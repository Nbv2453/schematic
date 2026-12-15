package dev.autoschematic.build;

import dev.autoschematic.config.BuilderConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.ArrayList;
import java.util.List;

/**
 * Places blocks exactly like a player does: select the item, right-click a neighbouring block face
 * through {@code MultiPlayerGameMode.useItemOn}. No custom packets are sent.
 * <p>
 * To reproduce block states (stairs facing, slab halves, logs axis, ...) the vanilla placement logic
 * ({@code Block.getStateForPlacement}) is evaluated locally for several click faces / hit heights /
 * view directions, and the first combination that yields the wanted state is used.
 */
public final class BlockPlacementManager {

    public enum Reason {
        OK, UNSUPPORTED, UNLOADED, OBSTACLE, OUT_OF_RANGE, TOO_CLOSE, NO_MATERIAL, NO_SUPPORT, NO_MATCH
    }

    public record Placement(Reason reason, BlockHitResult hit, float yaw, float pitch, boolean needsRotation,
                            Item item, boolean exact) {
        static Placement fail(Reason r) {
            return new Placement(r, null, 0f, 0f, false, Items.AIR, false);
        }
    }

    private record Click(BlockPos clicked, Direction face, Vec3 location) {
    }

    private static final float[] YAWS = {0f, 90f, 180f, -90f};
    private static final float[] PITCHES = {0f, 80f, -80f};

    // ------------------------------------------------------------------------------------------

    /** The inventory item that places this block, or AIR if the block cannot be placed by item. */
    public static Item itemFor(BlockState state) {
        Block b = state.getBlock();
        if (b instanceof LiquidBlock) {
            return Items.AIR;
        }
        return b.asItem();
    }

    public boolean hasItem(Player p, Item item) {
        return p.getAbilities().instabuild || count(p, item) > 0;
    }

    public int count(Player p, Item item) {
        Inventory inv = p.getInventory();
        int total = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(item)) {
                total += s.getCount();
            }
        }
        return total;
    }

    // ------------------------------------------------------------------------------------------

    public Placement plan(Minecraft mc, BlockPos pos, BlockState target, BuilderConfig cfg) {
        LocalPlayer p = mc.player;
        ClientLevel level = mc.level;
        if (p == null || level == null) {
            return Placement.fail(Reason.UNLOADED);
        }
        Item item = itemFor(target);
        if (item == Items.AIR) {
            return Placement.fail(Reason.UNSUPPORTED);
        }
        if (!level.hasChunkAt(pos)) {
            return Placement.fail(Reason.UNLOADED);
        }

        BlockState cur = level.getBlockState(pos);
        boolean stacking = false; // existing block of the same type that may be extended (slabs, candles, ...)
        if (!cur.isAir() && !cur.canBeReplaced()) {
            if (cur.getBlock() == target.getBlock()) {
                stacking = true;
            } else {
                return Placement.fail(Reason.OBSTACLE);
            }
        }

        Vec3 eye = p.getEyePosition();
        double reach = Math.min(cfg.range, p.blockInteractionRange());
        double dist = eye.distanceTo(Vec3.atCenterOf(pos));
        if (dist < cfg.safetyDistance) {
            return Placement.fail(Reason.TOO_CLOSE);
        }
        if (dist > reach + 1.0) {
            return Placement.fail(Reason.OUT_OF_RANGE);
        }
        if (!hasItem(p, item)) {
            return Placement.fail(Reason.NO_MATERIAL);
        }

        // --- click candidates ---
        List<Click> clicks = new ArrayList<>();
        boolean anySupport = false;
        for (Direction d : Direction.values()) {
            BlockPos clicked;
            Direction face;
            if (stacking) {
                clicked = pos;
                face = d;
            } else {
                clicked = pos.relative(d);
                BlockState cs = level.getBlockState(clicked);
                if (cs.isAir() || cs.canBeReplaced() || isInteractive(cs)) {
                    continue;
                }
                face = d.getOpposite();
            }
            anySupport = true;
            double[] offsets = face.getAxis().isHorizontal() ? new double[]{-0.25, 0.25} : new double[]{0.0};
            for (double off : offsets) {
                Vec3 c = Vec3.atCenterOf(clicked);
                Vec3 loc = new Vec3(c.x + face.getStepX() * 0.5,
                        c.y + face.getStepY() * 0.5 + (face.getAxis().isHorizontal() ? off : 0.0),
                        c.z + face.getStepZ() * 0.5);
                if (eye.distanceTo(loc) <= reach) {
                    clicks.add(new Click(clicked, face, loc));
                }
            }
        }
        if (!anySupport) {
            return Placement.fail(Reason.NO_SUPPORT);
        }
        if (clicks.isEmpty()) {
            return Placement.fail(Reason.OUT_OF_RANGE);
        }

        // --- predict the resulting block state with vanilla logic for several view directions ---
        float oy = p.getYRot();
        float ox = p.getXRot();
        List<float[]> rotations = new ArrayList<>();
        rotations.add(new float[]{oy, ox});
        if (cfg.rotatePlayer) {
            for (float pitch : PITCHES) {
                for (float yaw : YAWS) {
                    rotations.add(new float[]{yaw, pitch});
                }
            }
        }

        ItemStack stack = new ItemStack(item);
        Block block = target.getBlock();
        Placement best = null;
        int bestDiff = Integer.MAX_VALUE;
        boolean obstructed = false;
        try {
            search:
            for (int ri = 0; ri < rotations.size(); ri++) {
                float[] rot = rotations.get(ri);
                p.setYRot(rot[0]);
                p.setXRot(rot[1]);
                for (Click c : clicks) {
                    BlockHitResult hit = new BlockHitResult(c.location(), c.face(), c.clicked(), false);
                    BlockPlaceContext ctx = new BlockPlaceContext(p, InteractionHand.MAIN_HAND, stack, hit);
                    if (!ctx.canPlace() || !ctx.getClickedPos().equals(pos)) {
                        continue;
                    }
                    BlockState predicted = block.getStateForPlacement(ctx);
                    if (predicted == null || !predicted.canSurvive(level, pos)) {
                        continue;
                    }
                    if (!level.isUnobstructed(predicted, pos, CollisionContext.of(p))) {
                        obstructed = true;
                        continue;
                    }
                    int diff = StateMatcher.diff(predicted, target);
                    if (diff < 0) {
                        continue;
                    }
                    if (diff < bestDiff) {
                        bestDiff = diff;
                        best = new Placement(Reason.OK, hit, rot[0], rot[1], ri != 0, item, diff == 0);
                    }
                    if (diff == 0) {
                        break search;
                    }
                }
            }
        } finally {
            p.setYRot(oy);
            p.setXRot(ox);
        }

        if (best == null) {
            if (obstructed) {
                return Placement.fail(Reason.TOO_CLOSE);
            }
            return Placement.fail(stacking ? Reason.OBSTACLE : Reason.NO_MATCH);
        }
        if (!best.exact() && !cfg.allowOrientationMismatch) {
            return Placement.fail(Reason.NO_MATCH);
        }
        return best;
    }

    /** Performs the placement as a normal right-click. Returns true if the game accepted the interaction. */
    public boolean place(Minecraft mc, Placement plan) {
        LocalPlayer p = mc.player;
        if (p == null || mc.gameMode == null || plan.hit() == null) {
            return false;
        }
        if (!ensureInHand(mc, plan.item())) {
            return false;
        }
        InteractionResult result = mc.gameMode.useItemOn(p, InteractionHand.MAIN_HAND, plan.hit());
        if (result.consumesAction()) {
            p.swing(InteractionHand.MAIN_HAND);
            return true;
        }
        return false;
    }

    /** Brings the item into the selected hotbar slot using normal inventory interactions. */
    private boolean ensureInHand(Minecraft mc, Item item) {
        LocalPlayer p = mc.player;
        Inventory inv = p.getInventory();
        int sel = inv.getSelectedSlot();
        if (inv.getItem(sel).is(item)) {
            return true;
        }
        for (int i = 0; i < 9; i++) {
            if (inv.getItem(i).is(item)) {
                inv.setSelectedSlot(i);
                return true;
            }
        }
        if (p.getAbilities().instabuild) {
            mc.gameMode.handleCreativeModeItemAdd(new ItemStack(item), 36 + sel);
            return true;
        }
        for (int i = 9; i < 36; i++) {
            if (inv.getItem(i).is(item)) {
                mc.gameMode.handleInventoryMouseClick(p.inventoryMenu.containerId, i, sel, ClickType.SWAP, p);
                return true;
            }
        }
        return false;
    }

    /** Blocks that open a GUI or toggle when right-clicked must not be used as the click target. */
    private static boolean isInteractive(BlockState s) {
        if (s.hasBlockEntity()) {
            return true;
        }
        String p = StateMatcher.pathOf(s.getBlock());
        return p.endsWith("door") || p.endsWith("_gate") || p.endsWith("_button") || p.equals("lever")
                || p.endsWith("_bed") || p.endsWith("_table") || p.endsWith("anvil") || p.equals("note_block")
                || p.equals("repeater") || p.equals("comparator") || p.endsWith("cake") || p.equals("loom")
                || p.equals("grindstone") || p.equals("stonecutter") || p.equals("bell")
                || p.equals("daylight_detector") || p.equals("flower_pot") || p.endsWith("_command_block")
                || p.equals("command_block") || p.equals("respawn_anchor");
    }
}
