package dev.hugosmp.ai.mixin;
import dev.hugosmp.ai.config.AssistantConfig;
import dev.hugosmp.ai.gui.AssistantScreen;
import dev.hugosmp.ai.gui.UiPalette;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin {
 @Shadow protected int leftPos;
 @Shadow protected int topPos;
 private int hugoAi$iconX() { return leftPos - 23; }
 private int hugoAi$iconY() { return topPos + 8; }

 @Inject(method = "render", at = @At("TAIL"))
 private void hugoAi$renderInventoryAssistant(GuiGraphics g, int mouseX, int mouseY, float delta, CallbackInfo ci) {
  if (!(((Object) this) instanceof InventoryScreen) || !AssistantConfig.get().enabled || !AssistantConfig.get().inventoryIcon) return;
  int x = hugoAi$iconX(), y = hugoAi$iconY();
  g.fill(x - 2, y - 2, x + 20, y + 20, 0xD9000000); g.fill(x, y, x + 18, y + 18, UiPalette.panel());
  g.fill(x + 1, y + 1, x + 17, y + 3, UiPalette.accent());
  g.drawCenteredString(Minecraft.getInstance().font, Component.literal("✦"), x + 9, y + 5, UiPalette.accent());
  if (mouseX >= x - 2 && mouseX <= x + 20 && mouseY >= y - 2 && mouseY <= y + 20) {
   int tx = Math.min(mouseX + 10, Minecraft.getInstance().getWindow().getGuiScaledWidth() - 132);
   int ty = Math.min(mouseY + 10, Minecraft.getInstance().getWindow().getGuiScaledHeight() - 24);
   g.fill(tx, ty, tx + 128, ty + 18, 0xF0101512);
   g.drawString(Minecraft.getInstance().font, Component.literal("Minecraft KI öffnen"), tx + 4, ty + 5, UiPalette.text());
  }
 }

 @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
 private void hugoAi$openAssistant(MouseButtonEvent click, boolean doubled, CallbackInfoReturnable<Boolean> cir) {
  if (!(((Object) this) instanceof InventoryScreen) || click.button() != 0
      || !AssistantConfig.get().enabled || !AssistantConfig.get().inventoryIcon) return;
  double mouseX = click.x();
  double mouseY = click.y();
  int x = hugoAi$iconX(), y = hugoAi$iconY();
  if (mouseX >= x - 2 && mouseX <= x + 20 && mouseY >= y - 2 && mouseY <= y + 20) {
   Screen inventory = (Screen)(Object)this;
   Minecraft.getInstance().setScreen(new AssistantScreen(AssistantScreen.Page.CHAT, inventory));
   cir.setReturnValue(true);
  }
 }
}
