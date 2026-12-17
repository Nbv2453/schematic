package dev.hugosmp.ai.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public final class InventoryAssistantButton extends AbstractWidget {
    private final Runnable action;

    public InventoryAssistantButton(int x, int y, int width, int height, Runnable action) {
        super(x, y, width, height, Component.literal("Minecraft KI öffnen"));
        this.action = action;
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        boolean hovered = isHovered();
        int x = getX();
        int y = getY();
        int w = getWidth();
        int h = getHeight();

        UiPalette.rounded(graphics, x + 2, y + 3, w, h, 10, 0x85000000);
        UiPalette.roundedBorder(graphics, x, y, w, h, 10,
                hovered ? 0xFFE0F4FF : 0xB76E90B3,
                hovered ? 0xF03C5878 : 0xE8273D58);
        UiPalette.rounded(graphics, x + 8, y + 7, w - 16, 3, 2, UiPalette.accent());

        graphics.drawCenteredString(Minecraft.getInstance().font, "✦", x + w / 2, y + 17, UiPalette.accent());
        graphics.drawCenteredString(Minecraft.getInstance().font, "AI", x + w / 2, y + 31, UiPalette.text());
        graphics.drawCenteredString(Minecraft.getInstance().font, "CHAT", x + w / 2, y + 45, UiPalette.text());
        graphics.drawCenteredString(Minecraft.getInstance().font, "ÖFFNEN", x + w / 2, y + h - 17, 0xFFB6C7D9);

        if (hovered) {
            int tooltipWidth = 136;
            int tooltipX = Math.min(mouseX + 10,
                    Minecraft.getInstance().getWindow().getGuiScaledWidth() - tooltipWidth - 4);
            int tooltipY = Math.min(mouseY + 10,
                    Minecraft.getInstance().getWindow().getGuiScaledHeight() - 24);
            UiPalette.rounded(graphics, tooltipX, tooltipY, tooltipWidth, 20, 6, 0xF0141D2B);
            graphics.drawCenteredString(Minecraft.getInstance().font,
                    "Minecraft KI öffnen", tooltipX + tooltipWidth / 2, tooltipY + 6, UiPalette.text());
        }
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        if (active && event.button() == 0 && action != null) {
            action.run();
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
