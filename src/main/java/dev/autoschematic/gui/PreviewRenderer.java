package dev.autoschematic.gui;

import dev.autoschematic.schematic.Schematic;
import dev.autoschematic.schematic.SchematicTransform;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Arrays;

/**
 * Top-down map preview of a schematic using the real block map colours, honouring the configured
 * rotation / mirroring. With a layer selected it shows a cut view up to that layer and highlights it.
 * The pixel grid is rebuilt only when schematic, transform or layer change.
 */
public final class PreviewRenderer {

    private static final int MAX_CELLS = 96;

    private Schematic src;
    private int rot = -1;
    private int mir = -1;
    private int layer = -2;
    private int gw;
    private int gh;
    private int[] pix;

    /** @param layer -1 for the full top view, otherwise the 0-based layer to cut at */
    public void update(Schematic s, int rot, int mir, int layer) {
        if (s == src && rot == this.rot && mir == this.mir && layer == this.layer) {
            return;
        }
        this.src = s;
        this.rot = rot;
        this.mir = mir;
        this.layer = layer;
        rebuild();
    }

    private void rebuild() {
        if (src == null) {
            pix = null;
            return;
        }
        int tw = SchematicTransform.width(src.sx, src.sz, rot);
        int td = SchematicTransform.depth(src.sx, src.sz, rot);
        int stride = Math.max(1, (int) Math.ceil(Math.max(tw, td) / (double) MAX_CELLS));
        gw = (tw + stride - 1) / stride;
        gh = (td + stride - 1) / stride;
        pix = new int[gw * gh];
        int[] ymax = new int[gw * gh];
        Arrays.fill(ymax, -1);

        int top = layer < 0 ? src.sy - 1 : Math.min(src.sy - 1, layer);
        int[] mapColor = new int[src.paletteSize()];
        for (int i = 1; i < mapColor.length; i++) {
            BlockState st = src.state(i);
            int rgb = st.getBlock().defaultMapColor().col;
            mapColor[i] = rgb == 0 ? 0x8899AA : rgb;
        }

        int[] o = new int[2];
        for (int x = 0; x < src.sx; x++) {
            for (int z = 0; z < src.sz; z++) {
                SchematicTransform.map(x, z, src.sx, src.sz, rot, mir, o);
                int cell = (o[1] / stride) * gw + (o[0] / stride);
                for (int y = top; y > ymax[cell]; y--) {
                    int v = src.data[src.index(x, y, z)];
                    if (v != 0) {
                        ymax[cell] = y;
                        pix[cell] = shade(mapColor[v], y);
                        break;
                    }
                }
            }
        }
    }

    private int shade(int rgb, int y) {
        float f = 0.55f + 0.45f * (y / (float) Math.max(1, src.sy - 1));
        if (layer >= 0 && y == layer) {
            f = Math.min(1.25f, f + 0.3f);
        }
        int r = Math.min(255, (int) (((rgb >> 16) & 0xFF) * f));
        int g = Math.min(255, (int) (((rgb >> 8) & 0xFF) * f));
        int b = Math.min(255, (int) ((rgb & 0xFF) * f));
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    public void render(GuiGraphics g, Font font, int x, int y, int w, int h, String emptyText) {
        Draw.round(g, x, y, x + w, y + h, 6, 0xFF0F1120);
        if (pix == null) {
            Draw.textCentered(g, font, emptyText, x + w / 2, y + h / 2 - 4, Theme.SUB);
            return;
        }
        int cs = Math.max(1, Math.min((w - 10) / gw, (h - 10) / gh));
        int ox = x + (w - gw * cs) / 2;
        int oy = y + (h - gh * cs) / 2;
        for (int gz = 0; gz < gh; gz++) {
            for (int gx = 0; gx < gw; gx++) {
                int c = pix[gz * gw + gx];
                if (c != 0) {
                    g.fill(ox + gx * cs, oy + gz * cs, ox + (gx + 1) * cs, oy + (gz + 1) * cs, Draw.a(c));
                }
            }
        }
        Draw.textCentered(g, font, "N", x + w / 2, y + 3, Theme.SUB);
    }
}
