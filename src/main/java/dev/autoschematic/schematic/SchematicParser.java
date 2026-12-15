package dev.autoschematic.schematic;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Reads real schematic files.
 * <ul>
 *   <li>Litematica {@code .litematic} (multi-region, packed bit arrays, negative region sizes)</li>
 *   <li>Sponge {@code .schem} version 2 and 3 (WorldEdit / FAWE / Litematica export)</li>
 * </ul>
 */
public final class SchematicParser {

    private static final long MAX_VOLUME = 150_000_000L;

    private SchematicParser() {
    }

    public static boolean isSupported(Path path) {
        String n = path.getFileName().toString().toLowerCase(Locale.ROOT);
        return n.endsWith(".litematic") || n.endsWith(".schem");
    }

    public static Schematic parse(Path path) throws IOException {
        String fileName = path.getFileName().toString();
        String lower = fileName.toLowerCase(Locale.ROOT);
        String base = fileName.contains(".") ? fileName.substring(0, fileName.lastIndexOf('.')) : fileName;

        CompoundTag root = NbtIo.readCompressed(path, NbtAccounter.unlimitedHeap());
        if (lower.endsWith(".litematic")) {
            return parseLitematic(root, base);
        }
        if (lower.endsWith(".schem")) {
            return parseSponge(root, base);
        }
        throw new IOException("Unsupported schematic format: " + fileName);
    }

    // ------------------------------------------------------------------------------------------
    // Litematica
    // ------------------------------------------------------------------------------------------

    private record Region(int minX, int minY, int minZ, int ax, int ay, int az, BlockState[] palette, long[] bits) {
    }

    private static Schematic parseLitematic(CompoundTag root, String fileName) throws IOException {
        CompoundTag regionsTag = root.getCompoundOrEmpty("Regions");
        if (regionsTag.isEmpty()) {
            throw new IOException("Litematic file contains no regions");
        }
        String name = root.getCompoundOrEmpty("Metadata").getStringOr("Name", fileName);
        if (name.isBlank()) {
            name = fileName;
        }

        Set<String> unknown = new LinkedHashSet<>();
        List<Region> regions = new ArrayList<>();
        int gMinX = Integer.MAX_VALUE, gMinY = Integer.MAX_VALUE, gMinZ = Integer.MAX_VALUE;
        int gMaxX = Integer.MIN_VALUE, gMaxY = Integer.MIN_VALUE, gMaxZ = Integer.MIN_VALUE;

        for (String key : regionsTag.keySet()) {
            CompoundTag rc = regionsTag.getCompoundOrEmpty(key);
            CompoundTag pos = rc.getCompoundOrEmpty("Position");
            CompoundTag size = rc.getCompoundOrEmpty("Size");
            int px = pos.getIntOr("x", 0), py = pos.getIntOr("y", 0), pz = pos.getIntOr("z", 0);
            int sx = size.getIntOr("x", 0), sy = size.getIntOr("y", 0), sz = size.getIntOr("z", 0);
            int ax = Math.abs(sx), ay = Math.abs(sy), az = Math.abs(sz);
            if (ax == 0 || ay == 0 || az == 0) {
                continue;
            }
            // A negative size means the region extends in the negative direction from its position.
            int minX = px + (sx < 0 ? sx + 1 : 0);
            int minY = py + (sy < 0 ? sy + 1 : 0);
            int minZ = pz + (sz < 0 ? sz + 1 : 0);

            ListTag palTag = rc.getListOrEmpty("BlockStatePalette");
            List<BlockState> palette = new ArrayList<>();
            for (Tag t : palTag) {
                if (t instanceof CompoundTag c) {
                    palette.add(parseLitematicState(c, unknown));
                }
            }
            if (palette.isEmpty()) {
                throw new IOException("Region '" + key + "' has an empty block palette");
            }
            long[] bits = rc.getLongArray("BlockStates").orElse(new long[0]);
            int bitsPer = Math.max(2, 32 - Integer.numberOfLeadingZeros(palette.size() - 1));
            long needed = ((long) ax * ay * az * bitsPer + 63) / 64;
            if (bits.length < needed) {
                throw new IOException("Region '" + key + "' block data is truncated (" + bits.length + " < " + needed + " longs)");
            }
            regions.add(new Region(minX, minY, minZ, ax, ay, az, palette.toArray(new BlockState[0]), bits));
            gMinX = Math.min(gMinX, minX);
            gMinY = Math.min(gMinY, minY);
            gMinZ = Math.min(gMinZ, minZ);
            gMaxX = Math.max(gMaxX, minX + ax);
            gMaxY = Math.max(gMaxY, minY + ay);
            gMaxZ = Math.max(gMaxZ, minZ + az);
        }
        if (regions.isEmpty()) {
            throw new IOException("Litematic file contains no non-empty regions");
        }

        long w = (long) gMaxX - gMinX, h = (long) gMaxY - gMinY, l = (long) gMaxZ - gMinZ;
        if (w * h * l > MAX_VOLUME) {
            throw new IOException("Schematic too large: " + w + "x" + h + "x" + l);
        }
        Schematic out = new Schematic(name, "Litematica", (int) w, (int) h, (int) l);

        for (Region r : regions) {
            int bitsPer = Math.max(2, 32 - Integer.numberOfLeadingZeros(r.palette.length - 1));
            long mask = (1L << bitsPer) - 1L;
            int[] map = new int[r.palette.length];
            for (int i = 0; i < map.length; i++) {
                map[i] = r.palette[i].isAir() ? 0 : out.paletteIndex(r.palette[i]);
            }
            for (int y = 0; y < r.ay; y++) {
                for (int z = 0; z < r.az; z++) {
                    for (int x = 0; x < r.ax; x++) {
                        long idx = ((long) y * r.az + z) * r.ax + x;
                        int p = (int) readPacked(r.bits, idx, bitsPer, mask);
                        if (p <= 0 || p >= map.length) {
                            continue;
                        }
                        int g = map[p];
                        if (g == 0) {
                            continue;
                        }
                        int gx = r.minX + x - gMinX, gy = r.minY + y - gMinY, gz = r.minZ + z - gMinZ;
                        int di = out.index(gx, gy, gz);
                        if (out.data[di] == 0) {
                            out.nonAir++;
                        }
                        out.data[di] = g;
                    }
                }
            }
        }
        addUnknownWarnings(out, unknown);
        return out;
    }

    /** Litematica bit array: values are packed contiguously and may span two longs. */
    private static long readPacked(long[] arr, long index, int bits, long mask) {
        long bitIndex = index * bits;
        int startLong = (int) (bitIndex >> 6);
        int startOffset = (int) (bitIndex & 63L);
        int endLong = (int) (((index + 1) * bits - 1) >> 6);
        if (startLong == endLong) {
            return (arr[startLong] >>> startOffset) & mask;
        }
        int endOffset = 64 - startOffset;
        return ((arr[startLong] >>> startOffset) | (arr[endLong] << endOffset)) & mask;
    }

    private static BlockState parseLitematicState(CompoundTag c, Set<String> unknown) {
        String name = c.getStringOr("Name", "minecraft:air");
        CompoundTag props = c.getCompoundOrEmpty("Properties");
        StringBuilder sb = new StringBuilder(name);
        if (!props.isEmpty()) {
            sb.append('[');
            boolean first = true;
            for (String k : props.keySet()) {
                if (!first) {
                    sb.append(',');
                }
                first = false;
                sb.append(k).append('=').append(props.getStringOr(k, ""));
            }
            sb.append(']');
        }
        return parseState(sb.toString(), unknown);
    }

    // ------------------------------------------------------------------------------------------
    // Sponge .schem (v2 / v3)
    // ------------------------------------------------------------------------------------------

    private static Schematic parseSponge(CompoundTag file, String fileName) throws IOException {
        CompoundTag s = file.contains("Schematic") ? file.getCompoundOrEmpty("Schematic") : file;
        int version = s.getIntOr("Version", 2);
        int w = s.getShortOr("Width", (short) 0) & 0xFFFF;
        int h = s.getShortOr("Height", (short) 0) & 0xFFFF;
        int l = s.getShortOr("Length", (short) 0) & 0xFFFF;
        if (w == 0 || h == 0 || l == 0) {
            throw new IOException("Sponge schematic has invalid size " + w + "x" + h + "x" + l);
        }
        if ((long) w * h * l > MAX_VOLUME) {
            throw new IOException("Schematic too large: " + w + "x" + h + "x" + l);
        }

        CompoundTag paletteTag;
        byte[] blockData;
        if (version >= 3) {
            CompoundTag blocks = s.getCompoundOrEmpty("Blocks");
            paletteTag = blocks.getCompoundOrEmpty("Palette");
            blockData = blocks.getByteArray("Data").orElse(new byte[0]);
        } else {
            paletteTag = s.getCompoundOrEmpty("Palette");
            blockData = s.getByteArray("BlockData").orElse(new byte[0]);
        }
        if (paletteTag.isEmpty() || blockData.length == 0) {
            throw new IOException("Sponge schematic has no block data (version " + version + ")");
        }

        Set<String> unknown = new LinkedHashSet<>();
        int maxIdx = 0;
        for (String key : paletteTag.keySet()) {
            maxIdx = Math.max(maxIdx, paletteTag.getIntOr(key, 0));
        }
        BlockState[] states = new BlockState[maxIdx + 1];
        for (String key : paletteTag.keySet()) {
            states[paletteTag.getIntOr(key, 0)] = parseState(key, unknown);
        }

        Schematic out = new Schematic(fileName, "Sponge", w, h, l);
        int[] map = new int[states.length];
        for (int i = 0; i < states.length; i++) {
            BlockState st = states[i];
            map[i] = (st == null || st.isAir()) ? 0 : out.paletteIndex(st);
        }

        int total = w * h * l;
        int pos = 0;
        for (int i = 0; i < total; i++) {
            int value = 0;
            int shift = 0;
            while (true) {
                if (pos >= blockData.length) {
                    throw new IOException("Sponge block data is truncated at block " + i + " of " + total);
                }
                byte b = blockData[pos++];
                value |= (b & 0x7F) << shift;
                if ((b & 0x80) == 0) {
                    break;
                }
                shift += 7;
                if (shift > 35) {
                    throw new IOException("Invalid varint in Sponge block data");
                }
            }
            if (value < 0 || value >= map.length) {
                continue;
            }
            int g = map[value];
            if (g != 0) {
                out.data[i] = g;
                out.nonAir++;
            }
        }
        addUnknownWarnings(out, unknown);
        return out;
    }

    // ------------------------------------------------------------------------------------------
    // Shared
    // ------------------------------------------------------------------------------------------

    /** Parses "namespace:block[prop=value,...]" using vanilla's own parser; unknown blocks become air. */
    static BlockState parseState(String text, Set<String> unknown) {
        try {
            return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, text, false).blockState();
        } catch (CommandSyntaxException | RuntimeException e) {
            int bracket = text.indexOf('[');
            unknown.add(bracket >= 0 ? text.substring(0, bracket) : text);
            return Blocks.AIR.defaultBlockState();
        }
    }

    private static void addUnknownWarnings(Schematic out, Set<String> unknown) {
        if (!unknown.isEmpty()) {
            out.warnings.add(unknown.size() + " unknown block type(s) ignored: " + String.join(", ", unknown));
        }
    }
}
