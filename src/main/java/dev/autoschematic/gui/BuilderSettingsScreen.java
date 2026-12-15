package dev.autoschematic.gui;

import dev.autoschematic.build.AutoBuilder;
import dev.autoschematic.config.BuilderConfig;
import dev.autoschematic.schematic.SchematicManager;
import dev.autoschematic.schematic.SchematicTransform;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

import java.util.List;

/** Builder, schematic and safety settings. Every control writes straight into {@link BuilderConfig}. */
public final class BuilderSettingsScreen extends SettingsScreen {

    public BuilderSettingsScreen() {
        super(GuiManager.Tab.BUILDER);
    }

    private boolean locked() {
        return AutoBuilder.get().isActive();
    }

    @Override
    protected void buildRows() {
        BuilderConfig c = cfg;

        section("Builder Settings");
        row("Build speed", "Blocks per second (capped by the safety limit)",
                new Ui.Slider(1, 100, 1, () -> c.speed, v -> c.speed = (int) v, v -> (int) v + "/s"), 220);
        row("Placement range", "Maximum distance to a block (vanilla reach still applies)",
                new Ui.Slider(1, 6, 0.5, () -> c.range, v -> c.range = v, v -> String.format("%.1f", v)), 220);
        row("Block priority", "Which blocks are placed first",
                new Ui.Cycle(() -> c.priority.label(), () -> c.priority = c.priority.prev(), () -> c.priority = c.priority.next()), 200);
        row("Build order", "Bottom to top, inside to outside, or outside to inside",
                new Ui.Cycle(() -> c.order.label(), () -> c.order = c.order.prev(), () -> c.order = c.order.next()), 200);
        row("Random block order", "Randomise inside each layer instead of a fixed sequence",
                new Ui.Toggle(() -> c.randomOrder, v -> c.randomOrder = v), 110);
        row("Skip placed blocks", "Skip correct blocks and look ahead past blocked ones",
                new Ui.Toggle(() -> c.skipPlaced, v -> c.skipPlaced = v), 110);
        row("Pause on missing material", "Pause when the next blocks are not in your inventory",
                new Ui.Toggle(() -> c.pauseOnMissing, v -> c.pauseOnMissing = v), 110);
        row("Auto resume", "Resume automatically once materials are available",
                new Ui.Toggle(() -> c.autoResume, v -> c.autoResume = v), 110);
        row("Turn player to place", "Rotate the view so orientation matches (stairs, logs...)",
                new Ui.Toggle(() -> c.rotatePlayer, v -> c.rotatePlayer = v), 110);

        section("Schematic Settings");
        row("Schematic", "Select the loaded schematic (see Schematic Manager)",
                new Ui.Cycle(this::schematicLabel, () -> cycleSchematic(-1), () -> cycleSchematic(1)), 220);
        row("Reload schematic", "Read the file from disk again",
                new Ui.Button("Reload", Ui.Kind.NEUTRAL, () -> {
                    SchematicManager.Entry e = SchematicManager.get().active();
                    if (e != null) {
                        SchematicManager.get().reload(e);
                    }
                }).when(() -> SchematicManager.get().active() != null && !locked()), 120);
        row("Rotation", "Rotate the schematic clockwise",
                new Ui.Cycle(() -> SchematicTransform.rotationLabel(c.rotation),
                        () -> c.rotation = (c.rotation + 3) & 3, () -> c.rotation = (c.rotation + 1) & 3), 140);
        row("Mirror", "Mirror the schematic",
                new Ui.Cycle(() -> SchematicTransform.mirrorLabel(c.mirror),
                        () -> c.mirror = (c.mirror + 2) % 3, () -> c.mirror = (c.mirror + 1) % 3), 160);
        row("Origin X", "Minimum corner of the build (Shift = steps of 10)",
                new Ui.Stepper(() -> String.valueOf(c.originX), d -> c.originX += d), 140);
        row("Origin Y", null, new Ui.Stepper(() -> String.valueOf(c.originY), d -> c.originY += d), 140);
        row("Origin Z", null, new Ui.Stepper(() -> String.valueOf(c.originZ), d -> c.originZ += d), 140);
        row("Use my position", "Set the origin to the block you are standing on",
                new Ui.Button("Set origin", Ui.Kind.PRIMARY, () -> {
                    Minecraft mc = Minecraft.getInstance();
                    if (mc.player != null) {
                        BlockPos p = mc.player.blockPosition();
                        c.originX = p.getX();
                        c.originY = p.getY();
                        c.originZ = p.getZ();
                    }
                }).when(() -> Minecraft.getInstance().player != null), 120);

        section("Safety Settings");
        row("Maximum build speed", "Hard limit, the speed setting can never exceed it",
                new Ui.Slider(1, 100, 1, () -> c.maxSpeed, v -> c.maxSpeed = (int) v, v -> (int) v + "/s"), 220);
        row("Safety distance", "Never place blocks closer to your eyes than this",
                new Ui.Slider(0, 4, 0.5, () -> c.safetyDistance, v -> c.safetyDistance = v, v -> String.format("%.1f", v)), 220);
        row("Stop on missing material", "Abort instead of waiting when materials run out",
                new Ui.Toggle(() -> c.stopOnMissing, v -> c.stopOnMissing = v), 110);
        row("Pause on obstacles", "Pause when a wrong block is in the way (otherwise skip it)",
                new Ui.Toggle(() -> c.pauseOnObstacle, v -> c.pauseOnObstacle = v), 110);
        row("Abort on errors", "Abort the build after too many failed placements",
                new Ui.Toggle(() -> c.abortOnErrors, v -> c.abortOnErrors = v), 110);
        row("Error limit", "Number of errors that triggers the abort",
                new Ui.Slider(1, 100, 1, () -> c.maxErrors, v -> c.maxErrors = (int) v, v -> String.valueOf((int) v)), 220);
        row("Allow orientation mismatch", "Place blocks even if their facing cannot be reproduced",
                new Ui.Toggle(() -> c.allowOrientationMismatch, v -> c.allowOrientationMismatch = v), 110);
    }

    private String schematicLabel() {
        SchematicManager.Entry e = SchematicManager.get().active();
        if (e == null) {
            return SchematicManager.get().entries().isEmpty() ? "No schematics found" : "None selected";
        }
        return e.displayName;
    }

    private void cycleSchematic(int dir) {
        if (locked()) {
            return;
        }
        SchematicManager sm = SchematicManager.get();
        List<SchematicManager.Entry> list = sm.entries();
        if (list.isEmpty()) {
            return;
        }
        int cur = list.indexOf(sm.active());
        int next = cur < 0 ? (dir > 0 ? 0 : list.size() - 1) : Math.floorMod(cur + dir, list.size());
        sm.activate(list.get(next));
    }
}
