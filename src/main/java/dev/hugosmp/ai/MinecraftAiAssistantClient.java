package dev.hugosmp.ai;

import dev.hugosmp.ai.config.AssistantConfig;
import dev.hugosmp.ai.gui.AssistantScreen;
import dev.hugosmp.ai.gui.RoundedButton;
import dev.hugosmp.ai.service.ChatService;
import dev.hugosmp.ai.service.HugoKnowledgeBase;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;

public final class MinecraftAiAssistantClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        AssistantConfig.load();
        HugoKnowledgeBase.ensureFile();
        ChatService.load();

        KeyMapping key = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.minecraft_ai_assistant.open",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                KeyMapping.Category.MISC
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (key.consumeClick()) {
                if (AssistantConfig.get().enabled) {
                    client.setScreen(new AssistantScreen(AssistantScreen.Page.HOME, client.screen));
                }
            }
        });

        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (!(screen instanceof InventoryScreen)) return;
            if (!AssistantConfig.get().enabled || !AssistantConfig.get().inventoryIcon) return;

            int inventoryLeft = (scaledWidth - 176) / 2;
            int inventoryTop = (scaledHeight - 166) / 2;
            int buttonWidth = 52;
            int buttonHeight = 38;
            int buttonX = inventoryLeft - buttonWidth - 6;

            if (buttonX < 4) {
                buttonX = inventoryLeft + 176 + 6;
            }
            if (buttonX + buttonWidth > scaledWidth - 4) {
                buttonX = Math.max(4, scaledWidth - buttonWidth - 4);
            }

            int buttonY = inventoryTop + 23;
            if (buttonY + buttonHeight > scaledHeight - 4) {
                buttonY = Math.max(4, scaledHeight - buttonHeight - 4);
            }

            Screens.getButtons(screen).add(new RoundedButton(
                    buttonX, buttonY, buttonWidth, buttonHeight, "KI-Chat",
                    button -> client.setScreen(new AssistantScreen(AssistantScreen.Page.CHAT, screen))
            ));
        });
    }
}
