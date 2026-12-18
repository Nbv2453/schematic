# Hugo SMP Auto Order

Client-side Fabric helper for Minecraft 1.21.11. It watches the player's main inventory and only begins the /order flow when all 36 main-inventory slots are occupied and at least one stack of the configured item is present.

## Features

- German settings screen, opened with O.
- K starts or stops the automation.
- Configurable item ID (default: sweet_berries).
- Minimum order price per item.
- Selects the highest readable matching order that meets the minimum price.
- Finds HugoSMP menu buttons by visible title/lore rather than assuming fixed slots.
- Default confirmation is OFF. You can inspect the delivery menu and confirm it yourself, or explicitly enable auto-confirm.
- Config is stored at config/hugo_auto_order.json.

## Build

The parent repository contains the Gradle wrapper. From the repository root, run:

    ./gradlew -p hugosmp-auto-order build

On Windows:

    .\gradlew.bat -p hugosmp-auto-order build

The runtime JAR is written to `hugosmp-auto-order/build/libs/hugo-auto-order-1.0.0.jar`. **Use this file in the Minecraft `mods` folder. Do not install `hugo-auto-order-1.0.0-sources.jar`; it contains source code, not the compiled entrypoint class.**

Requires Java 21, Fabric Loader, and Fabric API. The project targets Fabric + Minecraft 1.21.11 and uses Yarn mappings for 1.21.11.

## Use

1. Install the built JAR and Fabric API in your Minecraft mods folder.
2. Check that client-side automation is allowed by the HugoSMP server rules.
3. Press O to set an item such as sweet_berries and a minimum price.
4. Fill all 36 main-inventory slots and keep at least one stack of the selected item in the inventory.
5. Press K to start. The mod waits until the inventory is full, opens /order for the selected item, filters matching offers, and chooses the best price it can read.
6. With default settings, the mod pauses at the final confirmation screen so you can review it. Enable Auto-Bestätigung only when you intentionally want the last click automated.

## Important limits

- HugoSMP can change its menu labels or price lore at any time. If the menu text or price format changes, the mod deliberately stops rather than guessing a slot.
- The minimum-price parser reads lines containing terms such as Preis, Price, Coin, Geld, euro or dollar signs.
- This is not an anti-cheat bypass. Do not use it where server rules prohibit macros or automation.
