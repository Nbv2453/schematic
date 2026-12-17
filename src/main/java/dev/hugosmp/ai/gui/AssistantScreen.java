package dev.hugosmp.ai.gui;
import dev.hugosmp.ai.config.AssistantConfig;
import dev.hugosmp.ai.service.ChatService;
import dev.hugosmp.ai.service.VoiceCapture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import net.minecraft.client.input.KeyEvent;
import java.util.List;

public final class AssistantScreen extends Screen {
 public enum Page { HOME, CHAT, DESIGN, SETTINGS, INVENTORY }
 private final Page page; private final Screen parent;
 private EditBox chatInput, endpointInput, modelInput, keyInput, sttInput, ttsInput, accentInput;
 private Button micButton; private String localStatus = "";
 public AssistantScreen(Page page, Screen parent) { super(Component.literal("Minecraft AI Assistant")); this.page = page; this.parent = parent; }

 @Override protected void init() {
  int center = width / 2; String[] labels = {"Start", "KI-Chat", "Design", "Einstellungen", "Inventar"};
  Page[] pages = {Page.HOME, Page.CHAT, Page.DESIGN, Page.SETTINGS, Page.INVENTORY};
  int start = Math.max(8, center - 207);
  for (int i = 0; i < pages.length; i++) {
   Page target = pages[i];
   addRenderableWidget(Button.builder(Component.literal(labels[i]), b -> open(target)).bounds(start + i * 83, 18, 78, 22).build());
  }
  addRenderableWidget(Button.builder(Component.literal("×"), b -> onClose()).bounds(width - 34, 18, 24, 22)
   .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Schließen"))).build());
  switch (page) { case HOME -> initHome(); case CHAT -> initChat(); case DESIGN -> initDesign(); case SETTINGS -> initSettings(); case INVENTORY -> initInventory(); }
 }

 private void initHome() {
  int c = width / 2;
  addRenderableWidget(action("KI-Chat öffnen", c - 190, 160, 180, () -> open(Page.CHAT)));
  addRenderableWidget(action("Design anpassen", c + 10, 160, 180, () -> open(Page.DESIGN)));
  addRenderableWidget(action("Einstellungen", c - 190, 202, 180, () -> open(Page.SETTINGS)));
  addRenderableWidget(action("Inventar-Integration", c + 10, 202, 180, () -> open(Page.INVENTORY)));
 }
 private void initChat() {
  int left = width / 2 - 245;
  chatInput = new EditBox(font, left + 10, height - 49, 330, 22, Component.literal("Nachricht"));
  chatInput.setMaxLength(2000); chatInput.setHint(Component.literal("Stelle eine Frage an deine Minecraft-KI …")); addRenderableWidget(chatInput);
  addRenderableWidget(Button.builder(Component.literal("Senden"), b -> sendMessage()).bounds(left + 348, height - 49, 76, 22).build());
  micButton = addRenderableWidget(Button.builder(Component.literal(VoiceCapture.isRecording() ? "Stop" : "Mikrofon"), b -> toggleMicrophone()).bounds(left + 429, height - 49, 62, 22).build());
  addRenderableWidget(Button.builder(Component.literal("Neuer Chat"), b -> ChatService.newChat()).bounds(width - 196, 58, 88, 20).build());
  addRenderableWidget(Button.builder(Component.literal("Verlauf löschen"), b -> ChatService.clearHistory()).bounds(width - 104, 58, 96, 20).build());
 }

 private void initDesign() {
  String[] themes = {"Dark Mode", "Minecraft Green", "Purple Neon", "Blue Ocean", "Minimal"}; int start = width / 2 - 225;
  for (int i = 0; i < themes.length; i++) {
   String theme = themes[i];
   addRenderableWidget(Button.builder(Component.literal(theme), b -> {
    AssistantConfig.get().theme = theme;
    AssistantConfig.get().accentColor = switch (theme) {
     case "Purple Neon" -> "#BE82FF"; case "Blue Ocean" -> "#53B9F2";
     case "Minimal" -> "#B4C0CC"; case "Dark Mode" -> "#8DA8C8"; default -> "#55D68B";
    };
    AssistantConfig.save(); if (accentInput != null) accentInput.setValue(AssistantConfig.get().accentColor); localStatus = "Theme: " + theme;
   }).bounds(start + i * 92, 130, 88, 24).build());
  }
  accentInput = new EditBox(font, width / 2 - 110, 214, 220, 22, Component.literal("Akzentfarbe"));
  accentInput.setMaxLength(7); accentInput.setValue(AssistantConfig.get().accentColor);
  accentInput.setHint(Component.literal("#55D68B")); addRenderableWidget(accentInput);
  addRenderableWidget(Button.builder(Component.literal("Farbe anwenden"), b -> {
   String value = accentInput.getValue().trim();
   if (value.matches("#[0-9a-fA-F]{6}")) { AssistantConfig.get().accentColor = value; AssistantConfig.save(); localStatus = "Akzentfarbe aktualisiert."; }
   else localStatus = "Bitte einen HEX-Farbwert wie #55D68B eingeben.";
  }).bounds(width / 2 - 75, 246, 150, 22).build());
  addRenderableWidget(Button.builder(Component.literal("Kompaktes Chatfenster: " + onOff(AssistantConfig.get().compactChat)), b -> {
   AssistantConfig.get().compactChat = !AssistantConfig.get().compactChat; AssistantConfig.save();
   b.setMessage(Component.literal("Kompaktes Chatfenster: " + onOff(AssistantConfig.get().compactChat)));
  }).bounds(width / 2 - 180, 300, 174, 22).build());
  addRenderableWidget(Button.builder(Component.literal("Animationen: " + onOff(AssistantConfig.get().animations)), b -> {
   AssistantConfig.get().animations = !AssistantConfig.get().animations; AssistantConfig.save();
   b.setMessage(Component.literal("Animationen: " + onOff(AssistantConfig.get().animations)));
  }).bounds(width / 2 + 6, 300, 174, 22).build());
  addRenderableWidget(Button.builder(Component.literal("Design zurücksetzen"), b -> {
   AssistantConfig.get().theme = "Minecraft Green"; AssistantConfig.get().accentColor = "#55D68B";
   AssistantConfig.get().cornerRadius = 12; AssistantConfig.get().compactChat = false; AssistantConfig.get().animations = true;
   AssistantConfig.save(); Minecraft.getInstance().setScreen(new AssistantScreen(Page.DESIGN, parent));
  }).bounds(width / 2 - 90, 354, 180, 22).build());
 }

 private void initSettings() {
  int c = width / 2, w = Math.min(440, width - 90), x = c - w / 2;
  endpointInput = field(x, 112, w, AssistantConfig.get().endpoint, "Chat-Completions-Endpoint");
  modelInput = field(x, 174, w, AssistantConfig.get().model, "Modellname");
  keyInput = field(x, 236, w, "", "API-Key neu eingeben (leer = unverändert)");
  sttInput = field(x, 298, w, AssistantConfig.get().speechToTextEndpoint, "Speech-to-Text-Endpoint");
  ttsInput = field(x, 360, w, AssistantConfig.get().textToSpeechEndpoint, "Text-to-Speech-Endpoint");
  addRenderableWidget(toggle("KI", AssistantConfig.get().enabled, x, 408, 100, v -> AssistantConfig.get().enabled = v));
  addRenderableWidget(toggle("Mikrofon", AssistantConfig.get().microphoneEnabled, x + 106, 408, 128, v -> AssistantConfig.get().microphoneEnabled = v));
  addRenderableWidget(toggle("Sprachausgabe", AssistantConfig.get().speechOutput, x + 240, 408, 130, v -> AssistantConfig.get().speechOutput = v));
  addRenderableWidget(toggle("Chat speichern", AssistantConfig.get().saveHistory, x + 376, 408, Math.max(74, w - 376), v -> AssistantConfig.get().saveHistory = v));
  addRenderableWidget(Button.builder(Component.literal("Einstellungen speichern"), b -> saveSettings()).bounds(c - 100, 448, 200, 24).build());
 }
 private Button toggle(String label, boolean initial, int x, int y, int w, java.util.function.Consumer<Boolean> setter) {
  return Button.builder(Component.literal(label + ": " + onOff(initial)), b -> {
   boolean next = switch (label) {
    case "Mikrofon" -> !AssistantConfig.get().microphoneEnabled;
    case "Sprachausgabe" -> !AssistantConfig.get().speechOutput;
    case "Chat speichern" -> !AssistantConfig.get().saveHistory;
    default -> !AssistantConfig.get().enabled;
   };
   setter.accept(next); b.setMessage(Component.literal(label + ": " + onOff(next))); AssistantConfig.save();
  }).bounds(x, y, w, 22).build();
 }
 private EditBox field(int x, int y, int w, String value, String hint) {
  EditBox box = new EditBox(font, x, y, w, 20, Component.literal(hint));
  box.setMaxLength(512); box.setValue(value); box.setHint(Component.literal(hint)); addRenderableWidget(box); return box;
 }
 private void saveSettings() {
  AssistantConfig.Data c = AssistantConfig.get();
  if (endpointInput.getValue().isBlank() || modelInput.getValue().isBlank()) { localStatus = "Endpoint und Modell dürfen nicht leer sein."; return; }
  c.endpoint = endpointInput.getValue().trim(); c.model = modelInput.getValue().trim();
  c.speechToTextEndpoint = sttInput.getValue().trim(); c.textToSpeechEndpoint = ttsInput.getValue().trim();
  if (!keyInput.getValue().isBlank() && !AssistantConfig.saveApiKey(keyInput.getValue())) { localStatus = "API-Key konnte lokal nicht gespeichert werden."; return; }
  AssistantConfig.save(); localStatus = "Einstellungen gespeichert."; keyInput.setValue("");
 }
 private void initInventory() {
  addRenderableWidget(Button.builder(Component.literal("Inventar-Symbol: " + onOff(AssistantConfig.get().inventoryIcon)), b -> {
   AssistantConfig.get().inventoryIcon = !AssistantConfig.get().inventoryIcon; AssistantConfig.save();
   b.setMessage(Component.literal("Inventar-Symbol: " + onOff(AssistantConfig.get().inventoryIcon)));
  }).bounds(width / 2 - 110, 170, 220, 26).build());
 }
 private Button action(String label, int x, int y, int w, Runnable task) {
  return Button.builder(Component.literal(label), b -> task.run()).bounds(x, y, w, 30).build();
 }
 private void open(Page target) { Minecraft.getInstance().setScreen(new AssistantScreen(target, parent)); }
 private static String onOff(boolean v) { return v ? "An" : "Aus"; }
 private void sendMessage() {
  if (chatInput == null) return; String text = chatInput.getValue().trim(); if (text.isEmpty()) return;
  chatInput.setValue(""); ChatService.send(text); localStatus = "";
 }
 private void toggleMicrophone() {
  if (!AssistantConfig.get().microphoneEnabled) { localStatus = "Die Mikrofonfunktion ist in den Einstellungen deaktiviert."; return; }
  if (!VoiceCapture.isRecording()) {
   try { VoiceCapture.start(); localStatus = "Mikrofon aktiv – klicke erneut zum Stoppen."; if (micButton != null) micButton.setMessage(Component.literal("Stop & Senden")); }
   catch (Exception e) { localStatus = "Mikrofon nicht verfügbar oder Zugriff verweigert."; }
  } else {
   VoiceCapture.stopAndTranscribe(transcript -> Minecraft.getInstance().execute(() -> {
    if (transcript == null || transcript.isBlank()) localStatus = "Keine Sprache erkannt oder Transkription nicht verfügbar.";
    else { localStatus = "Sprache erkannt – sende Frage …"; ChatService.send(transcript); if (chatInput != null) chatInput.setValue(transcript); }
    if (micButton != null) micButton.setMessage(Component.literal("Mikrofon"));
   }));
   localStatus = "Aufnahme wird beendet und übertragen …"; if (micButton != null) micButton.setMessage(Component.literal("Mikrofon"));
  }
 }

 @Override public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
  g.fill(0, 0, width, height, UiPalette.background()); g.fill(0, 0, width, 54, 0xD90C120F);
  g.drawCenteredString(font, "MINECRAFT AI", width / 2, 5, UiPalette.accent());
  g.drawCenteredString(font, "HUGO SMP  •  DEIN ASSISTENT", width / 2, 43, UiPalette.muted());
  switch (page) { case HOME -> renderHome(g); case CHAT -> renderChat(g); case DESIGN -> renderDesign(g); case SETTINGS -> renderSettings(g); case INVENTORY -> renderInventory(g); }
  if (!localStatus.isBlank()) g.drawCenteredString(font, localStatus, width / 2, height - 18, UiPalette.accent());
  super.render(g, mouseX, mouseY, delta);
 }
 private void renderHome(GuiGraphics g) {
  int l = width / 2 - 235; g.fill(l, 82, l + 470, 140, UiPalette.panel());
  g.drawString(font, "Willkommen bei deiner Minecraft-KI", l + 18, 97, UiPalette.text());
  g.drawString(font, "Frage zu Minecraft oder zu dokumentierten Hugo-SMP-Informationen.", l + 18, 116, UiPalette.muted());
  g.fill(width / 2 - 190, 151, width / 2 + 190, 252, UiPalette.panel());
  g.drawCenteredString(font, "WÄHLE EINEN BEREICH", width / 2, 267, UiPalette.accent());
  g.drawCenteredString(font, "Rechts-Umschalt öffnet dieses Menü jederzeit.", width / 2, 290, UiPalette.muted());
 }
 private void renderChat(GuiGraphics g) {
  int pw = AssistantConfig.get().compactChat ? 430 : Math.min(510, width - 36);
  int l = width / 2 - pw / 2, top = 84, bottom = height - 62;
  g.fill(l, top, l + pw, bottom, UiPalette.panel()); g.drawString(font, "UNTERHALTUNG", l + 12, top + 10, UiPalette.accent());
  List<ChatService.Message> msgs = ChatService.messages(); int max = Math.min(msgs.size(), 8), y = top + 31;
  for (int i = msgs.size() - max; i < msgs.size(); i++) {
   ChatService.Message m = msgs.get(i); boolean user = "user".equals(m.role);
   int bx = l + 12 + (user ? pw / 5 : 0), bw = user ? pw - pw / 5 - 24 : pw - 24;
   List<net.minecraft.util.FormattedCharSequence> lines = font.split(Component.literal(m.content), bw - 18);
   int bh = Math.max(27, lines.size() * 11 + 16);
   g.fill(bx, y, bx + bw, y + bh, user ? UiPalette.userBubble() : UiPalette.assistantBubble());
   g.drawString(font, user ? "DU" : "MINECRAFT KI", bx + 9, y + 5, user ? 0xFFC9F4DC : UiPalette.accent());
   int ly = y + 17; for (net.minecraft.util.FormattedCharSequence line : lines) { g.drawString(font, line, bx + 9, ly, UiPalette.text()); ly += 11; }
   y += bh + 7; if (y > bottom - 35) break;
  }
  g.drawString(font, ChatService.isLoading() ? "KI antwortet …" : ChatService.status(), l + 14, bottom - 23, UiPalette.muted());
 }
 private void renderDesign(GuiGraphics g) {
  int l = width / 2 - 235; g.fill(l, 86, l + 470, 112, UiPalette.panel());
  g.drawCenteredString(font, "THEME AUSWÄHLEN", width / 2, 94, UiPalette.accent());
  g.fill(l, 165, l + 470, 197, UiPalette.panel()); g.drawString(font, "Live-Vorschau", l + 14, 176, UiPalette.text());
  g.fill(l + 14, 204, l + 230, 264, UiPalette.assistantBubble());
  g.drawString(font, "MINECRAFT KI", l + 24, 212, UiPalette.accent()); g.drawString(font, "Hallo! Wobei kann ich helfen?", l + 24, 231, UiPalette.text());
  g.fill(l + 240, 204, l + 456, 264, UiPalette.userBubble());
  g.drawString(font, "DU", l + 250, 212, 0xFFC9F4DC); g.drawString(font, "Wie funktioniert Redstone?", l + 250, 231, UiPalette.text());
  g.drawCenteredString(font, "Akzentfarbe als HEX-Wert anpassen, z. B. #55D68B", width / 2, 284, UiPalette.muted());
 }
 private void renderSettings(GuiGraphics g) {
  int l = width / 2 - Math.min(220, (width - 90) / 2);
  g.drawString(font, "CHAT-COMPLETIONS-ENDPOINT", l, 96, UiPalette.muted());
  g.drawString(font, "MODELL", l, 158, UiPalette.muted()); g.drawString(font, "API-SCHLÜSSEL", l, 220, UiPalette.muted());
  g.drawString(font, "SPEECH-TO-TEXT-ENDPOINT", l, 282, UiPalette.muted());
  g.drawString(font, "TEXT-TO-SPEECH-ENDPOINT", l, 344, UiPalette.muted());
  g.drawCenteredString(font, "Der Schlüssel bleibt lokal und wird nicht in Logs ausgegeben.", width / 2, 388, UiPalette.muted());
 }
 private void renderInventory(GuiGraphics g) {
  int l = width / 2 - 220; g.fill(l, 90, l + 440, 145, UiPalette.panel());
  g.drawString(font, "Schnellzugriff im normalen Inventar", l + 16, 105, UiPalette.text());
  g.drawString(font, "Ein kleines KI-Symbol erscheint links neben dem Inventar.", l + 16, 123, UiPalette.muted());
  g.drawCenteredString(font, "Klicke auf das Symbol, um den Chat über dem Inventar zu öffnen.", width / 2, 222, UiPalette.accent());
 }
 @Override public boolean keyPressed(KeyEvent keyEvent) {
  if (page == Page.CHAT && keyEvent.key() == GLFW.GLFW_KEY_ENTER && chatInput != null && chatInput.isFocused()) { sendMessage(); return true; }
  return super.keyPressed(keyEvent);
 }
 @Override public void onClose() { Minecraft.getInstance().setScreen(parent); }
}
