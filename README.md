# Auto Schematic Builder (Fabric, Minecraft 1.21.11)

Client-side mod that builds Litematica (`.litematic`) and Sponge (`.schem` v2/v3) schematics with normal
block placement (right-click on a neighbouring block via the game's own interaction code, no custom packets).

## Build
Requires JDK 21 and internet access for Gradle (Loom downloads Minecraft + mappings).

    ./gradlew build        # jar in build/libs/

Versions (gradle.properties): MC 1.21.11, Fabric Loader 0.18.1, Fabric API 0.141.3+1.21.11, Loom 1.14,
official Mojang mappings (1.21.11 is the last obfuscated version; Yarn is discontinued).

## Use
1. Put schematics into `<game dir>/schematics/` (the Litematica folder, subfolders are scanned).
2. Press **B** (rebindable) to open the menu.
3. Schematic Manager: click a file (preview loads), double-click or "Select".
4. Builder Settings: set origin ("Use my position"), rotation, mirror, speed, safety.
5. Dashboard: **Start** / Pause / Stop. Extra keys: pause/resume and stop (unbound by default).

The schematic's minimum corner is placed at the configured origin (after mirror + rotation).

## Layout
| Class | Job |
|---|---|
| `AutoSchematicBuilderMod` | entrypoint, key bindings, tick hook |
| `config.BuilderConfig` | all settings, persisted to `config/autoschematicbuilder.json` |
| `schematic.SchematicParser` | real litematic / sponge parsing |
| `schematic.SchematicManager` | file discovery, async loading, cache |
| `schematic.SchematicTransform` | rotation / mirroring |
| `build.BuildPlan` | transformed, ordered task list |
| `build.AutoBuilder` | build state machine (start/pause/resume/stop) |
| `build.BlockPlacementManager` | vanilla placement prediction + right-click |
| `build.ProgressTracker` | counters, rate, ETA |
| `gui.*` | custom dark UI (GuiManager, Dashboard, SchematicManager, Builder/General settings, PreviewRenderer) |

## Server use
Many servers forbid automated building. Use it in singleplayer or where the rules allow it.
