package dev.autoschematic.schematic;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * In-memory schematic: a dense box of palette indices. Palette index 0 is always air.
 * Index layout: (y * sizeZ + z) * sizeX + x.
 */
public final class Schematic {

    public final String name;
    public final String format;
    public final int sx;
    public final int sy;
    public final int sz;
    public final int[] data;
    public final List<String> warnings = new ArrayList<>();
    public long nonAir;

    private final List<BlockState> palette = new ArrayList<>();
    private final Map<BlockState, Integer> lookup = new HashMap<>();

    public Schematic(String name, String format, int sx, int sy, int sz) {
        this.name = name;
        this.format = format;
        this.sx = sx;
        this.sy = sy;
        this.sz = sz;
        this.data = new int[sx * sy * sz];
        BlockState air = Blocks.AIR.defaultBlockState();
        palette.add(air);
        lookup.put(air, 0);
    }

    public int paletteIndex(BlockState state) {
        Integer existing = lookup.get(state);
        if (existing != null) {
            return existing;
        }
        int idx = palette.size();
        palette.add(state);
        lookup.put(state, idx);
        return idx;
    }

    public BlockState state(int paletteIdx) {
        return palette.get(paletteIdx);
    }

    public int paletteSize() {
        return palette.size();
    }

    public int index(int x, int y, int z) {
        return (y * sz + z) * sx + x;
    }

    public long volume() {
        return (long) sx * sy * sz;
    }
}
