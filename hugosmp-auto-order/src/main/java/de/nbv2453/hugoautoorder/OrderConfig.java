package de.nbv2453.hugoautoorder;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

public final class OrderConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("hugo_auto_order.json");

    public String itemId = "sweet_berries";
    public double minimumPrice = 0.0;
    public boolean autoConfirm = false;

    public static OrderConfig load() {
        if (Files.exists(FILE)) {
            try (Reader reader = Files.newBufferedReader(FILE)) {
                OrderConfig loaded = GSON.fromJson(reader, OrderConfig.class);
                if (loaded != null) {
                    if (loaded.itemId == null || loaded.itemId.isBlank()) loaded.itemId = "sweet_berries";
                    if (!Double.isFinite(loaded.minimumPrice) || loaded.minimumPrice < 0) loaded.minimumPrice = 0.0;
                    return loaded;
                }
            } catch (Exception exception) {
                System.err.println("[HugoAutoOrder] Config read error: " + exception.getMessage());
            }
        }
        OrderConfig defaults = new OrderConfig();
        defaults.save();
        return defaults;
    }

    public void save() {
        try {
            Files.createDirectories(FILE.getParent());
            try (Writer writer = Files.newBufferedWriter(FILE)) {
                GSON.toJson(this, writer);
            }
        } catch (Exception exception) {
            System.err.println("[HugoAutoOrder] Config save error: " + exception.getMessage());
        }
    }

    public String itemPath() {
        String value = itemId == null ? "sweet_berries" : itemId.trim().toLowerCase(java.util.Locale.ROOT);
        value = value.replace(' ', '_');
        int namespaceSeparator = value.indexOf(':');
        if (namespaceSeparator >= 0) value = value.substring(namespaceSeparator + 1);
        return value;
    }
}
