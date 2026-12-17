# Hugo SMP AI Assistant (Fabric · Minecraft 1.21.11)

Clientseitige Fabric-Mod mit eigenem KI-Menü, Chat, Inventar-Schnellzugriff, editierbarer Hugo-SMP-Wissensdatei, Themes und ausdrücklich gestarteter Spracheingabe.

## Zielplattform
- Minecraft Java Edition **1.21.11**
- Fabric Loader **0.18.1**
- Fabric API **0.141.7+1.21.11**
- Java **21**
- Fabric Loom **1.14.10**, offizielle Mojang-Mappings

## Build
Installiere JDK 21, klone das Repository, wechsle in den Branch `minecraft-ai-assistant-1.21.11` und führe `./gradlew build` aus (Windows: `gradlew.bat build`). Die Mod liegt danach in `build/libs/minecraft-ai-assistant-0.1.0.jar`; die Datei mit dem Suffix `-sources` ist nur der Quellcode.

## Installation
Installiere Fabric für Minecraft 1.21.11 und die passende Fabric API. Kopiere anschließend die Mod-JAR nach:
- Windows: `%appdata%\.minecraft\mods`
- macOS: `~/Library/Application Support/minecraft/mods`
- Linux: `~/.minecraft/mods`

Starte danach das Fabric-Profil für Minecraft 1.21.11.

## KI-Anbieter
Die Mod verwendet eine konfigurierbare OpenAI-kompatible Chat-Completions-Schnittstelle. Standardwerte: `https://api.openai.com/v1/chat/completions`, Modell `gpt-4o-mini`. Öffne mit **Rechts-Umschalt** das Assistentenmenü und wähle **Einstellungen**. Endpoint und Modell lassen sich dort ändern. Der API-Schlüssel wird lokal in `config/minecraft-ai-assistant-key.txt` gespeichert und nicht in Logs ausgegeben. Auf POSIX-Systemen setzt die Mod die Dateirechte auf Besitzer-Lesen/Schreiben. Alternativ hat `MINECRAFT_AI_API_KEY` Vorrang. Teile deinen API-Schlüssel niemals mit anderen.

Die KI-Anfragen gehen direkt von deinem Minecraft-Client an den konfigurierten Anbieter. Netzwerkverbindung und gültiger API-Schlüssel sind erforderlich.

## Hugo-SMP-Wissensdatenbank
Beim ersten Start wird `config/hugo-smp-knowledge.json` angelegt. Ergänze eigene, bestätigte Serverinformationen:
```json
{
  "entries": [
    {
      "title": "Serverregel Beispiel",
      "tags": ["regeln", "spawn"],
      "content": "Hier deine bestätigte Hugo-SMP-Information eintragen."
    }
  ]
}
```
Nach Änderungen Minecraft neu starten. Die KI erhält diese Daten als Server-Kontext und soll nicht dokumentierte Details ausdrücklich als unbekannt kennzeichnen. Die Beispieldatei enthält absichtlich keine erfundenen Hugo-SMP-Fakten.

## Inventar-Button (Fabric Screen API)
Der Schnellzugriff wird über `ScreenEvents.AFTER_INIT` und `Screens.getButtons(screen)` an das Spielerinventar angehängt. Es wird kein Mixin benötigt, um Widgets in das Inventar einzufügen.

## Bedienung
- **Rechts-Umschalt**: Assistentenmenü öffnen.
- **Inventar-Symbol links neben dem Inventar**: Chat über dem Inventar öffnen.
- **Chat**: Nachrichten senden, neuen Chat starten und Verlauf löschen.
- **Design**: Themes wählen, Akzentfarbe anpassen, Animationen und kompaktes Layout umschalten.
- **Einstellungen**: API-Endpunkt, Modell, Sprache, Mikrofon und Sprachausgabe konfigurieren.
- **Inventar**: Schnellzugriff aktivieren oder deaktivieren.

## Sprache
Die Mikrofonaufnahme startet ausschließlich nach Klick auf **Mikrofon**. Erneutes Klicken beendet die Aufnahme und überträgt sie an den Speech-to-Text-Endpoint `https://api.openai.com/v1/audio/transcriptions` (Modell `whisper-1`). Optional liest die Mod Antworten über `https://api.openai.com/v1/audio/speech` mit `gpt-4o-mini-tts` als WAV vor.

## Datenschutz
Mikrofonaufnahme nur nach ausdrücklichem Start. API-Schlüssel werden nicht in Logs geschrieben. Der Schlüssel liegt lokal in einer Datei; Umgebungsvariablen sind für strengere Secret-Verwaltung vorzuziehen. Chatverlauf lässt sich deaktivieren und löschen. Chat- und Sprachanfragen werden an den jeweils konfigurierten Anbieter übertragen.

Die Mod verwendet echte asynchrone HTTP-KI-Anfragen, keine simulierten Antworten. Ohne API-Schlüssel bleibt die UI nutzbar, aber es können keine Antworten vom KI-Anbieter abgerufen werden.
