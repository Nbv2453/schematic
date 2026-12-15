package dev.autoschematic.gui;

import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;

/**
 * Base of the scrolling settings pages. Subclasses describe sections and rows; this class lays them out,
 * scrolls them and only shows rows that fit completely into the viewport (no clipping artefacts).
 */
public abstract class SettingsScreen extends AsbScreen {

    private static final int ROW_H = 30;
    private static final int SECTION_H = 26;

    private record Row(String section, String label, String hint, Ui.Widget widget, int widgetW) {
        boolean isSection() {
            return section != null;
        }
    }

    private final List<Row> rows = new ArrayList<>();
    private double scroll;
    private double scrollTarget;
    private int contentHeight;

    protected SettingsScreen(GuiManager.Tab tab) {
        super(tab);
    }

    protected abstract void buildRows();

    @Override
    protected final void build() {
        rows.clear();
        scroll = 0;
        scrollTarget = 0;
        buildRows();
        contentHeight = 0;
        for (Row r : rows) {
            contentHeight += r.isSection() ? SECTION_H : ROW_H;
            if (r.widget != null) {
                widgets.add(r.widget);
            }
        }
    }

    protected final void section(String title) {
        rows.add(new Row(title, null, null, null, 0));
    }

    protected final void row(String label, String hint, Ui.Widget widget, int widgetW) {
        rows.add(new Row(null, label, hint, widget, widgetW));
    }

    protected final void row(String label, Ui.Widget widget) {
        row(label, null, widget, 200);
    }

    @Override
    protected void renderContent(GuiGraphics g, int mx, int my, float dt) {
        double maxScroll = Math.max(0, contentHeight - ch);
        scrollTarget = Math.max(0, Math.min(maxScroll, scrollTarget));
        scroll += (scrollTarget - scroll) * Math.min(1f, dt * 16f);
        if (Math.abs(scrollTarget - scroll) < 0.05) {
            scroll = scrollTarget;
        }

        int y = cy - (int) Math.round(scroll);
        for (Row r : rows) {
            int h = r.isSection() ? SECTION_H : ROW_H;
            boolean fits = y >= cy && y + h <= cy + ch;
            if (r.widget != null) {
                r.widget.visible = fits;
                int ww = Math.min(r.widgetW, cw - 150);
                r.widget.bounds(cx + cw - ww - 10, y + 5, ww, ROW_H - 10);
            }
            if (fits) {
                if (r.isSection()) {
                    Draw.text(g, font, r.section.toUpperCase(), cx, y + 12, Theme.accent());
                    g.fillGradient(cx + font.width(r.section) + 14, y + 16, cx + cw, y + 17,
                            Draw.a(Draw.withAlpha(Theme.accent(), 70)), Draw.a(Draw.withAlpha(Theme.accent(), 0)));
                } else {
                    boolean hot = mx >= cx && mx < cx + cw && my >= y && my < y + ROW_H;
                    Draw.round(g, cx, y + 1, cx + cw, y + ROW_H - 1, 5, hot ? Theme.CARD_HI : Theme.CARD);
                    Draw.text(g, font, r.label, cx + 10, y + (r.hint != null ? 5 : 11), Theme.TEXT);
                    if (r.hint != null) {
                        Draw.text(g, font, Draw.fit(font, r.hint, cw - Math.min(r.widgetW, cw - 150) - 30), cx + 10, y + 17, Theme.SUB);
                    }
                }
            }
            y += h;
        }

        if (maxScroll > 0) {
            int trackH = ch;
            int thumbH = Math.max(20, (int) (trackH * (ch / (double) contentHeight)));
            int thumbY = cy + (int) ((trackH - thumbH) * (scroll / maxScroll));
            Draw.round(g, cx + cw + 5, cy, cx + cw + 8, cy + trackH, 1, Theme.TRACK);
            Draw.round(g, cx + cw + 5, thumbY, cx + cw + 8, thumbY + thumbH, 1, Theme.accent());
        }
    }

    @Override
    protected void contentScroll(double mx, double my, double amount) {
        scrollTarget -= amount * 36;
    }
}
