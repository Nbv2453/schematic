package dev.autoschematic.gui;

import dev.autoschematic.config.BuilderConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Opens and switches the mod's screens; remembers the last visited tab. */
public final class GuiManager {

    public enum Tab {
        DASHBOARD("Dashboard"),
        SCHEMATICS("Schematic Manager"),
        BUILDER("Builder Settings"),
        GENERAL("General Settings");

        private final String label;

        Tab(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    private static boolean skipNextOpenAnimation;

    private GuiManager() {
    }

    public static void openLast() {
        Tab[] tabs = Tab.values();
        open(tabs[Math.max(0, Math.min(tabs.length - 1, BuilderConfig.get().lastTab))]);
    }

    public static void open(Tab tab) {
        Minecraft mc = Minecraft.getInstance();
        BuilderConfig.get().lastTab = tab.ordinal();
        mc.setScreen(create(tab));
    }

    /** Tab change inside the open menu: the new screen appears without replaying the open animation. */
    public static void switchTab(Tab tab) {
        skipNextOpenAnimation = true;
        open(tab);
    }

    static boolean consumeSkipFlag() {
        boolean v = skipNextOpenAnimation;
        skipNextOpenAnimation = false;
        return v;
    }

    private static Screen create(Tab tab) {
        return switch (tab) {
            case DASHBOARD -> new DashboardScreen();
            case SCHEMATICS -> new SchematicManagerScreen();
            case BUILDER -> new BuilderSettingsScreen();
            case GENERAL -> new GeneralSettingsScreen();
        };
    }
}
