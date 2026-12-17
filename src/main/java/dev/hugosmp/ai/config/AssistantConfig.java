package dev.hugosmp.ai.config;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.Set;

public final class AssistantConfig {
 private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
 private static final Path CONFIG_FILE = FabricLoader.getInstance().getConfigDir().resolve("minecraft-ai-assistant.json");
 private static final Path KEY_FILE = FabricLoader.getInstance().getConfigDir().resolve("minecraft-ai-assistant-key.txt");
 private static Data data = new Data();
 private AssistantConfig() {}
 public static synchronized void load() {
  try {
   if (Files.exists(CONFIG_FILE)) { Data loaded = GSON.fromJson(Files.readString(CONFIG_FILE), Data.class); if (loaded != null) data = loaded; }
   else save();
  } catch (Exception e) { System.err.println("[Minecraft AI Assistant] Config konnte nicht gelesen werden; Standardwerte werden verwendet."); data = new Data(); }
 }
 public static synchronized void save() {
  try { Files.createDirectories(CONFIG_FILE.getParent()); Files.writeString(CONFIG_FILE, GSON.toJson(data), StandardCharsets.UTF_8); }
  catch (IOException e) { System.err.println("[Minecraft AI Assistant] Einstellungen konnten nicht gespeichert werden."); }
 }
 public static synchronized Data get() { return data; }
 public static String apiKey() {
  String env = System.getenv("MINECRAFT_AI_API_KEY");
  if (env != null && !env.isBlank()) return env.trim();
  try { return Files.exists(KEY_FILE) ? Files.readString(KEY_FILE, StandardCharsets.UTF_8).trim() : ""; }
  catch (IOException e) { return ""; }
 }
 public static synchronized boolean saveApiKey(String key) {
  if (key == null || key.isBlank()) return true;
  try {
   Files.createDirectories(KEY_FILE.getParent()); Files.writeString(KEY_FILE, key.trim(), StandardCharsets.UTF_8);
   try { Files.setPosixFilePermissions(KEY_FILE, Set.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE)); }
   catch (UnsupportedOperationException ignored) {
    KEY_FILE.toFile().setReadable(false, false); KEY_FILE.toFile().setWritable(false, false);
    KEY_FILE.toFile().setReadable(true, true); KEY_FILE.toFile().setWritable(true, true);
   }
   return true;
  } catch (IOException e) { return false; }
 }
 public static final class Data {
  public boolean enabled = true, inventoryIcon = true, microphoneEnabled = true, speechOutput = false;
  public boolean saveHistory = true, compactChat = false, animations = true;
  public String endpoint = "https://api.openai.com/v1/chat/completions", model = "gpt-4o-mini";
  public String speechToTextEndpoint = "https://api.openai.com/v1/audio/transcriptions", speechToTextModel = "whisper-1";
  public String textToSpeechEndpoint = "https://api.openai.com/v1/audio/speech", textToSpeechModel = "gpt-4o-mini-tts";
  public String language = "Deutsch", answerStyle = "Freundlich und verständlich";
  public String theme = "Minecraft Green", accentColor = "#55D68B";
  public int cornerRadius = 12;
 }
}
