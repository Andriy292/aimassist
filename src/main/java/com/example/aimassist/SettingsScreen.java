package com.example.aimassist;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.LiteralText;
import net.minecraft.text.Text;

import java.util.function.Consumer;
import java.util.function.Supplier;

public class SettingsScreen extends Screen {
    private final Screen parent;

    public SettingsScreen(Screen parent) {
        super(new LiteralText("Aim Assist"));
        this.parent = parent;
    }

    private static class Slider extends SliderWidget {
        final String name; final double min, max; final Consumer<Double> set;
        Slider(int x, int y, int w, String name, double min, double max, double cur, Consumer<Double> set) {
            super(x, y, w, 20, LiteralText.EMPTY, (cur - min) / (max - min));
            this.name = name; this.min = min; this.max = max; this.set = set;
            updateMessage();
        }
        private double val() { return min + (max - min) * value; }
        @Override protected void updateMessage() {
            setMessage(new LiteralText(name + ": " + String.format("%.2f", val())));
        }
        @Override protected void applyValue() { set.accept(val()); }
    }

    private void toggle(int x, int y, int w, String name, Supplier<Boolean> get, Consumer<Boolean> set) {
        addButton(new ButtonWidget(x, y, w, 20, label(name, get.get()), b -> {
            set.accept(!get.get());
            b.setMessage(label(name, get.get()));
        }));
    }
    private static Text label(String n, boolean v) { return new LiteralText(n + ": " + (v ? "ON" : "OFF")); }

    @Override
    protected void init() {
        Config c = Config.I;
        // Две колонки — помещается даже на маленьком экране телефона
        int w = 150, gap = 8;
        int lx = width / 2 - w - gap / 2, rx = width / 2 + gap / 2;
        int y = Math.max(24, height / 2 - 60);

        toggle(lx, y, w, "Aim Assist", () -> c.enabled, v -> c.enabled = v);
        addButton(new Slider(lx, y + 24, w, "Range", 1, 6, c.range, v -> c.range = v));
        addButton(new Slider(lx, y + 48, w, "FOV", 10, 360, c.fov, v -> c.fov = v));
        addButton(new Slider(lx, y + 72, w, "Speed", 0.02, 1, c.speed, v -> c.speed = v));

        toggle(rx, y, w, "Players", () -> c.players, v -> c.players = v);
        toggle(rx, y + 24, w, "Mobs", () -> c.mobs, v -> c.mobs = v);
        toggle(rx, y + 48, w, "Visible only", () -> c.visibleOnly, v -> c.visibleOnly = v);
        toggle(rx, y + 72, w, "Only on attack", () -> c.onlyWhileAttacking, v -> c.onlyWhileAttacking = v);

        addButton(new ButtonWidget(width / 2 - 100, y + 102, 200, 20, new LiteralText("Done"), b -> onClose()));
    }

    @Override
    public void render(MatrixStack m, int mx, int my, float d) {
        renderBackground(m);
        drawCenteredText(m, textRenderer, title, width / 2, Math.max(6, height / 2 - 60 - 16), 0xFFFFFF);
        super.render(m, mx, my, d);
    }

    @Override
    public void onClose() {
        Config.save();
        client.openScreen(parent);
    }
}
