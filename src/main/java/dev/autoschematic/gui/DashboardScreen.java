package dev.autoschematic.gui;

import dev.autoschematic.build.AutoBuilder;
import dev.autoschematic.build.ProgressTracker;
import dev.autoschematic.schematic.Schematic;
import dev.autoschematic.schematic.SchematicManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Overview: selected schematic, live progress, block counters, missing materials and Start / Pause / Stop. */
public final class DashboardScreen extends AsbScreen {

    private final PreviewRenderer preview = new PreviewRenderer();
    private String message = "";
    private long messageAt;
    private float shownPercent;

    public DashboardScreen() {
        super(GuiManager.Tab.DASHBOARD);
    }

    @Override
    protected void build() {
        AutoBuilder b = AutoBuilder.get();
        int bw = (cw - 20) / 3;
        int by = cy + ch - 28;

        widgets.add(new Ui.Button(
                () -> b.state() == AutoBuilder.State.PAUSED ? "Resume" : "Start",
                Ui.Kind.PRIMARY, this::startOrResume)
                .when(() -> b.state() == AutoBuilder.State.PAUSED
                        || (!b.isActive() && SchematicManager.get().activeSchematic() != null))
                .bounds(cx, by, bw, 26));
        widgets.add(new Ui.Button("Pause", Ui.Kind.NEUTRAL, b::pause)
                .when(() -> b.state() == AutoBuilder.State.RUNNING)
                .bounds(cx + bw + 10, by, bw, 26));
        widgets.add(new Ui.Button("Stop", Ui.Kind.DANGER, b::stop)
                .when(b::isActive)
                .bounds(cx + (bw + 10) * 2, by, bw, 26));
    }

    private void startOrResume() {
        AutoBuilder b = AutoBuilder.get();
        if (b.state() == AutoBuilder.State.PAUSED) {
            b.resume();
            return;
        }
        String err = b.start(Minecraft.getInstance());
        if (err != null) {
            message = err;
            messageAt = System.currentTimeMillis();
        }
    }

    @Override
    protected void renderContent(GuiGraphics g, int mx, int my, float dt) {
        AutoBuilder b = AutoBuilder.get();
        ProgressTracker pt = b.progress();
        SchematicManager sm = SchematicManager.get();
        SchematicManager.Entry entry = sm.active();
        Schematic s = sm.activeSchematic();

        // --- schematic card ---
        int cardH = 92;
        Draw.round(g, cx, cy, cx + cw, cy + cardH, 8, Theme.CARD);
        int pvSize = cardH - 16;
        preview.update(s, cfg.rotation, cfg.mirror, -1);
        preview.render(g, font, cx + 8, cy + 8, pvSize, pvSize, entry == null ? "-" : "...");

        int tx = cx + pvSize + 20;
        if (entry == null) {
            Draw.text(g, font, "No schematic selected", tx, cy + 14, Theme.TEXT);
            Draw.text(g, font, "Open the Schematic Manager to pick one.", tx, cy + 30, Theme.SUB);
            Draw.text(g, font, "Folder: " + Draw.fit(font, sm.folder().toString(), cw - pvSize - 40), tx, cy + 46, Theme.SUB);
        } else {
            Draw.textScaled(g, font, Draw.fit(font, entry.displayName, (int) ((cw - pvSize - 30) / 1.25f)), tx, cy + 12, 1.25f, Theme.TEXT);
            switch (entry.status()) {
                case LOADING -> Draw.text(g, font, "Loading...", tx, cy + 32, Theme.WARN);
                case ERROR -> Draw.text(g, font, Draw.fit(font, "Error: " + entry.error(), cw - pvSize - 40), tx, cy + 32, Theme.BAD);
                case READY -> {
                    Draw.text(g, font, s.sx + " x " + s.sy + " x " + s.sz + "   " + entry.format(), tx, cy + 32, Theme.SUB);
                    Draw.text(g, font, "Origin " + cfg.originX + ", " + cfg.originY + ", " + cfg.originZ
                            + "   Rot " + cfg.rotation * 90 + "°", tx, cy + 46, Theme.SUB);
                    if (!s.warnings.isEmpty()) {
                        Draw.text(g, font, Draw.fit(font, s.warnings.get(0), cw - pvSize - 40), tx, cy + 62, Theme.WARN);
                    }
                }
                default -> Draw.text(g, font, "Not loaded", tx, cy + 32, Theme.SUB);
            }
        }

        // --- progress ---
        int py2 = cy + cardH + 10;
        float target = (float) pt.percent();
        shownPercent += (target - shownPercent) * Math.min(1f, dt * 8f);
        if (Math.abs(target - shownPercent) < 0.05f) {
            shownPercent = target;
        }
        Draw.text(g, font, "Progress", cx, py2, Theme.SUB);
        Draw.textRight(g, font, String.format("%.1f%%", shownPercent), cx + cw, py2, Theme.TEXT);
        int barY = py2 + 12;
        Draw.round(g, cx, barY, cx + cw, barY + 10, 5, Theme.TRACK);
        int fill = Math.round(cw * shownPercent / 100f);
        if (fill > 0) {
            Draw.roundGradient(g, cx, barY, cx + Math.max(8, fill), barY + 10, 5, Theme.accent(), Theme.accentDark());
        }

        // --- counters ---
        int total = pt.total > 0 ? pt.total : (s != null ? (int) Math.min(Integer.MAX_VALUE, s.nonAir) : 0);
        int remaining = pt.total > 0 ? pt.remaining() : total;
        int sy = barY + 20;
        int cwid = (cw - 24) / 4;
        stat(g, cx, sy, cwid, "Required", String.valueOf(total), Theme.TEXT);
        stat(g, cx + (cwid + 8), sy, cwid, "Placed", String.valueOf(pt.placed), Theme.OK);
        stat(g, cx + (cwid + 8) * 2, sy, cwid, "Remaining", String.valueOf(remaining), Theme.accent());
        stat(g, cx + (cwid + 8) * 3, sy, cwid, "Failed", String.valueOf(pt.failed), pt.failed > 0 ? Theme.BAD : Theme.SUB);

        // --- status / speed ---
        int iy = sy + 46;
        Draw.text(g, font, "Status: " + Draw.fit(font, b.state().label() + (b.isActive() || b.state() != AutoBuilder.State.IDLE ? " - " + b.status() : ""), cw - 70), cx, iy, Theme.TEXT);
        if (b.state() == AutoBuilder.State.RUNNING) {
            Draw.text(g, font, String.format("%.1f blocks/s   ETA %s   elapsed %s", pt.rate(),
                    ProgressTracker.formatDuration(pt.etaSeconds()), ProgressTracker.formatDuration(pt.elapsedSeconds())),
                    cx, iy + 13, Theme.SUB);
        } else {
            Draw.text(g, font, "Speed " + cfg.effectiveSpeed() + " blocks/s   Errors " + b.errors(), cx, iy + 13, Theme.SUB);
        }

        // --- missing materials ---
        List<AutoBuilder.MaterialLine> missing = b.missingMaterials(Minecraft.getInstance());
        int my2 = iy + 30;
        if (!missing.isEmpty()) {
            Draw.text(g, font, "Missing materials", cx, my2, Theme.WARN);
            int shown = Math.min(missing.size(), Math.max(0, (cy + ch - 36 - my2 - 12) / 12));
            for (int i = 0; i < shown; i++) {
                AutoBuilder.MaterialLine m = missing.get(i);
                String name = new ItemStack(m.item()).getHoverName().getString();
                Draw.text(g, font, Draw.fit(font, name, cw - 90), cx + 8, my2 + 12 + i * 12, Theme.SUB);
                Draw.textRight(g, font, m.have() + " / " + m.need(), cx + cw, my2 + 12 + i * 12, Theme.TEXT);
            }
        }

        if (!message.isEmpty() && System.currentTimeMillis() - messageAt < 3500) {
            Draw.textRight(g, font, message, px + pw - 40, py + 16, Theme.BAD);
        }
    }

    private void stat(GuiGraphics g, int x, int y, int w, String label, String value, int color) {
        Draw.round(g, x, y, x + w, y + 38, 6, Theme.CARD);
        Draw.text(g, font, label, x + 8, y + 7, Theme.SUB);
        Draw.textScaled(g, font, value, x + 8, y + 20, 1.2f, color);
    }
}
