package dev.autoschematic.gui;

import dev.autoschematic.build.AutoBuilder;
import dev.autoschematic.config.BuilderConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Base class of all menu screens: animated dark panel with sidebar navigation, header, widget
 * dispatch and open/close animation. Subclasses provide the content area.
 */
public abstract class AsbScreen extends Screen {

    protected static final int SIDEBAR_W = 128;
    protected static final int HEADER_H = 40;
    private static final long OPEN_NS = 180_000_000L;
    private static final long CLOSE_NS = 140_000_000L;

    protected final BuilderConfig cfg = BuilderConfig.get();
    protected final GuiManager.Tab tab;
    protected final List<Ui.Widget> widgets = new ArrayList<>();

    /** Panel and content rectangles, computed in init(). */
    protected int px, py, pw, ph;
    protected int cx, cy, cw, ch;

    private final float[] navHover = new float[GuiManager.Tab.values().length];
    private final long openedAt = System.nanoTime();
    private final boolean instantOpen;
    private long closeStart;
    private long lastFrame = System.nanoTime();
    private boolean closing;
    private Ui.Widget dragging;

    protected AsbScreen(GuiManager.Tab tab) {
        super(Component.literal(tab.label()));
        this.tab = tab;
        this.instantOpen = GuiManager.consumeSkipFlag() || !cfg.animations;
    }

    /** Create widgets and position them inside the content rectangle. */
    protected abstract void build();

    /** Draw non-widget content (cards, text, previews). */
    protected abstract void renderContent(GuiGraphics g, int mx, int my, float dt);

    /** Click on non-widget content. Return true if consumed. */
    protected boolean contentClick(double mx, double my, int button, boolean doubleClick) {
        return false;
    }

    protected void contentScroll(double mx, double my, double amount) {
    }

    protected void renderWidgets(GuiGraphics g, int mx, int my, float dt) {
        for (Ui.Widget w : widgets) {
            w.render(g, font, mx, my, dt);
        }
    }

    @Override
    protected void init() {
        pw = Math.min(width - 20, 780);
        ph = Math.min(height - 20, 450);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        cx = px + SIDEBAR_W + 14;
        cy = py + HEADER_H + 12;
        cw = pw - SIDEBAR_W - 28;
        ch = ph - HEADER_H - 26;
        widgets.clear();
        widgets.add(new Ui.Button("x", Ui.Kind.NEUTRAL, this::onClose).bounds(px + pw - 30, py + 10, 20, 20));
        build();
    }

    // ------------------------------------------------------------------------------------------
    // Animation
    // ------------------------------------------------------------------------------------------

    private static float ease(float t) {
        float u = 1f - t;
        return 1f - u * u * u;
    }

    private float openAmount() {
        long now = System.nanoTime();
        if (closing) {
            return ease(1f - Math.min(1f, (now - closeStart) / (float) CLOSE_NS));
        }
        if (instantOpen) {
            return 1f;
        }
        return ease(Math.min(1f, (now - openedAt) / (float) OPEN_NS));
    }

    @Override
    public void onClose() {
        if (!cfg.animations) {
            super.onClose();
            return;
        }
        if (!closing) {
            closing = true;
            closeStart = System.nanoTime();
        }
    }

    @Override
    public void removed() {
        cfg.save();
        Ui.TextField.blur();
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ------------------------------------------------------------------------------------------
    // Rendering
    // ------------------------------------------------------------------------------------------

    @Override
    public void render(GuiGraphics g, int mx, int my, float partialTick) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - lastFrame) / 1e9f);
        lastFrame = now;

        float open = openAmount();
        if (closing && open <= 0.002f) {
            closing = false;
            super.onClose();
            return;
        }
        Draw.alpha = open;
        try {
            g.fill(0, 0, width, height, Draw.a(0xA0050610));
            float s = 0.94f + 0.06f * open;
            g.pose().pushMatrix();
            g.pose().translate(width / 2f, height / 2f);
            g.pose().scale(s, s);
            g.pose().translate(-width / 2f, -height / 2f);
            try {
                drawFrame(g, mx, my, dt);
                renderContent(g, mx, my, dt);
                renderWidgets(g, mx, my, dt);
            } finally {
                g.pose().popMatrix();
            }
        } finally {
            Draw.alpha = 1f;
        }
    }

    private void drawFrame(GuiGraphics g, int mx, int my, float dt) {
        Draw.shadow(g, px, py, px + pw, py + ph, 10, 9, 150);
        Draw.roundGradient(g, px, py, px + pw, py + ph, 10, Theme.panel(0x1B1E34), Theme.panel(0x0E1020));

        // sidebar (left corners rounded, right edge straight)
        int sbTop = Theme.panel(0x14162B);
        int sbBot = Theme.panel(0x0A0B17);
        Draw.roundGradient(g, px, py, px + SIDEBAR_W + 12, py + ph, 10, sbTop, sbBot);
        g.fillGradient(px + SIDEBAR_W, py, px + SIDEBAR_W + 12, py + ph, Draw.a(Theme.panel(0x1A1D33)), Draw.a(Theme.panel(0x0E1020)));
        g.fillGradient(px + SIDEBAR_W, py + 10, px + SIDEBAR_W + 1, py + ph - 10,
                Draw.a(Draw.withAlpha(Theme.accent(), 90)), Draw.a(Draw.withAlpha(Theme.accent(), 10)));

        // brand
        Draw.textScaled(g, font, "AUTO", px + 14, py + 12, 1.3f, Theme.accent());
        Draw.textScaled(g, font, "SCHEMATIC BUILDER", px + 14, py + 26, 0.8f, Theme.SUB);

        // navigation
        GuiManager.Tab[] tabs = GuiManager.Tab.values();
        for (int i = 0; i < tabs.length; i++) {
            int ny = navY(i);
            boolean hot = mx >= px + 8 && mx < px + SIDEBAR_W - 8 && my >= ny && my < ny + 28;
            navHover[i] += ((hot ? 1f : 0f) - navHover[i]) * Math.min(1f, dt * 14f);
            boolean active = tabs[i] == tab;
            if (active) {
                Draw.round(g, px + 8, ny, px + SIDEBAR_W - 8, ny + 28, 6, Draw.withAlpha(Theme.accent(), 48));
                Draw.round(g, px + 8, ny + 6, px + 11, ny + 22, 1, Theme.accent());
            } else if (navHover[i] > 0.01f) {
                Draw.round(g, px + 8, ny, px + SIDEBAR_W - 8, ny + 28, 6, Draw.withAlpha(0xFFFFFF, (int) (22 * navHover[i])));
            }
            Draw.text(g, font, tabs[i].label(), px + 20 + Math.round(2 * navHover[i]), ny + 10,
                    active ? Theme.TEXT : Draw.mix(Theme.SUB, Theme.TEXT, navHover[i]));
        }

        // builder status chip
        AutoBuilder b = AutoBuilder.get();
        int chipY = py + ph - 46;
        Draw.round(g, px + 8, chipY, px + SIDEBAR_W - 8, chipY + 36, 6, Theme.CARD);
        int dot = switch (b.state()) {
            case RUNNING -> Theme.OK;
            case PAUSED -> Theme.WARN;
            case ABORTED -> Theme.BAD;
            case FINISHED -> Theme.accent();
            default -> Theme.SUB;
        };
        Draw.round(g, px + 16, chipY + 9, px + 22, chipY + 15, 3, dot);
        Draw.text(g, font, b.state().label(), px + 28, chipY + 8, Theme.TEXT);
        String pct = b.state() == AutoBuilder.State.IDLE ? "No build" : String.format("%.1f%%", b.progress().percent());
        Draw.text(g, font, pct, px + 16, chipY + 22, Theme.SUB);

        // header
        Draw.textScaled(g, font, tab.label(), cx, py + 14, 1.35f, Theme.TEXT);
        g.fillGradient(cx, py + HEADER_H, cx + cw, py + HEADER_H + 1,
                Draw.a(Draw.withAlpha(Theme.accent(), 160)), Draw.a(Draw.withAlpha(Theme.accent(), 0)));
    }

    private int navY(int i) {
        return py + 58 + i * 32;
    }

    // ------------------------------------------------------------------------------------------
    // Input (Minecraft 1.21.9+ event based signatures)
    // ------------------------------------------------------------------------------------------

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (closing) {
            return true;
        }
        double mx = event.x();
        double my = event.y();
        int button = event.button();
        boolean shift = event.hasShiftDown();

        Ui.TextField.blur();
        if (button == 0) {
            GuiManager.Tab[] tabs = GuiManager.Tab.values();
            for (int i = 0; i < tabs.length; i++) {
                int ny = navY(i);
                if (mx >= px + 8 && mx < px + SIDEBAR_W - 8 && my >= ny && my < ny + 28) {
                    if (tabs[i] != tab) {
                        GuiManager.switchTab(tabs[i]);
                    }
                    return true;
                }
            }
        }
        for (int i = widgets.size() - 1; i >= 0; i--) {
            Ui.Widget w = widgets.get(i);
            if (w.visible && w.enabled.getAsBoolean() && w.contains(mx, my) && w.click(mx, my, button, shift)) {
                dragging = w;
                return true;
            }
        }
        if (contentClick(mx, my, button, doubleClick)) {
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging != null) {
            dragging.drag(event.x(), event.y());
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (dragging != null) {
            dragging.release(event.x(), event.y(), event.button());
            dragging = null;
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        contentScroll(mx, my, scrollY);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        for (Ui.Widget w : widgets) {
            if (w.key(event.key())) {
                return true;
            }
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        String s = event.codepointAsString();
        for (Ui.Widget w : widgets) {
            if (w.typed(s)) {
                return true;
            }
        }
        return super.charTyped(event);
    }
}
