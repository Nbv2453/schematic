package dev.autoschematic.schematic;

import dev.autoschematic.AutoSchematicBuilderMod;
import dev.autoschematic.config.BuilderConfig;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Stream;

/**
 * Finds schematic files (the Litematica folder {@code <game dir>/schematics}), loads them off the render
 * thread, caches a few parsed schematics for previews and tracks the active (buildable) schematic.
 */
public final class SchematicManager {

    public enum Status { NOT_LOADED, LOADING, READY, ERROR }

    public static final class Entry {
        public final Path path;
        public final String relative;
        public final String displayName;
        public final long sizeBytes;
        private volatile Status status = Status.NOT_LOADED;
        private volatile String error = "";
        private volatile Schematic parsed;

        Entry(Path path, String relative, long sizeBytes) {
            this.path = path;
            this.relative = relative;
            this.sizeBytes = sizeBytes;
            String n = path.getFileName().toString();
            this.displayName = n.contains(".") ? n.substring(0, n.lastIndexOf('.')) : n;
        }

        public Status status() {
            return status;
        }

        public String error() {
            return error;
        }

        public Schematic parsed() {
            return parsed;
        }

        public String format() {
            String n = path.getFileName().toString().toLowerCase(Locale.ROOT);
            return n.endsWith(".litematic") ? "Litematica" : "Sponge";
        }
    }

    private static final int CACHE_LIMIT = 3;
    private static final SchematicManager INSTANCE = new SchematicManager();

    private final List<Entry> entries = new ArrayList<>();
    private final LinkedHashMap<Path, Entry> loadedOrder = new LinkedHashMap<>(8, 0.75f, true);
    private ExecutorService executor;
    private Entry active;

    private SchematicManager() {
    }

    public static SchematicManager get() {
        return INSTANCE;
    }

    public Path folder() {
        return FabricLoader.getInstance().getGameDir().resolve("schematics");
    }

    public List<Entry> entries() {
        return entries;
    }

    public Entry active() {
        return active;
    }

    /** The active schematic's data if it is fully loaded, else null. */
    public Schematic activeSchematic() {
        return active != null ? active.parsed : null;
    }

    /** Scans the schematic folder. Keeps already parsed data of entries that still exist. */
    public void refresh() {
        Path dir = folder();
        List<Entry> found = new ArrayList<>();
        try {
            Files.createDirectories(dir);
            try (Stream<Path> walk = Files.walk(dir, 4)) {
                walk.filter(Files::isRegularFile).filter(SchematicParser::isSupported).forEach(p -> {
                    try {
                        found.add(new Entry(p, dir.relativize(p).toString().replace('\\', '/'), Files.size(p)));
                    } catch (IOException e) {
                        AutoSchematicBuilderMod.LOGGER.warn("Skipping unreadable file {}", p, e);
                    }
                });
            }
        } catch (IOException e) {
            AutoSchematicBuilderMod.LOGGER.error("Could not scan schematic folder {}", dir, e);
        }
        found.sort(Comparator.comparing(e -> e.relative.toLowerCase(Locale.ROOT)));

        // carry over loaded state for unchanged files
        Map<Path, Entry> old = new LinkedHashMap<>();
        for (Entry e : entries) {
            old.put(e.path, e);
        }
        entries.clear();
        for (Entry n : found) {
            Entry prev = old.get(n.path);
            if (prev != null && prev.sizeBytes == n.sizeBytes) {
                entries.add(prev);
            } else {
                entries.add(n);
            }
        }
        loadedOrder.keySet().removeIf(p -> entries.stream().noneMatch(e -> e.path.equals(p)));
        if (active != null && !entries.contains(active)) {
            active = null;
        }
        // restore last selection
        if (active == null) {
            String sel = BuilderConfig.get().selectedSchematic;
            if (!sel.isEmpty()) {
                for (Entry e : entries) {
                    if (e.relative.equals(sel)) {
                        activate(e);
                        break;
                    }
                }
            }
        }
    }

    /** Starts loading an entry asynchronously (no-op if already loading/loaded). */
    public void load(Entry e) {
        if (e.status == Status.LOADING || e.status == Status.READY) {
            if (e.status == Status.READY) {
                loadedOrder.get(e.path); // refresh LRU order
            }
            return;
        }
        e.status = Status.LOADING;
        e.error = "";
        executor().submit(() -> {
            try {
                Schematic s = SchematicParser.parse(e.path);
                Minecraft.getInstance().execute(() -> {
                    e.parsed = s;
                    e.status = Status.READY;
                    loadedOrder.put(e.path, e);
                    trimCache();
                    AutoSchematicBuilderMod.LOGGER.info("Loaded schematic '{}' ({}x{}x{}, {} blocks)",
                            e.displayName, s.sx, s.sy, s.sz, s.nonAir);
                });
            } catch (Throwable t) {
                AutoSchematicBuilderMod.LOGGER.error("Failed to load schematic {}", e.path, t);
                Minecraft.getInstance().execute(() -> {
                    e.error = t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName();
                    e.status = Status.ERROR;
                });
            }
        });
    }

    /** Makes an entry the active build schematic (loads it first if necessary). */
    public void activate(Entry e) {
        active = e;
        BuilderConfig.get().selectedSchematic = e.relative;
        load(e);
    }

    public void unload() {
        if (active != null) {
            Entry a = active;
            active = null;
            a.parsed = null;
            a.status = Status.NOT_LOADED;
            loadedOrder.remove(a.path);
        }
        BuilderConfig.get().selectedSchematic = "";
    }

    /** Re-reads the file from disk (e.g. after it was re-saved in Litematica). */
    public void reload(Entry e) {
        e.parsed = null;
        e.status = Status.NOT_LOADED;
        loadedOrder.remove(e.path);
        load(e);
    }

    private void trimCache() {
        while (loadedOrder.size() > CACHE_LIMIT) {
            Path eldest = loadedOrder.keySet().iterator().next();
            Entry e = loadedOrder.get(eldest);
            if (e == active) {
                // never evict the active schematic; move it to the end and stop if it is the only candidate
                loadedOrder.get(eldest);
                if (loadedOrder.size() <= 1) {
                    break;
                }
                continue;
            }
            loadedOrder.remove(eldest);
            if (e != null) {
                e.parsed = null;
                e.status = Status.NOT_LOADED;
            }
        }
    }

    private synchronized ExecutorService executor() {
        if (executor == null) {
            executor = Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "ASB-SchematicLoader");
                t.setDaemon(true);
                return t;
            });
        }
        return executor;
    }

    public synchronized void shutdown() {
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
    }
}
