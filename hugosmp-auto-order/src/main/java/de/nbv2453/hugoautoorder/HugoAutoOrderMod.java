package de.nbv2453.hugoautoorder;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public final class HugoAutoOrderMod implements ClientModInitializer {
    public static final String MOD_ID = "hugo_auto_order";

    private static OrderConfig config;
    private static OrderAutomation automation;
    private static KeyBinding toggleKey;
    private static KeyBinding settingsKey;

    @Override
    public void onInitializeClient() {
        config = OrderConfig.load();
        automation = new OrderAutomation(config);

        KeyBinding.Category category = KeyBinding.Category.create(Identifier.of(MOD_ID, "main"));
        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.hugo_auto_order.toggle", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_K, category));
        settingsKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.hugo_auto_order.settings", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_O, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (settingsKey.wasPressed()) {
                if (client.player != null) {
                    client.setScreen(new OrderSettingsScreen(client.currentScreen, config, automation));
                }
            }
            while (toggleKey.wasPressed()) {
                automation.toggle(client);
            }
            automation.tick(client);
        });
    }
}
