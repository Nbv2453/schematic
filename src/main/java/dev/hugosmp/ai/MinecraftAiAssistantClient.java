package dev.hugosmp.ai;
import dev.hugosmp.ai.config.AssistantConfig;
import dev.hugosmp.ai.gui.AssistantScreen;
import dev.hugosmp.ai.service.ChatService;
import dev.hugosmp.ai.service.HugoKnowledgeBase;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;

public final class MinecraftAiAssistantClient implements ClientModInitializer {
 @Override public void onInitializeClient() {
  AssistantConfig.load(); HugoKnowledgeBase.ensureFile(); ChatService.load();
  KeyMapping key = KeyBindingHelper.registerKeyBinding(new KeyMapping(
   "key.minecraft_ai_assistant.open", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT,
   "category.minecraft_ai_assistant"));
  ClientTickEvents.END_CLIENT_TICK.register(client -> {
   while (key.consumeClick()) if (AssistantConfig.get().enabled)
    client.setScreen(new AssistantScreen(AssistantScreen.Page.HOME, client.screen));
  });
 }
}
