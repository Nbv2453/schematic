package dev.autoschematic.schematic;

import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;

/**
 * Horizontal rotation / mirroring of schematic coordinates. Same order as vanilla structures:
 * mirror first, then rotate, then normalise to the minimum corner.
 * <p>
 * rotation: 0..3 (clockwise quarter turns). mirror: 0 none, 1 LEFT_RIGHT (flips Z), 2 FRONT_BACK (flips X).
 */
public final class SchematicTransform {

    private static final Rotation[] ROTATIONS = {
            Rotation.NONE, Rotation.CLOCKWISE_90, Rotation.CLOCKWISE_180, Rotation.COUNTERCLOCKWISE_90
    };
    private static final Mirror[] MIRRORS = {Mirror.NONE, Mirror.LEFT_RIGHT, Mirror.FRONT_BACK};

    private SchematicTransform() {
    }

    public static Rotation rotation(int rot) {
        return ROTATIONS[rot & 3];
    }

    public static Mirror mirror(int mir) {
        return MIRRORS[Math.max(0, Math.min(2, mir))];
    }

    public static int width(int sx, int sz, int rot) {
        return (rot & 1) == 0 ? sx : sz;
    }

    public static int depth(int sx, int sz, int rot) {
        return (rot & 1) == 0 ? sz : sx;
    }

    /** Maps source column (x, z) to transformed column; result written to out[0]=x, out[1]=z. */
    public static void map(int x, int z, int sx, int sz, int rot, int mir, int[] out) {
        int w = sx;
        int d = sz;
        if (mir == 2) {
            x = w - 1 - x;
        } else if (mir == 1) {
            z = d - 1 - z;
        }
        switch (rot & 3) {
            case 1 -> {
                out[0] = d - 1 - z;
                out[1] = x;
            }
            case 2 -> {
                out[0] = w - 1 - x;
                out[1] = d - 1 - z;
            }
            case 3 -> {
                out[0] = z;
                out[1] = w - 1 - x;
            }
            default -> {
                out[0] = x;
                out[1] = z;
            }
        }
    }

    public static String rotationLabel(int rot) {
        return ((rot & 3) * 90) + "°";
    }

    public static String mirrorLabel(int mir) {
        return switch (mir) {
            case 1 -> "Left-Right";
            case 2 -> "Front-Back";
            default -> "None";
        };
    }
}
