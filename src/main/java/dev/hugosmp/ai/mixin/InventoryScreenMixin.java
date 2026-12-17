package dev.hugosmp.ai.mixin;

import dev.hugosmp.ai.config.AssistantConfig;
import dev.hugosmp.ai.gui.AssistantScreen;
import dev.hugosmp.ai.gui.InventoryAssistantButton;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin {
    @Shadow protected int leftPos;
    @Shadow protected int topPos;
    @Shadow public int width;
    @Shadow public int height;

    @Shadow
    protected abstract <T extends GuiEventListener & Renderable & NarratableEntry> T addRenderableWidget(T widget);

    @Inject(method = "init", at = @At("TAIL"))
    private void hugoAi$addAssistantButton(CallbackInfo ci) {
        if (!AssistantConfig.get().enabled || !AssistantConfig.get().inventoryIcon) return;

        int buttonWidth = 58;
        int buttonHeight = 78;
        int x = leftPos - 62;

        // Keep the quick-access button on screen even at high GUI scales.
        if (x < 4) {
            x = leftPos + 180;
        }
        if (x + buttonWidth > width - 4) {
            x = Math.max(4, leftPos - buttonWidth - 4);
        }

        int y = topPos + 7;
        if (y + buttonHeight > height - 4) {
            y = Math.max(4, height - buttonHeight - 4);
        }

        addRenderableWidget(new InventoryAssistantButton(x, y, buttonWidth, buttonHeight, () -> {
            InventoryScreen inventory = (InventoryScreen) (Object) this;
            Minecraft.getInstance().setScreen(
                    new AssistantScreen(AssistantScreen.Page.CHAT, inventory)
            );
        }));
    }
}
