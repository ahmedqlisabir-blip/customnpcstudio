package com.customnpcstudio.client;

import com.customnpcstudio.network.ModNetwork;
import com.customnpcstudio.npc.NpcData;
import com.customnpcstudio.npc.NpcData.OptionIcon;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

public class NpcDialogueScreen extends Screen {
    private record Opt(int realIdx, String label, String tag, OptionIcon icon) {}
    private record HitBox(int realIdx, int x, int y, int w, int h) {}

    private final int entityId;
    private final String npcName;
    private final String nodeId;
    private final String npcText;
    private final List<Opt> options = new ArrayList<>();
    private final List<HitBox> hits = new ArrayList<>();

    public NpcDialogueScreen(int entityId, String npcName, CompoundTag node) {
        super(Component.literal(npcName));
        this.entityId = entityId;
        this.npcName = npcName;
        this.nodeId = node.getString("Id");
        this.npcText = node.getString("Text");
        ListTag list = node.getList("Options", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            options.add(new Opt(t.getInt("RealIdx"), t.getString("Label"), t.getString("Tag"),
                    NpcData.safeEnum(OptionIcon.class, t.getString("Icon"), OptionIcon.DIAMOND)));
        }
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int pw = Math.min(390, width - 36);
        int ph = Math.min(238, height - 38);
        int px = (width - pw) / 2 - 14;
        if (px < 12) px = (width - pw) / 2;
        int py = (height - ph) / 2 + 12;

        // 1. Основное окно диалога (макет скриншота 1 в палитре Disco Elysium)
        DiscoStyle.drawPanel(g, px, py, pw, ph, DiscoStyle.ACCENT_OCHRE);

        // 2. Выступающая вертикальная карточка портрета + имя (перекрывает правый верхний угол!)
        int cardW = 78, cardH = 112;
        int cardX = px + pw - cardW + 24;
        if (cardX + cardW > width - 6) cardX = width - cardW - 6;
        int cardY = py - 24;
        int textMaxW = cardX - px - 22;

        // 3. Декоративный фриз в верхней части диалога
        DiscoStyle.drawFrieze(g, px + 10, py + 12, Math.max(120, cardX - px - 14), 28);

        // 4. Реплика NPC
        int curY = py + 50;
        List<FormattedCharSequence> npcLines = font.split(Component.literal(npcText), textMaxW);
        for (FormattedCharSequence line : npcLines) {
            g.drawString(font, line, px + 16, curY, DiscoStyle.TEXT_PARCHMENT, false);
            curY += 11;
        }

        // Тонкий латунный разделитель под репликой
        curY += 6;
        g.fill(px + 14, curY, cardX - 10, curY + 1, DiscoStyle.DIVIDER);
        g.fill(px + 14, curY - 1, px + 17, curY + 2, DiscoStyle.BORDER_BRASS);
        curY += 12;

        // 5. Варианты ответа (иконка + текст + [Тег действия] + подчёркивание при наведении)
        hits.clear();
        for (Opt o : options) {
            String full = o.tag.isEmpty() ? o.label : o.label + " [" + o.tag + "]";
            int optW = Math.min(pw - 42, (curY < cardY + cardH) ? textMaxW - 14 : pw - 42);
            List<FormattedCharSequence> lines = font.split(Component.literal(full), Math.max(90, optW));
            int optH = Math.max(12, lines.size() * 11);
            boolean hov = mx >= px + 14 && mx <= px + 34 + optW && my >= curY - 2 && my <= curY + optH;

            if (hov) {
                g.fill(px + 12, curY - 2, px + 32 + optW, curY + optH, 0x33D25233);
                g.fill(px + 12, curY - 2, px + 14, curY + optH, DiscoStyle.ACCENT_RUST);
            }
            DiscoStyle.drawOptionIcon(g, o.icon, px + 17, curY + 1, hov);

            int ly = curY;
            for (int li = 0; li < lines.size(); li++) {
                FormattedCharSequence raw = lines.get(li);
                if (hov) {
                    g.drawString(font, raw, px + 32, ly, DiscoStyle.TEXT_PARCHMENT, false);
                    int lw = font.width(raw);
                    g.fill(px + 32, ly + 9, px + 32 + lw, ly + 10, DiscoStyle.ACCENT_RUST);
                } else {
                    int baseCol = (o.icon == OptionIcon.UNLOCK) ? DiscoStyle.ACCENT_TEAL : 0xFFD9CEB8;
                    g.drawString(font, raw, px + 32, ly, baseCol, false);
                }
                ly += 11;
            }
            hits.add(new HitBox(o.realIdx, px + 14, curY - 2, optW + 20, optH + 2));
            curY = ly + 5;
        }

        // Если ответов пока нет — подсказка ESC
        if (options.isEmpty()) {
            g.drawString(font, "[ESC] Закрыть разговор", px + 16, curY + 6, DiscoStyle.TEXT_MUTED, false);
        }

        // 6. Рисуем выступающий портрет поверх рамки
        DiscoStyle.drawPortraitCard(g, font, cardX, cardY, cardW, cardH, npcName, entityId, mx, my);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int btn) {
        if (btn == 0) {
            for (HitBox h : hits) {
                if (mx >= h.x && mx <= h.x + h.w && my >= h.y && my <= h.y + h.h) {
                    minecraft.setScreen(null);
                    ModNetwork.CH.sendToServer(new ModNetwork.C2SDialogueChoice(entityId, nodeId, h.realIdx));
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, btn);
    }
}
