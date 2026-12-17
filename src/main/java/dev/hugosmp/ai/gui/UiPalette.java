package dev.hugosmp.ai.gui;
import dev.hugosmp.ai.config.AssistantConfig;
public final class UiPalette {
 private UiPalette() {}
 public static int background() { return switch (AssistantConfig.get().theme) {
  case "Purple Neon" -> 0xF8171024; case "Blue Ocean" -> 0xF8101B2A;
  case "Minimal" -> 0xF81D2228; case "Dark Mode" -> 0xF814171B; default -> 0xF8111B18;
 }; }
 public static int panel() { return switch (AssistantConfig.get().theme) {
  case "Purple Neon" -> 0xF8261D38; case "Blue Ocean" -> 0xF81B2B3D;
  case "Minimal" -> 0xF82A3038; case "Dark Mode" -> 0xF822262C; default -> 0xF81E2B25;
 }; }
 public static int accent() { try { return 0xFF000000 | Integer.parseInt(AssistantConfig.get().accentColor.replace("#", ""), 16); } catch (Exception e) { return 0xFF55D68B; } }
 public static int text() { return 0xFFF2F5F3; }
 public static int muted() { return 0xFFAFBBB5; }
 public static int userBubble() { return 0xFF254D3C; }
 public static int assistantBubble() { return 0xFF27332D; }
}
