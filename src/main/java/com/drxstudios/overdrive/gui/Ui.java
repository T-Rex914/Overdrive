package com.drxstudios.overdrive.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Drawing helpers and the color palette for Overdrive's screens. */
final class Ui {
    // Surfaces
    static final int PANEL = 0xF20D1117;
    static final int CARD = 0xFF161B22;
    static final int CARD_HOVER = 0xFF1D242D;
    static final int CARD_INSET = 0xFF11161D;
    static final int BORDER = 0xFF2A313B;

    // Text
    static final int TEXT = 0xFFE6EDF3;
    static final int TEXT_MUTED = 0xFF9AA4AF;
    static final int TEXT_DIM = 0xFF6E7681;

    // Brand
    static final int THEME = 0xFFF2763A;
    static final int THEME_END = 0xFFE0405E;
    static final int THEME_LIGHT = 0xFFFFB27A;

    // Status
    static final int GOOD = 0xFF3FB950;
    static final int WARN = 0xFFD29922;
    static final int BAD = 0xFFF85149;
    static final int INFO = 0xFF58A6FF;

    private Ui() {
    }

    static int alpha(int color, float alpha) {
        int a = Math.round(((color >>> 24) & 0xFF) * Math.max(0f, Math.min(1f, alpha)));
        return (a << 24) | (color & 0x00FFFFFF);
    }

    static int lerpColor(int from, int to, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int a = (int) (((from >>> 24) & 0xFF) + (((to >>> 24) & 0xFF) - ((from >>> 24) & 0xFF)) * t);
        int r = (int) (((from >> 16) & 0xFF) + (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * t);
        int g = (int) (((from >> 8) & 0xFF) + (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * t);
        int b = (int) ((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    /** Rectangle with 1px chamfered corners, which reads as rounded at GUI scale. */
    static void card(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
        if (w <= 2 || h <= 2) {
            g.fill(x, y, x + w, y + h, color);
            return;
        }
        g.fill(x + 1, y, x + w - 1, y + h, color);
        g.fill(x, y + 1, x + 1, y + h - 1, color);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    /** 1px border following the chamfered card shape. */
    static void cardBorder(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
        g.fill(x + 1, y, x + w - 1, y + 1, color);
        g.fill(x + 1, y + h - 1, x + w - 1, y + h, color);
        g.fill(x, y + 1, x + 1, y + h - 1, color);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    /** Left-to-right gradient, drawn as thin vertical strips. */
    static void horizontalGradient(GuiGraphicsExtractor g, int x, int y, int w, int h, int left, int right) {
        int strip = 2;
        for (int i = 0; i < w; i += strip) {
            int sw = Math.min(strip, w - i);
            float t = w <= 1 ? 0f : (i + sw * 0.5f) / w;
            g.fill(x + i, y, x + i + sw, y + h, lerpColor(left, right, t));
        }
    }

    /** Pill-shaped status tag; returns its width. */
    static int pill(GuiGraphicsExtractor g, Font font, String text, int x, int y, int background, int foreground) {
        int w = font.width(text) + 10;
        card(g, x, y, w, 12, background);
        g.text(font, text, x + 5, y + 2, foreground);
        return w;
    }

    static String truncate(Font font, String text, int maxWidth) {
        if (font.width(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "...";
        int target = maxWidth - font.width(ellipsis);
        int end = text.length();
        while (end > 0 && font.width(text.substring(0, end)) > target) {
            end--;
        }
        return text.substring(0, Math.max(0, end)) + ellipsis;
    }

    /** Frame-time color: green under 60 FPS budget, amber under 30 FPS budget, red above. */
    static int frameColor(float millis) {
        if (millis <= 16.7f) {
            return lerpColor(GOOD, 0xFF7CE38B, millis / 16.7f);
        }
        if (millis <= 33.3f) {
            return lerpColor(WARN, 0xFFFF9F43, (millis - 16.7f) / 16.6f);
        }
        return BAD;
    }

    static String compact(int value) {
        if (value >= 10_000) {
            return (value / 1000) + "k";
        }
        if (value >= 1_000) {
            return String.format(java.util.Locale.ROOT, "%.1fk", value / 1000f);
        }
        return Integer.toString(value);
    }
}
