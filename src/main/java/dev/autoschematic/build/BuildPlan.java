package dev.autoschematic.build;

import dev.autoschematic.config.BuilderConfig;
import dev.autoschematic.schematic.Schematic;
import dev.autoschematic.schematic.SchematicTransform;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.Arrays;
import java.util.Random;

/**
 * The ordered list of block placements for one build run: a schematic transformed by rotation,
 * mirroring and origin, and sorted according to the builder settings.
 * <p>
 * status: 0 = pending, 1 = verified correct in the world, 2 = failed / given up.
 */
public final class BuildPlan {

    public static final byte PENDING = 0;
    public static final byte DONE = 1;
    public static final byte FAILED = 2;

    public final int count;
    public final long[] pos;
    public final BlockState[] state;
    public final byte[] status;
    public final byte[] attempts;
    public final int[] lastTick;
    public final int unsupported;
    public final BlockPos min;
    public final BlockPos max;

    public int cursor;
    public int doneCount;
    public int failedCount;
    private int refreshPtr;

    private BuildPlan(int count, long[] pos, BlockState[] state, int unsupported, BlockPos min, BlockPos max) {
        this.count = count;
        this.pos = pos;
        this.state = state;
        this.status = new byte[count];
        this.attempts = new byte[count];
        this.lastTick = new int[count];
        Arrays.fill(this.lastTick, Integer.MIN_VALUE / 2);
        this.unsupported = unsupported;
        this.min = min;
        this.max = max;
    }

    public int remaining() {
        return count - doneCount - failedCount;
    }

    public static BuildPlan create(Schematic s, BuilderConfig cfg) {
        int rot = cfg.rotation & 3;
        int mir = cfg.mirror;
        Rotation r = SchematicTransform.rotation(rot);
        Mirror m = SchematicTransform.mirror(mir);
        int tw = SchematicTransform.width(s.sx, s.sz, rot);
        int td = SchematicTransform.depth(s.sx, s.sz, rot);

        int psz = s.paletteSize();
        BlockState[] tp = new BlockState[psz];
        boolean[] skip = new boolean[psz];       // not placed at all (air, derived halves)
        boolean[] unsupportedIdx = new boolean[psz];
        byte[] cls = new byte[psz];
        for (int i = 1; i < psz; i++) {
            BlockState st = s.state(i);
            if (st.isAir()) {
                skip[i] = true;
                continue;
            }
            BlockState t = st.mirror(m).rotate(r);
            tp[i] = t;
            if (isDerivedHalf(t)) {
                skip[i] = true;
            } else if (BlockPlacementManager.itemFor(t) == Items.AIR) {
                skip[i] = true;
                unsupportedIdx[i] = true;
            }
            boolean fragile = isFragile(t);
            cls[i] = (byte) switch (cfg.priority) {
                case SOLID_FIRST -> fragile ? 1 : 0;
                case FRAGILE_FIRST -> fragile ? 0 : 1;
                default -> 0;
            };
        }

        int total = 0;
        int unsup = 0;
        for (int v : s.data) {
            if (v != 0) {
                if (!skip[v]) {
                    total++;
                } else if (unsupportedIdx[v]) {
                    unsup++;
                }
            }
        }

        long[] pos = new long[total];
        BlockState[] states = new BlockState[total];
        long[] keys = new long[total];
        Random rnd = new Random(0x5EEDL ^ (long) s.sx * 31 + s.sy * 17L + s.sz);
        int cxm = tw / 2, cym = s.sy / 2, czm = td / 2;
        int ox = cfg.originX, oy = cfg.originY, oz = cfg.originZ;
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;

        int[] out = new int[2];
        int n = 0;
        final int layerMax = (1 << 20) - 1;
        for (int y = 0; y < s.sy; y++) {
            for (int z = 0; z < s.sz; z++) {
                for (int x = 0; x < s.sx; x++) {
                    int v = s.data[s.index(x, y, z)];
                    if (v == 0 || skip[v]) {
                        continue;
                    }
                    SchematicTransform.map(x, z, s.sx, s.sz, rot, mir, out);
                    int wx = ox + out[0], wy = oy + y, wz = oz + out[1];
                    pos[n] = BlockPos.asLong(wx, wy, wz);
                    states[n] = tp[v];
                    minX = Math.min(minX, wx);
                    minY = Math.min(minY, wy);
                    minZ = Math.min(minZ, wz);
                    maxX = Math.max(maxX, wx);
                    maxY = Math.max(maxY, wy);
                    maxZ = Math.max(maxZ, wz);

                    int layer;
                    switch (cfg.order) {
                        case INSIDE_OUT, OUTSIDE_IN -> {
                            int dx = out[0] - cxm, dy = y - cym, dz = out[1] - czm;
                            int dist2 = dx * dx + dy * dy + dz * dz;
                            int key = cfg.randomOrder ? (int) Math.sqrt(dist2) : Math.min(dist2, layerMax);
                            layer = cfg.order == BuilderConfig.BuildOrder.INSIDE_OUT ? key : layerMax - Math.min(key, layerMax);
                        }
                        default -> layer = Math.min(y, layerMax);
                    }
                    int tie = cfg.randomOrder ? rnd.nextInt(256) : 0;
                    int high = (cls[v] << 28) | (layer << 8) | tie;
                    keys[n] = ((long) high << 32) | (n & 0xFFFFFFFFL);
                    n++;
                }
            }
        }

        Arrays.sort(keys);
        long[] sortedPos = new long[total];
        BlockState[] sortedStates = new BlockState[total];
        for (int i = 0; i < total; i++) {
            int src = (int) (keys[i] & 0xFFFFFFFFL);
            sortedPos[i] = pos[src];
            sortedStates[i] = states[src];
        }
        BlockPos bmin = total == 0 ? BlockPos.ZERO : new BlockPos(minX, minY, minZ);
        BlockPos bmax = total == 0 ? BlockPos.ZERO : new BlockPos(maxX, maxY, maxZ);
        return new BuildPlan(total, sortedPos, sortedStates, unsup, bmin, bmax);
    }

    /** The upper half of tall blocks and the head of beds are placed together with their other half. */
    private static boolean isDerivedHalf(BlockState s) {
        if (s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                && s.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER) {
            return true;
        }
        return s.hasProperty(BlockStateProperties.BED_PART) && s.getValue(BlockStateProperties.BED_PART) == BedPart.HEAD;
    }

    /** Blocks without collision (torches, buttons, redstone dust, signs...) usually need a support block first. */
    private static boolean isFragile(BlockState s) {
        try {
            return s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty();
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Marks tasks that are already correct in loaded chunks. */
    public void initialScan(ClientLevel level) {
        for (int i = 0; i < count; i++) {
            BlockPos p = BlockPos.of(pos[i]);
            if (level.hasChunkAt(p) && StateMatcher.matches(level.getBlockState(p), state[i])) {
                status[i] = DONE;
                doneCount++;
            }
        }
        advanceCursor();
    }

    public void advanceCursor() {
        while (cursor < count && status[cursor] != PENDING) {
            cursor++;
        }
    }

    public void markDone(int i) {
        if (status[i] == PENDING) {
            status[i] = DONE;
            doneCount++;
        } else if (status[i] == FAILED) {
            status[i] = DONE;
            failedCount--;
            doneCount++;
        }
    }

    public void markFailed(int i) {
        if (status[i] == PENDING) {
            status[i] = FAILED;
            failedCount++;
        }
    }

    /** Incrementally re-verifies a window of tasks against the world (round robin). */
    public void refresh(ClientLevel level, int window) {
        if (count == 0) {
            return;
        }
        for (int k = 0; k < window; k++) {
            int i = refreshPtr++;
            if (refreshPtr >= count) {
                refreshPtr = 0;
            }
            BlockPos p = BlockPos.of(pos[i]);
            if (!level.hasChunkAt(p)) {
                continue;
            }
            boolean ok = StateMatcher.matches(level.getBlockState(p), state[i]);
            byte s = status[i];
            if (ok && s != DONE) {
                markDone(i);
            } else if (!ok && s == DONE) {
                status[i] = PENDING;
                doneCount--;
                attempts[i] = 0;
                cursor = Math.min(cursor, i);
            }
        }
    }

    public BlockPos blockPos(int i) {
        return BlockPos.of(pos[i]);
    }
}
