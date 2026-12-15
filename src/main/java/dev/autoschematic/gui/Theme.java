package dev.autoschematic.gui;

import dev.autoschematic.config.BuilderConfig;
import net.minecraft.util.Mth;

/** Colour palette of the dark UI. The accent colour is derived from the configured hue. */
public final class Theme {

    public static final int TEXT = 0xFFEAECF8;
    public static final int SUB = 0xFF8E94B4;
    public static final int CARD = 0xFF1F2338;
    public static final int CARD_HI = 0xFF2A2F4C;
    public static final int TRACK = 0xFF2B3050;
    public static final int OK = 0xFF3DD68C;
    public static final int WARN = 0xFFF5A524;
    public static final int BAD = 0xFFE5484D;

    private Theme() {
    }

    public static int accent() {
        return 0xFF000000 | Mth.hsvToRgb(BuilderConfig.get().accentHue, 0.58f, 1f);
    }

    public static int accentDark() {
        return 0xFF000000 | Mth.hsvToRgb(BuilderConfig.get().accentHue, 0.70f, 0.62f);
    }

    /** Applies the configured background opacity to an opaque RGB colour. */
    public static int panel(int rgb) {
        int a = (int) (BuilderConfig.get().backgroundOpacity * 255f);
        return (a << 24) | (rgb & 0xFFFFFF);
    }
}
