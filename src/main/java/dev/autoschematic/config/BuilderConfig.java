package dev.autoschematic.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.autoschematic.AutoSchematicBuilderMod;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Persistent mod configuration (JSON in the Fabric config directory).
 * Single source of truth for all builder, schematic, safety and GUI settings.
 */
public final class BuilderConfig {

    public enum BuildOrder {
        BOTTOM_UP("Bottom to top"),
        INSIDE_OUT("Inside to outside"),
        OUTSIDE_IN("Outside to inside");

        private final String label;

        BuildOrder(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }

        public BuildOrder next() {
            BuildOrder[] v = values();
            return v[(ordinal() + 1) % v.length];
        }

        public BuildOrder prev() {
            BuildOrder[] v = values();
            return v[(ordinal() + v.length - 1) % v.length];
        }
    }

    public enum PriorityMode {
        NONE("None"),
        SOLID_FIRST("Solid blocks first"),
        FRAGILE_FIRST("Fragile blocks first");

        private final String label;

        PriorityMode(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }

        public PriorityMode next() {
            PriorityMode[] v = values();
            return v[(ordinal() + 1) % v.length];
        }

        public PriorityMode prev() {
            PriorityMode[] v = values();
            return v[(ordinal() + v.length - 1) % v.length];
        }
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static BuilderConfig instance;

    // ---- Builder settings ----
    public int speed = 8;                         // blocks per second
    public double range = 4.5;                    // placement reach in blocks
    public PriorityMode priority = PriorityMode.SOLID_FIRST;
    public BuildOrder order = BuildOrder.BOTTOM_UP;
    public boolean randomOrder = false;
    public boolean skipPlaced = true;             // skip correct blocks + look ahead past blocked ones
    public boolean pauseOnMissing = true;
    public boolean autoResume = true;
    public boolean rotatePlayer = true;           // turn the view to reproduce block orientation

    // ---- Schematic settings ----
    public String selectedSchematic = "";         // relative path inside the schematics folder
    public int originX = 0;
    public int originY = 64;
    public int originZ = 0;
    public int rotation = 0;                      // 0..3 (x 90 degrees clockwise)
    public int mirror = 0;                        // 0 none, 1 left-right (flip Z), 2 front-back (flip X)

    // ---- Safety settings ----
    public int maxSpeed = 20;                     // hard cap in blocks per second
    public double safetyDistance = 1.0;           // minimum distance between player eyes and target block
    public boolean stopOnMissing = false;
    public boolean pauseOnObstacle = true;
    public boolean abortOnErrors = false;
    public int maxErrors = 25;
    public boolean allowOrientationMismatch = false;
    public boolean confirmOnServers = true;

    // ---- General / GUI settings ----
    public boolean animations = true;
    public float accentHue = 0.72f;               // 0..1
    public float backgroundOpacity = 0.92f;       // 0.5..1
    public boolean showActionBar = true;
    public int lastTab = 0;

    public static BuilderConfig get() {
        if (instance == null) {
            load();
        }
        return instance;
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("autoschematicbuilder.json");
    }

    public static void load() {
        BuilderConfig loaded = null;
        Path p = path();
        if (Files.exists(p)) {
            try (Reader r = Files.newBufferedReader(p, StandardCharsets.UTF_8)) {
                loaded = GSON.fromJson(r, BuilderConfig.class);
            } catch (Exception e) {
                AutoSchematicBuilderMod.LOGGER.warn("Could not read config {} - using defaults", p, e);
            }
        }
        instance = loaded != null ? loaded : new BuilderConfig();
        instance.sanitize();
    }

    public void save() {
        sanitize();
        Path p = path();
        try {
            Files.createDirectories(p.getParent());
            Files.writeString(p, GSON.toJson(this), StandardCharsets.UTF_8);
        } catch (IOException e) {
            AutoSchematicBuilderMod.LOGGER.error("Could not save config {}", p, e);
        }
    }

    public void resetToDefaults() {
        BuilderConfig d = new BuilderConfig();
        // keep schematic selection and position, reset everything else
        d.selectedSchematic = selectedSchematic;
        d.originX = originX;
        d.originY = originY;
        d.originZ = originZ;
        d.rotation = rotation;
        d.mirror = mirror;
        instance = d;
        d.save();
    }

    private void sanitize() {
        if (priority == null) priority = PriorityMode.SOLID_FIRST;
        if (order == null) order = BuildOrder.BOTTOM_UP;
        if (selectedSchematic == null) selectedSchematic = "";
        maxSpeed = clamp(maxSpeed, 1, 100);
        speed = clamp(speed, 1, 100);
        range = Math.max(1.0, Math.min(6.0, range));
        safetyDistance = Math.max(0.0, Math.min(4.0, safetyDistance));
        maxErrors = clamp(maxErrors, 1, 500);
        rotation = ((rotation % 4) + 4) % 4;
        mirror = clamp(mirror, 0, 2);
        accentHue = Math.max(0f, Math.min(1f, accentHue));
        backgroundOpacity = Math.max(0.5f, Math.min(1f, backgroundOpacity));
        lastTab = clamp(lastTab, 0, 3);
    }

    /** Effective build speed in blocks per second, capped by the safety limit. */
    public int effectiveSpeed() {
        return Math.min(speed, maxSpeed);
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
