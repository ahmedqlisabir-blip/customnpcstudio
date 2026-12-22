package com.customnpcstudio.client;

import com.customnpcstudio.entity.CustomNpcEntity;
import com.customnpcstudio.npc.NpcData.OptionIcon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

public final class DiscoStyle {
    private DiscoStyle() {}

    // Палитра Disco Elysium: графитовый уголь, старый пергамент, ржавая терракота, охра, холодный сланец
    public static final int BG_INK          = 0xEE111317;
    public static final int BG_PANEL        = 0xF31A1D23;
    public static final int BG_PANEL_DARK   = 0xF613151A;
    public static final int BG_CARD         = 0xF821252C;
    public static final int BG_HOVER        = 0xF42E211D;
    public static final int BORDER_OUTER    = 0xFF07080A;
    public static final int BORDER_BRASS    = 0xFFA5844C;
    public static final int BORDER_DIM      = 0xFF453F36;
    public static final int ACCENT_RUST     = 0xFFD25233;
    public static final int ACCENT_TEAL     = 0xFF74B3C7;
    public static final int ACCENT_OCHRE    = 0xFFD9A648;
    public static final int ACCENT_GREEN    = 0xFF7FBC84;
    public static final int TEXT_PARCHMENT  = 0xFFEAE0CE;
    public static final int TEXT_MUTED      = 0xFF9C9485;
    public static final int DIVIDER         = 0xFF494238;

    public static void drawPanel(GuiGraphics g, int x, int y, int w, int h, int accent) {
        // Внешняя тень-подтёк (эффект живописной рамки DE)
        g.fill(x - 3, y - 3, x + w + 3, y + h + 3, 0x66000000);
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, BORDER_OUTER);
        g.fillGradient(x, y, x + w, y + h, BG_PANEL, BG_PANEL_DARK);
        // Двойная латунная/ржавая рамка
        g.renderOutline(x, y, w, h, BORDER_BRASS);
        g.renderOutline(x + 3, y + 3, w - 6, h - 6, BORDER_DIM);
        // Верхняя полоса акцента и лёгкий фактурный градиент сбоку
        g.fill(x + 4, y + 4, x + w - 4, y + 6, accent);
        g.fillGradient(x + 4, y + 6, x + 22, y + h - 4, 0x18FFFFFF, 0x00000000);
        // Угловые скобы
        int c = accent;
        g.fill(x - 1, y - 1, x + 10, y + 1, c);
        g.fill(x - 1, y - 1, x + 1, y + 10, c);
        g.fill(x + w - 10, y + h - 1, x + w + 1, y + h + 1, c);
        g.fill(x + w - 1, y + h - 10, x + w + 1, y + h + 1, c);
    }

    public static void drawFrieze(GuiGraphics g, int x, int y, int w, int h) {
        // Декоративная полоса в верхней части диалога (отсылка к скриншоту 1 в геометрии DE)
        g.fill(x, y, x + w, y + h, 0xFF14171D);
        g.fill(x, y + h - 1, x + w, y + h, BORDER_BRASS);
        g.fill(x, y, x + w, y + 1, BORDER_DIM);
        for (int i = x + 6; i < x + w - 10; i += 14) {
            int barH = 4 + ((i * 7) % Math.max(4, h - 8));
            g.fill(i, y + h - barH - 2, i + 2, y + h - 2, (i % 28 == 0) ? 0x88D25233 : 0x5574B3C7);
            g.fill(i + 5, y + 4, i + 7, y + h - 5, 0x33A5844C);
        }
        // Центральный «диск солнца / мысль DE»
        int cx = x + w / 2, cy = y + h / 2;
        g.fill(cx - 10, cy - 10, cx + 10, cy + 10, 0xFF231C19);
        g.renderOutline(cx - 10, cy - 10, 20, 20, ACCENT_OCHRE);
        g.fill(cx - 6, cy - 6, cx + 6, cy + 6, ACCENT_RUST);
        g.fill(cx - 2, cy - 2, cx + 2, cy + 2, TEXT_PARCHMENT);
        for (int k = -4; k <= 4; k++) {
            g.fill(cx + k * 7, cy + 10, cx + k * 7 + 1, y + h - 1, 0x55D9A648);
        }
    }

    public static void drawPortraitCard(GuiGraphics g, Font font, int x, int y, int w, int h,
                                        String npcName, int entityId, int mouseX, int mouseY) {
        int nameH = 20;
        int portH = h - nameH - 4;
        // Основная выступающая карточка портрета (как у Нинель на скрине 1)
        drawPanel(g, x, y, w, portH, ACCENT_RUST);
        g.fillGradient(x + 4, y + 6, x + w - 4, y + portH - 4, 0xFF252A34, 0xFF121014);
        // Вертикальная живописная полоса позади персонажа
        g.fill(x + w / 2 - 14, y + 6, x + w / 2 + 14, y + portH - 4, 0x22D25233);

        Entity e = Minecraft.getInstance().level != null ? Minecraft.getInstance().level.getEntity(entityId) : null;
        if (e instanceof LivingEntity le) {
            float sc = (e instanceof CustomNpcEntity cne) ? cne.getNpcScale() : 1.0F;
            int renderScale = (int) Math.max(18, Math.min(72, (portH * 0.72F) / Math.max(0.4F, sc)));
            int cx = x + w / 2;
            int baseY = y + portH + (int) (renderScale * 1.12F);
            g.enableScissor(x + 4, y + 6, x + w - 4, y + portH - 4);
            InventoryScreen.renderEntityInInventoryFollowsMouse(g, cx, baseY, renderScale,
                    (float) (cx - mouseX), (float) (y + portH * 0.38F - mouseY), le);
            g.disableScissor();
        } else {
            g.drawCenteredString(font, "?", x + w / 2, y + portH / 2 - 4, TEXT_MUTED);
        }

        // Табличка имени прямо под портретом
        int ny = y + portH + 2;
        drawPanel(g, x - 4, ny, w + 8, nameH, ACCENT_OCHRE);
        String trim = font.plainSubstrByWidth(npcName, w - 2);
        g.drawCenteredString(font, trim, x + w / 2, ny + 6, TEXT_PARCHMENT);
    }

    public static void drawOptionIcon(GuiGraphics g, OptionIcon icon, int x, int y, boolean hovered) {
        int c = hovered ? ACCENT_RUST : (icon == OptionIcon.UNLOCK ? ACCENT_TEAL : ACCENT_OCHRE);
        switch (icon) {
            case UNLOCK -> {
                // Открытый замок как на скриншоте 1
                g.fill(x + 1, y + 4, x + 7, y + 9, c);
                g.fill(x + 3, y + 6, x + 5, y + 7, BG_PANEL);
                g.fill(x + 5, y, x + 8, y + 1, c);
                g.fill(x + 7, y, x + 8, y + 4, c);
                g.fill(x + 4, y, x + 5, y + 2, c);
            }
            case TRADE -> {
                g.fill(x + 1, y + 1, x + 7, y + 7, ACCENT_OCHRE);
                g.renderOutline(x + 1, y + 1, 6, 6, hovered ? TEXT_PARCHMENT : BORDER_OUTER);
                g.fill(x + 3, y + 3, x + 5, y + 5, TEXT_PARCHMENT);
            }
            case QUEST -> {
                g.fill(x + 3, y, x + 5, y + 6, ACCENT_OCHRE);
                g.fill(x + 3, y + 7, x + 5, y + 9, hovered ? TEXT_PARCHMENT : ACCENT_RUST);
            }
            case GIFT -> {
                g.fill(x + 1, y + 3, x + 8, y + 9, ACCENT_RUST);
                g.fill(x + 4, y + 3, x + 5, y + 9, ACCENT_OCHRE);
                g.fill(x, y + 2, x + 9, y + 4, ACCENT_OCHRE);
            }
            default -> {
                // Ромб ◇
                g.fill(x + 3, y + 1, x + 5, y + 2, c);
                g.fill(x + 2, y + 2, x + 6, y + 3, c);
                g.fill(x + 1, y + 3, x + 7, y + 5, hovered ? c : BG_PANEL);
                g.renderOutline(x + 1, y + 3, 6, 2, c);
                g.fill(x + 2, y + 5, x + 6, y + 6, c);
                g.fill(x + 3, y + 6, x + 5, y + 7, c);
            }
        }
    }

    public static void drawRibbonButton(GuiGraphics g, Font font, int x, int y, int w, int h,
                                        String text, int iconKind, int accent, boolean hovered) {
        // Скрин 2: квадратная рамка-иконка слева + рваная лента справа в тёмном стиле Disco Elysium
        int box = h;
        int rx = x + box + 4;
        int rw = w - box - 4;
        g.fill(x - 1, y - 1, x + box + 1, y + box + 1, BORDER_OUTER);
        g.fill(x, y, x + box, y + box, hovered ? BG_HOVER : BG_CARD);
        g.renderOutline(x, y, box, box, hovered ? ACCENT_RUST : accent);
        g.renderOutline(x + 2, y + 2, box - 4, box - 4, BORDER_DIM);
        drawHubIcon(g, iconKind, x + box / 2 - 5, y + box / 2 - 5, hovered ? ACCENT_RUST : accent);

        // Сама лента с «рваным» правым краем
        g.fill(rx - 1, y + 2, rx + rw + 2, y + h - 2, BORDER_OUTER);
        g.fillGradient(rx, y + 3, rx + rw, y + h - 3, hovered ? BG_HOVER : BG_PANEL, BG_PANEL_DARK);
        g.fill(rx, y + 3, rx + rw, y + 4, hovered ? ACCENT_RUST : BORDER_BRASS);
        g.fill(rx, y + h - 4, rx + rw - 4, y + h - 3, hovered ? ACCENT_RUST : BORDER_DIM);
        g.fill(rx, y + 3, rx + 2, y + h - 3, accent);
        // Вырез-треугольник справа
        g.fill(rx + rw - 6, y + h / 2 - 2, rx + rw + 2, y + h / 2 + 2, 0x00000000);
        g.fill(rx + rw - 2, y + 3, rx + rw, y + h / 2 - 2, hovered ? ACCENT_RUST : BORDER_DIM);
        g.fill(rx + rw - 2, y + h / 2 + 2, rx + rw, y + h - 3, hovered ? ACCENT_RUST : BORDER_DIM);

        int col = hovered ? TEXT_PARCHMENT : 0xFFD9CEB8;
        g.drawString(font, text, rx + 10, y + (h - 8) / 2, col, false);
        if (hovered) g.fill(rx + 10, y + (h + 8) / 2 + 1, rx + 10 + font.width(text), y + (h + 8) / 2 + 2, ACCENT_RUST);
    }

    private static void drawHubIcon(GuiGraphics g, int kind, int x, int y, int col) {
        switch (kind) {
            case 0 -> { // Диалог (облако речи)
                g.fill(x, y + 1, x + 10, y + 7, TEXT_PARCHMENT);
                g.fill(x + 2, y + 7, x + 5, y + 10, TEXT_PARCHMENT);
                g.fill(x + 2, y + 3, x + 3, y + 5, BG_PANEL);
                g.fill(x + 5, y + 3, x + 6, y + 5, BG_PANEL);
                g.fill(x + 8, y + 3, x + 9, y + 5, BG_PANEL);
            }
            case 1 -> { // Торговля (подарок/монета)
                g.fill(x + 1, y + 3, x + 9, y + 10, ACCENT_RUST);
                g.fill(x + 4, y + 3, x + 6, y + 10, ACCENT_OCHRE);
                g.fill(x, y + 2, x + 10, y + 4, ACCENT_OCHRE);
                g.fill(x + 2, y, x + 4, y + 2, ACCENT_OCHRE);
                g.fill(x + 6, y, x + 8, y + 2, ACCENT_OCHRE);
            }
            case 2 -> { // Задания (звезда/свиток)
                g.fill(x + 1, y + 1, x + 9, y + 9, ACCENT_OCHRE);
                g.fill(x + 2, y + 2, x + 8, y + 8, BG_PANEL);
                g.fill(x + 4, y + 3, x + 6, y + 6, TEXT_PARCHMENT);
                g.fill(x + 4, y + 7, x + 6, y + 8, col);
            }
            default -> { // Админ-настройки
                g.fill(x + 1, y + 4, x + 9, y + 6, ACCENT_TEAL);
                g.fill(x + 4, y + 1, x + 6, y + 9, ACCENT_TEAL);
                g.fill(x + 3, y + 3, x + 7, y + 7, BG_PANEL);
                g.fill(x + 4, y + 4, x + 6, y + 6, ACCENT_RUST);
            }
        }
    }
}
