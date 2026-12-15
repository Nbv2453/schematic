package dev.autoschematic.build;

import dev.autoschematic.AutoSchematicBuilderMod;
import dev.autoschematic.build.BlockPlacementManager.Placement;
import dev.autoschematic.build.BlockPlacementManager.Reason;
import dev.autoschematic.config.BuilderConfig;
import dev.autoschematic.schematic.Schematic;
import dev.autoschematic.schematic.SchematicManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Client tick driven build state machine. One instance for the whole session.
 * Runs entirely on the client main thread, allocates nothing while idle.
 */
public final class AutoBuilder {

    public enum State {
        IDLE("Idle"), RUNNING("Building"), PAUSED("Paused"), FINISHED("Finished"), STOPPED("Stopped"), ABORTED("Aborted");

        private final String label;

        State(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public record MaterialLine(Item item, int need, int have) {
    }

    private enum Outcome { PLACED, ROTATED, NONE }

    private static final int LOOKAHEAD = 512;
    private static final int MAX_FULL_PLANS = 4;
    private static final int PENDING_TICKS = 8;
    private static final int MAX_ATTEMPTS = 12;

    private static final AutoBuilder INSTANCE = new AutoBuilder();

    private final BlockPlacementManager placer = new BlockPlacementManager();
    private final ProgressTracker progress = new ProgressTracker();

    private State state = State.IDLE;
    private BuildPlan plan;
    private String status = "Idle";
    private boolean pausedForMaterials;
    private int tick;
    // Rotating look-ahead position so blocked early tasks cannot starve later reachable blocks.
    private int scanCursor;
    private double budget;
    private int errors;
    private long lastMaterialRefresh;
    private List<MaterialLine> materials = List.of();

    private AutoBuilder() {
    }

    public static AutoBuilder get() {
        return INSTANCE;
    }

    public State state() {
        return state;
    }

    public ProgressTracker progress() {
        return progress;
    }

    public BuildPlan plan() {
        return plan;
    }

    public String status() {
        return status;
    }

    public int errors() {
        return errors;
    }

    public boolean isActive() {
        return state == State.RUNNING || state == State.PAUSED;
    }

    // ------------------------------------------------------------------------------------------
    // Control
    // ------------------------------------------------------------------------------------------

    /** Starts a build. Returns an error message, or null on success. */
    public String start(Minecraft mc) {
        if (isActive()) {
            return "A build is already running";
        }
        Schematic s = SchematicManager.get().activeSchematic();
        if (s == null) {
            return SchematicManager.get().active() == null ? "No schematic loaded" : "Schematic is still loading";
        }
        if (mc.player == null || mc.level == null || mc.gameMode == null) {
            return "You are not in a world";
        }
        if (mc.player.isSpectator()) {
            return "Cannot build in spectator mode";
        }
        BuilderConfig cfg = BuilderConfig.get();
        BuildPlan p = BuildPlan.create(s, cfg);
        if (p.count == 0) {
            return "Nothing to build: the schematic has no placeable blocks";
        }
        p.initialScan(mc.level);
        plan = p;
        scanCursor = p.cursor;
        progress.reset(p);
        errors = 0;
        budget = 0;
        pausedForMaterials = false;
        state = State.RUNNING;
        status = "Starting...";
        AutoSchematicBuilderMod.LOGGER.info("Build started: {} ({} blocks, {} unsupported ignored) origin {},{},{} rot {} mirror {}",
                s.name, p.count, p.unsupported, cfg.originX, cfg.originY, cfg.originZ, cfg.rotation, cfg.mirror);
        chat(mc, "Build started: " + s.name + " (" + p.count + " blocks)"
                + (p.unsupported > 0 ? ", " + p.unsupported + " unplaceable blocks ignored" : ""));
        return null;
    }

    public void pause() {
        if (state == State.RUNNING) {
            state = State.PAUSED;
            pausedForMaterials = false;
            status = "Paused";
        }
    }

    public void resume() {
        if (state == State.PAUSED) {
            state = State.RUNNING;
            pausedForMaterials = false;
            status = "Resuming...";
        }
    }

    public void stop() {
        if (isActive()) {
            state = State.STOPPED;
            status = "Stopped by user";
            progress.update(plan);
            AutoSchematicBuilderMod.LOGGER.info("Build stopped at {}/{}", progress.placed, progress.total);
        }
    }

    public void onDisconnect() {
        if (isActive()) {
            state = State.ABORTED;
            status = "Aborted: left the world";
        }
    }

    private void abort(Minecraft mc, String reason) {
        state = State.ABORTED;
        status = "Aborted: " + reason;
        progress.update(plan);
        AutoSchematicBuilderMod.LOGGER.warn("Build aborted: {}", reason);
        chat(mc, "Build aborted: " + reason);
    }

    private void pauseWith(Minecraft mc, String reason, boolean forMaterials) {
        state = State.PAUSED;
        pausedForMaterials = forMaterials;
        status = "Paused: " + reason;
        chat(mc, "Build paused: " + reason);
    }

    // ------------------------------------------------------------------------------------------
    // Tick
    // ------------------------------------------------------------------------------------------

    public void tick(Minecraft mc) {
        tick++;
        if (!isActive()) {
            return;
        }
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null || mc.gameMode == null) {
            state = State.ABORTED;
            status = "Aborted: world closed";
            return;
        }
        BuilderConfig cfg = BuilderConfig.get();

        plan.refresh(level, 800);
        progress.update(plan);

        if (plan.remaining() == 0) {
            finish(mc);
            return;
        }

        if (state == State.PAUSED) {
            if (pausedForMaterials && cfg.autoResume && tick % 20 == 0 && materialsAvailable(player)) {
                resume();
                chat(mc, "Materials available again - build resumed");
            }
            hud(mc, cfg);
            return;
        }

        budget = Math.min(budget + cfg.effectiveSpeed() / 20.0, 4.0);
        Wait wait = new Wait();
        int guard = 0;
        boolean placedAny = false;
        while (budget >= 1.0 && state == State.RUNNING && guard++ < 8) {
            Outcome o = step(mc, cfg, wait);
            if (o == Outcome.PLACED) {
                budget -= 1.0;
                placedAny = true;
            } else if (o == Outcome.ROTATED) {
                budget -= 1.0;
                placedAny = true;
                break;
            } else {
                break;
            }
        }

        if (state == State.RUNNING) {
            if (placedAny) {
                status = "Building";
            } else {
                applyWaitPolicy(mc, cfg, wait);
            }
        }
        if (state == State.RUNNING && plan.remaining() == 0) {
            finish(mc);
            return;
        }
        hud(mc, cfg);
    }

    private static final class Wait {
        Item missing;
        int blocked;       // tasks waiting for range / support / loading
        int examined;
        Reason lastReason = Reason.OK;
        BlockPos obstacle;

        void note(Reason r) {
            blocked++;
            lastReason = r;
        }
    }

    private Outcome step(Minecraft mc, BuilderConfig cfg, Wait wait) {
        ClientLevel level = mc.level;
        LocalPlayer player = mc.player;
        plan.advanceCursor();

        int limit = cfg.skipPlaced ? LOOKAHEAD : 1;
        int examined = 0;
        int fullPlans = 0;
        int start = cfg.skipPlaced ? scanCursor : plan.cursor;

        // Walk cyclically when look-ahead is enabled. This avoids retrying the same first
        // out-of-range/support-blocked entries forever and lets later reachable blocks progress.
        for (int offset = 0; offset < plan.count && examined < limit; offset++) {
            int i = cfg.skipPlaced ? (start + offset) % plan.count : start + offset;
            if (i >= plan.count) {
                break;
            }
            if (cfg.skipPlaced) {
                scanCursor = (i + 1) % plan.count;
            }
            if (plan.status[i] != BuildPlan.PENDING) {
                continue;
            }
            examined++;
            if (tick - plan.lastTick[i] < PENDING_TICKS) {
                continue; // just placed, waiting for the server to confirm
            }
            BlockPos pos = plan.blockPos(i);
            BlockState want = plan.state[i];
            if (!level.hasChunkAt(pos)) {
                wait.note(Reason.UNLOADED);
                continue;
            }
            if (StateMatcher.matches(level.getBlockState(pos), want)) {
                plan.markDone(i);
                continue;
            }
            if (fullPlans >= MAX_FULL_PLANS) {
                // Retry this entry next tick; the cursor otherwise continues after the planned blocks.
                if (cfg.skipPlaced) {
                    scanCursor = i;
                }
                break;
            }
            fullPlans++;

            Placement pl = placer.plan(mc, pos, want, cfg);
            switch (pl.reason()) {
                case OK -> {
                    if (pl.needsRotation() && cfg.rotatePlayer) {
                        player.setYRot(pl.yaw());
                        player.setXRot(pl.pitch());
                        // Retry this exact block after the view direction has changed.
                        if (cfg.skipPlaced) {
                            scanCursor = i;
                        }
                        return Outcome.ROTATED;
                    }
                    boolean ok = placer.place(mc, pl);
                    plan.lastTick[i] = tick;
                    plan.attempts[i]++;
                    if (plan.attempts[i] > MAX_ATTEMPTS) {
                        plan.markFailed(i);
                        if (registerError(mc, cfg, "Could not place " + want.getBlock().getName().getString() + " at " + pos.toShortString())) {
                            return Outcome.NONE;
                        }
                    }
                    if (ok) {
                        return Outcome.PLACED;
                    }
                    wait.note(Reason.NO_MATERIAL);
                }
                case OBSTACLE -> {
                    if (cfg.pauseOnObstacle) {
                        wait.obstacle = pos;
                        pauseWith(mc, "obstacle at " + pos.toShortString(), false);
                        return Outcome.NONE;
                    }
                    plan.markFailed(i);
                    if (registerError(mc, cfg, "Obstacle at " + pos.toShortString())) {
                        return Outcome.NONE;
                    }
                }
                case NO_MATCH -> {
                    plan.markFailed(i);
                    if (registerError(mc, cfg, "Cannot reproduce state of " + want.getBlock().getName().getString()
                            + " at " + pos.toShortString())) {
                        return Outcome.NONE;
                    }
                }
                case NO_MATERIAL -> {
                    if (wait.missing == null) {
                        wait.missing = BlockPlacementManager.itemFor(want);
                    }
                    wait.examined++;
                }
                case UNSUPPORTED -> plan.markFailed(i);
                default -> wait.note(pl.reason());
            }
        }
        return Outcome.NONE;
    }

    /** Nothing could be placed this tick: decide between waiting, pausing and stopping. */
    private void applyWaitPolicy(Minecraft mc, BuilderConfig cfg, Wait wait) {
        if (wait.missing != null && wait.blocked == 0) {
            String name = new ItemStack(wait.missing).getHoverName().getString();
            if (cfg.stopOnMissing) {
                abort(mc, "missing material " + name);
                return;
            }
            if (cfg.pauseOnMissing) {
                pauseWith(mc, "missing material " + name, true);
                return;
            }
            status = "Waiting for material: " + name;
            return;
        }
        if (wait.missing != null) {
            status = "Waiting: out of reach, or missing " + new ItemStack(wait.missing).getHoverName().getString();
            return;
        }
        status = switch (wait.lastReason) {
            case OUT_OF_RANGE -> "Waiting: move closer to the build area";
            case NO_SUPPORT -> "Waiting: no support block to place against yet";
            case TOO_CLOSE -> "Waiting: you are standing in the way";
            case UNLOADED -> "Waiting: chunks not loaded";
            default -> wait.blocked == 0 ? "Verifying..." : "Waiting";
        };
    }

    /** @return true if the build was aborted because of too many errors. */
    private boolean registerError(Minecraft mc, BuilderConfig cfg, String message) {
        errors++;
        AutoSchematicBuilderMod.LOGGER.warn("Build error #{}: {}", errors, message);
        if (cfg.abortOnErrors && errors >= cfg.maxErrors) {
            abort(mc, errors + " errors (last: " + message + ")");
            return true;
        }
        return false;
    }

    private void finish(Minecraft mc) {
        progress.update(plan);
        state = State.FINISHED;
        status = progress.failed == 0 ? "Finished" : "Finished with " + progress.failed + " failed block(s)";
        AutoSchematicBuilderMod.LOGGER.info("Build finished: {} placed, {} failed", progress.placed, progress.failed);
        chat(mc, "Build finished: " + progress.placed + "/" + progress.total + " blocks"
                + (progress.failed > 0 ? ", " + progress.failed + " failed" : ""));
    }

    private boolean materialsAvailable(LocalPlayer player) {
        int seen = 0;
        for (int i = plan.cursor; i < plan.count && seen < 400; i++) {
            if (plan.status[i] != BuildPlan.PENDING) {
                continue;
            }
            seen++;
            Item item = BlockPlacementManager.itemFor(plan.state[i]);
            if (placer.hasItem(player, item)) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------------------------------
    // Reports for the GUI
    // ------------------------------------------------------------------------------------------

    /** Materials still needed that the player does not have; recomputed at most once per second. */
    public List<MaterialLine> missingMaterials(Minecraft mc) {
        if (plan == null || mc.player == null || !isActive()) {
            return List.of();
        }
        long now = System.currentTimeMillis();
        if (now - lastMaterialRefresh < 1000) {
            return materials;
        }
        lastMaterialRefresh = now;
        Map<Item, Integer> need = new IdentityHashMap<>();
        for (int i = 0; i < plan.count; i++) {
            if (plan.status[i] == BuildPlan.PENDING) {
                need.merge(BlockPlacementManager.itemFor(plan.state[i]), 1, Integer::sum);
            }
        }
        boolean creative = mc.player.getAbilities().instabuild;
        List<MaterialLine> out = new ArrayList<>();
        for (Map.Entry<Item, Integer> e : need.entrySet()) {
            int have = creative ? Integer.MAX_VALUE : placer.count(mc.player, e.getKey());
            if (have < e.getValue()) {
                out.add(new MaterialLine(e.getKey(), e.getValue(), have));
            }
        }
        out.sort((a, b) -> Integer.compare(b.need() - b.have(), a.need() - a.have()));
        materials = out.size() > 6 ? new ArrayList<>(out.subList(0, 6)) : out;
        return materials;
    }

    private void hud(Minecraft mc, BuilderConfig cfg) {
        if (cfg.showActionBar && tick % 10 == 0 && mc.gui != null) {
            String text = state.label() + ": " + String.format("%.1f%%", progress.percent())
                    + " (" + progress.placed + "/" + progress.total + ")";
            if (state == State.RUNNING && progress.rate() > 0.05) {
                text += "  " + String.format("%.1f", progress.rate()) + " blocks/s  ETA "
                        + ProgressTracker.formatDuration(progress.etaSeconds());
            } else if (state == State.PAUSED) {
                text += "  " + status;
            }
            mc.gui.setOverlayMessage(Component.literal(text), false);
        }
    }

    private static void chat(Minecraft mc, String text) {
        if (mc.player != null) {
            mc.player.displayClientMessage(Component.literal("[Auto Schematic Builder] " + text), false);
        }
    }
}
