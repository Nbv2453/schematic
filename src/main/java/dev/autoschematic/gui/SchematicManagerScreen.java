package dev.autoschematic.gui;

import dev.autoschematic.build.AutoBuilder;
import dev.autoschematic.schematic.Schematic;
import dev.autoschematic.schematic.SchematicManager;
import dev.autoschematic.schematic.SchematicManager.Entry;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Lists all schematic files with search, select / load / unload / reload and a top-down preview with layer cut. */
public final class SchematicManagerScreen extends AsbScreen {

    private static final int ITEM_H = 30;

    private final PreviewRenderer preview = new PreviewRenderer();
    private final List<Entry> filtered = new ArrayList<>();
    private Ui.TextField search;
    private Entry selected;
    private double scroll;
    private double scrollTarget;
    private int layer = -1; // -1 = no cut
    private int listX, listY, listW, listH;

    public SchematicManagerScreen() {
        super(GuiManager.Tab.SCHEMATICS);
    }

    @Override
    protected void build() {
        SchematicManager sm = SchematicManager.get();
        sm.refresh();
        selected = sm.active();

        listX = cx;
        listY = cy + 28;
        listW = (int) (cw * 0.5) - 6;
        listH = ch - 28;

        search = new Ui.TextField("Search schematics...", this::applyFilter);
        search.bounds(cx, cy, listW - 66, 22);
        widgets.add(search);
        widgets.add(new Ui.Button("Refresh", Ui.Kind.NEUTRAL, () -> {
            sm.refresh();
            applyFilter();
        }).bounds(cx + listW - 60, cy, 60, 22));

        int rx = cx + listW + 12;
        int rw = cw - listW - 12;
        int by = cy + ch - 24;
        int half = (rw - 6) / 2;
        widgets.add(new Ui.Button("Select", Ui.Kind.PRIMARY, () -> {
            if (selected != null) {
                sm.activate(selected);
            }
        }).when(() -> selected != null && !AutoBuilder.get().isActive() && sm.active() != selected)
                .bounds(rx, by - 28, half, 22));
        widgets.add(new Ui.Button("Unload", Ui.Kind.DANGER, sm::unload)
                .when(() -> sm.active() != null && !AutoBuilder.get().isActive())
                .bounds(rx + half + 6, by - 28, half, 22));
        widgets.add(new Ui.Button("Load preview", Ui.Kind.NEUTRAL, () -> {
            if (selected != null) {
                sm.load(selected);
            }
        }).when(() -> selected != null && selected.status() == SchematicManager.Status.NOT_LOADED)
                .bounds(rx, by, half, 22));
        widgets.add(new Ui.Button("Reload file", Ui.Kind.NEUTRAL, () -> {
            if (selected != null) {
                sm.reload(selected);
            }
        }).when(() -> selected != null && !(AutoBuilder.get().isActive() && selected == sm.active()))
                .bounds(rx + half + 6, by, half, 22));
        widgets.add(new Ui.Slider(0, () -> {
            Schematic s = selected != null ? selected.parsed() : null;
            return s != null ? s.sy : 0;
        }, 1, () -> layer < 0 ? 0 : layer + 1, v -> layer = (int) v - 1,
                v -> v < 1 ? "All" : "Y " + (int) v).bounds(rx, by - 54, rw, 20));

        applyFilter();
    }

    private void applyFilter() {
        filtered.clear();
        String q = search == null ? "" : search.text.toLowerCase(Locale.ROOT).trim();
        for (Entry e : SchematicManager.get().entries()) {
            if (q.isEmpty() || e.relative.toLowerCase(Locale.ROOT).contains(q)) {
                filtered.add(e);
            }
        }
        scrollTarget = 0;
        scroll = 0;
    }

    @Override
    protected void renderContent(GuiGraphics g, int mx, int my, float dt) {
        SchematicManager sm = SchematicManager.get();

        // --- list ---
        double maxScroll = Math.max(0, filtered.size() * ITEM_H - listH);
        scrollTarget = Math.max(0, Math.min(maxScroll, scrollTarget));
        scroll += (scrollTarget - scroll) * Math.min(1f, dt * 16f);

        if (filtered.isEmpty()) {
            String msg = sm.entries().isEmpty() ? "No .litematic / .schem files found" : "No matches";
            Draw.textCentered(g, font, msg, listX + listW / 2, listY + 24, Theme.SUB);
            if (sm.entries().isEmpty()) {
                Draw.textCentered(g, font, Draw.fit(font, sm.folder().toString(), listW - 10), listX + listW / 2, listY + 40, Theme.SUB);
            }
        }
        int y = listY - (int) Math.round(scroll);
        for (Entry e : filtered) {
            if (y >= listY && y + ITEM_H <= listY + listH) {
                boolean hot = mx >= listX && mx < listX + listW && my >= y && my < y + ITEM_H;
                boolean sel = e == selected;
                boolean act = e == sm.active();
                int bg = sel ? Draw.withAlpha(Theme.accent(), 55) : (hot ? Theme.CARD_HI : Theme.CARD);
                Draw.round(g, listX, y + 1, listX + listW, y + ITEM_H - 1, 5, bg);
                if (act) {
                    Draw.round(g, listX, y + 5, listX + 3, y + ITEM_H - 5, 1, Theme.OK);
                }
                Draw.text(g, font, Draw.fit(font, e.displayName, listW - 20), listX + 9, y + 6, Theme.TEXT);
                String sub = e.format() + "  " + humanSize(e.sizeBytes)
                        + switch (e.status()) {
                    case LOADING -> "  loading...";
                    case READY -> "  " + e.parsed().sx + "x" + e.parsed().sy + "x" + e.parsed().sz;
                    case ERROR -> "  error";
                    default -> "";
                } + (act ? "  [active]" : "");
                Draw.text(g, font, Draw.fit(font, sub, listW - 20), listX + 9, y + 17, e.status() == SchematicManager.Status.ERROR ? Theme.BAD : Theme.SUB);
            }
            y += ITEM_H;
        }
        if (maxScroll > 0) {
            int thumbH = Math.max(16, (int) (listH * (listH / (double) (filtered.size() * ITEM_H))));
            int thumbY = listY + (int) ((listH - thumbH) * (scroll / maxScroll));
            Draw.round(g, listX + listW + 2, thumbY, listX + listW + 5, thumbY + thumbH, 1, Theme.accent());
        }

        // --- details + preview ---
        int rx = cx + listW + 12;
        int rw = cw - listW - 12;
        Schematic s = selected != null ? selected.parsed() : null;
        preview.update(s, cfg.rotation, cfg.mirror, layer);
        int pvH = ch - 118;
        String empty = selected == null ? "Select a schematic"
                : selected.status() == SchematicManager.Status.ERROR ? "Load failed"
                : selected.status() == SchematicManager.Status.LOADING ? "Loading..." : "Press 'Load preview'";
        preview.render(g, font, rx, cy, rw, pvH, empty);

        int ty = cy + pvH + 6;
        if (selected != null) {
            if (selected.status() == SchematicManager.Status.ERROR) {
                Draw.text(g, font, Draw.fit(font, selected.error(), rw), rx, ty, Theme.BAD);
            } else if (s != null) {
                Draw.text(g, font, s.sx + " x " + s.sy + " x " + s.sz + "   " + s.nonAir + " blocks   " + (s.paletteSize() - 1) + " types", rx, ty, Theme.SUB);
                if (!s.warnings.isEmpty()) {
                    Draw.text(g, font, Draw.fit(font, s.warnings.get(0), rw), rx, ty + 11, Theme.WARN);
                }
            }
        }
    }

    private static String humanSize(long b) {
        if (b < 1024) {
            return b + " B";
        }
        if (b < 1024 * 1024) {
            return String.format("%.1f KB", b / 1024.0);
        }
        return String.format("%.1f MB", b / 1048576.0);
    }

    @Override
    protected boolean contentClick(double mx, double my, int button, boolean doubleClick) {
        if (button != 0 || mx < listX || mx >= listX + listW || my < listY || my >= listY + listH) {
            return false;
        }
        int idx = (int) ((my - listY + scroll) / ITEM_H);
        if (idx < 0 || idx >= filtered.size()) {
            return true;
        }
        Entry e = filtered.get(idx);
        selected = e;
        layer = -1;
        SchematicManager sm = SchematicManager.get();
        sm.load(e);
        if (doubleClick && !AutoBuilder.get().isActive()) {
            sm.activate(e);
        }
        return true;
    }

    @Override
    protected void contentScroll(double mx, double my, double amount) {
        scrollTarget -= amount * 30;
    }
}
