package dev.hugosmp.ai.gui;
import dev.hugosmp.ai.config.AssistantConfig;
import net.minecraft.client.gui.GuiGraphics;

public final class UiPalette {
    private UiPalette() {}
    public static int accent() {
        try { return 0xFF000000 | Integer.parseInt(AssistantConfig.get().accentColor.replace("#", ""), 16); }
        catch (Exception ignored) { return 0xFF65C8E8; }
    }
    public static int text() { return 0xFFF2F5FB; }
    public static int muted() { return 0xFFADB8CA; }
    public static int panel() { return 0xF51B2232; }
    public static int panelSoft() { return 0xD82A3A51; }
    public static int userBubble() { return 0xE832526C; }
    public static int assistantBubble() { return 0xE827354B; }
    public static int border() { return 0x805B7594; }
    public static int button(boolean hover) { return hover ? 0xE84A5C78 : 0xD8324056; }
    public static int rail() {
        return switch (AssistantConfig.get().theme) {
            case "Purple Neon" -> 0xF827183A;
            case "Blue Ocean" -> 0xF8143048;
            case "Minimal" -> 0xF8242B35;
            case "Dark Mode" -> 0xF81D2532;
            default -> 0xF8173540;
        };
    }
    public static int background() {
        return switch (AssistantConfig.get().theme) {
            case "Purple Neon" -> 0xF52A1842;
            case "Blue Ocean" -> 0xF51B2949;
            case "Minimal" -> 0xF52D303B;
            case "Dark Mode" -> 0xF5232534;
            default -> 0xF5272440;
        };
    }
    public static void rounded(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        if (w <= 0 || h <= 0) return;
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        if (r == 0) { g.fill(x, y, x + w, y + h, color); return; }
        for (int row = 0; row < h; row++) {
            int dy = row < r ? r - row : row >= h - r ? row - (h - r - 1) : 0;
            int inset = dy == 0 ? 0 : r - (int)Math.floor(Math.sqrt((double)r*r - (double)dy*dy));
            g.fill(x + inset, y + row, x + w - inset, y + row + 1, color);
        }
    }
    public static void roundedBorder(GuiGraphics g, int x, int y, int w, int h, int r, int border, int fill) {
        rounded(g, x, y, w, h, r, border);
        rounded(g, x + 1, y + 1, w - 2, h - 2, Math.max(0, r - 1), fill);
    }
}
