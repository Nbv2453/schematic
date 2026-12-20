# Auto Totem — Fabric 1.21.11

Client-side Fabric mod with two features:

- **Auto Refill:** after an offhand Totem of Undying is consumed, the mod swaps another totem from the inventory into the offhand.
- **Auto Double Hand:** after the pop/refill, selects the next hotbar slot containing a totem. The configured Double-Hand key can also switch to the next hotbar totem manually.

## Requirements

- Minecraft Java Edition **1.21.11**
- Fabric Loader **0.18.4** or newer
- Fabric API **0.141.7+1.21.11**
- Java 21

## Controls

- **Right Shift:** open the settings menu (rebindable).
- **G:** switch to the next hotbar totem (rebindable).
- The settings menu lets you turn both features on/off and set the refill delay from **0 to 1000 ms** in 50 ms steps.

Settings are stored in `config/auto-totem.json`.

## Build

From the repository root:

```bash
./gradlew -p auto-totem build
```

The mod jar is created in `auto-totem/build/libs/`.

## Install

1. Install Fabric Loader for Minecraft 1.21.11.
2. Install the matching Fabric API.
3. Put `auto-totem-1.0.0.jar` into the Minecraft `mods` folder.
4. Start the Fabric 1.21.11 profile and press **Right Shift** to open the settings.

Use automation only on worlds and servers where client-side inventory automation is permitted.
