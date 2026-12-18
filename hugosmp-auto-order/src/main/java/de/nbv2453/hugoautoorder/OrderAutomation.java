package de.nbv2453.hugoautoorder;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class OrderAutomation {
    private enum State {
        STOPPED, WAIT_FOR_FULL_INVENTORY, WAIT_ORDER_MENU, WAIT_DELIVERY_MENU,
        WAIT_CONFIRM_MENU, WAIT_MANUAL_CONFIRM, WAIT_RESULT
    }

    private static final Pattern NUMBER = Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s*([kKmM]?)");

    private final OrderConfig config;
    private State state = State.STOPPED;
    private boolean running;
    private int stateTicks;
    private int cooldownTicks;
    private int targetCountBeforeDelivery;
    private int lastStatusTicks;
    private Screen manualConfirmScreen;
    private ScreenHandler manualConfirmHandler;
    private String status = "Gestoppt";

    public OrderAutomation(OrderConfig config) {
        this.config = config;
    }

    public boolean isRunning() {
        return running;
    }

    public String getStatus() {
        return status;
    }

    public void toggle(MinecraftClient client) {
        if (running) {
            stop(client, "Manuell gestoppt.");
            return;
        }
        if (client.player == null || client.world == null || client.player.networkHandler == null) return;

        running = true;
        state = State.WAIT_FOR_FULL_INVENTORY;
        stateTicks = 0;
        cooldownTicks = 0;
        status = "Warte auf volles Inventar";
        tell(client, "§aAktiv. Start erst bei 36 belegten Inventarplätzen.");
    }

    public void tick(MinecraftClient client) {
        if (!running) return;
        if (client.player == null || client.world == null || client.player.networkHandler == null) {
            running = false;
            state = State.STOPPED;
            status = "Welt verlassen";
            return;
        }

        stateTicks++;
        lastStatusTicks++;
        if (lastStatusTicks >= 40) {
            lastStatusTicks = 0;
            client.player.sendMessage(Text.literal("§6[HugoOrder] §e" + status), true);
        }

        switch (state) {
            case WAIT_FOR_FULL_INVENTORY -> waitForFullInventory(client);
            case WAIT_ORDER_MENU -> handleOrderMenu(client);
            case WAIT_DELIVERY_MENU -> handleDeliveryMenu(client);
            case WAIT_CONFIRM_MENU -> handleConfirmMenu(client);
            case WAIT_MANUAL_CONFIRM -> waitForManualConfirmation(client);
            case WAIT_RESULT -> checkResult(client);
            case STOPPED -> { }
        }
    }

    private void waitForFullInventory(MinecraftClient client) {
        if (cooldownTicks > 0) {
            cooldownTicks--;
            return;
        }
        // A server menu may stay open between deliveries. Inventory fullness must
        // still be checked while a GUI is open; /order can replace that menu.
        if (!isMainInventoryFull(client)) {
            status = "Warte auf volles Inventar";
            return;
        }

        targetCountBeforeDelivery = countTargetItem(client);
        if (targetCountBeforeDelivery == 0) {
            status = "Inventar voll, aber Item fehlt: " + config.itemPath();
            return;
        }

        String itemPath = config.itemPath();
        if (!itemPath.matches("[a-z0-9_]+")) {
            stop(client, "Ungültige Item-ID in den Einstellungen.");
            return;
        }

        client.player.networkHandler.sendChatCommand("order " + itemPath);
        tell(client, "§7Öffne §f/order " + itemPath + "§7 …");
        state = State.WAIT_ORDER_MENU;
        stateTicks = 0;
        status = "Suche passende Order";
    }

    private void handleOrderMenu(MinecraftClient client) {
        if (client.currentScreen instanceof HandledScreen<?> handled && stateTicks >= 6) {
            OrderChoice choice = findBestOrder(handled.getScreenHandler());
            if (choice == null) {
                tell(client, "§cKeine lesbare passende Order über dem Mindestpreis gefunden. Nichts geliefert.");
                stop(client, "Keine lesbare passende Order über dem Mindestpreis gefunden. Es wurde nichts geliefert.");
                return;
            }

            client.interactionManager.clickSlot(
                    handled.getScreenHandler().syncId, choice.slot(), 0, SlotActionType.PICKUP, client.player);
            tell(client, "§aWähle bestes Angebot: §e" + choice.price());
            state = State.WAIT_DELIVERY_MENU;
            stateTicks = 0;
            status = "Öffne Lieferauswahl";
            return;
        }
        if (stateTicks > 100) stop(client, "Order-Menü nicht erkannt. Makro sicherheitshalber gestoppt.");
    }

    private void handleDeliveryMenu(MinecraftClient client) {
        if (client.currentScreen instanceof HandledScreen<?> handled && stateTicks >= 6) {
            int slot = findButtonSlot(handled.getScreenHandler(),
                    "ganzes inventar liefern", "deliver whole inventory");
            if (slot >= 0) {
                client.interactionManager.clickSlot(
                        handled.getScreenHandler().syncId, slot, 0, SlotActionType.PICKUP, client.player);
                state = State.WAIT_CONFIRM_MENU;
                stateTicks = 0;
                status = "Warte auf Bestätigung";
                tell(client, "§7Lieferoption ausgewählt.");
                return;
            }
        }
        if (stateTicks > 100) stop(client, "Schaltfläche „Ganzes Inventar liefern“ nicht eindeutig gefunden.");
    }

    private void handleConfirmMenu(MinecraftClient client) {
        if (client.currentScreen instanceof HandledScreen<?> handled && stateTicks >= 6) {
            int slot = findButtonSlot(handled.getScreenHandler(), "bestätigen", "bestaetigen", "confirm");
            if (slot >= 0) {
                if (!config.autoConfirm) {
                    manualConfirmScreen = client.currentScreen;
                    manualConfirmHandler = handled.getScreenHandler();
                    state = State.WAIT_MANUAL_CONFIRM;
                    stateTicks = 0;
                    status = "Bitte Lieferung manuell bestätigen";
                    tell(client, "§eBitte prüfe die Liefermenge und bestätige im Spiel selbst.");
                    return;
                }
                client.interactionManager.clickSlot(
                        handled.getScreenHandler().syncId, slot, 0, SlotActionType.PICKUP, client.player);
                state = State.WAIT_RESULT;
                stateTicks = 0;
                status = "Warte auf Lieferergebnis";
                tell(client, "§aBestätigung ausgelöst.");
                return;
            }
        }
        if (stateTicks > 100) stop(client, "Bestätigungs-Schaltfläche nicht eindeutig gefunden.");
    }

    private void waitForManualConfirmation(MinecraftClient client) {
        boolean menuChanged = client.currentScreen != manualConfirmScreen;

        if (!menuChanged && client.currentScreen instanceof HandledScreen<?> currentScreen) {
            ScreenHandler currentHandler = currentScreen.getScreenHandler();
            menuChanged = currentHandler != manualConfirmHandler
                    || currentHandler.syncId != (manualConfirmHandler == null ? -1 : manualConfirmHandler.syncId);
        }

        // Some server menus update inventory without closing the GUI. Treat that
        // as a completed delivery too, rather than waiting forever for a null screen.
        boolean inventoryChanged = countTargetItem(client) < targetCountBeforeDelivery
                || !isMainInventoryFull(client);

        if (menuChanged || inventoryChanged) {
            manualConfirmScreen = null;
            manualConfirmHandler = null;
            state = State.WAIT_RESULT;
            stateTicks = 0;
            status = "Prüfe Lieferung";
        }
    }

    private void checkResult(MinecraftClient client) {
        if (stateTicks < 20) return;
        int currentCount = countTargetItem(client);
        boolean inventoryHasSpace = !isMainInventoryFull(client);
        if (currentCount < targetCountBeforeDelivery || inventoryHasSpace) {
            tell(client, "§aLieferung erkannt. Warte erneut auf ein volles Inventar.");
            state = State.WAIT_FOR_FULL_INVENTORY;
            stateTicks = 0;
            cooldownTicks = 60;
            status = "Warte auf volles Inventar";
            return;
        }
        if (stateTicks > 120) stop(client, "Keine Inventaränderung erkannt. Bitte Lieferstatus prüfen.");
    }

    private boolean isMainInventoryFull(MinecraftClient client) {
        for (int slot = 0; slot < 36; slot++) {
            if (client.player.getInventory().getStack(slot).isEmpty()) return false;
        }
        return true;
    }

    private int countTargetItem(MinecraftClient client) {
        String wanted = config.itemPath();
        int count = 0;
        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = client.player.getInventory().getStack(slot);
            if (!stack.isEmpty() && Registries.ITEM.getId(stack.getItem()).getPath().equals(wanted)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    private OrderChoice findBestOrder(ScreenHandler handler) {
        int topSlots = getTopContainerSlotCount(handler);
        OrderChoice best = null;

        for (int i = 0; i < topSlots; i++) {
            Slot slot = handler.getSlot(i);
            if (slot == null || !slot.hasStack()) continue;
            ItemStack stack = slot.getStack();
            if (!Registries.ITEM.getId(stack.getItem()).getPath().equals(config.itemPath())) continue;

            double price = readPrice(stack);
            if (!Double.isFinite(price) || price < config.minimumPrice) continue;
            if (best == null || price > best.price()) best = new OrderChoice(i, price);
        }
        return best;
    }

    private double readPrice(ItemStack stack) {
        List<String> lines = new ArrayList<>();
        lines.add(stack.getName().getString());
        LoreComponent lore = stack.get(DataComponentTypes.LORE);
        if (lore != null) {
            for (Text line : lore.lines()) lines.add(line.getString());
        }

        for (String line : lines) {
            String lower = line.toLowerCase(Locale.ROOT);
            boolean looksLikePrice = lower.contains("preis") || lower.contains("price")
                    || lower.contains("coin") || lower.contains("geld")
                    || lower.contains("€") || lower.contains("$");
            if (!looksLikePrice) continue;

            Matcher matcher = NUMBER.matcher(line);
            if (!matcher.find()) continue;
            String numeric = matcher.group(1).replace(',', '.');
            double value;
            try {
                value = Double.parseDouble(numeric);
            } catch (NumberFormatException ignored) {
                continue;
            }
            String suffix = matcher.group(2).toLowerCase(Locale.ROOT);
            if (suffix.equals("k")) value *= 1_000.0;
            if (suffix.equals("m")) value *= 1_000_000.0;
            return value;
        }
        return -1.0;
    }

    private int findButtonSlot(ScreenHandler handler, String... phrases) {
        int topSlots = getTopContainerSlotCount(handler);
        for (int i = 0; i < topSlots; i++) {
            Slot slot = handler.getSlot(i);
            if (slot == null || !slot.hasStack()) continue;

            StringBuilder description = new StringBuilder(slot.getStack().getName().getString());
            LoreComponent lore = slot.getStack().get(DataComponentTypes.LORE);
            if (lore != null) {
                for (Text line : lore.lines()) description.append(' ').append(line.getString());
            }

            String normalized = description.toString().toLowerCase(Locale.ROOT);
            for (String phrase : phrases) {
                if (normalized.contains(phrase)) return i;
            }
        }
        return -1;
    }

    private int getTopContainerSlotCount(ScreenHandler handler) {
        int total = handler.slots.size();
        if (total >= 90) return 54;
        if (total >= 63) return 27;
        return Math.max(0, total - 36);
    }

    private void stop(MinecraftClient client, String reason) {
        running = false;
        state = State.STOPPED;
        stateTicks = 0;
        status = "Gestoppt";
        manualConfirmScreen = null;
        manualConfirmHandler = null;
        tell(client, "§c" + reason);
    }

    private void tell(MinecraftClient client, String message) {
        if (client.player != null) {
            client.player.sendMessage(Text.literal("§6[HugoOrder] " + message), false);
        }
    }

    private record OrderChoice(int slot, double price) { }
}
