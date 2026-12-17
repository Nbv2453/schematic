package dev.hugosmp.ai.service;

import com.google.gson.*;
import dev.hugosmp.ai.config.AssistantConfig;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class ChatService {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .build();
    private static final Path HISTORY_FILE = FabricLoader.getInstance().getConfigDir()
            .resolve("minecraft-ai-assistant").resolve("chat-history.json");
    private static final List<Message> MESSAGES = new ArrayList<>();

    private static volatile boolean loading;
    private static volatile String status = "Bereit.";
    private static long requestSequence;

    private ChatService() {}

    public static synchronized void load() {
        if (!AssistantConfig.get().saveHistory || !Files.exists(HISTORY_FILE)) return;
        try {
            Message[] stored = GSON.fromJson(Files.readString(HISTORY_FILE), Message[].class);
            MESSAGES.clear();
            if (stored != null) Collections.addAll(MESSAGES, stored);
        } catch (Exception exception) {
            status = "Der gespeicherte Chatverlauf konnte nicht geladen werden.";
        }
    }

    public static synchronized List<Message> messages() {
        return new ArrayList<>(MESSAGES);
    }

    public static boolean isLoading() {
        return loading;
    }

    public static String status() {
        return status;
    }

    public static synchronized void newChat() {
        requestSequence++;
        loading = false;
        MESSAGES.clear();
        persist();
        status = "Neuer Chat gestartet.";
    }

    public static synchronized void clearHistory() {
        requestSequence++;
        loading = false;
        MESSAGES.clear();
        persist();
        status = "Chatverlauf gelöscht.";
    }

    /**
     * Adds the player's question to the visible transcript immediately.
     * Returns false only when the text is empty or another request is active.
     */
    public static boolean send(String prompt) {
        String question = prompt == null ? "" : prompt.trim();
        if (question.isEmpty()) return false;

        final String apiKey;
        final long requestId;
        final List<Message> context;

        synchronized (ChatService.class) {
            if (loading) return false;

            MESSAGES.add(new Message("user", question));
            persist();

            if (!AssistantConfig.get().enabled) {
                addErrorLocked("Die KI ist deaktiviert. Aktiviere sie in den Einstellungen.");
                status = "KI ist deaktiviert.";
                return true;
            }

            apiKey = AssistantConfig.apiKey();
            if (apiKey.isBlank()) {
                addErrorLocked("API-Schlüssel fehlt. Öffne Einstellungen und trage einen gültigen API-Key ein. Deine Frage bleibt im Chatverlauf.");
                status = "API-Schlüssel fehlt.";
                return true;
            }

            requestId = ++requestSequence;
            loading = true;
            status = "Die KI denkt nach …";

            List<Message> filtered = new ArrayList<>();
            for (Message message : MESSAGES) {
                if ("user".equals(message.role) || "assistant".equals(message.role)) {
                    filtered.add(message);
                }
            }
            int first = Math.max(0, filtered.size() - 24);
            context = new ArrayList<>(filtered.subList(first, filtered.size()));
        }

        try {
            AssistantConfig.Data config = AssistantConfig.get();
            URI endpoint = URI.create(config.endpoint.trim());
            if (!("http".equalsIgnoreCase(endpoint.getScheme())
                    || "https".equalsIgnoreCase(endpoint.getScheme()))
                    || endpoint.getHost() == null) {
                finishWithError(requestId, "Der API-Endpoint ist ungültig. Bitte eine vollständige http://- oder https://-Adresse eintragen.");
                return true;
            }

            JsonObject payload = new JsonObject();
            payload.addProperty("model", config.model);

            JsonArray requestMessages = new JsonArray();
            JsonObject system = new JsonObject();
            system.addProperty("role", "system");
            system.addProperty("content", systemPrompt());
            requestMessages.add(system);

            for (Message message : context) {
                JsonObject item = new JsonObject();
                item.addProperty("role", message.role);
                item.addProperty("content", message.content);
                requestMessages.add(item);
            }
            payload.add("messages", requestMessages);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(endpoint)
                    .timeout(Duration.ofSeconds(90))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(
                            GSON.toJson(payload), StandardCharsets.UTF_8))
                    .build();

            HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                    .whenComplete((response, failure) -> {
                        if (failure != null) {
                            finishWithError(requestId,
                                    "Keine Verbindung zum KI-Anbieter. Prüfe Internetverbindung und API-Endpoint.");
                            return;
                        }

                        if (response.statusCode() < 200 || response.statusCode() >= 300) {
                            String detail = providerError(response.body());
                            String message = "KI-Anbieter meldet HTTP " + response.statusCode()
                                    + (detail.isBlank() ? ". Prüfe API-Key, Modell und Endpoint." : ": " + detail);
                            finishWithError(requestId, message);
                            return;
                        }

                        try {
                            String answer = parseAssistantResponse(response.body());
                            finishWithAnswer(requestId, answer);
                        } catch (Exception exception) {
                            finishWithError(requestId,
                                    "Die API hat geantwortet, aber das Antwortformat wird nicht unterstützt. Nutze einen OpenAI-kompatiblen Chat-Completions-Endpoint.");
                        }
                    });
        } catch (Exception exception) {
            finishWithError(requestId,
                    "Die Anfrage konnte nicht vorbereitet werden. Prüfe API-Endpoint und Modellnamen.");
        }
        return true;
    }

    private static String systemPrompt() {
        AssistantConfig.Data config = AssistantConfig.get();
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
                """.formatted(config.language, config.answerStyle, HugoKnowledgeBase.loadContext());
    }

    private static String parseAssistantResponse(String body) {
        JsonObject root = JsonParser.parseString(body).getAsJsonObject();
        JsonArray choices = root.getAsJsonArray("choices");
        if (choices == null || choices.isEmpty()) {
            throw new IllegalStateException("Missing choices");
        }

        JsonObject message = choices.get(0).getAsJsonObject().getAsJsonObject("message");
        if (message == null) throw new IllegalStateException("Missing message");

        JsonElement content = message.get("content");
        if (content == null || content.isJsonNull()) throw new IllegalStateException("Missing content");

        if (content.isJsonPrimitive()) {
            return content.getAsString().trim();
        }

        if (content.isJsonArray()) {
            StringBuilder combined = new StringBuilder();
            for (JsonElement part : content.getAsJsonArray()) {
                if (!part.isJsonObject()) continue;
                JsonObject object = part.getAsJsonObject();
                JsonElement text = object.get("text");
                if (text != null && text.isJsonPrimitive()) {
                    if (!combined.isEmpty()) combined.append('\n');
                    combined.append(text.getAsString());
                }
            }
            if (!combined.isEmpty()) return combined.toString().trim();
        }

        throw new IllegalStateException("Unsupported response content");
    }

    private static String providerError(String body) {
        try {
            JsonObject root = JsonParser.parseString(body).getAsJsonObject();
            JsonElement error = root.get("error");
            if (error == null || error.isJsonNull()) return "";
            String detail;
            if (error.isJsonObject()) {
                JsonElement message = error.getAsJsonObject().get("message");
                detail = message == null || message.isJsonNull() ? "" : message.getAsString();
            } else {
                detail = error.getAsString();
            }
            detail = detail.replaceAll("[\\r\\n\\t]+", " ").trim();
            return detail.length() > 220 ? detail.substring(0, 217) + "..." : detail;
        } catch (Exception ignored) {
            return "";
        }
    }

    private static void finishWithAnswer(long requestId, String answer) {
        String clean = answer == null || answer.isBlank()
                ? "Ich habe eine leere Antwort erhalten."
                : answer.trim();

        Minecraft.getInstance().execute(() -> {
            boolean readAloud;
            synchronized (ChatService.class) {
                if (requestId != requestSequence) return;
                MESSAGES.add(new Message("assistant", clean));
                persist();
                loading = false;
                status = "Antwort erhalten.";
                readAloud = AssistantConfig.get().speechOutput;
            }
            if (readAloud) SpeechService.speak(clean);
        });
    }

    private static void finishWithError(long requestId, String message) {
        Minecraft.getInstance().execute(() -> {
            synchronized (ChatService.class) {
                if (requestId != requestSequence) return;
                addErrorLocked(message);
                persist();
                loading = false;
                status = message;
            }
        });
    }

    private static void addErrorLocked(String message) {
        MESSAGES.add(new Message("error", message));
        persist();
    }

    private static synchronized void persist() {
        if (!AssistantConfig.get().saveHistory) return;
        try {
            Files.createDirectories(HISTORY_FILE.getParent());
            Files.writeString(HISTORY_FILE, GSON.toJson(MESSAGES), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            status = "Chatverlauf konnte nicht gespeichert werden.";
        }
    }

    public static final class Message {
        public String role;
        public String content;
        public long createdAt;

        public Message() {}

        public Message(String role, String content) {
            this.role = role;
            this.content = content;
            this.createdAt = System.currentTimeMillis();
        }
    }
}
