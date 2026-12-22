package com.customnpcstudio.client;

import com.customnpcstudio.entity.CustomNpcEntity;
import com.customnpcstudio.menu.NpcTradeMenu;
import com.customnpcstudio.network.ModNetwork;
import com.customnpcstudio.npc.NpcData.TradeOffer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class NpcTradeScreen extends AbstractContainerScreen<NpcTradeMenu> {
    private int selOffer = 0;
    private final int[] maxUses = new int[CustomNpcEntity.MAX_TRADES];
    private final String[] reqFlags = new String[CustomNpcEntity.MAX_TRADES];
    private final String[] reqQuests = new String[CustomNpcEntity.MAX_TRADES];
    private EditBox boxMax, boxFlag, boxQuest;
    private final List<int[]> buyBounds = new ArrayList<>();

    public NpcTradeScreen(NpcTradeMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = 350;
        this.imageHeight = 232;
        for (int i = 0; i < CustomNpcEntity.MAX_TRADES; i++) {
            reqFlags[i] = ""; reqQuests[i] = "";
            if (i < menu.clientOffers.size()) {
                TradeOffer o = menu.clientOffers.get(i);
                maxUses[i] = o.maxUses; reqFlags[i] = o.requiredFlag; reqQuests[i] = o.requiredQuestId;
            }
        }
    }

    @Override
    protected void init() {
        super.init();
        clearWidgets();
        if (menu.editorMode) {
            for (int i = 0; i < CustomNpcEntity.MAX_TRADES; i++) {
                final int fi = i;
                int col = i / 4, row = i % 4;
                int bx = leftPos + 106 + col * 164, by = topPos + 24 + row * 28;
                addRenderableWidget(Button.builder(Component.literal(selOffer == i ? "★" : "#" + (i + 1)), b -> {
                    flushMeta(); selOffer = fi; init();
                }).bounds(bx, by, 24, 16).build());
            }
            boxMax = new EditBox(font, leftPos + 18, topPos + 150, 64, 14, Component.literal("Лимит"));
            boxMax.setValue(String.valueOf(maxUses[selOffer]));
            boxFlag = new EditBox(font, leftPos + 18, topPos + 174, 64, 14, Component.literal("Флаг"));
            boxFlag.setValue(reqFlags[selOffer]);
            boxQuest = new EditBox(font, leftPos + 18, topPos + 198, 64, 14, Component.literal("Квест"));
            boxQuest.setValue(reqQuests[selOffer]);
            addRenderableWidget(boxMax); addRenderableWidget(boxFlag); addRenderableWidget(boxQuest);

            addRenderableWidget(Button.builder(Component.literal("Сохранить"), b -> {
                flushMeta();
                CompoundTag root = new CompoundTag();
                ListTag ml = new ListTag();
                for (int i = 0; i < CustomNpcEntity.MAX_TRADES; i++) {
                    CompoundTag t = new CompoundTag();
                    t.putInt("MaxUses", maxUses[i]);
                    t.putString("ReqFlag", reqFlags[i]);
                    t.putString("ReqQuest", reqQuests[i]);
                    ml.add(t);
                }
                root.put("Meta", ml);
                ModNetwork.CH.sendToServer(new ModNetwork.C2SSaveTradeMeta(menu.entityId, root));
            }).bounds(leftPos + 266, topPos + 152, 74, 18).build());

            addRenderableWidget(Button.builder(Component.literal("В редактор"), b ->
                    ModNetwork.CH.sendToServer(new ModNetwork.C2SHubAction(menu.entityId, (byte) 3)))
                    .bounds(leftPos + 266, topPos + 176, 74, 18).build());
        } else {
            addRenderableWidget(Button.builder(Component.literal("Закрыть"), b -> onClose())
                    .bounds(leftPos + 268, topPos + 196, 72, 18).build());
        }
    }

    private void flushMeta() {
        if (!menu.editorMode || boxMax == null) return;
        try { maxUses[selOffer] = Math.max(0, Integer.parseInt(boxMax.getValue().trim())); } catch (Exception ignored) {}
        reqFlags[selOffer] = boxFlag.getValue().trim();
        reqQuests[selOffer] = boxQuest.getValue().trim();
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (menu.editorMode && key != 256 && ((boxMax != null && boxMax.isFocused()) ||
                (boxFlag != null && boxFlag.isFocused()) || (boxQuest != null && boxQuest.isFocused()))) {
            return super.keyPressed(key, scan, mods) || true;
        }
        return super.keyPressed(key, scan, mods);
    }

    private boolean canAfford(TradeOffer o) {
        return hasStack(o.costA) && hasStack(o.costB);
    }

    private boolean hasStack(ItemStack cost) {
        if (cost.isEmpty() || minecraft == null || minecraft.player == null) return true;
        int need = cost.getCount();
        Inventory inv = minecraft.player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && ItemStack.isSameItemSameTags(s, cost)) need -= s.getCount();
        }
        return need <= 0;
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {}

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        DiscoStyle.drawPanel(g, leftPos, topPos, imageWidth, imageHeight, DiscoStyle.ACCENT_OCHRE);
        String head = menu.editorMode
                ? "РЕДАКТОР ТОРГОВЛИ  (ЛКМ: копия/убрать | ПКМ: 1/+1)"
                : "ТОРГОВЛЯ — " + title.getString();
        g.drawString(font, head, leftPos + 14, topPos + 10, DiscoStyle.ACCENT_OCHRE, false);

        // Рамка инвентаря игрока
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 9; c++)
                drawSlotBox(g, leftPos + 93 + c * 18, topPos + 147 + r * 18);
        for (int c = 0; c < 9; c++) drawSlotBox(g, leftPos + 93 + c * 18, topPos + 205);

        buyBounds.clear();
        if (menu.editorMode) {
            for (int i = 0; i < CustomNpcEntity.MAX_TRADES; i++) {
                int col = i / 4, row = i % 4;
                int bx = leftPos + 17 + col * 164, by = topPos + 23 + row * 28;
                drawSlotBox(g, bx, by); drawSlotBox(g, bx + 20, by);
                g.drawString(font, "→", bx + 41, by + 4, selOffer == i ? DiscoStyle.ACCENT_RUST : DiscoStyle.TEXT_MUTED, false);
                drawSlotBox(g, bx + 54, by);
            }
            g.drawString(font, "Лимит #" + (selOffer + 1) + ":", leftPos + 18, topPos + 141, DiscoStyle.TEXT_MUTED, false);
            g.drawString(font, "Флаг:", leftPos + 18, topPos + 165, DiscoStyle.TEXT_MUTED, false);
            g.drawString(font, "Квест:", leftPos + 18, topPos + 189, DiscoStyle.TEXT_MUTED, false);
        } else {
            for (int i = 0; i < menu.clientOffers.size(); i++) {
                TradeOffer o = menu.clientOffers.get(i);
                int used = menu.usedCounts.get(i);
                boolean soldOut = o.maxUses > 0 && used >= o.maxUses;
                boolean ok = !soldOut && canAfford(o);
                int col = i / 4, row = i % 4;
                int bx = leftPos + 14 + col * 164, by = topPos + 24 + row * 28;
                g.fill(bx, by, bx + 158, by + 24, DiscoStyle.BG_CARD);
                g.renderOutline(bx, by, 158, 24, ok ? DiscoStyle.BORDER_BRASS : DiscoStyle.BORDER_DIM);

                drawOfferItem(g, o.costA, bx + 4, by + 4, mx, my);
                drawOfferItem(g, o.costB, bx + 23, by + 4, mx, my);
                g.drawString(font, "→", bx + 44, by + 8, DiscoStyle.ACCENT_OCHRE, false);
                drawOfferItem(g, o.result, bx + 56, by + 4, mx, my);

                int btnX = bx + 98, btnY = by + 4, btnW = 54, btnH = 16;
                boolean hov = ok && mx >= btnX && mx <= btnX + btnW && my >= btnY && my <= btnY + btnH;
                g.fill(btnX, btnY, btnX + btnW, btnY + btnH, hov ? DiscoStyle.ACCENT_RUST : (ok ? 0xFF283229 : 0xFF202226));
                g.renderOutline(btnX, btnY, btnW, btnH, ok ? DiscoStyle.ACCENT_GREEN : DiscoStyle.BORDER_DIM);
                String lbl = soldOut ? "Пусто" : "Купить";
                g.drawCenteredString(font, lbl, btnX + btnW / 2, btnY + 4, ok ? DiscoStyle.TEXT_PARCHMENT : DiscoStyle.TEXT_MUTED);
                if (o.maxUses > 0) g.drawString(font, (o.maxUses - used) + "", bx + 78, by + 8, DiscoStyle.TEXT_MUTED, false);
                if (ok) buyBounds.add(new int[]{menu.realIndices.get(i), btnX, btnY, btnW, btnH});
            }
            if (menu.clientOffers.isEmpty()) {
                g.drawString(font, "Товаров пока нет.", leftPos + 18, topPos + 36, DiscoStyle.TEXT_MUTED, false);
            }
        }
    }

    private void drawSlotBox(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + 18, y + 18, 0xFF101216);
        g.renderOutline(x, y, 18, 18, DiscoStyle.BORDER_DIM);
    }

    private void drawOfferItem(GuiGraphics g, ItemStack s, int x, int y, int mx, int my) {
        if (s.isEmpty()) return;
        g.renderItem(s, x, y);
        g.renderItemDecorations(font, s, x, y);
        if (mx >= x && mx <= x + 16 && my >= y && my <= y + 16) g.renderTooltip(font, s, mx, my);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int btn) {
        if (!menu.editorMode && btn == 0) {
            for (int[] b : buyBounds) {
                if (mx >= b[1] && mx <= b[1] + b[3] && my >= b[2] && my <= b[2] + b[4]) {
                    ModNetwork.CH.sendToServer(new ModNetwork.C2SExecuteTrade(menu.entityId, b[0]));
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, btn);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        super.render(g, mx, my, pt);
        renderTooltip(g, mx, my);
    }
}
