package dev.nbv2453.autototem;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

public final class AutoTotemScreen extends Screen {
    private enum KeyCapture {
        NONE,
        MENU,
        DOUBLE_HAND
    }

    private Button refillButton;
    private Button doubleHandButton;
    private Button menuKeyButton;
    private Button doubleHandKeyButton;
    private KeyCapture keyCapture = KeyCapture.NONE;

    public AutoTotemScreen() {
        super(Component.literal("Auto Totem"));
    }

    @Override
    protected void init() {
        int left = this.width / 2 - 170;
        int top = this.height / 2 - 128;

        refillButton = addRenderableWidget(Button.builder(
                Component.literal("Auto Refill: " + onOff(AutoTotemConfig.autoRefill)),
                button -> {
                    AutoTotemConfig.autoRefill = !AutoTotemConfig.autoRefill;
                    AutoTotemConfig.save();
                    updateButtonLabels();
                }
        ).bounds(left + 20, top + 43, 300, 22).build());

        doubleHandButton = addRenderableWidget(Button.builder(
                Component.literal("Auto Double Hand: " + onOff(AutoTotemConfig.autoDoubleHand)),
                button -> {
                    AutoTotemConfig.autoDoubleHand = !AutoTotemConfig.autoDoubleHand;
                    AutoTotemConfig.save();
                    updateButtonLabels();
                }
        ).bounds(left + 20, top + 70, 300, 22).build());

        addRenderableWidget(new AbstractSliderButton(
                left + 20,
                top + 100,
                300,
                20,
                Component.literal("Refill-Verzögerung: " + AutoTotemConfig.delayMs + " ms"),
                AutoTotemConfig.delayMs / 100.0
        ) {
            @Override
            protected void updateMessage() {
                int milliseconds = (int) Math.round(this.value * 20.0) * 5;
                setMessage(Component.literal("Refill-Verzögerung: " + milliseconds + " ms"));
            }

            @Override
            protected void applyValue() {
                int milliseconds = Math.max(0, Math.min(100,
                        (int) Math.round(this.value * 20.0) * 5));
                this.value = milliseconds / 100.0;
                if (AutoTotemConfig.delayMs != milliseconds) {
                    AutoTotemConfig.delayMs = milliseconds;
                    AutoTotemConfig.save();
                }
            }
        });

        menuKeyButton = addRenderableWidget(Button.builder(
                Component.literal("Menü-Taste: " + keyName(AutoTotemConfig.menuKey)),
                button -> {
                    keyCapture = KeyCapture.MENU;
                    updateButtonLabels();
                }
        ).bounds(left + 20, top + 128, 300, 22).build());

        doubleHandKeyButton = addRenderableWidget(Button.builder(
                Component.literal("Double-Hand-Taste: " + keyName(AutoTotemConfig.doubleHandKey)),
                button -> {
                    keyCapture = KeyCapture.DOUBLE_HAND;
                    updateButtonLabels();
                }
        ).bounds(left + 20, top + 155, 300, 22).build());

        addRenderableWidget(Button.builder(
                Component.literal("Fertig"),
                button -> onClose()
        ).bounds(left + 20, top + 213, 300, 22).build());

        updateButtonLabels();
    }

    private void updateButtonLabels() {
        if (refillButton != null) {
            refillButton.setMessage(Component.literal("Auto Refill: " + onOff(AutoTotemConfig.autoRefill)));
        }
        if (doubleHandButton != null) {
            doubleHandButton.setMessage(Component.literal("Auto Double Hand: " + onOff(AutoTotemConfig.autoDoubleHand)));
        }
        if (menuKeyButton != null) {
            String label = keyCapture == KeyCapture.MENU
                    ? "Drücke eine Taste für das Menü …"
                    : "Menü-Taste: " + keyName(AutoTotemConfig.menuKey);
            menuKeyButton.setMessage(Component.literal(label));
        }
        if (doubleHandKeyButton != null) {
            String label = keyCapture == KeyCapture.DOUBLE_HAND
                    ? "Drücke eine Taste für Double Hand …"
                    : "Double-Hand-Taste: " + keyName(AutoTotemConfig.doubleHandKey);
            doubleHandKeyButton.setMessage(Component.literal(label));
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int keyCode = event.key();
        if (keyCapture != KeyCapture.NONE) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                keyCapture = KeyCapture.NONE;
                updateButtonLabels();
                return true;
            }

            if (keyCapture == KeyCapture.MENU) {
                AutoTotemConfig.menuKey = keyCode;
            } else {
                AutoTotemConfig.doubleHandKey = keyCode;
            }
            keyCapture = KeyCapture.NONE;
            AutoTotemConfig.save();
            updateButtonLabels();
            return true;
        }

        return super.keyPressed(event);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);

        int left = this.width / 2 - 170;
        int top = this.height / 2 - 128;

        graphics.fill(left, top, left + 340, top + 256, 0xF0182030);
        graphics.fill(left, top, left + 340, top + 3, 0xFF56D6C2);
        graphics.drawCenteredString(this.font, Component.literal("AUTO TOTEM"), this.width / 2, top + 12, 0xFFFFFFFF);
        graphics.drawCenteredString(this.font, Component.literal("Fabric  •  Minecraft 1.21.11"), this.width / 2, top + 27, 0xFFB4C4D8);
        graphics.drawString(this.font, Component.literal("Nach einem Pop: Offhand auffüllen und"),
                left + 20, top + 185, 0xFFB4C4D8, false);
        graphics.drawString(this.font, Component.literal("optional zum nächsten Hotbar-Totem wechseln."),
                left + 20, top + 197, 0xFFB4C4D8, false);

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void onClose() {
        AutoTotemConfig.save();
        super.onClose();
    }

    private static String onOff(boolean enabled) {
        return enabled ? "AN" : "AUS";
    }

    private static String keyName(int keyCode) {
        String special = switch (keyCode) {
            case GLFW.GLFW_KEY_RIGHT_SHIFT -> "RECHTE SHIFT";
            case GLFW.GLFW_KEY_LEFT_SHIFT -> "LINKE SHIFT";
            case GLFW.GLFW_KEY_RIGHT_CONTROL -> "RECHTER STRG";
            case GLFW.GLFW_KEY_LEFT_CONTROL -> "LINKER STRG";
            case GLFW.GLFW_KEY_RIGHT_ALT -> "RECHTES ALT";
            case GLFW.GLFW_KEY_LEFT_ALT -> "LINKES ALT";
            case GLFW.GLFW_KEY_SPACE -> "LEERTASTE";
            case GLFW.GLFW_KEY_TAB -> "TAB";
            case GLFW.GLFW_KEY_ENTER -> "ENTER";
            default -> null;
        };
        if (special != null) {
            return special;
        }

        String name = GLFW.glfwGetKeyName(keyCode, 0);
        return name == null ? "Taste " + keyCode : name.toUpperCase(Locale.ROOT);
    }
}
