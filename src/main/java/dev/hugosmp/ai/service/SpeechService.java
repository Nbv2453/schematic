package dev.hugosmp.ai.service;
import com.google.gson.*;
import dev.hugosmp.ai.config.AssistantConfig;
import javax.sound.sampled.*;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

public final class SpeechService {
 private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();
 private static final Gson GSON = new Gson();
 private SpeechService() {}
 public static void speak(String text) {
  if (!AssistantConfig.get().speechOutput || AssistantConfig.apiKey().isBlank()) return;
  CompletableFuture.runAsync(() -> {
   try {
    JsonObject payload = new JsonObject();
    payload.addProperty("model", AssistantConfig.get().textToSpeechModel);
    payload.addProperty("voice", "alloy"); payload.addProperty("input", text); payload.addProperty("response_format", "wav");
    HttpRequest req = HttpRequest.newBuilder().uri(URI.create(AssistantConfig.get().textToSpeechEndpoint.trim()))
     .timeout(Duration.ofSeconds(90)).header("Authorization", "Bearer " + AssistantConfig.apiKey())
     .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(payload), StandardCharsets.UTF_8)).build();
    HttpResponse<byte[]> res = HTTP.send(req, HttpResponse.BodyHandlers.ofByteArray());
    if (res.statusCode() < 200 || res.statusCode() >= 300) return;
    try (AudioInputStream stream = AudioSystem.getAudioInputStream(new ByteArrayInputStream(res.body()))) {
     Clip clip = AudioSystem.getClip(); clip.open(stream); clip.start();
    }
   } catch (Exception ignored) { /* Text chat remains available if audio playback is unsupported. */ }
  });
 }
}
