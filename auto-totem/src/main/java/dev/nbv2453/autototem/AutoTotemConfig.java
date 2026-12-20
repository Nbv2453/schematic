package dev.nbv2453.autototem;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class AutoTotemConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance()
            .getConfigDir()
            .resolve("auto-totem.json");

    public static boolean autoRefill = true;
    public static boolean autoDoubleHand = true;
    public static int delayMs = 100;
    public static int menuKey = GLFW.GLFW_KEY_RIGHT_SHIFT;
    public static int doubleHandKey = GLFW.GLFW_KEY_G;

    private AutoTotemConfig() {
    }

    public static void load() {
        if (!Files.exists(FILE)) {
            save();
            return;
        }

        try {
            JsonObject json = JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
            autoRefill = readBoolean(json, "autoRefill", true);
            autoDoubleHand = readBoolean(json, "autoDoubleHand", true);
            delayMs = clamp(readInt(json, "delayMs", 100), 0, 1000);
            menuKey = readInt(json, "menuKey", GLFW.GLFW_KEY_RIGHT_SHIFT);
            doubleHandKey = readInt(json, "doubleHandKey", GLFW.GLFW_KEY_G);
        } catch (Exception exception) {
            System.err.println("[Auto Totem] Could not read config; restoring defaults: " + exception.getMessage());
            autoRefill = true;
            autoDoubleHand = true;
            delayMs = 100;
            menuKey = GLFW.GLFW_KEY_RIGHT_SHIFT;
            doubleHandKey = GLFW.GLFW_KEY_G;
            save();
        }
    }

    public static void save() {
        JsonObject json = new JsonObject();
        json.addProperty("autoRefill", autoRefill);
        json.addProperty("autoDoubleHand", autoDoubleHand);
        json.addProperty("delayMs", clamp(delayMs, 0, 1000));
        json.addProperty("menuKey", menuKey);
        json.addProperty("doubleHandKey", doubleHandKey);

        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(json));
        } catch (IOException exception) {
            System.err.println("[Auto Totem] Could not save config: " + exception.getMessage());
        }
    }

    private static boolean readBoolean(JsonObject json, String key, boolean fallback) {
        return json.has(key) ? json.get(key).getAsBoolean() : fallback;
    }

    private static int readInt(JsonObject json, String key, int fallback) {
        return json.has(key) ? json.get(key).getAsInt() : fallback;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
