package dev.autoschematic.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

/**
 * Small retained widget set for the custom UI: button, toggle, slider, cycle selector, stepper and
 * text field. All widgets animate hover state and draw rounded dark-theme visuals.
 */
public final class Ui {

    private Ui() {
    }

    @FunctionalInterface
    public interface DoubleConsumer2 {
        void accept(double v);
    }

    @FunctionalInterface
    public interface DoubleFormat {
        String format(double v);
    }

    public abstract static class Widget {
        public int x, y, w, h;
        public boolean visible = true;
        public BooleanSupplier enabled = () -> true;
        public float hover;

        public Widget bounds(int x, int y, int w, int h) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            return this;
        }

        public boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }

        public final void render(GuiGraphics g, Font f, int mx, int my, float dt) {
            if (!visible) {
                return;
            }
            float target = enabled.getAsBoolean() && contains(mx, my) ? 1f : 0f;
            hover += (target - hover) * Math.min(1f, dt * 14f);
            draw(g, f, mx, my, dt);
        }

        protected abstract void draw(GuiGraphics g, Font f, int mx, int my, float dt);

        /** @return true if the click was consumed */
        public boolean click(double mx, double my, int button, boolean shift) {
            return false;
        }

        public void release(double mx, double my, int button) {
        }

        public void drag(double mx, double my) {
        }

        public boolean key(int keyCode) {
            return false;
        }

        public boolean typed(String text) {
            return false;
        }
    }

    // ------------------------------------------------------------------------------------------

    public enum Kind { PRIMARY, DANGER, NEUTRAL }

    public static class Button extends Widget {
        private final Supplier<String> label;
        private final Runnable action;
        private final Kind kind;

        public Button(String label, Kind kind, Runnable action) {
            this(() -> label, kind, action);
        }

        public Button(Supplier<String> label, Kind kind, Runnable action) {
            this.label = label;
            this.kind = kind;
            this.action = action;
        }

        public Button when(BooleanSupplier cond) {
            this.enabled = cond;
            return this;
        }

        @Override
        protected void draw(GuiGraphics g, Font f, int mx, int my, float dt) {
            boolean on = enabled.getAsBoolean();
            int base = switch (kind) {
                case PRIMARY -> Theme.accentDark();
                case DANGER -> 0xFFB83A40;
                default -> Theme.CARD_HI;
            };
            int top = Draw.mix(base, 0xFFFFFFFF, 0.10f + 0.12f * hover);
            int bottom = Draw.mix(base, 0xFF000000, 0.10f - 0.04f * hover);
            if (!on) {
                top = Draw.mix(top, 0xFF1A1D2E, 0.65f);
                bottom = Draw.mix(bottom, 0xFF1A1D2E, 0.65f);
            }
            Draw.shadow(g, x, y, x + w, y + h, 4, 3, 60);
            Draw.roundGradient(g, x, y, x + w, y + h, 4, top, bottom);
            String s = Draw.fit(f, label.get(), w - 8);
            Draw.textCentered(g, f, s, x + w / 2, y + (h - 8) / 2, on ? 0xFFFFFFFF : 0xFF7A7F9A);
        }

        @Override
        public boolean click(double mx, double my, int button, boolean shift) {
            if (button == 0 && enabled.getAsBoolean()) {
                action.run();
                return true;
            }
            return false;
        }
    }

    // ------------------------------------------------------------------------------------------

    public static class Toggle extends Widget {
        private final BooleanSupplier get;
        private final Consumer<Boolean> set;
        private float pos = -1f;

        public Toggle(BooleanSupplier get, Consumer<Boolean> set) {
            this.get = get;
            this.set = set;
        }

        @Override
        protected void draw(GuiGraphics g, Font f, int mx, int my, float dt) {
            boolean on = get.getAsBoolean();
            if (pos < 0) {
                pos = on ? 1f : 0f;
            }
            pos += ((on ? 1f : 0f) - pos) * Math.min(1f, dt * 16f);
            int tw = 34, th = 16;
            int tx = x + w - tw, ty = y + (h - th) / 2;
            int off = Draw.mix(Theme.TRACK, 0xFFFFFFFF, 0.08f * hover);
            Draw.round(g, tx, ty, tx + tw, ty + th, 8, Draw.mix(off, Theme.accent(), pos));
            int kx = tx + 2 + Math.round((tw - th) * pos);
            Draw.round(g, kx, ty + 2, kx + th - 4, ty + th - 2, 6, 0xFFFFFFFF);
            Draw.textRight(g, f, on ? "ON" : "OFF", tx - 6, y + (h - 8) / 2, on ? Theme.accent() : Theme.SUB);
        }

        @Override
        public boolean click(double mx, double my, int button, boolean shift) {
            if (button == 0) {
                set.accept(!get.getAsBoolean());
                return true;
            }
            return false;
        }
    }

    // ------------------------------------------------------------------------------------------

    public static class Slider extends Widget {
        private static final int VALUE_W = 46;
        private final double min, step;
        private final DoubleSupplier maxSupplier;
        private final DoubleSupplier get;
        private final DoubleConsumer2 set;
        private final DoubleFormat fmt;
        private boolean dragging;

        public Slider(double min, double max, double step, DoubleSupplier get, DoubleConsumer2 set, DoubleFormat fmt) {
            this(min, () -> max, step, get, set, fmt);
        }

        /** Slider whose upper bound can change at runtime (e.g. the height of the loaded schematic). */
        public Slider(double min, DoubleSupplier maxSupplier, double step, DoubleSupplier get, DoubleConsumer2 set, DoubleFormat fmt) {
            this.min = min;
            this.maxSupplier = maxSupplier;
            this.step = step;
            this.get = get;
            this.set = set;
            this.fmt = fmt;
        }

        private int barX() {
            return x;
        }

        private int barW() {
            return Math.max(10, w - VALUE_W - 8);
        }

        @Override
        protected void draw(GuiGraphics g, Font f, int mx, int my, float dt) {
            double max = Math.max(min, maxSupplier.getAsDouble());
            double v = Math.max(min, Math.min(max, get.getAsDouble()));
            float t = max > min ? (float) ((v - min) / (max - min)) : 0f;
            int cy = y + h / 2;
            int bx = barX(), bw = barW();
            Draw.round(g, bx, cy - 2, bx + bw, cy + 2, 2, Theme.TRACK);
            int fillW = Math.round(bw * t);
            if (fillW > 0) {
                Draw.round(g, bx, cy - 2, bx + Math.max(4, fillW), cy + 2, 2, Theme.accent());
            }
            float grow = (dragging ? 1f : hover);
            int kr = 5 + Math.round(grow);
            int kx = bx + fillW;
            Draw.shadow(g, kx - kr, cy - kr, kx + kr, cy + kr, kr, 2, 70);
            Draw.round(g, kx - kr, cy - kr, kx + kr, cy + kr, kr, 0xFFFFFFFF);
            Draw.textRight(g, f, fmt.format(v), x + w, cy - 4, Theme.TEXT);
        }

        private void setFromMouse(double mx) {
            double max = Math.max(min, maxSupplier.getAsDouble());
            double t = (mx - barX()) / barW();
            t = Math.max(0, Math.min(1, t));
            double v = min + (max - min) * t;
            if (step > 0) {
                v = Math.round((v - min) / step) * step + min;
            }
            v = Math.max(min, Math.min(max, v));
            set.accept(v);
        }

        @Override
        public boolean click(double mx, double my, int button, boolean shift) {
            if (button == 0 && mx <= x + barW() + 6) {
                dragging = true;
                setFromMouse(mx);
                return true;
            }
            return false;
        }

        @Override
        public void drag(double mx, double my) {
            if (dragging) {
                setFromMouse(mx);
            }
        }

        @Override
        public void release(double mx, double my, int button) {
            dragging = false;
        }
    }

    // ------------------------------------------------------------------------------------------

    public static class Cycle extends Widget {
        private final Supplier<String> label;
        private final Runnable prev, next;

        public Cycle(Supplier<String> label, Runnable prev, Runnable next) {
            this.label = label;
            this.prev = prev;
            this.next = next;
        }

        @Override
        protected void draw(GuiGraphics g, Font f, int mx, int my, float dt) {
            Draw.round(g, x, y, x + w, y + h, 4, Draw.mix(Theme.CARD_HI, 0xFFFFFFFF, 0.05f * hover));
            boolean leftHot = hover > 0.01f && mx < x + 18;
            boolean rightHot = hover > 0.01f && mx >= x + w - 18;
            Draw.text(g, f, "<", x + 7, y + (h - 8) / 2, leftHot ? Theme.accent() : Theme.SUB);
            Draw.text(g, f, ">", x + w - 13, y + (h - 8) / 2, rightHot ? Theme.accent() : Theme.SUB);
            Draw.textCentered(g, f, Draw.fit(f, label.get(), w - 40), x + w / 2, y + (h - 8) / 2, Theme.TEXT);
        }

        @Override
        public boolean click(double mx, double my, int button, boolean shift) {
            if (button == 0) {
                if (mx < x + w / 3.0) {
                    prev.run();
                } else {
                    next.run();
                }
                return true;
            }
            return false;
        }
    }

    // ------------------------------------------------------------------------------------------

    public static class Stepper extends Widget {
        private final Supplier<String> label;
        private final java.util.function.IntConsumer change;

        /** {@code change} receives +1 / -1 (or +-10 with Shift). */
        public Stepper(Supplier<String> label, java.util.function.IntConsumer change) {
            this.label = label;
            this.change = change;
        }

        @Override
        protected void draw(GuiGraphics g, Font f, int mx, int my, float dt) {
            Draw.round(g, x, y, x + w, y + h, 4, Theme.CARD_HI);
            boolean l = hover > 0.01f && mx < x + 14;
            boolean r = hover > 0.01f && mx >= x + w - 14;
            if (l) {
                Draw.round(g, x, y, x + 14, y + h, 4, Theme.accentDark());
            }
            if (r) {
                Draw.round(g, x + w - 14, y, x + w, y + h, 4, Theme.accentDark());
            }
            Draw.textCentered(g, f, "-", x + 7, y + (h - 8) / 2, Theme.TEXT);
            Draw.textCentered(g, f, "+", x + w - 7, y + (h - 8) / 2, Theme.TEXT);
            Draw.textCentered(g, f, label.get(), x + w / 2, y + (h - 8) / 2, Theme.TEXT);
        }

        @Override
        public boolean click(double mx, double my, int button, boolean shift) {
            if (button != 0) {
                return false;
            }
            int amount = shift ? 10 : 1;
            if (mx < x + w / 2.0) {
                change.accept(-amount);
            } else {
                change.accept(amount);
            }
            return true;
        }
    }

    // ------------------------------------------------------------------------------------------

    public static class TextField extends Widget {
        private static TextField focused;
        private final String placeholder;
        private final Runnable onChange;
        public String text = "";

        public TextField(String placeholder, Runnable onChange) {
            this.placeholder = placeholder;
            this.onChange = onChange;
        }

        public static void blur() {
            focused = null;
        }

        public boolean isFocused() {
            return focused == this;
        }

        @Override
        protected void draw(GuiGraphics g, Font f, int mx, int my, float dt) {
            boolean foc = isFocused();
            Draw.round(g, x, y, x + w, y + h, 4, foc ? Theme.accent() : Theme.TRACK);
            Draw.round(g, x + 1, y + 1, x + w - 1, y + h - 1, 4, Draw.mix(0xFF171A2C, 0xFF20243C, hover));
            int ty = y + (h - 8) / 2;
            if (text.isEmpty() && !foc) {
                Draw.text(g, f, placeholder, x + 7, ty, Theme.SUB);
            } else {
                String shown = Draw.fit(f, text, w - 18);
                Draw.text(g, f, shown, x + 7, ty, Theme.TEXT);
                if (foc && (System.currentTimeMillis() / 500) % 2 == 0) {
                    Draw.rect(g, x + 8 + f.width(shown), ty - 1, x + 9 + f.width(shown), ty + 9, Theme.accent());
                }
            }
        }

        @Override
        public boolean click(double mx, double my, int button, boolean shift) {
            if (button == 0) {
                focused = this;
                return true;
            }
            return false;
        }

        @Override
        public boolean key(int keyCode) {
            if (!isFocused()) {
                return false;
            }
            if (keyCode == 259) { // GLFW_KEY_BACKSPACE
                if (!text.isEmpty()) {
                    text = text.substring(0, text.length() - 1);
                    onChange.run();
                }
                return true;
            }
            if (keyCode == 256 || keyCode == 257) { // ESC / ENTER: leave the field
                focused = null;
                return keyCode == 256;
            }
            return false;
        }

        @Override
        public boolean typed(String s) {
            if (!isFocused() || s.isEmpty() || Character.isISOControl(s.codePointAt(0)) || text.length() > 48) {
                return false;
            }
            text += s;
            onChange.run();
            return true;
        }
    }
}
