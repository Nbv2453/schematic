package dev.autoschematic.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/**
 * 2D drawing helpers built on GuiGraphics.fill: rounded rectangles, vertical gradients, soft shadows.
 * All colours are ARGB. {@link #alpha} is a global multiplier used for open/close fade animations.
 */
public final class Draw {

    /** Global alpha multiplier (0..1) applied to every colour drawn through this class. */
    public static float alpha = 1f;

    private Draw() {
    }

    public static int a(int argb) {
        if (alpha >= 0.999f) {
            return argb;
        }
        int al = (int) (((argb >>> 24) & 0xFF) * alpha);
        return (argb & 0x00FFFFFF) | (al << 24);
    }

    public static int mix(int c1, int c2, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int a = (int) (((c1 >>> 24) & 0xFF) * (1 - t) + ((c2 >>> 24) & 0xFF) * t);
        int r = (int) (((c1 >> 16) & 0xFF) * (1 - t) + ((c2 >> 16) & 0xFF) * t);
        int g = (int) (((c1 >> 8) & 0xFF) * (1 - t) + ((c2 >> 8) & 0xFF) * t);
        int b = (int) ((c1 & 0xFF) * (1 - t) + (c2 & 0xFF) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public static int withAlpha(int rgb, int alpha255) {
        return ((alpha255 & 0xFF) << 24) | (rgb & 0x00FFFFFF);
    }

    public static void rect(GuiGraphics g, int x1, int y1, int x2, int y2, int color) {
        g.fill(x1, y1, x2, y2, a(color));
    }

    public static void round(GuiGraphics g, int x1, int y1, int x2, int y2, int r, int color) {
        roundGradient(g, x1, y1, x2, y2, r, color, color);
    }

    /** Rounded rectangle with a vertical gradient from {@code top} to {@code bottom}. */
    public static void roundGradient(GuiGraphics g, int x1, int y1, int x2, int y2, int r, int top, int bottom) {
        int w = x2 - x1;
        int h = y2 - y1;
        if (w <= 0 || h <= 0) {
            return;
        }
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        for (int row = 0; row < r; row++) {
            float dy = r - row - 0.5f;
            int inset = (int) Math.round(r - Math.sqrt(Math.max(0, r * r - dy * dy)));
            float t = (row + 0.5f) / h;
            int c = a(mix(top, bottom, t));
            g.fill(x1 + inset, y1 + row, x2 - inset, y1 + row + 1, c);
            float tb = (h - row - 0.5f) / h;
            int cb = a(mix(top, bottom, tb));
            g.fill(x1 + inset, y2 - row - 1, x2 - inset, y2 - row, cb);
        }
        int my1 = y1 + r;
        int my2 = y2 - r;
        if (my2 > my1) {
            if (top == bottom) {
                g.fill(x1, my1, x2, my2, a(top));
            } else {
                int cTop = a(mix(top, bottom, (float) r / h));
                int cBot = a(mix(top, bottom, (float) (h - r) / h));
                g.fillGradient(x1, my1, x2, my2, cTop, cBot);
            }
        }
    }

    /** Soft drop shadow: a few expanding translucent rounded rectangles behind a box. */
    public static void shadow(GuiGraphics g, int x1, int y1, int x2, int y2, int r, int spread, int maxAlpha) {
        for (int i = spread; i >= 1; i--) {
            int al = maxAlpha * (spread - i + 1) / (spread * (spread + 2));
            round(g, x1 - i, y1 - i + spread / 2, x2 + i, y2 + i + spread / 2, r + i, al << 24);
        }
    }

    public static void text(GuiGraphics g, Font f, String s, int x, int y, int color) {
        g.drawString(f, s, x, y, a(color), false);
    }

    public static void textRight(GuiGraphics g, Font f, String s, int xRight, int y, int color) {
        g.drawString(f, s, xRight - f.width(s), y, a(color), false);
    }

    public static void textCentered(GuiGraphics g, Font f, String s, int cx, int y, int color) {
        g.drawString(f, s, cx - f.width(s) / 2, y, a(color), false);
    }

    /** Draws text scaled by {@code scale} (top-left anchored). */
    public static void textScaled(GuiGraphics g, Font f, String s, int x, int y, float scale, int color) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.drawString(f, s, 0, 0, a(color), false);
        g.pose().popMatrix();
    }

    /** Shortens a string with an ellipsis so that it fits into {@code maxWidth} pixels. */
    public static String fit(Font f, String s, int maxWidth) {
        if (f.width(s) <= maxWidth) {
            return s;
        }
        String ell = "...";
        int end = s.length();
        while (end > 0 && f.width(s.substring(0, end) + ell) > maxWidth) {
            end--;
        }
        return s.substring(0, Math.max(0, end)) + ell;
    }
}
