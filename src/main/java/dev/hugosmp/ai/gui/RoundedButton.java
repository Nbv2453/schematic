package dev.hugosmp.ai.gui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import java.util.function.Consumer;

public final class RoundedButton extends AbstractWidget {
    private final Consumer<RoundedButton> action;
    public RoundedButton(int x, int y, int w, int h, String label, Consumer<RoundedButton> action) {
        super(x, y, w, h, Component.literal(label));
        this.action = action;
    }
    @Override protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float delta) {
        boolean hover = isHovered();
        UiPalette.rounded(g, getX() + 1, getY() + 3, width, height, 9, 0x55000000);
        UiPalette.roundedBorder(g, getX(), getY(), width, height, 9,
                hover ? 0xAA8BB0D4 : UiPalette.border(), UiPalette.button(hover));
        UiPalette.rounded(g, getX() + 8, getY() + 7, 3, Math.max(5, height - 14), 2,
                hover ? UiPalette.accent() : 0x886E9BAF);
        g.drawCenteredString(Minecraft.getInstance().font, getMessage(), getX() + width / 2 + 2,
                getY() + (height - Minecraft.getInstance().font.lineHeight) / 2,
                active ? UiPalette.text() : 0xFF8994A5);
    }
    @Override protected void onClick(MouseButtonEvent event, boolean doubleClick) {
        if (active && action != null) action.accept(this);
    }
    @Override protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
