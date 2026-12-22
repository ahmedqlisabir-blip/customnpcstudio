package com.customnpcstudio.client;

import com.customnpcstudio.network.ModNetwork;
import com.customnpcstudio.npc.NpcData;
import com.customnpcstudio.npc.NpcData.OptionIcon;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class NpcDialogueScreen extends Screen {
    private record Opt(int realIdx, String label, String tag, OptionIcon icon) {}
    private record HitBox(int realIdx, int x, int y, int w, int h) {}

    private final int entityId;
    private final String npcName;
    private final String nodeId;
    private final String npcText;
    private final String soundName;
    private final List<Opt> options = new ArrayList<>();
    private final List<HitBox> hits = new ArrayList<>();
    private boolean voicePlayed = false;
    private static SoundInstance activeVoice;

    public NpcDialogueScreen(int entityId, String npcName, CompoundTag node) {
        super(Component.literal(npcName));
        this.entityId = entityId;
        this.npcName = npcName;
        this.nodeId = node.getString("Id");
        this.npcText = node.getString("Text");
        this.soundName = node.getString("Sound");
        ListTag list = node.getList("Options", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            options.add(new Opt(t.getInt("RealIdx"), t.getString("Label"), t.getString("Tag"),
                    NpcData.safeEnum(OptionIcon.class, t.getString("Icon"), OptionIcon.DIAMOND)));
        }
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        super.init();
        if (!voicePlayed && !soundName.isEmpty() && minecraft != null) {
            voicePlayed = true;
            stopVoice();
            String key = soundName.toLowerCase(Locale.ROOT).replace(".ogg", "").replaceAll("[^a-z0-9_]", "_");
            if (!key.isEmpty()) {
                ResourceLocation rl = new ResourceLocation("inlandvoice", key);
                if (minecraft.getSoundManager().getSoundEvent(rl) != null) {
                    activeVoice = SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(rl), 1.0F, 1.0F);
                    minecraft.getSoundManager().play(activeVoice);
                }
            }
        }
    }

    private void stopVoice() {
        if (activeVoice != null && minecraft != null) {
            minecraft.getSoundManager().stop(activeVoice);
            activeVoice = null;
        }
    }

    @Override
    public void removed() {
        stopVoice();
        super.removed();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int pw = Math.min(390, width - 36);
        int ph = Math.min(238, height - 38);
        int px = (width - pw) / 2 - 14;
        if (px < 12) px = (width - pw) / 2;
        int py = (height - ph) / 2 + 12;

        DiscoStyle.drawPanel(g, px, py, pw, ph, DiscoStyle.ACCENT_OCHRE);

        int cardW = 78, cardH = 112;
        int cardX = px + pw - cardW + 24;
        if (cardX + cardW > width - 6) cardX = width - cardW - 6;
        int cardY = py - 24;
        int textMaxW = cardX - px - 22;

        DiscoStyle.drawFrieze(g, px + 10, py + 12, Math.max(120, cardX - px - 14), 28);

        int curY = py + 50;
        for (FormattedCharSequence line : font.split(Component.literal(npcText), textMaxW)) {
            g.drawString(font, line, px + 16, curY, DiscoStyle.TEXT_PARCHMENT, false);
            curY += 11;
        }

        curY += 6;
        g.fill(px + 14, curY, cardX - 10, curY + 1, DiscoStyle.DIVIDER);
        g.fill(px + 14, curY - 1, px + 17, curY + 2, DiscoStyle.BORDER_BRASS);
        curY += 12;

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
            for (FormattedCharSequence raw : lines) {
                if (hov) {
                    g.drawString(font, raw, px + 32, ly, DiscoStyle.TEXT_PARCHMENT, false);
                    g.fill(px + 32, ly + 9, px + 32 + font.width(raw), ly + 10, DiscoStyle.ACCENT_RUST);
                } else {
                    int baseCol = (o.icon == OptionIcon.UNLOCK) ? DiscoStyle.ACCENT_TEAL : 0xFFD9CEB8;
                    g.drawString(font, raw, px + 32, ly, baseCol, false);
                }
                ly += 11;
            }
            hits.add(new HitBox(o.realIdx, px + 14, curY - 2, optW + 20, optH + 2));
            curY = ly + 5;
        }

        if (options.isEmpty()) {
            g.drawString(font, "[ESC] Закрыть разговор", px + 16, curY + 6, DiscoStyle.TEXT_MUTED, false);
        }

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
