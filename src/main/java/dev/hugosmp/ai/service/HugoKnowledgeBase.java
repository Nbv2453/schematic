package dev.hugosmp.ai.service;
import com.google.gson.*;
import net.fabricmc.loader.api.FabricLoader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class HugoKnowledgeBase {
 private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("hugo-smp-knowledge.json");
 private HugoKnowledgeBase() {}
 public static void ensureFile() {
  if (Files.exists(FILE)) return;
  String starter = """
   {
     "description": "Eigene, bestätigte Informationen über Hugo SMP eintragen.",
     "entries": [
       {
         "title": "Beispiel-Eintrag",
         "tags": ["beispiel"],
         "content": "Ersetze diesen Text durch eine bestätigte Information über Hugo SMP."
       }
     ]
   }
   """;
  try { Files.createDirectories(FILE.getParent()); Files.writeString(FILE, starter, StandardCharsets.UTF_8); }
  catch (IOException e) { System.err.println("[Minecraft AI Assistant] Hugo-SMP-Wissensdatei konnte nicht angelegt werden."); }
 }
 public static String loadContext() {
  ensureFile();
  try {
   JsonElement rootElement = JsonParser.parseString(Files.readString(FILE, StandardCharsets.UTF_8));
   if (!rootElement.isJsonObject()) return "Keine gültigen Hugo-SMP-Wissenseinträge geladen.";
   JsonArray entries = rootElement.getAsJsonObject().getAsJsonArray("entries");
   if (entries == null || entries.isEmpty()) return "Die Hugo-SMP-Wissensdatenbank enthält derzeit keine Einträge.";
   StringBuilder result = new StringBuilder();
   for (JsonElement element : entries) {
    if (!element.isJsonObject()) continue;
    JsonObject entry = element.getAsJsonObject();
    String title = value(entry, "title"), content = value(entry, "content");
    if (content.isBlank()) continue;
    result.append("\n- ").append(title.isBlank() ? "Eintrag" : title).append(": ").append(content);
    JsonArray tags = entry.getAsJsonArray("tags");
    if (tags != null && !tags.isEmpty()) {
     result.append(" [Tags: ");
     for (int i = 0; i < tags.size(); i++) { if (i > 0) result.append(", "); result.append(tags.get(i).getAsString()); }
     result.append("]");
    }
   }
   return result.length() == 0 ? "Die Hugo-SMP-Wissensdatenbank enthält derzeit keine Einträge." : result.toString();
  } catch (Exception e) {
   return "Die Hugo-SMP-Wissensdatei konnte nicht gelesen werden. Erfinde keine Server-Fakten; teile mit, dass die Information gerade nicht verfügbar ist.";
  }
 }
 private static String value(JsonObject o, String k) {
  JsonElement e = o.get(k); return e == null || e.isJsonNull() ? "" : e.getAsString();
 }
}
