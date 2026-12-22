package com.customnpcstudio.client;

import com.customnpcstudio.network.ModNetwork;
import com.customnpcstudio.npc.NpcData.ObjectiveType;
import com.customnpcstudio.npc.NpcData.QuestData;
import com.customnpcstudio.npc.NpcData.QuestObjective;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class NpcQuestScreen extends Screen {
    private static class QView {
        QuestData q; String state; boolean canTurnIn; List<Integer> prog = new ArrayList<>();
    }

    private final int entityId;
    private final String npcName;
    private final List<QView> quests = new ArrayList<>();
    private int idx = 0;

    public NpcQuestScreen(int entityId, String npcName, CompoundTag data) {
        super(Component.literal(npcName));
        this.entityId = entityId;
        this.npcName = npcName;
        ListTag list = data.getList("Quests", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            QView qv = new QView();
            qv.q = QuestData.load(t);
            qv.state = t.getString("State");
            qv.canTurnIn = t.getBoolean("CanTurnIn");
            ListTag pl = t.getList("Prog", Tag.TAG_INT);
            for (int j = 0; j < pl.size(); j++) qv.prog.add(pl.getInt(j));
            quests.add(qv);
        }
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        clearWidgets();
        int pw = Math.min(370, width - 36), ph = Math.min(228, height - 38);
        int px = (width - pw) / 2 - 12, py = (height - ph) / 2 + 10;
        if (quests.size() > 1) {
            addRenderableWidget(Button.builder(Component.literal("<"), b -> {
                idx = (idx - 1 + quests.size()) % quests.size(); init();
            }).bounds(px + 12, py + ph - 26, 22, 18).build());
            addRenderableWidget(Button.builder(Component.literal(">"), b -> {
                idx = (idx + 1) % quests.size(); init();
            }).bounds(px + 38, py + ph - 26, 22, 18).build());
        }
        if (!quests.isEmpty()) {
            QView qv = quests.get(idx);
            if (qv.state.equals("NEW")) {
                addRenderableWidget(Button.builder(Component.literal("Принять задание"), b ->
                        ModNetwork.CH.sendToServer(new ModNetwork.C2SQuestAction(entityId, qv.q.id, false)))
                        .bounds(px + pw - 165, py + ph - 26, 108, 18).build());
            } else if (qv.state.equals("ACTIVE") && qv.canTurnIn) {
                addRenderableWidget(Button.builder(Component.literal("Сдать задание"), b ->
                        ModNetwork.CH.sendToServer(new ModNetwork.C2SQuestAction(entityId, qv.q.id, true)))
                        .bounds(px + pw - 165, py + ph - 26, 108, 18).build());
            }
        }
        addRenderableWidget(Button.builder(Component.literal("Закрыть"), b -> onClose())
                .bounds(px + pw - 52, py + ph - 26, 44, 18).build());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int pw = Math.min(370, width - 36), ph = Math.min(228, height - 38);
        int px = (width - pw) / 2 - 12, py = (height - ph) / 2 + 10;
        DiscoStyle.drawPanel(g, px, py, pw, ph, DiscoStyle.ACCENT_OCHRE);

        int cardW = 74, cardH = 104, cardX = Math.min(width - cardW - 6, px + pw - cardW + 22);
        int textW = cardX - px - 22;

        g.drawString(font, "ЗАДАНИЯ", px + 14, py + 12, DiscoStyle.ACCENT_OCHRE, false);
        if (quests.isEmpty()) {
            g.drawString(font, "Нет доступных заданий.", px + 14, py + 38, DiscoStyle.TEXT_MUTED, false);
        } else {
            QView qv = quests.get(idx);
            String badge = switch (qv.state) {
                case "DONE" -> "§a[Выполнено]";
                case "ACTIVE" -> qv.canTurnIn ? "§e[Можно сдать]" : "§b[В процессе]";
                default -> "§6[Новое]";
            };
            g.drawString(font, qv.q.title + " " + badge, px + 14, py + 28, DiscoStyle.TEXT_PARCHMENT, false);
            int y = py + 43;
            for (FormattedCharSequence line : font.split(Component.literal(qv.q.description), textW)) {
                g.drawString(font, line, px + 14, y, DiscoStyle.TEXT_MUTED, false); y += 10;
            }
            y += 6;
            g.fill(px + 14, y, cardX - 8, y + 1, DiscoStyle.DIVIDER); y += 7;
            g.drawString(font, "Цели:", px + 14, y, DiscoStyle.ACCENT_TEAL, false); y += 11;
            for (int i = 0; i < qv.q.objectives.size(); i++) {
                QuestObjective o = qv.q.objectives.get(i);
                int cur = (i < qv.prog.size()) ? qv.prog.get(i) : 0;
                String line = "- " + o.type.label + ": " + o.targetId +
                        (o.type == ObjectiveType.REACH_LOCATION ? " (" + o.x + "," + o.y + "," + o.z + ")" : "") +
                        (qv.state.equals("ACTIVE") ? " [" + cur + "/" + o.count + "]" : " x" + o.count);
                int col = (qv.state.equals("DONE") || cur >= o.count) ? DiscoStyle.ACCENT_GREEN : DiscoStyle.TEXT_PARCHMENT;
                g.drawString(font, font.plainSubstrByWidth(line, pw - 96), px + 18, y, col, false);
                y += 11;
            }
            y += 6;
            g.drawString(font, "Награда: " + qv.q.rewardXp + " XP", px + 14, y, DiscoStyle.ACCENT_OCHRE, false);
            int rx = px + 115;
            for (ItemStack r : qv.q.rewardItems) {
                g.renderItem(r, rx, y - 4);
                g.renderItemDecorations(font, r, rx, y - 4);
                if (mx >= rx && mx <= rx + 16 && my >= y - 4 && my <= y + 12) g.renderTooltip(font, r, mx, my);
                rx += 18;
            }
            if (quests.size() > 1) {
                g.drawString(font, (idx + 1) + "/" + quests.size(), px + 66, py + ph - 21, DiscoStyle.TEXT_MUTED, false);
            }
        }
        DiscoStyle.drawPortraitCard(g, font, cardX, py - 20, cardW, cardH, npcName, entityId, mx, my);
        super.render(g, mx, my, pt);
    }
}
