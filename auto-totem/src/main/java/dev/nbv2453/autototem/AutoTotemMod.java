package dev.nbv2453.autototem;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;

public final class AutoTotemMod implements ClientModInitializer {
    private static boolean menuKeyWasDown;
    private static boolean doubleHandKeyWasDown;
    private static boolean lastOffhandWasTotem;
    private static int refillCountdown = -1;
    private static int doubleHandCountdown = -1;

    @Override
    public void onInitializeClient() {
        AutoTotemConfig.load();
        ClientTickEvents.END_CLIENT_TICK.register(AutoTotemMod::tick);
    }

    private static void tick(Minecraft client) {
        Player player = client.player;
        if (player == null || client.getWindow() == null) {
            menuKeyWasDown = false;
            doubleHandKeyWasDown = false;
            lastOffhandWasTotem = false;
            refillCountdown = -1;
            doubleHandCountdown = -1;
            return;
        }

        long window = client.getWindow().handle();
        boolean menuDown = GLFW.glfwGetKey(window, AutoTotemConfig.menuKey) == GLFW.GLFW_PRESS;
        boolean doubleHandDown = GLFW.glfwGetKey(window, AutoTotemConfig.doubleHandKey) == GLFW.GLFW_PRESS;

        if (menuDown && !menuKeyWasDown && client.screen == null) {
            client.setScreen(new AutoTotemScreen());
        }
        if (doubleHandDown && !doubleHandKeyWasDown && client.screen == null) {
            switchToNextHotbarTotem(player);
        }

        menuKeyWasDown = menuDown;
        doubleHandKeyWasDown = doubleHandDown;

        boolean offhandHasTotem = player.getOffhandItem().is(Items.TOTEM_OF_UNDYING);
        if (lastOffhandWasTotem && !offhandHasTotem) {
            int delayTicks = (AutoTotemConfig.delayMs + 49) / 50;
            if (AutoTotemConfig.autoRefill) {
                refillCountdown = delayTicks;
            }
            if (AutoTotemConfig.autoDoubleHand) {
                doubleHandCountdown = delayTicks;
            }
        }
        lastOffhandWasTotem = offhandHasTotem;

        if (refillCountdown >= 0) {
            if (refillCountdown > 0) {
                refillCountdown--;
            }
            if (refillCountdown == 0) {
                tryRefill(client, player);
            }
        }

        if (doubleHandCountdown >= 0) {
            if (doubleHandCountdown > 0) {
                doubleHandCountdown--;
            }
            if (doubleHandCountdown == 0) {
                switchToNextHotbarTotem(player);
                doubleHandCountdown = -1;
            }
        }
    }

    private static void tryRefill(Minecraft client, Player player) {
        if (!AutoTotemConfig.autoRefill || !player.getOffhandItem().isEmpty()) {
            refillCountdown = -1;
            return;
        }

        // Inventory slot IDs are stable only while the player's own inventory menu is active.
        if (client.gameMode == null || player.containerMenu != player.inventoryMenu) {
            return;
        }

        int inventoryIndex = findTotemInInventory(player);
        if (inventoryIndex < 0) {
            // Keep checking; the player may pick up another totem after the pop.
            return;
        }

        int menuSlot = inventoryIndex < 9 ? 36 + inventoryIndex : inventoryIndex;
        client.gameMode.handleInventoryMouseClick(
                player.inventoryMenu.containerId,
                menuSlot,
                40,
                ClickType.SWAP,
                player
        );
        refillCountdown = -1;
    }

    private static int findTotemInInventory(Player player) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < 36; slot++) {
            if (inventory.getItem(slot).is(Items.TOTEM_OF_UNDYING)) {
                return slot;
            }
        }
        return -1;
    }

    private static void switchToNextHotbarTotem(Player player) {
        Inventory inventory = player.getInventory();
        int current = inventory.getSelectedSlot();

        for (int step = 1; step <= 8; step++) {
            int candidate = (current + step) % 9;
            if (inventory.getItem(candidate).is(Items.TOTEM_OF_UNDYING)) {
                inventory.setSelectedSlot(candidate);
                return;
            }
        }
    }
}
