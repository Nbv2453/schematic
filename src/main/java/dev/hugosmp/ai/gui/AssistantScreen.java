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

    private boolean compactLayout() {
        return width < 700;
    }

    @Override
    protected void init() {
        scrollWidgets.clear();
        editBoxes.clear();
        labels.clear();
        scroll = 0;
        calculateLayout();

        switch (page) {
            case HOME -> initHome();
            case CHAT -> initChat();
            case DESIGN -> initDesign();
            case SETTINGS -> initSettings();
            case INVENTORY -> initInventory();
        }
        updateScrollBounds();
    }

    private void calculateLayout() {
        panelW = Math.min(1600, Math.max(1, width - 16));
        panelH = Math.min(1000, Math.max(1, height - 16));
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;

        if (compactLayout()) {
            railW = 0;
            contentX = panelX + 10;
            contentW = panelW - 20;
            viewTop = panelY + 84;
            viewBottom = panelY + panelH - 28;
            composerY = panelY + panelH - 14;
        } else {
            railW = Math.min(194, Math.max(150, (int) (panelW * 0.19)));
            contentX = panelX + railW + 22;
            contentW = panelW - railW - 42;
            viewTop = panelY + 112;
            viewBottom = panelY + panelH - 42;
            composerY = panelY + panelH - 30;
        }
    }

    private int chatViewportBottom() {
        return compactLayout() ? panelY + panelH - 76 : panelY + panelH - 72;
    }

    private int viewportHeight() {
        int bottom = page == Page.CHAT ? chatViewportBottom() : viewBottom;
        return Math.max(48, bottom - viewTop);
    }

    private int contentHeight() {
        return switch (page) {
            case HOME -> 430;
            case CHAT -> chatContentHeight();
            case DESIGN -> 620;
            case SETTINGS -> 900;
            case INVENTORY -> 300;
        };
    }

    private int chatContentHeight() {
        int total = 54;
        int maxWidth = Math.max(90, contentW - 52);
        for (ChatService.Message message : ChatService.messages()) {
            int bubbleWidth = "user".equals(message.role) ? maxWidth - 24 : maxWidth;
            List<FormattedCharSequence> lines = font.split(Component.literal(message.content), Math.max(60, bubbleWidth - 22));
            total += Math.max(45, lines.size() * 12 + 30) + 8;
        }
        if (ChatService.messages().isEmpty()) total += 72;
        return Math.max(viewportHeight(), total);
    }

    private void updateScrollBounds() {
        maxScroll = Math.max(0, contentHeight() - viewportHeight());
        scroll = Math.max(0, Math.min(scroll, maxScroll));
    }

    private int contentStartY() {
        return viewTop + 12;
    }

    private void addLabel(String text, int x, int y) {
        labels.add(new Label(text, x, y));
    }

    private void addScrollWidget(AbstractWidget widget, int baseY) {
        addRenderableWidget(widget);
        scrollWidgets.add(new Pos(widget, baseY));
        if (widget instanceof EditBox box) editBoxes.add(box);
    }

    private void addFixedWidget(AbstractWidget widget) {
        addRenderableWidget(widget);
        if (widget instanceof EditBox box) editBoxes.add(box);
    }

    private RoundedButton button(int x, int y, int w, int h, String text, Consumer<RoundedButton> action) {
        return new RoundedButton(x, y, w, h, text, action);
    }

    private RoundedButton toggle(int x, int y, int w, String name,
                                 BooleanSupplier getter, Consumer<Boolean> setter) {
        return button(x, y, w, 30, name + ": " + onOff(getter.getAsBoolean()), b -> {
            boolean next = !getter.getAsBoolean();
            setter.accept(next);
            b.setMessage(Component.literal(name + ": " + onOff(next)));
            AssistantConfig.save();
        });
    }

    private EditBox field(int x, int y, int w, String value, String hint) {
        EditBox box = new EditBox(font, x, y, Math.max(40, w), 22, Component.literal(hint));
        box.setMaxLength(1024);
        box.setBordered(false);
        box.setTextColor(UiPalette.text());
        box.setTextColorUneditable(UiPalette.muted());
        box.setValue(value == null ? "" : value);
        box.setHint(Component.literal(hint));
        addScrollWidget(box, y);
        return box;
    }

    private void initHome() {
        int x = contentX + 8;
        int y = contentStartY() + 8;
        int usableW = contentW - 16;
        boolean twoColumns = usableW >= 460;
        int cardW = twoColumns ? (usableW - 12) / 2 : usableW;
        int step = twoColumns ? 62 : 54;

        addLabel("WILLKOMMEN ZURÜCK", x + 8, y + 6);
        addLabel("Dein Assistent für Minecraft und dokumentiertes Hugo-SMP-Wissen.", x + 8, y + 25);

        int row1 = y + 66;
        addScrollWidget(button(x, row1, cardW, 42, "✦   KI-Chat öffnen", b -> open(Page.CHAT)), row1);
        int row2 = row1 + step;
        int secondX = twoColumns ? x + cardW + 12 : x;
        addScrollWidget(button(secondX, twoColumns ? row1 : row2, cardW, 42,
                "◈   Design anpassen", b -> open(Page.DESIGN)), twoColumns ? row1 : row2);

        int thirdY = twoColumns ? row2 : row2 + step;
        addScrollWidget(button(x, thirdY, cardW, 42, "⚙   Einstellungen", b -> open(Page.SETTINGS)), thirdY);

        int fourthY = twoColumns ? row2 : thirdY + step;
        int fourthX = twoColumns ? secondX : x;
        addScrollWidget(button(fourthX, fourthY, cardW, 42,
                "▣   Inventar-Integration", b -> open(Page.INVENTORY)), fourthY);

        int infoY = (twoColumns ? fourthY : fourthY) + 66;
        addLabel("TIPP", x + 8, infoY);
        addLabel("Rechts-Umschalt öffnet dieses Menü jederzeit.", x + 8, infoY + 20);
        addLabel("Serverwissen: config/hugo-smp-knowledge.json", x + 8, infoY + 39);
    }

    private void initChat() {
        int x = contentX + 8;
        int available = contentW - 16;

        if (compactLayout() || available < 340) {
            chatInput = new EditBox(font, x, composerY - 54, available, 22, Component.literal("Nachricht"));
            chatInput.setMaxLength(2000);
            chatInput.setBordered(false);
            chatInput.setTextColor(UiPalette.text());
            chatInput.setHint(Component.literal("Deine Frage …"));
            addFixedWidget(chatInput);

            int buttonY = composerY - 26;
            int buttonGap = 8;
            int sendWidth = Math.max(56, (available - buttonGap) / 2);
            int micWidth = Math.max(56, available - sendWidth - buttonGap);
            addFixedWidget(button(x, buttonY, sendWidth, 23, "Senden", b -> sendMessage()));
            micButton = button(x + sendWidth + buttonGap, buttonY, micWidth, 23,
                    VoiceCapture.isRecording() ? "Stop" : "Mikrofon", b -> toggleMicrophone());
            addFixedWidget(micButton);
        } else {
            int sendW = 76, micW = 86, gap = 8;
            int inputW = Math.max(80, available - sendW - micW - gap * 2);
            chatInput = new EditBox(font, x, composerY - 18, inputW, 22, Component.literal("Nachricht"));
            chatInput.setMaxLength(2000);
            chatInput.setBordered(false);
            chatInput.setTextColor(UiPalette.text());
            chatInput.setHint(Component.literal("Stelle eine Frage an deine Minecraft-KI …"));
            addFixedWidget(chatInput);
            addFixedWidget(button(x + inputW + gap, composerY - 18, sendW, 26, "Senden", b -> sendMessage()));
            micButton = button(x + inputW + gap + sendW + gap, composerY - 18, micW, 26,
                    VoiceCapture.isRecording() ? "Stop" : "Mikrofon", b -> toggleMicrophone());
            addFixedWidget(micButton);
        }

        int top = contentStartY();
        int actionW = compactLayout() ? Math.max(74, (available - 8) / 2) : 102;
        int actionY = top;
        addScrollWidget(button(contentX + contentW - actionW * 2 - 8, actionY, actionW, 24,
                "Neuer Chat", b -> {
                    ChatService.newChat();
                    scroll = 0;
                    status = "Neuer Chat gestartet.";
                    updateScrollBounds();
                }), actionY);
        addScrollWidget(button(contentX + contentW - actionW, actionY, actionW, 24,
                "Verlauf löschen", b -> {
                    ChatService.clearHistory();
                    scroll = 0;
                    status = "Chatverlauf gelöscht.";
                    updateScrollBounds();
                }), actionY);
        addLabel("DEINE UNTERHALTUNG", contentX + 8, top + 36);
    }

    private void initDesign() {
        int x = contentX + 8;
        int y = contentStartY() + 8;
        int usableW = contentW - 16;
        boolean twoColumns = usableW >= 460;
        int gap = 10;
        int columns = twoColumns ? 2 : 1;
        int cardW = twoColumns ? (usableW - gap) / 2 : usableW;
        String[] themes = {"Dark Mode", "Minecraft Green", "Purple Neon", "Blue Ocean", "Minimal"};

        addLabel("DESIGN-VORLAGEN", x + 4, y);
        for (int i = 0; i < themes.length; i++) {
            String theme = themes[i];
            int column = i % columns;
            int row = i / columns;
            int bx = x + column * (cardW + gap);
            int by = y + 22 + row * 42;
            addScrollWidget(button(bx, by, cardW, 32, theme, b -> {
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

        int rows = (themes.length + columns - 1) / columns;
        int colorY = y + 22 + rows * 42 + 14;
        addLabel("AKZENTFARBE (HEX)", x + 4, colorY);
        boolean inlineApply = usableW >= 350;
        int applyWidth = Math.min(116, usableW);
        int colorFieldWidth = inlineApply ? Math.min(220, usableW - applyWidth - 8) : usableW;
        accentInput = field(x, colorY + 15, colorFieldWidth, AssistantConfig.get().accentColor, "#55D68B");

        int applyX = inlineApply ? x + colorFieldWidth + 8 : x;
        int applyY = inlineApply ? colorY + 14 : colorY + 41;
        addScrollWidget(button(applyX, applyY, applyWidth, 22,
                "Farbe anwenden", b -> applyAccent()), applyY);

        int optionY = colorY + (inlineApply ? 60 : 76);
        addLabel("OBERFLÄCHE", x + 4, optionY);
        int half = (usableW - 10) / 2;
        addScrollWidget(toggle(x, optionY + 18, half, "Kompakt",
                () -> AssistantConfig.get().compactChat, v -> AssistantConfig.get().compactChat = v), optionY + 18);
        addScrollWidget(toggle(x + half + 10, optionY + 18, usableW - half - 10, "Animationen",
                () -> AssistantConfig.get().animations, v -> AssistantConfig.get().animations = v), optionY + 18);
        addScrollWidget(button(x, optionY + 62, Math.min(250, usableW), 32,
                "Standarddesign zurücksetzen", b -> {
                    AssistantConfig.get().theme = "Minecraft Green";
                    AssistantConfig.get().accentColor = "#55D68B";
                    AssistantConfig.get().cornerRadius = 12;
                    AssistantConfig.get().compactChat = false;
                    AssistantConfig.get().animations = true;
                    AssistantConfig.save();
                    status = "Standarddesign wiederhergestellt.";
                    open(Page.DESIGN);
                }), optionY + 62);
    }

    private void applyAccent() {
        if (accentInput != null && accentInput.getValue().trim().matches("#[0-9a-fA-F]{6}")) {
            AssistantConfig.get().accentColor = accentInput.getValue().trim();
            AssistantConfig.save();
            status = "Akzentfarbe aktualisiert.";
        } else {
            status = "Bitte einen HEX-Farbwert wie #55D68B eingeben.";
        }
    }

    private void initSettings() {
        AssistantConfig.Data c = AssistantConfig.get();
        int x = contentX + 8;
        int w = contentW - 16;
        int y = contentStartY() + 6;
        int gap = 8;

        addLabel("ALLGEMEIN", x + 4, y);
        y += 22;
        boolean threeColumns = w >= 520;
        if (threeColumns) {
            int itemW = (w - gap * 2) / 3;
            addScrollWidget(toggle(x, y, itemW, "KI", () -> c.enabled, v -> c.enabled = v), y);
            addScrollWidget(toggle(x + itemW + gap, y, itemW, "Verlauf", () -> c.saveHistory, v -> c.saveHistory = v), y);
            addScrollWidget(toggle(x + (itemW + gap) * 2, y, itemW, "Inventar", () -> c.inventoryIcon, v -> c.inventoryIcon = v), y);
            y += 42;
        } else {
            addScrollWidget(toggle(x, y, w, "KI", () -> c.enabled, v -> c.enabled = v), y);
            y += 36;
            addScrollWidget(toggle(x, y, w, "Chatverlauf speichern", () -> c.saveHistory, v -> c.saveHistory = v), y);
            y += 36;
            addScrollWidget(toggle(x, y, w, "Inventar-Button", () -> c.inventoryIcon, v -> c.inventoryIcon = v), y);
            y += 42;
        }

        addLabel("KI-ANBINDUNG", x + 4, y);
        y += 22;
        addLabel("API-ENDPOINT", x + 4, y);
        endpointInput = field(x, y + 14, w, c.endpoint, "https://api.openai.com/v1/chat/completions");
        y += 50;

        addLabel("MODELL", x + 4, y);
        modelInput = field(x, y + 14, w, c.model, "gpt-4o-mini");
        y += 50;

        addLabel("API-SCHLÜSSEL", x + 4, y);
        keyInput = field(x, y + 14, w, "", "API-Key neu eingeben (leer = unverändert)");
        y += 52;

        addLabel("SPRACHE", x + 4, y);
        languageInput = field(x, y + 14, w, c.language, "Deutsch");
        y += 50;

        addLabel("ANTWORTSTIL", x + 4, y);
        styleInput = field(x, y + 14, w, c.answerStyle, "Freundlich und verständlich");
        y += 52;

        addLabel("SPRACHFUNKTIONEN", x + 4, y);
        y += 22;
        if (w >= 360) {
            int half = (w - gap) / 2;
            addScrollWidget(toggle(x, y, half, "Mikrofon", () -> c.microphoneEnabled,
                    v -> c.microphoneEnabled = v), y);
            addScrollWidget(toggle(x + half + gap, y, w - half - gap, "Sprachausgabe",
                    () -> c.speechOutput, v -> c.speechOutput = v), y);
            y += 42;
        } else {
            addScrollWidget(toggle(x, y, w, "Mikrofon", () -> c.microphoneEnabled,
                    v -> c.microphoneEnabled = v), y);
            y += 36;
            addScrollWidget(toggle(x, y, w, "Sprachausgabe", () -> c.speechOutput,
                    v -> c.speechOutput = v), y);
            y += 42;
        }

        addLabel("SPRACHERKENNUNG-ENDPOINT", x + 4, y);
        sttInput = field(x, y + 14, w, c.speechToTextEndpoint,
                "https://api.openai.com/v1/audio/transcriptions");
        y += 50;

        addLabel("TRANSKRIPTIONSMODELL", x + 4, y);
        sttModelInput = field(x, y + 14, w, c.speechToTextModel, "whisper-1");
        y += 50;

        addLabel("SPRACHAUSGABE-ENDPOINT", x + 4, y);
        ttsInput = field(x, y + 14, w, c.textToSpeechEndpoint,
                "https://api.openai.com/v1/audio/speech");
        y += 50;

        addLabel("SPRACHAUSGABEMODELL", x + 4, y);
        ttsModelInput = field(x, y + 14, w, c.textToSpeechModel, "gpt-4o-mini-tts");
        y += 60;

        addScrollWidget(button(x, y, Math.min(250, w), 34,
                "Einstellungen speichern", b -> saveSettings()), y);
        addLabel("Dein API-Schlüssel bleibt lokal auf deinem Gerät.", x + 4, y + 48);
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
        c.answerStyle = styleInput.getValue().isBlank()
                ? "Freundlich und verständlich" : styleInput.getValue().trim();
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
        int x = contentX + 8;
        int y = contentStartY() + 16;
        int w = contentW - 16;
        addLabel("INVENTAR-SCHNELLZUGRIFF", x + 4, y);
        addLabel("Der große KI-Button sitzt direkt neben den Rüstungsslots.", x + 4, y + 24);
        addScrollWidget(toggle(x, y + 54, Math.min(360, w), "Inventar-Button",
                () -> AssistantConfig.get().inventoryIcon, v -> AssistantConfig.get().inventoryIcon = v), y + 54);
        addLabel("Klicke im normalen Spielerinventar auf AI / CHAT / ÖFFNEN.", x + 4, y + 110);
        addLabel("Der Button öffnet den Chat direkt über dem Inventar.", x + 4, y + 130);
    }

    private void sendMessage() {
        if (chatInput == null || chatInput.getValue().isBlank()) return;
        String message = chatInput.getValue().trim();
        if (!ChatService.send(message)) {
            status = "Die KI verarbeitet noch die vorherige Frage. Deine Eingabe bleibt erhalten.";
            return;
        }
        chatInput.setValue("");
        updateScrollBounds();
        scroll = maxScroll;
        status = ChatService.status();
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
            if (transcript == null || transcript.isBlank()) {
                status = "Keine Sprache erkannt oder Transkription nicht verfügbar.";
            } else {
                chatInput.setValue(transcript);
                sendMessage();
            }
            if (micButton != null) micButton.setMessage(Component.literal("Mikrofon"));
        }));
        status = "Aufnahme wird beendet und übertragen …";
        micButton.setMessage(Component.literal("Mikrofon"));
    }

    private void open(Page target) {
        Minecraft.getInstance().setScreen(new AssistantScreen(target, parent));
    }

    private String pageTitle() {
        return switch (page) {
            case HOME -> "Dein Assistent";
            case CHAT -> "KI-Chat";
            case DESIGN -> "Design";
            case SETTINGS -> "Einstellungen";
            case INVENTORY -> "Inventar-Integration";
        };
    }

    private String pageSubtitle() {
        return switch (page) {
            case HOME -> "Minecraft-Wissen und dein Hugo-SMP-Begleiter";
            case CHAT -> "Stelle Fragen und führe natürliche Gespräche";
            case DESIGN -> "Farben, Layout und Darstellung anpassen";
            case SETTINGS -> "Verbindung, Sprache und Verhalten konfigurieren";
            case INVENTORY -> "Schnellzugriff direkt neben deiner Rüstung";
        };
    }

    private void drawFrame(GuiGraphics g) {
        UiPalette.rounded(g, panelX + 5, panelY + 7, panelW, panelH, 18, 0x72000000);
        UiPalette.roundedBorder(g, panelX, panelY, panelW, panelH, 18, 0xB66D8AA2, 0xF5141D2D);

        if (compactLayout()) {
            UiPalette.rounded(g, panelX + 3, panelY + 3, panelW - 6, 74, 12, 0x4A283D58);
            g.drawString(font, pageTitle().toUpperCase(), panelX + 12, panelY + 9, UiPalette.text());
            g.drawString(font, "HUGO SMP  •  AI ASSISTANT", panelX + 12, panelY + 21, UiPalette.muted());
            drawCompactNavigation(g);
            g.drawString(font, pageSubtitle(), contentX + 4, panelY + 61, UiPalette.muted());
            int closeX = panelX + panelW - 29;
            UiPalette.rounded(g, closeX, panelY + 7, 18, 18, 6, 0x4AFFFFFF);
            g.drawCenteredString(font, "×", closeX + 9, panelY + 10, UiPalette.text());
        } else {
            UiPalette.rounded(g, panelX + 2, panelY + 2, railW, panelH - 4, 16, UiPalette.rail());
            g.fillGradient(panelX + railW, panelY + 7, panelX + panelW - 7, panelY + panelH - 7,
                    UiPalette.rail(), UiPalette.background());
            g.fill(panelX + railW, panelY + 60, panelX + panelW - 2, panelY + 61, 0x465F7790);
            g.fill(panelX + railW, panelY + panelH - 39,
                    panelX + panelW - 2, panelY + panelH - 38, 0x465F7790);

            UiPalette.rounded(g, panelX + 17, panelY + 20, railW - 34, 48, 12, 0x3DFFFFFF);
            g.drawString(font, "HUGO", panelX + 29, panelY + 27, 0xFF49C7E4);
            g.drawString(font, "AI", panelX + 72, panelY + 27, 0xFFBE91FF);
            g.drawString(font, "ASSISTANT", panelX + 29, panelY + 45, UiPalette.muted());
            g.drawString(font, "NAVIGATION", panelX + 22, panelY + 91, 0xFF8297B0);
            drawRailItem(g, Page.HOME, "Übersicht", 110);
            drawRailItem(g, Page.CHAT, "KI-Chat", 151);
            drawRailItem(g, Page.DESIGN, "Design", 192);
            drawRailItem(g, Page.SETTINGS, "Einstellungen", 233);
            drawRailItem(g, Page.INVENTORY, "Inventar", 274);
            g.drawString(font, "FABRIC  •  1.21.11", panelX + 22, panelY + panelH - 61, 0xFF8193A7);
            g.drawString(font, "HUGO SMP", panelX + 22, panelY + panelH - 45, UiPalette.muted());

            g.drawString(font, pageTitle().toUpperCase(), contentX + 6, panelY + 18, UiPalette.text());
            g.drawString(font, "DEIN MINECRAFT-KI-ASSISTENT", contentX + 6, panelY + 37, UiPalette.muted());
            int closeX = panelX + panelW - 37;
            UiPalette.rounded(g, closeX, panelY + 17, 22, 22, 7, 0x4AFFFFFF);
            g.drawCenteredString(font, "×", closeX + 11, panelY + 21, UiPalette.text());
            g.drawString(font, pageSubtitle(), contentX + 6, panelY + 83, UiPalette.muted());
        }

        g.fill(panelX + 1, panelY + panelH - 25, panelX + panelW - 1,
                panelY + panelH - 24, 0x465F7790);
    }

    private void drawRailItem(GuiGraphics g, Page item, String text, int relativeY) {
        int x = panelX + 12;
        int y = panelY + relativeY;
        int w = railW - 24;
        if (page == item) {
            UiPalette.rounded(g, x, y - 5, w, 30, 8, 0x8B33485E);
            UiPalette.rounded(g, x, y - 5, 3, 30, 2, UiPalette.accent());
        }
        g.drawString(font, text, x + 12, y + 4, page == item ? UiPalette.text() : UiPalette.muted());
    }

    private void drawCompactNavigation(GuiGraphics g) {
        String[] names = {"Start", "Chat", "Design", "Setup", "Inv."};
        Page[] pages = {Page.HOME, Page.CHAT, Page.DESIGN, Page.SETTINGS, Page.INVENTORY};
        int gap = 3;
        int totalW = panelW - 20;
        int itemW = (totalW - gap * 4) / 5;
        int x = panelX + 10;
        int y = panelY + 34;
        for (int i = 0; i < names.length; i++) {
            UiPalette.rounded(g, x, y, itemW, 20, 6, page == pages[i] ? 0xAA48617C : 0x65415269);
            g.drawCenteredString(font, names[i], x + itemW / 2, y + 6,
                    page == pages[i] ? UiPalette.text() : UiPalette.muted());
            x += itemW + gap;
        }
    }

    private void drawPage(GuiGraphics g) {
        int x = contentX + 8;
        int y = contentStartY();

        if (page == Page.HOME) {
            UiPalette.rounded(g, x, y + 2 - scroll, contentW - 16, 54, 12, 0x6B1A3548);
            UiPalette.rounded(g, x + 8, y + 12 - scroll, 3, 34, 2, UiPalette.accent());
        } else if (page == Page.CHAT) {
            drawChatMessages(g);
        } else if (page == Page.DESIGN) {
            int usableW = contentW - 16;
            int themeRows = usableW >= 460 ? 3 : 5;
            int colorY = contentStartY() + 8 + 22 + themeRows * 42 + 14;
            int previewY = colorY + (usableW >= 350 ? 176 : 192) - scroll;
            int previewW = contentW - 32;
            int half = (previewW - 24) / 2;
            UiPalette.rounded(g, x, previewY, previewW, 92, 12, 0x98303A54);
            UiPalette.rounded(g, x + 12, previewY + 18, half, 58, 9, UiPalette.assistantBubble());
            UiPalette.rounded(g, x + 24 + half, previewY + 18, half, 58, 9, UiPalette.userBubble());
            g.drawString(font, "MINECRAFT KI", x + 22, previewY + 27, UiPalette.accent());
            g.drawString(font, "Hallo! Wobei kann ich helfen?", x + 22, previewY + 47, UiPalette.text());
            g.drawString(font, "DU", x + 34 + half, previewY + 27, 0xFFC9F4DC);
            g.drawString(font, "Wie funktioniert Redstone?", x + 34 + half, previewY + 47, UiPalette.text());
        } else if (page == Page.SETTINGS) {
            UiPalette.rounded(g, x, y + 58 - scroll, contentW - 16, 230, 12, 0x321D3047);
            UiPalette.rounded(g, x, y + 288 - scroll, contentW - 16, 260, 12, 0x321D3047);
            UiPalette.rounded(g, x, y + 548 - scroll, contentW - 16, 270, 12, 0x321D3047);
        } else if (page == Page.INVENTORY) {
            int previewY = y + 116 - scroll;
            UiPalette.rounded(g, x, viewTop + 4, contentW - 16, 235, 13, 0x6A1D3348);
            UiPalette.roundedBorder(g, x + 18, previewY, 62, 92, 12, 0xA77BB2D2, 0xE92B4663);
            g.drawCenteredString(font, "AI", x + 49, previewY + 22, UiPalette.accent());
            g.drawCenteredString(font, "CHAT", x + 49, previewY + 48, UiPalette.text());
            g.drawCenteredString(font, "ÖFFNEN", x + 49, previewY + 65, UiPalette.muted());
            g.drawString(font, "GROSSER INVENTAR-BUTTON", x + 98, previewY + 18, UiPalette.text());
            g.drawString(font, "Direkt links neben den Rüstungsslots.", x + 98, previewY + 38, UiPalette.muted());
            g.drawString(font, "Beim Anklicken öffnet sich der Chat.", x + 98, previewY + 54, UiPalette.muted());
        }

        for (Label label : labels) {
            int labelY = label.y() - scroll;
            if (labelY >= viewTop - 14 && labelY <= viewBottom) {
                g.drawString(font, label.text(), label.x(), labelY, UiPalette.muted());
            }
        }
    }

    private void drawChatMessages(GuiGraphics g) {
        int x = contentX + 8;
        int y = viewTop + 42 - scroll;
        int bottom = chatViewportBottom();
        int maxWidth = Math.max(80, contentW - 48);

        g.enableScissor(contentX + 4, viewTop + 34, contentX + contentW - 6, bottom);
        List<ChatService.Message> messages = ChatService.messages();

        if (messages.isEmpty()) {
            UiPalette.rounded(g, x, y, maxWidth, 78, 12, UiPalette.assistantBubble());
            UiPalette.rounded(g, x + 10, y + 12, 3, 52, 2, UiPalette.accent());
            g.drawString(font, "WILLKOMMEN IM KI-CHAT", x + 23, y + 13, UiPalette.accent());
            g.drawString(font, "Stelle deine erste Frage zu Minecraft.", x + 23, y + 34, UiPalette.text());
            g.drawString(font, "Auch Hugo SMP – nur mit bestätigtem Serverwissen.", x + 23, y + 52, UiPalette.muted());
            y += 88;
        }

        for (ChatService.Message message : messages) {
            boolean user = "user".equals(message.role);
            boolean error = "error".equals(message.role);
            int bubbleW = user ? maxWidth - 24 : maxWidth;
            int bubbleX = user ? x + 24 : x;
            List<FormattedCharSequence> lines = font.split(Component.literal(message.content),
                    Math.max(60, bubbleW - 28));
            int bubbleH = Math.max(48, lines.size() * 12 + 34);
            int fill = error ? 0xE849343A : user ? UiPalette.userBubble() : UiPalette.assistantBubble();
            int labelColor = error ? 0xFFFFA18F : user ? 0xFFC9F4DC : UiPalette.accent();

            UiPalette.rounded(g, bubbleX + 1, y + 2, bubbleW, bubbleH, 12, 0x45000000);
            UiPalette.rounded(g, bubbleX, y, bubbleW, bubbleH, 12, fill);
            UiPalette.rounded(g, bubbleX + 9, y + 9, 3, bubbleH - 18, 2,
                    error ? 0xFFFF8C78 : user ? 0xFF75BCE2 : UiPalette.accent());

            String heading = error ? "HINWEIS" : user ? "DU" : "MINECRAFT KI";
            g.drawString(font, heading, bubbleX + 20, y + 8, labelColor);

            int lineY = y + 23;
            for (FormattedCharSequence line : lines) {
                g.drawString(font, line, bubbleX + 20, lineY, UiPalette.text());
                lineY += 12;
            }
            y += bubbleH + 9;
        }

        if (ChatService.isLoading()) {
            UiPalette.rounded(g, x, y, Math.min(maxWidth, 196), 34, 10, UiPalette.panelSoft());
            UiPalette.rounded(g, x + 10, y + 13, 6, 6, 3, UiPalette.accent());
            g.drawString(font, "Minecraft KI antwortet …", x + 24, y + 11, UiPalette.text());
        }
        g.disableScissor();
    }

    private void updateWidgetPositions() {
        for (Pos pos : scrollWidgets) {
            pos.widget().setY(pos.y() - scroll);
        }
    }

    private void drawInputBackgrounds(GuiGraphics g) {
        for (EditBox box : editBoxes) {
            UiPalette.roundedBorder(g, box.getX() - 6, box.getY() - 4,
                    box.getWidth() + 12, box.getHeight() + 8, 8,
                    box.isFocused() ? 0xBB78B7D5 : 0x655E7892,
                    box.isFocused() ? 0xD82C3D54 : 0xA91A283B);
        }
    }

    private void drawScrollBar(GuiGraphics g) {
        if (maxScroll <= 0) return;
        int bottom = page == Page.CHAT ? chatViewportBottom() : viewBottom;
        int trackHeight = Math.max(20, bottom - viewTop);
        int x = panelX + panelW - 9;
        int thumbHeight = Math.max(22, (int) ((float) viewportHeight() / contentHeight() * trackHeight));
        int thumbY = viewTop + (int) ((float) scroll / maxScroll * (trackHeight - thumbHeight));
        UiPalette.rounded(g, x, viewTop, 3, trackHeight, 2, 0x355D7897);
        UiPalette.rounded(g, x - 1, thumbY, 5, thumbHeight, 2, 0xB981A5C4);
    }

    private int navHit(double mouseX, double mouseY) {
        if (compactLayout()) {
            int gap = 3;
            int totalW = panelW - 20;
            int itemW = (totalW - gap * 4) / 5;
            int y = panelY + 34;
            if (mouseY >= y && mouseY <= y + 20) {
                int index = (int) ((mouseX - (panelX + 10)) / (itemW + gap));
                return index >= 0 && index < 5 ? index : -1;
            }
        } else {
            int railX = panelX + 12;
            int railButtonWidth = railW - 24;
            int[] ys = {panelY + 105, panelY + 146, panelY + 187, panelY + 228, panelY + 269};
            for (int i = 0; i < ys.length; i++) {
                if (mouseX >= railX && mouseX <= railX + railButtonWidth
                        && mouseY >= ys[i] && mouseY <= ys[i] + 30) return i;
            }
        }

        int closeX = panelX + panelW - (compactLayout() ? 29 : 37);
        int closeY = panelY + (compactLayout() ? 7 : 17);
        int closeSize = compactLayout() ? 18 : 22;
        if (mouseX >= closeX && mouseX <= closeX + closeSize
                && mouseY >= closeY && mouseY <= closeY + closeSize) return -2;

        return -1;
    }

    private void navigate(int index) {
        Page[] pages = {Page.HOME, Page.CHAT, Page.DESIGN, Page.SETTINGS, Page.INVENTORY};
        if (index >= 0 && index < pages.length) open(pages[index]);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent click, boolean doubleClick) {
        if (click.button() == 0) {
            int nav = navHit(click.x(), click.y());
            if (nav == -2) {
                onClose();
                return true;
            }
            if (nav >= 0) {
                navigate(nav);
                return true;
            }

            boolean chatComposer = page == Page.CHAT
                    && click.y() >= composerY - (compactLayout() ? 60 : 24)
                    && click.y() <= panelY + panelH - 6
                    && click.x() >= contentX && click.x() <= contentX + contentW;
            boolean body = click.x() >= contentX && click.x() <= contentX + contentW
                    && click.y() >= viewTop - 4 && click.y() <= viewBottom;
            if (!body && !chatComposer) return true;
        }
        return super.mouseClicked(click, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        int bottom = page == Page.CHAT ? chatViewportBottom() : viewBottom;
        if (mouseX >= contentX && mouseX <= contentX + contentW
                && mouseY >= viewTop && mouseY <= bottom && maxScroll > 0) {
            scroll = Math.max(0, Math.min(maxScroll, scroll - (int) Math.round(verticalAmount * 34)));
            updateWidgetPositions();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (page == Page.CHAT && event.key() == GLFW.GLFW_KEY_ENTER
                && chatInput != null && chatInput.isFocused()) {
            sendMessage();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        renderBackground(g, mouseX, mouseY, delta);
        g.fill(0, 0, width, height, 0x79040B16);
        drawFrame(g);
        updateScrollBounds();
        updateWidgetPositions();

        int clipBottom = page == Page.CHAT ? panelY + panelH - 6 : viewBottom;
        g.enableScissor(contentX, viewTop - 4, contentX + contentW, clipBottom);
        drawPage(g);
        drawInputBackgrounds(g);
        super.render(g, mouseX, mouseY, delta);
        g.disableScissor();
        drawScrollBar(g);

        if (!status.isBlank()) {
            UiPalette.rounded(g, contentX + 8, panelY + panelH - 23,
                    Math.min(contentW - 20, font.width(status) + 22), 18, 6, 0xD52C4055);
            g.drawString(font, status, contentX + 18, panelY + panelH - 18, UiPalette.accent());
        } else {
            g.drawString(font, "Mausrad: Scrollen", contentX + 8,
                    panelY + panelH - 18, 0xFF8495AA);
        }
        if (!compactLayout()) {
            g.drawString(font, "HUGO AI  •  FABRIC", panelX + 19, panelY + panelH - 18, 0xFF8797AA);
        }
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }

    private static String onOff(boolean enabled) {
        return enabled ? "An" : "Aus";
    }
}
