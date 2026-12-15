package dev.autoschematic.build;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Decides whether a world block "is the same" as the schematic block.
 * Properties that vanilla derives from neighbours or world state (fence connections, stair shape,
 * powered, waterlogged, ...) are ignored; everything the builder can influence must match exactly.
 */
public final class StateMatcher {

    private static final Set<String> ALWAYS_IGNORED = Set.of(
            "powered", "power", "distance", "persistent", "triggered", "shape", "waterlogged",
            "lit", "snowy", "in_wall", "attached", "bottom", "occupied", "extended"
    );
    private static final Set<String> CONNECTION_PROPS = Set.of("north", "east", "south", "west", "up", "down");
    private static final Map<Block, String> PATH_CACHE = new HashMap<>();

    private StateMatcher() {
    }

    public static String pathOf(Block block) {
        return PATH_CACHE.computeIfAbsent(block, b -> BuiltInRegistries.BLOCK.getKey(b).getPath());
    }

    private static boolean connectsToNeighbours(Block block) {
        String p = pathOf(block);
        if (p.endsWith("_fence_gate")) {
            return false;
        }
        return p.endsWith("fence") || p.endsWith("_wall") || p.endsWith("glass_pane") || p.endsWith("_pane")
                || p.endsWith("bars") || p.equals("redstone_wire") || p.equals("chorus_plant") || p.equals("tripwire");
    }

    private static boolean ignored(Block block, String propName) {
        if (ALWAYS_IGNORED.contains(propName)) {
            return true;
        }
        return CONNECTION_PROPS.contains(propName) && connectsToNeighbours(block);
    }

    /** Number of differing relevant properties, or -1 if the blocks themselves differ. */
    public static int diff(BlockState have, BlockState want) {
        if (have.getBlock() != want.getBlock()) {
            return -1;
        }
        if (have == want) {
            return 0;
        }
        int d = 0;
        Block block = want.getBlock();
        for (Property<?> p : want.getProperties()) {
            if (ignored(block, p.getName())) {
                continue;
            }
            if (!have.getValue(p).equals(want.getValue(p))) {
                d++;
            }
        }
        return d;
    }

    public static boolean matches(BlockState have, BlockState want) {
        return diff(have, want) == 0;
    }
}
