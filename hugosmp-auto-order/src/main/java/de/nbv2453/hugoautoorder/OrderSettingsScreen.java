package de.nbv2453.hugoautoorder;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

public final class OrderSettingsScreen extends Screen {
    private final Screen parent;
    private final OrderConfig config;
    private final OrderAutomation automation;

    private TextFieldWidget itemField;
    private TextFieldWidget minimumPriceField;

    public OrderSettingsScreen(Screen parent, OrderConfig config, OrderAutomation automation) {
        super(Text.literal("Hugo SMP Auto Order"));
        this.parent = parent;
        this.config = config;
        this.automation = automation;
    }

    @Override
    protected void init() {
        int panelWidth = Math.min(440, this.width - 24);
        int left = (this.width - panelWidth) / 2;
        int fieldWidth = Math.min(250, panelWidth - 150);

        itemField = new TextFieldWidget(this.textRenderer, left + 150, 100, fieldWidth, 20, Text.literal("Item-ID"));
        itemField.setMaxLength(64);
        itemField.setText(config.itemId);
        this.addDrawableChild(itemField);

        minimumPriceField = new TextFieldWidget(this.textRenderer, left + 150, 146, fieldWidth, 20, Text.literal("Mindestpreis"));
        minimumPriceField.setMaxLength(16);
        minimumPriceField.setText(Double.toString(config.minimumPrice));
        this.addDrawableChild(minimumPriceField);

        this.addDrawableChild(ButtonWidget.builder(autoConfirmLabel(), button -> {
            config.autoConfirm = !config.autoConfirm;
            config.save();
            button.setMessage(autoConfirmLabel());
        }).dimensions(left + 18, 188, panelWidth - 36, 20).build());

        this.addDrawableChild(ButtonWidget.builder(startLabel(), button -> {
            automation.toggle(MinecraftClient.getInstance());
            button.setMessage(startLabel());
        }).dimensions(left + 18, 216, panelWidth - 36, 20).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Speichern"), button -> saveAndClose())
                .dimensions(left + 18, 252, (panelWidth - 44) / 2, 22).build());
        this.addDrawableChild(ButtonWidget.builder(Text.literal("Schließen"), button -> close())
                .dimensions(left + 26 + (panelWidth - 44) / 2, 252, (panelWidth - 44) / 2, 22).build());
    }

    private Text autoConfirmLabel() {
        return Text.literal("Auto-Bestätigung: " + (config.autoConfirm ? "AN" : "AUS"));
    }

    private Text startLabel() {
        return Text.literal(automation.isRunning() ? "Automatik stoppen" : "Automatik starten");
    }

    private void saveAndClose() {
        String item = itemField.getText().trim().toLowerCase(java.util.Locale.ROOT).replace(' ', '_');
        if (item.startsWith("minecraft:")) item = item.substring("minecraft:".length());

        if (!item.matches("[a-z0-9_]+")) {
            if (this.client != null && this.client.player != null) {
                this.client.player.sendMessage(Text.literal("§cBitte eine gültige Item-ID eingeben, z. B. sweet_berries."), false);
            }
            return;
        }

        double price;
        try {
            price = Double.parseDouble(minimumPriceField.getText().trim().replace(',', '.'));
        } catch (NumberFormatException exception) {
            if (this.client != null && this.client.player != null) {
                this.client.player.sendMessage(Text.literal("§cDer Mindestpreis muss eine Zahl sein."), false);
            }
            return;
        }

        if (!Double.isFinite(price) || price < 0) {
            if (this.client != null && this.client.player != null) {
                this.client.player.sendMessage(Text.literal("§cDer Mindestpreis muss 0 oder größer sein."), false);
            }
            return;
        }

        config.itemId = item;
        config.minimumPrice = price;
        config.save();
        close();
    }

    @Override
    public void close() {
        if (this.client != null) this.client.setScreen(parent);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, this.width, this.height, 0xEE080D16);

        int panelWidth = Math.min(440, this.width - 24);
        int left = (this.width - panelWidth) / 2;
        int top = 36;
        int bottom = Math.min(this.height - 24, 288);

        context.fill(left, top, left + panelWidth, bottom, 0xFF141E2C);
        context.fill(left, top, left + panelWidth, top + 3, 0xFF48D6C8);
        context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("HUGO SMP  •  AUTO ORDER"),
                this.width / 2, 52, 0xFF69E5D2);
        context.drawCenteredTextWithShadow(this.textRenderer, Text.literal("Automatisches Liefern mit Preisfilter"),
                this.width / 2, 69, 0xFFB7C7D9);

        context.drawText(this.textRenderer, Text.literal("Item-ID"), left + 18, 105, 0xFFE7EEF7, false);
        context.drawText(this.textRenderer, Text.literal("Mindestpreis / Item"), left + 18, 151, 0xFFE7EEF7, false);
        context.drawText(this.textRenderer, Text.literal("Nur bei vollem Inventar: IMMER"), left + 18, 278,
                0xFF48D6C8, false);

        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
