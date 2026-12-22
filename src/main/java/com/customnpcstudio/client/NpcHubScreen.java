package com.customnpcstudio.client;

import com.customnpcstudio.entity.CustomNpcEntity;
import com.customnpcstudio.network.ModNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

public class NpcHubScreen extends Screen {
    private record HubBtn(String label, int icon, int accent, byte action) {}

    private final int entityId;
    private final String npcName;
    private final List<HubBtn> buttons = new ArrayList<>();

    public NpcHubScreen(int entityId, String npcName, byte flags, boolean isAdmin) {
        super(Component.literal(npcName));
        this.entityId = entityId;
        this.npcName = npcName;
        if ((flags & CustomNpcEntity.FLAG_DIALOGUE) != 0)
            buttons.add(new HubBtn("Поговорить", 0, DiscoStyle.ACCENT_TEAL, (byte) 0));
        if ((flags & CustomNpcEntity.FLAG_TRADING) != 0)
            buttons.add(new HubBtn("Торговать", 1, DiscoStyle.ACCENT_OCHRE, (byte) 1));
        if ((flags & CustomNpcEntity.FLAG_QUESTS) != 0)
            buttons.add(new HubBtn("Задания", 2, DiscoStyle.ACCENT_OCHRE, (byte) 2));
        if (isAdmin)
            buttons.add(new HubBtn("Настроить NPC", 3, DiscoStyle.ACCENT_RUST, (byte) 3));
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        // Лёгкая кинематографичная виньетка (как на скрине 2 — мир виден позади!)
        g.fillGradient(0, 0, width, height, 0x3308090C, 0x6608090C);

        int bx = Math.max(24, width / 2 - 140);
        int bw = 185, bh = 28, gap = 8;
        int totalH = buttons.size() * (bh + gap);
        int startY = (height - totalH) / 2;

        // Имя персонажа над списком лент
        g.drawString(font, npcName, bx + 4, startY - 14, DiscoStyle.ACCENT_OCHRE, true);

        for (int i = 0; i < buttons.size(); i++) {
            HubBtn b = buttons.get(i);
            int by = startY + i * (bh + gap);
            boolean hov = mx >= bx && mx <= bx + bw && my >= by && my <= by + bh;
            DiscoStyle.drawRibbonButton(g, font, bx, by, bw, bh, b.label, b.icon, b.accent, hov);
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int btn) {
        if (btn == 0) {
            int bx = Math.max(24, width / 2 - 140);
            int bw = 185, bh = 28, gap = 8;
            int startY = (height - buttons.size() * (bh + gap)) / 2;
            for (int i = 0; i < buttons.size(); i++) {
                int by = startY + i * (bh + gap);
                if (mx >= bx && mx <= bx + bw && my >= by && my <= by + bh) {
                    ModNetwork.CH.sendToServer(new ModNetwork.C2SHubAction(entityId, buttons.get(i).action));
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, btn);
    }
}
