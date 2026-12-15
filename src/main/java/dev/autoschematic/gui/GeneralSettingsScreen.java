package dev.autoschematic.gui;

import dev.autoschematic.config.BuilderConfig;
import net.minecraft.client.gui.GuiGraphics;

/** GUI options, animations, colours and persistence of the settings. */
public final class GeneralSettingsScreen extends SettingsScreen {

    private long savedAt;

    public GeneralSettingsScreen() {
        super(GuiManager.Tab.GENERAL);
    }

    @Override
    protected void buildRows() {
        BuilderConfig c = cfg;

        section("Interface");
        row("Animations", "Fade / zoom when opening and closing, smooth hover effects",
                new Ui.Toggle(() -> c.animations, v -> c.animations = v), 110);
        row("Accent colour", "Hue of highlights, buttons and progress bars",
                new Ui.Slider(0, 1, 0.01, () -> c.accentHue, v -> c.accentHue = (float) v, v -> (int) Math.round(v * 360) + "°"), 220);
        row("Panel opacity", "Transparency of the menu background",
                new Ui.Slider(0.5, 1, 0.01, () -> c.backgroundOpacity, v -> c.backgroundOpacity = (float) v,
                        v -> (int) Math.round(v * 100) + "%"), 220);
        row("Progress in action bar", "Show build progress above the hotbar while building",
                new Ui.Toggle(() -> c.showActionBar, v -> c.showActionBar = v), 110);

        section("Settings");
        row("Save settings", "Settings are also saved automatically when the menu closes",
                new Ui.Button("Save now", Ui.Kind.PRIMARY, () -> {
                    c.save();
                    savedAt = System.currentTimeMillis();
                }), 120);
        row("Reset to defaults", "Restores all options except schematic and position",
                new Ui.Button("Reset", Ui.Kind.DANGER, () -> {
                    c.resetToDefaults();
                    GuiManager.switchTab(GuiManager.Tab.GENERAL);
                }), 120);
    }

    @Override
    protected void renderContent(GuiGraphics g, int mx, int my, float dt) {
        super.renderContent(g, mx, my, dt);
        if (System.currentTimeMillis() - savedAt < 1800) {
            Draw.textRight(g, font, "Settings saved", px + pw - 40, py + 16, Theme.OK);
        }
    }
}
