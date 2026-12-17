package dev.hugosmp.ai.gui;

import dev.hugosmp.ai.config.AssistantConfig;
import dev.hugosmp.ai.service.ChatService;
import dev.hugosmp.ai.service.VoiceCapture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public final class AssistantScreen extends Screen {
    public enum Page { HOME, CHAT, DESIGN, SETTINGS, INVENTORY }
    private record Pos(AbstractWidget widget, int y) {}
    private record Label(String text, int x, int y) {}

    private final Page page;
    private final Screen parent;
    private final List<Pos> scrollWidgets = new ArrayList<>();
    private final List<EditBox> editBoxes = new ArrayList<>();
    private final List<Label> labels = new ArrayList<>();

    private EditBox chatInput, endpointInput, modelInput, keyInput, languageInput, styleInput;
    private EditBox sttInput, sttModelInput, ttsInput, ttsModelInput, accentInput;
    private RoundedButton micButton;
    private String status = "";

    private int panelX, panelY, panelW, panelH, railW;
    private int contentX, contentW, viewTop, viewBottom, composerY;
    private int scroll, maxScroll;

    public AssistantScreen(Page page, Screen parent) {
        super(Component.literal("Hugo SMP AI Assistant"));
        this.page = page;
        this.parent = parent;
    }

    @Override
    protected void init() {
        scrollWidgets.clear();
        editBoxes.clear();
        labels.clear();
        scroll = 0;
        layout();
        switch (page) {
            case HOME -> initHome();
            case CHAT -> initChat();
            case DESIGN -> initDesign();
            case SETTINGS -> initSettings();
            case INVENTORY -> initInventory();
        }
        updateBounds();
    }

    private void layout() {
        panelW = Math.min(1240, Math.max(420, (int) (width * 0.80)));
        panelH = Math.min(680, Math.max(320, (int) (height * 0.88)));
        panelX = Math.max(8, (width - panelW) / 2);
        panelY = Math.max(8, (height - panelH) / 2);
        railW = Math.min(182, Math.max(112, (int) (panelW * 0.19)));
        contentX = panelX + railW + 22;
        contentW = panelW - railW - 42;
        viewTop = panelY + 126;
        viewBottom = panelY + panelH - 48;
        composerY = panelY + panelH - 35;
    }

    private int viewHeight() {
        return Math.max(80, (page == Page.CHAT ? panelY + panelH - 104 : viewBottom) - viewTop);
    }

    private int contentHeight() {
        return switch (page) {
            case HOME -> 340;
            case CHAT -> Math.max(viewHeight(), 38 + ChatService.messages().size() * 82);
            case DESIGN -> 500;
            case SETTINGS -> 620;
            case INVENTORY -> 280;
        };
    }

    private void updateBounds() {
        maxScroll = Math.max(0, contentHeight() - viewHeight());
        scroll = Math.max(0, Math.min(scroll, maxScroll));
    }

    private int startY() { return viewTop + 12; }
    private void label(String text, int x, int y) { labels.add(new Label(text, x, y)); }

    private void addScroll(AbstractWidget widget, int y) {
        addRenderableWidget(widget);
        scrollWidgets.add(new Pos(widget, y));
        if (widget instanceof EditBox box) editBoxes.add(box);
    }

    private void addFixed(AbstractWidget widget) {
        addRenderableWidget(widget);
        if (widget instanceof EditBox box) editBoxes.add(box);
    }

    private RoundedButton button(int x, int y, int w, int h, String text, Consumer<RoundedButton> action) {
        return new RoundedButton(x, y, w, h, text, action);
    }

    private RoundedButton toggle(int x, int y, int w, String name, BooleanSupplier getter, Consumer<Boolean> setter) {
        RoundedButton control = button(x, y, w, 30, name + ": " + onOff(getter.getAsBoolean()), b -> {
            boolean next = !getter.getAsBoolean();
            setter.accept(next);
            b.setMessage(Component.literal(name + ": " + onOff(next)));
            AssistantConfig.save();
        });
        return control;
    }

    private EditBox field(int x, int y, int w, String value, String hint) {
        EditBox box = new EditBox(font, x, y, w, 22, Component.literal(hint));
        box.setMaxLength(1024);
        box.setBordered(false);
        box.setTextColor(UiPalette.text());
        box.setTextColorUneditable(UiPalette.muted());
        box.setValue(value == null ? "" : value);
        box.setHint(Component.literal(hint));
        addScroll(box, y);
        return box;
    }

    private void initHome() {
        int x = contentX + 8, y = startY() + 8;
        int cardW = (contentW - 34) / 2;
        label("WILLKOMMEN ZURÜCK", x + 8, y + 6);
        label("Dein Assistent für Minecraft und dokumentiertes Hugo-SMP-Wissen.", x + 8, y + 26);
        addScroll(button(x, y + 72, cardW, 52, "✦   KI-Chat öffnen", b -> open(Page.CHAT)), y + 72);
        addScroll(button(x + cardW + 12, y + 72, cardW, 52, "◈   Design anpassen", b -> open(Page.DESIGN)), y + 72);
        addScroll(button(x, y + 136, cardW, 52, "⚙   Einstellungen", b -> open(Page.SETTINGS)), y + 136);
        addScroll(button(x + cardW + 12, y + 136, cardW, 52, "▣   Inventar-Integration", b -> open(Page.INVENTORY)), y + 136);
        label("TIPP", x + 8, y + 222);
        label("Rechts-Umschalt öffnet dieses Menü jederzeit.", x + 8, y + 242);
        label("Serverwissen bearbeitest du in config/hugo-smp-knowledge.json.", x + 8, y + 261);
    }

    private void initChat() {
        int x = contentX + 8;
        int sendW = 72, micW = 78, gap = 8;
        int inputW = Math.max(120, contentW - 32 - sendW - micW - gap * 2);
        chatInput = new EditBox(font, x, composerY - 18, inputW, 22, Component.literal("Nachricht"));
        chatInput.setMaxLength(2000);
        chatInput.setBordered(false);
        chatInput.setTextColor(UiPalette.text());
        chatInput.setHint(Component.literal("Stelle eine Frage an deine Minecraft-KI …"));
        addFixed(chatInput);
        addFixed(button(x + inputW + gap, composerY - 18, sendW, 26, "Senden", b -> sendMessage()));
        micButton = button(x + inputW + gap + sendW + gap, composerY - 18, micW, 26,
                VoiceCapture.isRecording() ? "Stop" : "Mikrofon", b -> toggleMicrophone());
        addFixed(micButton);

        int top = startY();
        int actionW = 102;
        addScroll(button(contentX + contentW - actionW * 2 - 12, top, actionW, 26, "Neuer Chat", b -> {
            ChatService.newChat(); scroll = 0; status = "Neuer Chat gestartet."; updateBounds();
        }), top);
        addScroll(button(contentX + contentW - actionW, top, actionW, 26, "Verlauf löschen", b -> {
            ChatService.clearHistory(); scroll = 0; status = "Chatverlauf gelöscht."; updateBounds();
        }), top);
        label("Deine Unterhaltung", contentX + 8, top + 39);
    }

    private void initDesign() {
        int x = contentX + 8, y = startY() + 8;
        int gap = 10, cardW = (contentW - 28) / 2;
        String[] themes = {"Dark Mode", "Minecraft Green", "Purple Neon", "Blue Ocean", "Minimal"};
        label("DESIGN-VORLAGEN", x + 4, y);
        for (int i = 0; i < themes.length; i++) {
            String theme = themes[i];
            int bx = x + (i % 2) * (cardW + gap);
            int by = y + 22 + (i / 2) * 42;
            addScroll(button(bx, by, cardW, 32, theme, b -> {
                AssistantConfig.get().theme = theme;
                AssistantConfig.get().accentColor = switch (theme) {
                    case "Purple Neon" -> "#BE82FF";
                    case "Blue Ocean" -> "#53B9F2";
                    case "Minimal" -> "#B4C0CC";
                    case "Dark Mode" -> "#8DA8C8";
                    default -> "#55D68B";
                };
                AssistantConfig.save();
                if (accentInput != null) accentInput.setValue(AssistantConfig.get().accentColor);
                status = "Theme „" + theme + "“ aktiviert.";
            }), by);
        }

        int colorY = y + 22 + 3 * 42 + 12;
        label("AKZENTFARBE (HEX)", x + 4, colorY);
        accentInput = field(x, colorY + 15, Math.min(220, contentW - 150),
                AssistantConfig.get().accentColor, "#55D68B");
        addScroll(button(x + Math.min(230, contentW - 140), colorY + 14, 120, 29,
                "Anwenden", b -> applyAccent()), colorY + 14);

        int optionY = colorY + 64, half = (contentW - 20) / 2;
        label("OBERFLÄCHE", x + 4, optionY);
        addScroll(toggle(x, optionY + 18, half, "Kompakt",
                () -> AssistantConfig.get().compactChat, v -> AssistantConfig.get().compactChat = v), optionY + 18);
        addScroll(toggle(x + half + 10, optionY + 18, half, "Animationen",
                () -> AssistantConfig.get().animations, v -> AssistantConfig.get().animations = v), optionY + 18);
        addScroll(button(x, optionY + 64, Math.min(230, contentW - 16), 32, "Standarddesign zurücksetzen", b -> {
            AssistantConfig.get().theme = "Minecraft Green";
            AssistantConfig.get().accentColor = "#55D68B";
            AssistantConfig.get().cornerRadius = 12;
            AssistantConfig.get().compactChat = false;
            AssistantConfig.get().animations = true;
            AssistantConfig.save();
            status = "Standarddesign wiederhergestellt.";
            Minecraft.getInstance().setScreen(new AssistantScreen(Page.DESIGN, parent));
        }), optionY + 64);
    }

    private void applyAccent() {
        if (accentInput != null && accentInput.getValue().trim().matches("#[0-9a-fA-F]{6}")) {
            AssistantConfig.get().accentColor = accentInput.getValue().trim();
            AssistantConfig.save();
            status = "Akzentfarbe aktualisiert.";
        } else status = "Bitte einen HEX-Farbwert wie #55D68B eingeben.";
    }

    private void initSettings() {
        AssistantConfig.Data c = AssistantConfig.get();
        int x = contentX + 8, w = contentW - 16, gap = 10, y = startY() + 6;
        int third = (w - gap * 2) / 3, half = (w - gap) / 2;

        label("ALLGEMEIN", x + 4, y);
        addScroll(toggle(x, y + 18, third, "KI", () -> c.enabled, v -> c.enabled = v), y + 18);
        addScroll(toggle(x + third + gap, y + 18, third, "Verlauf", () -> c.saveHistory, v -> c.saveHistory = v), y + 18);
        addScroll(toggle(x + 2 * (third + gap), y + 18, third, "Inventar", () -> c.inventoryIcon, v -> c.inventoryIcon = v), y + 18);

        int apiY = y + 68;
        label("KI-ANBINDUNG", x + 4, apiY);
        label("API-ENDPOINT", x + 4, apiY + 22);
        endpointInput = field(x, apiY + 36, w, c.endpoint, "https://api.openai.com/v1/chat/completions");

        int modelY = apiY + 76;
        label("MODELL", x + 4, modelY);
        label("API-SCHLÜSSEL", x + half + gap + 4, modelY);
        modelInput = field(x, modelY + 14, half, c.model, "Modellname");
        keyInput = field(x + half + gap, modelY + 14, half, "", "API-Key neu eingeben");

        int languageY = modelY + 58;
        label("SPRACHE & ANTWORTSTIL", x + 4, languageY);
        label("SPRACHE", x + 4, languageY + 22);
        label("ANTWORTSTIL", x + half + gap + 4, languageY + 22);
        languageInput = field(x, languageY + 36, half, c.language, "Deutsch");
        styleInput = field(x + half + gap, languageY + 36, half, c.answerStyle, "Freundlich und verständlich");

        int voiceY = languageY + 80;
        label("SPRACHFUNKTIONEN", x + 4, voiceY);
        addScroll(toggle(x, voiceY + 18, half, "Mikrofon",
                () -> c.microphoneEnabled, v -> c.microphoneEnabled = v), voiceY + 18);
        addScroll(toggle(x + half + gap, voiceY + 18, half, "Sprachausgabe",
                () -> c.speechOutput, v -> c.speechOutput = v), voiceY + 18);

        int sttY = voiceY + 66;
        label("SPRACHERKENNUNG-ENDPOINT", x + 4, sttY);
        sttInput = field(x, sttY + 14, w, c.speechToTextEndpoint, "https://api.openai.com/v1/audio/transcriptions");
        label("TRANSKRIPTIONSMODELL", x + 4, sttY + 48);
        sttModelInput = field(x, sttY + 62, half, c.speechToTextModel, "whisper-1");

        int ttsY = sttY + 104;
        label("SPRACHAUSGABE-ENDPOINT", x + 4, ttsY);
        ttsInput = field(x, ttsY + 14, w, c.textToSpeechEndpoint, "https://api.openai.com/v1/audio/speech");
        label("SPRACHAUSGABEMODELL", x + 4, ttsY + 48);
        ttsModelInput = field(x, ttsY + 62, half, c.textToSpeechModel, "gpt-4o-mini-tts");

        int saveY = ttsY + 104;
        addScroll(button(x, saveY, Math.min(230, w), 34, "Einstellungen speichern", b -> saveSettings()), saveY);
        label("API-Schlüssel bleiben lokal auf deinem Gerät.", x + 4, saveY + 48);
    }

    private void saveSettings() {
        AssistantConfig.Data c = AssistantConfig.get();
        if (endpointInput.getValue().isBlank() || modelInput.getValue().isBlank()) {
            status = "Endpoint und Modell dürfen nicht leer sein.";
            return;
        }
        c.endpoint = endpointInput.getValue().trim();
        c.model = modelInput.getValue().trim();
        c.language = languageInput.getValue().isBlank() ? "Deutsch" : languageInput.getValue().trim();
        c.answerStyle = styleInput.getValue().isBlank() ? "Freundlich und verständlich" : styleInput.getValue().trim();
        c.speechToTextEndpoint = sttInput.getValue().trim();
        c.speechToTextModel = sttModelInput.getValue().trim();
        c.textToSpeechEndpoint = ttsInput.getValue().trim();
        c.textToSpeechModel = ttsModelInput.getValue().trim();
        if (!keyInput.getValue().isBlank() && !AssistantConfig.saveApiKey(keyInput.getValue())) {
            status = "API-Key konnte lokal nicht gespeichert werden.";
            return;
        }
        AssistantConfig.save();
        keyInput.setValue("");
        status = "Einstellungen gespeichert.";
    }

    private void initInventory() {
        int x = contentX + 8, y = startY() + 16, cardW = Math.min(440, contentW - 16);
        label("INVENTAR-SCHNELLZUGRIFF", x + 4, y);
        label("Ein großer KI-Button erscheint links neben den Rüstungsslots.", x + 4, y + 24);
        addScroll(toggle(x, y + 54, cardW, "Inventar",
                () -> AssistantConfig.get().inventoryIcon, v -> AssistantConfig.get().inventoryIcon = v), y + 54);
        label("VORSCHAU", x + 4, y + 108);
        label("Beim Anklicken öffnet sich der Chat direkt über dem Inventar.", x + 4, y + 188);
    }

    private void sendMessage() {
        if (chatInput == null || chatInput.getValue().isBlank()) return;
        String message = chatInput.getValue().trim();
        chatInput.setValue("");
        ChatService.send(message);
        updateBounds();
        scroll = maxScroll;
        status = "";
    }

    private void toggleMicrophone() {
        if (!AssistantConfig.get().microphoneEnabled) {
            status = "Die Mikrofonfunktion ist in den Einstellungen deaktiviert.";
            return;
        }
        if (!VoiceCapture.isRecording()) {
            try {
                VoiceCapture.start();
                status = "Mikrofon aktiv – klicke erneut zum Stoppen.";
                micButton.setMessage(Component.literal("Stop & Senden"));
            } catch (Exception exception) {
                status = "Mikrofon nicht verfügbar oder Zugriff verweigert.";
            }
            return;
        }
        VoiceCapture.stopAndTranscribe(transcript -> Minecraft.getInstance().execute(() -> {
            if (transcript == null || transcript.isBlank()) status = "Keine Sprache erkannt oder Transkription nicht verfügbar.";
            else { chatInput.setValue(transcript); sendMessage(); }
            micButton.setMessage(Component.literal("Mikrofon"));
        }));
        status = "Aufnahme wird beendet und übertragen …";
        micButton.setMessage(Component.literal("Mikrofon"));
    }

    private void open(Page target) {
        Minecraft.getInstance().setScreen(new AssistantScreen(target, parent));
    }

    private int contentHeight() {
        return switch (page) {
            case HOME -> 340;
            case CHAT -> Math.max(viewHeight(), 36 + ChatService.messages().size() * 82);
            case DESIGN -> 500;
            case SETTINGS -> 620;
            case INVENTORY -> 280;
        };
    }

    private void drawFrame(GuiGraphics g) {
        UiPalette.rounded(g, panelX + 5, panelY + 7, panelW, panelH, 18, 0x72000000);
        UiPalette.roundedBorder(g, panelX, panelY, panelW, panelH, 18, 0xB66D8AA2, 0xF5141D2D);
        UiPalette.rounded(g, panelX + 2, panelY + 2, railW, panelH - 4, 16, UiPalette.rail());
        g.fillGradient(panelX + railW, panelY + 7, panelX + panelW - 7, panelY + panelH - 7,
                UiPalette.rail(), UiPalette.background());
        g.fill(panelX + railW, panelY + 60, panelX + panelW - 2, panelY + 61, 0x465F7790);
        g.fill(panelX + railW, panelY + panelH - 39, panelX + panelW - 2, panelY + panelH - 38, 0x465F7790);
        UiPalette.rounded(g, panelX + 17, panelY + 20, railW - 34, 48, 12, 0x3DFFFFFF);
        g.drawString(font, "HUGO", panelX + 29, panelY + 27, 0xFF49C7E4);
        g.drawString(font, "AI", panelX + 72, panelY + 27, 0xFFBE91FF);
        g.drawString(font, "ASSISTANT", panelX + 29, panelY + 45, UiPalette.muted());
        g.drawString(font, "NAVIGATION", panelX + 22, panelY + 91, 0xFF8297B0);
        drawRail(g, Page.HOME, "Übersicht", 110);
        drawRail(g, Page.CHAT, "KI-Chat", 151);
        drawRail(g, Page.DESIGN, "Design", 192);
        drawRail(g, Page.SETTINGS, "Einstellungen", 233);
        drawRail(g, Page.INVENTORY, "Inventar", 274);
        g.drawString(font, "FABRIC  •  1.21.11", panelX + 22, panelY + panelH - 61, 0xFF8193A7);
        g.drawString(font, "HUGO SMP", panelX + 22, panelY + panelH - 45, UiPalette.muted());

        g.drawString(font, title().toUpperCase(), contentX + 6, panelY + 18, UiPalette.text());
        g.drawString(font, "DEIN MINECRAFT-KI-ASSISTENT", contentX + 6, panelY + 37, UiPalette.muted());
        drawTabs(g);
        int closeX = panelX + panelW - 37;
        UiPalette.rounded(g, closeX, panelY + 17, 22, 22, 7, 0x4AFFFFFF);
        g.drawCenteredString(font, "×", closeX + 11, panelY + 21, UiPalette.text());
        g.drawString(font, subtitle(), contentX + 6, panelY + 83, UiPalette.muted());
    }

    private String title() {
        return switch (page) {
            case HOME -> "Dein Assistent";
            case CHAT -> "KI-Chat";
            case DESIGN -> "Design";
            case SETTINGS -> "Einstellungen";
            case INVENTORY -> "Inventar-Integration";
        };
    }

    private String subtitle() {
        return switch (page) {
            case HOME -> "Minecraft-Wissen und dein Hugo-SMP-Begleiter";
            case CHAT -> "Stelle Fragen und führe natürliche Gespräche";
            case DESIGN -> "Farben, Layout und Darstellung anpassen";
            case SETTINGS -> "Verbindung, Sprache und Verhalten konfigurieren";
            case INVENTORY -> "Schnellzugriff direkt neben deiner Rüstung";
        };
    }

    private void drawRail(GuiGraphics g, Page item, String name, int relY) {
        int x = panelX + 12, y = panelY + relY, w = railW - 24;
        if (page == item) {
            UiPalette.rounded(g, x, y - 5, w, 30, 8, 0x8B33485E);
            UiPalette.rounded(g, x, y - 5, 3, 30, 2, UiPalette.accent());
        }
        g.drawString(font, name, x + 15, y + 4, page == item ? UiPalette.text() : UiPalette.muted());
    }

    private void drawTabs(GuiGraphics g) {
        String[] names = {"Start", "KI-Chat", "Design", "Einstellungen", "Inventar"};
        Page[] pages = {Page.HOME, Page.CHAT, Page.DESIGN, Page.SETTINGS, Page.INVENTORY};
        int[] widths = {56, 70, 58, 104, 70};
        int x = contentX + 6, y = panelY + 50;
        for (int i = 0; i < names.length; i++) {
            if (page == pages[i]) {
                UiPalette.rounded(g, x - 7, y - 5, widths[i] + 14, 27, 8, 0x613D5D78);
                UiPalette.rounded(g, x - 5, y + 19, widths[i] + 10, 2, 1, UiPalette.accent());
            }
            g.drawString(font, names[i], x, y + 3, page == pages[i] ? UiPalette.text() : UiPalette.muted());
            x += widths[i] + 15;
        }
    }

    private void drawPage(GuiGraphics g) {
        int x = contentX + 8, y = startY();
        if (page == Page.HOME) {
            UiPalette.rounded(g, x, y + 2 - scroll, contentW - 16, 54, 12, 0x6B1A3548);
            UiPalette.rounded(g, x + 8, y + 12 - scroll, 3, 34, 2, UiPalette.accent());
        } else if (page == Page.CHAT) {
            drawChat(g);
        } else if (page == Page.DESIGN) {
            int py = y + 300 - scroll, half = (contentW - 48) / 2;
            UiPalette.rounded(g, x, py, contentW - 16, 92, 12, 0x98303A54);
            UiPalette.rounded(g, x + 13, py + 18, half, 58, 9, UiPalette.assistantBubble());
            UiPalette.rounded(g, x + 22 + half, py + 18, half, 58, 9, UiPalette.userBubble());
            g.drawString(font, "MINECRAFT KI", x + 24, py + 27, UiPalette.accent());
            g.drawString(font, "Hallo! Wobei kann ich helfen?", x + 24, py + 47, UiPalette.text());
            g.drawString(font, "DU", x + 33 + half, py + 27, 0xFFC9F4DC);
            g.drawString(font, "Wie funktioniert Redstone?", x + 33 + half, py + 47, UiPalette.text());
        } else if (page == Page.SETTINGS) {
            UiPalette.rounded(g, x, y + 62 - scroll, contentW - 16, 148, 12, 0x321D3047);
            UiPalette.rounded(g, x, y + 210 - scroll, contentW - 16, 124, 12, 0x321D3047);
            UiPalette.rounded(g, x, y + 334 - scroll, contentW - 16, 280, 12, 0x321D3047);
        } else if (page == Page.INVENTORY) {
            int py = y + 116 - scroll;
            UiPalette.rounded(g, x, contentTopSafe(), contentW - 16, 235, 13, 0x6A1D3348);
            UiPalette.roundedBorder(g, x + 18, py, 62, 92, 12, 0xA77BB2D2, 0xE92B4663);
            g.drawCenteredString(font, "AI", x + 49, py + 22, UiPalette.accent());
            g.drawCenteredString(font, "CHAT", x + 49, py + 48, UiPalette.text());
            g.drawCenteredString(font, "ÖFFNEN", x + 49, py + 65, UiPalette.muted());
            g.drawString(font, "GROSSER INVENTAR-BUTTON", x + 98, py + 18, UiPalette.text());
            g.drawString(font, "Direkt links neben den Rüstungsslots.", x + 98, py + 38, UiPalette.muted());
            g.drawString(font, "Beim Anklicken öffnet sich der Chat.", x + 98, py + 54, UiPalette.muted());
        }

        for (Label label : labels) {
            int ly = label.y() - scroll;
            if (ly >= viewTop - 14 && ly <= viewBottom) g.drawString(font, label.text(), label.x(), ly, UiPalette.muted());
        }
    }

    private int contentTopSafe() { return viewTop + 4; }

    private void drawChat(GuiGraphics g) {
        int bottom = panelY + panelH - 104;
        int x = contentX + 8, y = viewTop + 42 - scroll;
        int maxW = contentW - 48;
        g.enableScissor(contentX + 4, viewTop + 34, contentX + contentW - 6, bottom);
        List<ChatService.Message> messages = ChatService.messages();
        for (ChatService.Message message : messages) {
            boolean user = "user".equals(message.role);
            int bw = user ? maxW - 28 : maxW;
            int bx = user ? x + 28 : x;
            List<FormattedCharSequence> lines = font.split(Component.literal(message.content), bw - 22);
            int bh = Math.max(45, lines.size() * 12 + 30);
            UiPalette.rounded(g, bx, y, bw, bh, 10, user ? UiPalette.userBubble() : UiPalette.assistantBubble());
            g.drawString(font, user ? "DU" : "MINECRAFT KI", bx + 11, y + 7, user ? 0xFFC9F4DC : UiPalette.accent());
            int ly = y + 21;
            for (FormattedCharSequence line : lines) {
                g.drawString(font, line, bx + 11, ly, UiPalette.text());
                ly += 12;
            }
            y += bh + 8;
        }
        if (ChatService.isLoading()) {
            UiPalette.rounded(g, x, y, Math.min(maxW, 190), 32, 9, UiPalette.panelSoft());
            g.drawString(font, "KI antwortet …", x + 12, y + 11, UiPalette.accent());
        } else if (messages.isEmpty()) {
            UiPalette.rounded(g, x, y, maxW, 64, 10, UiPalette.assistantBubble());
            g.drawString(font, "Hallo! Ich kann dir bei Minecraft helfen.", x + 12, y + 14, UiPalette.text());
            g.drawString(font, "Zu Hugo SMP nutze ich nur bestätigte Server-Informationen.", x + 12, y + 34, UiPalette.muted());
        }
        g.disableScissor();
    }

    private void updateWidgetPositions() {
        for (Pos pos : scrollWidgets) pos.widget().setY(pos.y() - scroll);
    }

    private void drawInputBackgrounds(GuiGraphics g) {
        for (EditBox box : editBoxes) {
            UiPalette.roundedBorder(g, box.getX() - 6, box.getY() - 4,
                    box.getWidth() + 12, box.getHeight() + 8, 8,
                    box.isFocused() ? 0xBB78B7D5 : 0x655E7892,
                    box.isFocused() ? 0xD82C3D54 : 0xA91A283B);
        }
    }

    private void drawScrollbar(GuiGraphics g) {
        if (maxScroll <= 0) return;
        int x = panelX + panelW - 11, top = viewTop, h = viewBottom - viewTop;
        int thumb = Math.max(28, (int)((float)viewHeight() / contentHeight() * h));
        int ty = top + (int)((float)scroll / maxScroll * (h - thumb));
        UiPalette.rounded(g, x, top, 3, h, 2, 0x355D7897);
        UiPalette.rounded(g, x - 1, ty, 5, thumb, 2, 0xB981A5C4);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        renderBackground(g, mouseX, mouseY, delta);
        g.fill(0, 0, width, height, 0x79040B16);
        drawFrame(g);
        updateBounds();
        updateWidgetPositions();
        int clipBottom = page == Page.CHAT ? panelY + panelH - 7 : viewBottom;
        g.enableScissor(contentX, viewTop - 4, contentX + contentW, clipBottom);
        drawPage(g);
        drawInputBackgrounds(g);
        super.render(g, mouseX, mouseY, delta);
        g.disableScissor();
        drawScrollbar(g);

        if (!status.isBlank()) {
            UiPalette.rounded(g, contentX + 8, panelY + panelH - 33,
                    Math.min(contentW - 20, font.width(status) + 22), 22, 7, 0xD52C4055);
            g.drawString(font, status, contentX + 18, panelY + panelH - 27, UiPalette.accent());
        } else {
            g.drawString(font, "Links: Auswählen  •  Mausrad: Scrollen",
                    contentX + 8, panelY + panelH - 25, 0xFF8495AA);
        }
        g.drawString(font, "HUGO AI  •  FABRIC", panelX + 19, panelY + panelH - 25, 0xFF8797AA);
    }

    private void drawFrame(GuiGraphics g) {
        UiPalette.rounded(g, panelX + 5, panelY + 7, panelW, panelH, 18, 0x72000000);
        UiPalette.roundedBorder(g, panelX, panelY, panelW, panelH, 18, 0xB66D8AA2, 0xF5141D2D);
        UiPalette.rounded(g, panelX + 2, panelY + 2, railW, panelH - 4, 16, UiPalette.rail());
        g.fillGradient(panelX + railW, panelY + 7, panelX + panelW - 7, panelY + panelH - 7,
                UiPalette.rail(), UiPalette.background());
        g.fill(panelX + railW, panelY + 60, panelX + panelW - 2, panelY + 61, 0x465F7790);
        g.fill(panelX + railW, panelY + panelH - 39, panelX + panelW - 2, panelY + panelH - 38, 0x465F7790);

        UiPalette.rounded(g, panelX + 17, panelY + 20, railW - 34, 48, 12, 0x3DFFFFFF);
        g.drawString(font, "HUGO", panelX + 29, panelY + 27, 0xFF49C7E4);
        g.drawString(font, "AI", panelX + 72, panelY + 27, 0xFFBE91FF);
        g.drawString(font, "ASSISTANT", panelX + 29, panelY + 45, UiPalette.muted());
        g.drawString(font, "NAVIGATION", panelX + 22, panelY + 91, 0xFF8297B0);
        drawRail(g, Page.HOME, "Übersicht", 110);
        drawRail(g, Page.CHAT, "KI-Chat", 151);
        drawRail(g, Page.DESIGN, "Design", 192);
        drawRail(g, Page.SETTINGS, "Einstellungen", 233);
        drawRail(g, Page.INVENTORY, "Inventar", 274);
        g.drawString(font, "FABRIC  •  1.21.11", panelX + 22, panelY + panelH - 61, 0xFF8193A7);
        g.drawString(font, "HUGO SMP", panelX + 22, panelY + panelH - 45, UiPalette.muted());

        g.drawString(font, title().toUpperCase(), contentX + 6, panelY + 18, UiPalette.text());
        g.drawString(font, "DEIN MINECRAFT-KI-ASSISTENT", contentX + 6, panelY + 37, UiPalette.muted());
        drawTabs(g);
        int closeX = panelX + panelW - 37;
        UiPalette.rounded(g, closeX, panelY + 17, 22, 22, 7, 0x4AFFFFFF);
        g.drawCenteredString(font, "×", closeX + 11, panelY + 21, UiPalette.text());
        g.drawString(font, subtitle(), contentX + 6, panelY + 83, UiPalette.muted());
    }

    private String title() {
        return switch (page) {
            case HOME -> "Dein Assistent";
            case CHAT -> "KI-Chat";
            case DESIGN -> "Design";
            case SETTINGS -> "Einstellungen";
            case INVENTORY -> "Inventar-Integration";
        };
    }

    private String subtitle() {
        return switch (page) {
            case HOME -> "Minecraft-Wissen und dein Hugo-SMP-Begleiter";
            case CHAT -> "Stelle Fragen und führe natürliche Gespräche";
            case DESIGN -> "Farben, Layout und Darstellung anpassen";
            case SETTINGS -> "Verbindung, Sprache und Verhalten konfigurieren";
            case INVENTORY -> "Schnellzugriff direkt neben deiner Rüstung";
        };
    }

    private void drawRail(GuiGraphics g, Page item, String text, int relY) {
        int x = panelX + 12, y = panelY + relY, w = railW - 24;
        if (page == item) {
            UiPalette.rounded(g, x, y - 5, w, 30, 8, 0x8B33485E);
            UiPalette.rounded(g, x, y - 5, 3, 30, 2, UiPalette.accent());
        }
        g.drawString(font, text, x + 15, y + 4, page == item ? UiPalette.text() : UiPalette.muted());
    }

    private void drawTabs(GuiGraphics g) {
        String[] names = {"Start", "KI-Chat", "Design", "Einstellungen", "Inventar"};
        Page[] pages = {Page.HOME, Page.CHAT, Page.DESIGN, Page.SETTINGS, Page.INVENTORY};
        int[] widths = {56, 70, 58, 104, 70};
        int x = contentX + 6, y = panelY + 50;
        for (int i = 0; i < names.length; i++) {
            if (page == pages[i]) {
                UiPalette.rounded(g, x - 7, y - 5, widths[i] + 14, 27, 8, 0x613D5D78);
                UiPalette.rounded(g, x - 5, y + 19, widths[i] + 10, 2, 1, UiPalette.accent());
            }
            g.drawString(font, names[i], x, y + 3, page == pages[i] ? UiPalette.text() : UiPalette.muted());
            x += widths[i] + 15;
        }
    }

    private int navHit(double mx, double my) {
        int closeX = panelX + panelW - 37;
        if (mx >= closeX && mx <= closeX + 22 && my >= panelY + 17 && my <= panelY + 39) return -2;

        int[] widths = {56, 70, 58, 104, 70};
        int x = contentX + 6, y = panelY + 45;
        for (int i = 0; i < widths.length; i++) {
            if (mx >= x - 7 && mx <= x + widths[i] + 7 && my >= y && my <= y + 30) return i;
            x += widths[i] + 15;
        }

        int railX = panelX + 12, railW2 = railW - 24;
        int[] ys = {panelY + 105, panelY + 146, panelY + 187, panelY + 228, panelY + 269};
        for (int i = 0; i < ys.length; i++) {
            if (mx >= railX && mx <= railX + railW2 && my >= ys[i] && my <= ys[i] + 30) return i;
        }
        return -1;
    }

    private void navigate(int n) {
        Page[] pages = {Page.HOME, Page.CHAT, Page.DESIGN, Page.SETTINGS, Page.INVENTORY};
        if (n >= 0 && n < pages.length) open(pages[n]);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent click, boolean doubleClick) {
        if (click.button() == 0) {
            int nav = navHit(click.x(), click.y());
            if (nav == -2) { onClose(); return true; }
            if (nav >= 0) { navigate(nav); return true; }

            boolean chatComposer = page == Page.CHAT && click.y() >= composerY - 24
                    && click.y() <= panelY + panelH - 8 && click.x() >= contentX
                    && click.x() <= contentX + contentW;
            boolean body = click.x() >= contentX && click.x() <= contentX + contentW
                    && click.y() >= viewTop - 4 && click.y() <= viewBottom;
            if (!body && !chatComposer) return true;
        }
        return super.mouseClicked(click, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        int end = page == Page.CHAT ? panelY + panelH - 105 : viewBottom;
        if (mouseX >= contentX && mouseX <= contentX + contentW && mouseY >= viewTop && mouseY <= end && maxScroll > 0) {
            scroll = Math.max(0, Math.min(maxScroll, scroll - (int)Math.round(verticalAmount * 34)));
            updateWidgetPositions();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (page == Page.CHAT && event.key() == GLFW.GLFW_KEY_ENTER && chatInput != null && chatInput.isFocused()) {
            sendMessage();
            return true;
        }
        return super.keyPressed(event);
    }

    private void updateWidgetPositions() {
        for (Pos pos : scrollWidgets) pos.widget().setY(pos.y() - scroll);
    }

    private void drawInputBackgrounds(GuiGraphics g) {
        for (EditBox box : editBoxes) {
            UiPalette.roundedBorder(g, box.getX() - 6, box.getY() - 4, box.getWidth() + 12, box.getHeight() + 8,
                    8, box.isFocused() ? 0xBB78B7D5 : 0x655E7892,
                    box.isFocused() ? 0xD82C3D54 : 0xA91A283B);
        }
    }

    private void drawScrollbar(GuiGraphics g) {
        if (maxScroll <= 0) return;
        int x = panelX + panelW - 11, trackH = viewBottom - viewTop;
        int thumbH = Math.max(28, (int)((float)viewHeight() / contentHeight() * trackH));
        int thumbY = viewTop + (int)((float)scroll / maxScroll * (trackH - thumbH));
        UiPalette.rounded(g, x, viewTop, 3, trackH, 2, 0x355D7897);
        UiPalette.rounded(g, x - 1, thumbY, 5, thumbH, 2, 0xB981A5C4);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        renderBackground(g, mouseX, mouseY, delta);
        g.fill(0, 0, width, height, 0x79040B16);
        drawFrame(g);
        updateBounds();
        updateWidgetPositions();

        int clipBottom = page == Page.CHAT ? panelY + panelH - 7 : viewBottom;
        g.enableScissor(contentX, viewTop - 4, contentX + contentW, clipBottom);
        drawPage(g);
        drawInputBackgrounds(g);
        super.render(g, mouseX, mouseY, delta);
        g.disableScissor();
        drawScrollbar(g);

        if (!status.isBlank()) {
            UiPalette.rounded(g, contentX + 8, panelY + panelH - 33,
                    Math.min(contentW - 20, font.width(status) + 22), 22, 7, 0xD52C4055);
            g.drawString(font, status, contentX + 18, panelY + panelH - 27, UiPalette.accent());
        } else {
            g.drawString(font, "Links: Auswählen  •  Mausrad: Scrollen", contentX + 8,
                    panelY + panelH - 25, 0xFF8495AA);
        }
        g.drawString(font, "HUGO AI  •  FABRIC", panelX + 19, panelY + panelH - 25, 0xFF8797AA);
    }

    private void drawPage(GuiGraphics g) {
        int x = contentX + 8, y = startY();
        if (page == Page.HOME) {
            UiPalette.rounded(g, x, y + 2 - scroll, contentW - 16, 54, 12, 0x6B1A3548);
            UiPalette.rounded(g, x + 8, y + 12 - scroll, 3, 34, 2, UiPalette.accent());
        } else if (page == Page.CHAT) {
            drawChat(g);
        } else if (page == Page.DESIGN) {
            int py = y + 300 - scroll, half = (contentW - 48) / 2;
            UiPalette.rounded(g, x, py, contentW - 16, 92, 12, 0x98303A54);
            UiPalette.rounded(g, x + 13, py + 18, half, 58, 9, UiPalette.assistantBubble());
            UiPalette.rounded(g, x + 22 + half, py + 18, half, 58, 9, UiPalette.userBubble());
            g.drawString(font, "MINECRAFT KI", x + 24, py + 27, UiPalette.accent());
            g.drawString(font, "Hallo! Wobei kann ich helfen?", x + 24, py + 47, UiPalette.text());
            g.drawString(font, "DU", x + 33 + half, py + 27, 0xFFC9F4DC);
            g.drawString(font, "Wie funktioniert Redstone?", x + 33 + half, py + 47, UiPalette.text());
        } else if (page == Page.SETTINGS) {
            UiPalette.rounded(g, x, y + 62 - scroll, contentW - 16, 148, 12, 0x321D3047);
            UiPalette.rounded(g, x, y + 210 - scroll, contentW - 16, 124, 12, 0x321D3047);
            UiPalette.rounded(g, x, y + 334 - scroll, contentW - 16, 280, 12, 0x321D3047);
        } else if (page == Page.INVENTORY) {
            int py = y + 116 - scroll;
            UiPalette.rounded(g, x, viewTop + 4, contentW - 16, 235, 13, 0x6A1D3348);
            UiPalette.roundedBorder(g, x + 18, py, 62, 92, 12, 0xA77BB2D2, 0xE92B4663);
            g.drawCenteredString(font, "AI", x + 49, py + 22, UiPalette.accent());
            g.drawCenteredString(font, "CHAT", x + 49, py + 48, UiPalette.text());
            g.drawCenteredString(font, "ÖFFNEN", x + 49, py + 65, UiPalette.muted());
            g.drawString(font, "GROSSER INVENTAR-BUTTON", x + 98, py + 18, UiPalette.text());
            g.drawString(font, "Direkt links neben den Rüstungsslots.", x + 98, py + 38, UiPalette.muted());
            g.drawString(font, "Beim Anklicken öffnet sich der Chat.", x + 98, py + 54, UiPalette.muted());
        }

        for (Label label : labels) {
            int labelY = label.y() - scroll;
            if (labelY >= viewTop - 14 && labelY <= viewBottom) g.drawString(font, label.text(), label.x(), labelY, UiPalette.muted());
        }
    }

    private void drawChat(GuiGraphics g) {
        int bottom = panelY + panelH - 104;
        int x = contentX + 8, y = viewTop + 42 - scroll, maxW = contentW - 48;
        g.enableScissor(contentX + 4, viewTop + 34, contentX + contentW - 6, bottom);
        List<ChatService.Message> messages = ChatService.messages();
        for (ChatService.Message message : messages) {
            boolean user = "user".equals(message.role);
            int bw = user ? maxW - 28 : maxW, bx = user ? x + 28 : x;
            List<FormattedCharSequence> lines = font.split(Component.literal(message.content), bw - 22);
            int bh = Math.max(45, lines.size() * 12 + 30);
            UiPalette.rounded(g, bx, y, bw, bh, 10, user ? UiPalette.userBubble() : UiPalette.assistantBubble());
            g.drawString(font, user ? "DU" : "MINECRAFT KI", bx + 11, y + 7, user ? 0xFFC9F4DC : UiPalette.accent());
            int ly = y + 21;
            for (FormattedCharSequence line : lines) {
                g.drawString(font, line, bx + 11, ly, UiPalette.text());
                ly += 12;
            }
            y += bh + 8;
        }
        if (ChatService.isLoading()) {
            UiPalette.rounded(g, x, y, Math.min(maxW, 190), 32, 9, UiPalette.panelSoft());
            g.drawString(font, "KI antwortet …", x + 12, y + 11, UiPalette.accent());
        } else if (messages.isEmpty()) {
            UiPalette.rounded(g, x, y, maxW, 64, 10, UiPalette.assistantBubble());
            g.drawString(font, "Hallo! Ich kann dir bei Minecraft helfen.", x + 12, y + 14, UiPalette.text());
            g.drawString(font, "Zu Hugo SMP nutze ich nur bestätigte Server-Informationen.", x + 12, y + 34, UiPalette.muted());
        }
        g.disableScissor();
    }

    private void drawFrame(GuiGraphics g) {
        UiPalette.rounded(g, panelX + 5, panelY + 7, panelW, panelH, 18, 0x72000000);
        UiPalette.roundedBorder(g, panelX, panelY, panelW, panelH, 18, 0xB66D8AA2, 0xF5141D2D);
        UiPalette.rounded(g, panelX + 2, panelY + 2, railW, panelH - 4, 16, UiPalette.rail());
        g.fillGradient(panelX + railW, panelY + 7, panelX + panelW - 7, panelY + panelH - 7,
                UiPalette.rail(), UiPalette.background());
        g.fill(panelX + railW, panelY + 60, panelX + panelW - 2, panelY + 61, 0x465F7790);
        g.fill(panelX + railW, panelY + panelH - 39, panelX + panelW - 2, panelY + panelH - 38, 0x465F7790);
        UiPalette.rounded(g, panelX + 17, panelY + 20, railW - 34, 48, 12, 0x3DFFFFFF);
        g.drawString(font, "HUGO", panelX + 29, panelY + 27, 0xFF49C7E4);
        g.drawString(font, "AI", panelX + 72, panelY + 27, 0xFFBE91FF);
        g.drawString(font, "ASSISTANT", panelX + 29, panelY + 45, UiPalette.muted());
        g.drawString(font, "NAVIGATION", panelX + 22, panelY + 91, 0xFF8297B0);
        drawRail(g, Page.HOME, "Übersicht", 110);
        drawRail(g, Page.CHAT, "KI-Chat", 151);
        drawRail(g, Page.DESIGN, "Design", 192);
        drawRail(g, Page.SETTINGS, "Einstellungen", 233);
        drawRail(g, Page.INVENTORY, "Inventar", 274);
        g.drawString(font, "FABRIC  •  1.21.11", panelX + 22, panelY + panelH - 61, 0xFF8193A7);
        g.drawString(font, "HUGO SMP", panelX + 22, panelY + panelH - 45, UiPalette.muted());

        g.drawString(font, title().toUpperCase(), contentX + 6, panelY + 18, UiPalette.text());
        g.drawString(font, "DEIN MINECRAFT-KI-ASSISTENT", contentX + 6, panelY + 37, UiPalette.muted());
        drawTabs(g);
        int closeX = panelX + panelW - 37;
        UiPalette.rounded(g, closeX, panelY + 17, 22, 22, 7, 0x4AFFFFFF);
        g.drawCenteredString(font, "×", closeX + 11, panelY + 21, UiPalette.text());
        g.drawString(font, subtitle(), contentX + 6, panelY + 83, UiPalette.muted());
    }

    private String title() {
        return switch (page) {
            case HOME -> "Dein Assistent";
            case CHAT -> "KI-Chat";
            case DESIGN -> "Design";
            case SETTINGS -> "Einstellungen";
            case INVENTORY -> "Inventar-Integration";
        };
    }

    private String subtitle() {
        return switch (page) {
            case HOME -> "Minecraft-Wissen und dein Hugo-SMP-Begleiter";
            case CHAT -> "Stelle Fragen und führe natürliche Gespräche";
            case DESIGN -> "Farben, Layout und Darstellung anpassen";
            case SETTINGS -> "Verbindung, Sprache und Verhalten konfigurieren";
            case INVENTORY -> "Schnellzugriff direkt neben deiner Rüstung";
        };
    }

    private void drawRail(GuiGraphics g, Page item, String text, int relY) {
        int x = panelX + 12, y = panelY + relY, w = railW - 24;
        if (page == item) {
            UiPalette.rounded(g, x, y - 5, w, 30, 8, 0x8B33485E);
            UiPalette.rounded(g, x, y - 5, 3, 30, 2, UiPalette.accent());
        }
        g.drawString(font, text, x + 15, y + 4, page == item ? UiPalette.text() : UiPalette.muted());
    }

    private void drawTabs(GuiGraphics g) {
        String[] names = {"Start", "KI-Chat", "Design", "Einstellungen", "Inventar"};
        Page[] pages = {Page.HOME, Page.CHAT, Page.DESIGN, Page.SETTINGS, Page.INVENTORY};
        int[] widths = {56, 70, 58, 104, 70};
        int x = contentX + 6, y = panelY + 50;
        for (int i = 0; i < names.length; i++) {
            if (page == pages[i]) {
                UiPalette.rounded(g, x - 7, y - 5, widths[i] + 14, 27, 8, 0x613D5D78);
                UiPalette.rounded(g, x - 5, y + 19, widths[i] + 10, 2, 1, UiPalette.accent());
            }
            g.drawString(font, names[i], x, y + 3, page == pages[i] ? UiPalette.text() : UiPalette.muted());
            x += widths[i] + 15;
        }
    }

    private int navHit(double mx, double my) {
        int closeX = panelX + panelW - 37;
        if (mx >= closeX && mx <= closeX + 22 && my >= panelY + 17 && my <= panelY + 39) return -2;
        int[] widths = {56, 70, 58, 104, 70};
        int x = contentX + 6, y = panelY + 45;
        for (int i = 0; i < widths.length; i++) {
            if (mx >= x - 7 && mx <= x + widths[i] + 7 && my >= y && my <= y + 30) return i;
            x += widths[i] + 15;
        }
        int rx = panelX + 12, rw = railW - 24;
        int[] ys = {panelY + 105, panelY + 146, panelY + 187, panelY + 228, panelY + 269};
        for (int i = 0; i < ys.length; i++) {
            if (mx >= rx && mx <= rx + rw && my >= ys[i] && my <= ys[i] + 30) return i;
        }
        return -1;
    }

    private void navigate(int index) {
        Page[] pages = {Page.HOME, Page.CHAT, Page.DESIGN, Page.SETTINGS, Page.INVENTORY};
        if (index >= 0 && index < pages.length) open(pages[index]);
    }

    private void open(Page target) { Minecraft.getInstance().setScreen(new AssistantScreen(target, parent)); }

    @Override
    public boolean mouseClicked(MouseButtonEvent click, boolean doubleClick) {
        if (click.button() == 0) {
            int nav = navHit(click.x(), click.y());
            if (nav == -2) { onClose(); return true; }
            if (nav >= 0) { navigate(nav); return true; }
            boolean chatComposer = page == Page.CHAT && click.y() >= composerY - 24
                    && click.y() <= panelY + panelH - 8 && click.x() >= contentX && click.x() <= contentX + contentW;
            boolean body = click.x() >= contentX && click.x() <= contentX + contentW
                    && click.y() >= viewTop - 4 && click.y() <= viewBottom;
            if (!body && !chatComposer) return true;
        }
        return super.mouseClicked(click, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        int end = page == Page.CHAT ? panelY + panelH - 105 : viewBottom;
        if (mouseX >= contentX && mouseX <= contentX + contentW && mouseY >= viewTop && mouseY <= end && maxScroll > 0) {
            scroll = Math.max(0, Math.min(maxScroll, scroll - (int)Math.round(verticalAmount * 34)));
            updateWidgetPositions();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    private void updateWidgetPositions() {
        for (Pos pos : scrollWidgets) pos.widget().setY(pos.y() - scroll);
    }

    private void drawScrollbar(GuiGraphics g) {
        if (maxScroll <= 0) return;
        int x = panelX + panelW - 11, trackH = viewBottom - viewTop;
        int thumbH = Math.max(28, (int)((float)viewHeight() / contentHeight() * trackH));
        int thumbY = viewTop + (int)((float)scroll / maxScroll * (trackH - thumbH));
        UiPalette.rounded(g, x, viewTop, 3, trackH, 2, 0x355D7897);
        UiPalette.rounded(g, x - 1, thumbY, 5, thumbH, 2, 0xB981A5C4);
    }

    private void drawInputBackgrounds(GuiGraphics g) {
        for (EditBox box : editBoxes) {
            UiPalette.roundedBorder(g, box.getX() - 6, box.getY() - 4, box.getWidth() + 12, box.getHeight() + 8,
                    8, box.isFocused() ? 0xBB78B7D5 : 0x655E7892,
                    box.isFocused() ? 0xD82C3D54 : 0xA91A283B);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        renderBackground(g, mouseX, mouseY, delta);
        g.fill(0, 0, width, height, 0x79040B16);
        drawFrame(g);
        updateBounds();
        updateWidgetPositions();
        int clipBottom = page == Page.CHAT ? panelY + panelH - 7 : viewBottom;
        g.enableScissor(contentX, viewTop - 4, contentX + contentW, clipBottom);
        drawPage(g);
        drawInputBackgrounds(g);
        super.render(g, mouseX, mouseY, delta);
        g.disableScissor();
        drawScrollbar(g);

        if (!status.isBlank()) {
            UiPalette.rounded(g, contentX + 8, panelY + panelH - 33,
                    Math.min(contentW - 20, font.width(status) + 22), 22, 7, 0xD52C4055);
            g.drawString(font, status, contentX + 18, panelY + panelH - 27, UiPalette.accent());
        } else {
            g.drawString(font, "Links: Auswählen  •  Mausrad: Scrollen", contentX + 8,
                    panelY + panelH - 25, 0xFF8495AA);
        }
        g.drawString(font, "HUGO AI  •  FABRIC", panelX + 19, panelY + panelH - 25, 0xFF8797AA);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (page == Page.CHAT && event.key() == GLFW.GLFW_KEY_ENTER && chatInput != null && chatInput.isFocused()) {
            sendMessage();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() { Minecraft.getInstance().setScreen(parent); }

    private static String onOff(boolean enabled) { return enabled ? "An" : "Aus"; }
}
