package dev.hugosmp.ai.service;
import com.google.gson.*;
import dev.hugosmp.ai.config.AssistantConfig;
import javax.sound.sampled.*;
import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

public final class VoiceCapture {
 private static final AudioFormat FORMAT = new AudioFormat(16000.0f, 16, 1, true, false);
 private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();
 private static volatile boolean recording; private static volatile TargetDataLine line;
 private static ByteArrayOutputStream captured; private static Thread captureThread;
 private VoiceCapture() {}
 public static synchronized boolean isRecording() { return recording; }
 public static synchronized void start() throws LineUnavailableException {
  if (recording) return;
  line = (TargetDataLine) AudioSystem.getLine(new DataLine.Info(TargetDataLine.class, FORMAT));
  line.open(FORMAT); line.start(); captured = new ByteArrayOutputStream(); recording = true;
  TargetDataLine active = line;
  captureThread = new Thread(() -> {
   byte[] buffer = new byte[4096];
   try { while (recording) { int n = active.read(buffer, 0, buffer.length); if (n > 0) synchronized (VoiceCapture.class) { if (captured != null) captured.write(buffer, 0, n); } } }
   catch (Exception ignored) { /* Closing the line ends capture. */ }
  }, "Minecraft-AI-Microphone");
  captureThread.setDaemon(true); captureThread.start();
 }
 public static synchronized void stopAndTranscribe(Consumer<String> callback) {
  if (!recording) { callback.accept(""); return; }
  recording = false; TargetDataLine active = line; Thread worker = captureThread;
  if (active != null) { active.stop(); active.close(); } line = null;
  CompletableFuture.runAsync(() -> {
   try {
    if (worker != null) worker.join(1500);
    byte[] audio;
    synchronized (VoiceCapture.class) { audio = captured == null ? new byte[0] : captured.toByteArray(); captured = null; captureThread = null; }
    if (audio.length < 2048) { callback.accept(""); return; }
    Path wav = Files.createTempFile("minecraft-ai-assistant-", ".wav");
    try {
     try (AudioInputStream input = new AudioInputStream(new ByteArrayInputStream(audio), FORMAT, audio.length / FORMAT.getFrameSize())) {
      AudioSystem.write(input, AudioFileFormat.Type.WAVE, wav.toFile());
     }
     callback.accept(transcribe(wav));
    } finally { Files.deleteIfExists(wav); }
   } catch (Exception e) { callback.accept(""); }
  });
 }
 private static String transcribe(Path wav) throws Exception {
  String key = AssistantConfig.apiKey(); if (key.isBlank()) throw new IOException("Missing API key");
  String boundary = "----MinecraftAIAssistant" + UUID.randomUUID(); ByteArrayOutputStream body = new ByteArrayOutputStream();
  writePart(body, boundary, "model", AssistantConfig.get().speechToTextModel);
  body.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"recording.wav\"\r\nContent-Type: audio/wav\r\n\r\n").getBytes(StandardCharsets.UTF_8));
  Files.copy(wav, body); body.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
  HttpRequest req = HttpRequest.newBuilder().uri(URI.create(AssistantConfig.get().speechToTextEndpoint.trim()))
   .timeout(Duration.ofSeconds(90)).header("Authorization", "Bearer " + key).header("Content-Type", "multipart/form-data; boundary=" + boundary)
   .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray())).build();
  HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
  if (res.statusCode() < 200 || res.statusCode() >= 300) throw new IOException("Transcription failed");
  JsonObject json = JsonParser.parseString(res.body()).getAsJsonObject();
  return json.has("text") ? json.get("text").getAsString().trim() : "";
 }
 private static void writePart(ByteArrayOutputStream body, String boundary, String name, String value) throws IOException {
  body.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + name + "\"\r\n\r\n" + value + "\r\n").getBytes(StandardCharsets.UTF_8));
 }
}
