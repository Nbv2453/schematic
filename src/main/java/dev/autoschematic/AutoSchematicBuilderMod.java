package dev.autoschematic;

import com.mojang.blaze3d.platform.InputConstants;
import dev.autoschematic.build.AutoBuilder;
import dev.autoschematic.config.BuilderConfig;
import dev.autoschematic.gui.GuiManager;
import dev.autoschematic.schematic.SchematicManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Main mod class (client only): registers key bindings, the tick hook and lifecycle handlers.
 */
public final class AutoSchematicBuilderMod implements ClientModInitializer {

    public static final String MOD_ID = "autoschematicbuilder";
    public static final Logger LOGGER = LoggerFactory.getLogger("AutoSchematicBuilder");

    private static KeyMapping openMenuKey;
    private static KeyMapping pauseKey;
    private static KeyMapping stopKey;

    @Override
    public void onInitializeClient() {
        BuilderConfig.load();
        SchematicManager.get().refresh();

        openMenuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.autoschematicbuilder.open_menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, KeyMapping.Category.MISC));
        pauseKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.autoschematicbuilder.toggle_pause", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, KeyMapping.Category.MISC));
        stopKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.autoschematicbuilder.stop", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, KeyMapping.Category.MISC));

        ClientTickEvents.END_CLIENT_TICK.register(AutoSchematicBuilderMod::onTick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> AutoBuilder.get().onDisconnect());
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            BuilderConfig.get().save();
            SchematicManager.get().shutdown();
        });

        LOGGER.info("Auto Schematic Builder initialised. Schematic folder: {}", SchematicManager.get().folder());
    }

    private static void onTick(Minecraft mc) {
        while (openMenuKey.consumeClick()) {
            if (mc.screen == null && mc.player != null) {
                GuiManager.openLast();
            }
        }
        while (pauseKey.consumeClick()) {
            AutoBuilder b = AutoBuilder.get();
            if (b.state() == AutoBuilder.State.RUNNING) {
                b.pause();
                message(mc, "Build paused");
            } else if (b.state() == AutoBuilder.State.PAUSED) {
                b.resume();
                message(mc, "Build resumed");
            }
        }
        while (stopKey.consumeClick()) {
            if (AutoBuilder.get().isActive()) {
                AutoBuilder.get().stop();
                message(mc, "Build stopped");
            }
        }
        AutoBuilder.get().tick(mc);
    }

    private static void message(Minecraft mc, String text) {
        if (mc.player != null) {
            mc.player.displayClientMessage(Component.literal("[Auto Schematic Builder] " + text), true);
        }
    }
}
