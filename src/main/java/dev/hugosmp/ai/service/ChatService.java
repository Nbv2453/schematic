package dev.hugosmp.ai.service;
import com.google.gson.*;
import dev.hugosmp.ai.config.AssistantConfig;
import net.minecraft.client.Minecraft;
import net.fabricmc.loader.api.FabricLoader;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;

public final class ChatService {
 private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
 private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();
 private static final Path HISTORY_FILE = FabricLoader.getInstance().getConfigDir().resolve("minecraft-ai-assistant").resolve("chat-history.json");
 private static final List<Message> MESSAGES = new ArrayList<>();
 private static volatile boolean loading;
 private static volatile String status = "Bereit.";
 private ChatService() {}
 public static synchronized void load() {
  if (!AssistantConfig.get().saveHistory || !Files.exists(HISTORY_FILE)) return;
  try { Message[] stored = GSON.fromJson(Files.readString(HISTORY_FILE), Message[].class); MESSAGES.clear(); if (stored != null) Collections.addAll(MESSAGES, stored); }
  catch (Exception e) { status = "Der gespeicherte Chatverlauf konnte nicht geladen werden."; }
 }
 public static synchronized List<Message> messages() { return new ArrayList<>(MESSAGES); }
 public static boolean isLoading() { return loading; }
 public static String status() { return status; }
 public static synchronized void newChat() { MESSAGES.clear(); persist(); status = "Neuer Chat gestartet."; }
 public static synchronized void clearHistory() { MESSAGES.clear(); persist(); status = "Chatverlauf gelöscht."; }

 public static void send(String prompt) {
  String question = prompt == null ? "" : prompt.trim();
  if (question.isEmpty() || loading) return;
  if (!AssistantConfig.get().enabled) { status = "Die KI ist in den Einstellungen deaktiviert."; return; }
  String apiKey = AssistantConfig.apiKey();
  if (apiKey.isBlank()) { status = "API-Schlüssel fehlt. Bitte unter Einstellungen eintragen."; return; }
  synchronized (ChatService.class) { MESSAGES.add(new Message("user", question)); persist(); }
  loading = true; status = "Die KI denkt nach …";
  try {
   JsonObject payload = new JsonObject(); payload.addProperty("model", AssistantConfig.get().model);
   JsonArray requestMessages = new JsonArray();
   JsonObject system = new JsonObject(); system.addProperty("role", "system"); system.addProperty("content", systemPrompt()); requestMessages.add(system);
   List<Message> context = messages(); int first = Math.max(0, context.size() - 24);
   for (int i = first; i < context.size(); i++) {
    Message m = context.get(i); JsonObject item = new JsonObject(); item.addProperty("role", m.role); item.addProperty("content", m.content); requestMessages.add(item);
   }
   payload.add("messages", requestMessages);
   HttpRequest request = HttpRequest.newBuilder().uri(URI.create(AssistantConfig.get().endpoint.trim()))
    .timeout(Duration.ofSeconds(90)).header("Authorization", "Bearer " + apiKey).header("Content-Type", "application/json")
    .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(payload), StandardCharsets.UTF_8)).build();
   HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)).whenComplete((response, failure) -> {
    if (failure != null) { finishWithError("Keine Verbindung zum KI-Anbieter. Prüfe Endpoint und Internetverbindung."); return; }
    if (response.statusCode() < 200 || response.statusCode() >= 300) {
     finishWithError("Der KI-Anbieter antwortete mit HTTP " + response.statusCode() + ". Prüfe Modell, Endpoint und API-Zugang."); return;
    }
    try {
     JsonObject root = JsonParser.parseString(response.body()).getAsJsonObject();
     String answer = root.getAsJsonArray("choices").get(0).getAsJsonObject().getAsJsonObject("message").get("content").getAsString();
     finishWithAnswer(answer);
    } catch (Exception e) { finishWithError("Die Antwort des KI-Anbieters hatte ein unerwartetes Format."); }
   });
  } catch (Exception e) { finishWithError("Die Anfrage konnte nicht vorbereitet werden. Prüfe den API-Endpoint."); }
 }

 private static String systemPrompt() {
  AssistantConfig.Data c = AssistantConfig.get();
  return """
   Du bist der Minecraft AI Assistant für Minecraft Java und Hugo SMP.
   Antworte freundlich, verständlich und in der Sprache: %s.
   Antwortstil: %s.
   Bei allgemeinem Minecraft-Wissen hilfst du mit Spielmechaniken, Rezepten, Befehlen,
   Biomen, Strukturen, Mobs, Verzauberungen, Redstone und Farmen.
   Bei Fragen über Hugo SMP darfst du nur die unten bereitgestellten Wissenseinträge als bestätigte Server-Fakten verwenden.
   Wenn eine Hugo-SMP-Information nicht in diesen Einträgen steht oder unsicher ist, sage klar, dass du es nicht weißt.
   Erfinde niemals Spielernamen, Regeln, Ereignisse, Gegenstände oder Serverfunktionen.
   Trenne allgemeines Minecraft-Wissen deutlich von Hugo-SMP-spezifischen Aussagen.
   Hugo-SMP-Wissensdatenbank:
   %s
   """.formatted(c.language, c.answerStyle, HugoKnowledgeBase.loadContext());
 }

 private static void finishWithAnswer(String answer) {
  String clean = answer == null || answer.isBlank() ? "Ich habe eine leere Antwort erhalten." : answer.trim();
  Minecraft.getInstance().execute(() -> {
   synchronized (ChatService.class) { MESSAGES.add(new Message("assistant", clean)); persist(); }
   loading = false; status = "Antwort erhalten.";
   if (AssistantConfig.get().speechOutput) SpeechService.speak(clean);
  });
 }
 private static void finishWithError(String message) { Minecraft.getInstance().execute(() -> { loading = false; status = message; }); }
 private static synchronized void persist() {
  if (!AssistantConfig.get().saveHistory) return;
  try { Files.createDirectories(HISTORY_FILE.getParent()); Files.writeString(HISTORY_FILE, GSON.toJson(MESSAGES), StandardCharsets.UTF_8); }
  catch (IOException e) { status = "Chatverlauf konnte nicht gespeichert werden."; }
 }
 public static final class Message {
  public String role, content; public long createdAt;
  public Message() {}
  public Message(String role, String content) { this.role = role; this.content = content; this.createdAt = System.currentTimeMillis(); }
 }
}
