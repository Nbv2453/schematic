package dev.hugosmp.ai.mixin;

import dev.hugosmp.ai.config.AssistantConfig;
import dev.hugosmp.ai.gui.AssistantScreen;
import dev.hugosmp.ai.gui.UiPalette;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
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

    private int hugoAi$buttonX() { return leftPos - 59; }
    private int hugoAi$buttonY() { return topPos + 42; }

    @Inject(method = "render", at = @At("TAIL"))
    private void hugoAi$renderInventoryAssistant(GuiGraphics graphics, int mouseX, int mouseY,
                                                  float delta, CallbackInfo ci) {
        if (!(((Object) this) instanceof InventoryScreen)
                || !AssistantConfig.get().enabled || !AssistantConfig.get().inventoryIcon) return;

        int x = hugoAi$buttonX();
        int y = hugoAi$buttonY();
        boolean hovered = mouseX >= x && mouseX <= x + 54 && mouseY >= y && mouseY <= y + 78;

        UiPalette.rounded(graphics, x + 2, y + 3, 54, 78, 11, 0x85000000);
        UiPalette.roundedBorder(graphics, x, y, 54, 78, 11,
                hovered ? 0xFF9DC7E5 : 0xB76E90B3,
                hovered ? 0xF03C5878 : 0xE8273D58);
        UiPalette.rounded(graphics, x + 9, y + 8, 36, 3, 2, UiPalette.accent());
        graphics.drawCenteredString(Minecraft.getInstance().font, "AI", x + 27, y + 20, UiPalette.accent());
        graphics.drawCenteredString(Minecraft.getInstance().font, "CHAT", x + 27, y + 40, UiPalette.text());
        graphics.drawCenteredString(Minecraft.getInstance().font, "ÖFFNEN", x + 27, y + 57, 0xFFB6C7D9);

        if (hovered) {
            int tx = Math.min(mouseX + 10, Minecraft.getInstance().getWindow().getGuiScaledWidth() - 142);
            int ty = Math.min(mouseY + 10, Minecraft.getInstance().getWindow().getGuiScaledHeight() - 24);
            UiPalette.rounded(graphics, tx, ty, 136, 20, 6, 0xF0141D2B);
            graphics.drawCenteredString(Minecraft.getInstance().font,
                    Component.literal("Minecraft KI öffnen"), tx + 68, ty + 6, UiPalette.text());
        }
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void hugoAi$openAssistant(MouseButtonEvent click, boolean doubleClick,
                                      CallbackInfoReturnable<Boolean> cir) {
        if (!(((Object) this) instanceof InventoryScreen) || click.button() != 0
                || !AssistantConfig.get().enabled || !AssistantConfig.get().inventoryIcon) return;

        double mouseX = click.x();
        double mouseY = click.y();
        int x = hugoAi$buttonX();
        int y = hugoAi$buttonY();
        if (mouseX >= x && mouseX <= x + 54 && mouseY >= y && mouseY <= y + 78) {
            Screen inventory = (Screen) (Object) this;
            Minecraft.getInstance().setScreen(new AssistantScreen(AssistantScreen.Page.CHAT, inventory));
            cir.setReturnValue(true);
        }
    }
}
