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
    private static int page = 0; // 0 = Aim, 1 = Trigger, 2 = Visual, 3 = Misc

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

    private void cycle(int x, int y, int w, String name, String[] values, Supplier<Integer> get, Consumer<Integer> set) {
        addButton(new ButtonWidget(x, y, w, 20, new LiteralText(name + ": " + values[get.get()]), b -> {
            set.accept((get.get() + 1) % values.length);
            b.setMessage(new LiteralText(name + ": " + values[get.get()]));
        }));
    }

    private static Text label(String n, boolean v) { return new LiteralText(n + ": " + (v ? "ON" : "OFF")); }

    private void tab(int x, int y, int w, String name, int index) {
        addButton(new ButtonWidget(x, y, w, 20,
                new LiteralText(page == index ? "[" + name + "]" : name), b -> {
            page = index;
            init(client, width, height); // перерисовать вкладку
        }));
    }

    @Override
    protected void init() {
        Config c = Config.I;
        int w = 150, gap = 8;
        int lx = width / 2 - w - gap / 2, rx = width / 2 + gap / 2;
        int y0 = Math.max(24, height / 2 - 84);

        // вкладки
        int tw = 76, tg = 4;
        int tx = width / 2 - (4 * tw + 3 * tg) / 2;
        tab(tx, y0, tw, "Aim", 0);
        tab(tx + (tw + tg), y0, tw, "Trigger", 1);
        tab(tx + 2 * (tw + tg), y0, tw, "Visual", 2);
        tab(tx + 3 * (tw + tg), y0, tw, "Misc", 3);

        int y = y0 + 28;
        int rows;

        if (page == 0) {
            toggle(lx, y, w, "Aim Assist (R)", () -> c.enabled, v -> c.enabled = v);
            addButton(new Slider(lx, y + 24, w, "Range", 1, 6, c.range, v -> c.range = v));
            addButton(new Slider(lx, y + 48, w, "FOV", 10, 360, c.fov, v -> c.fov = v));
            addButton(new Slider(lx, y + 72, w, "Speed", 0.02, 1.0, c.speed, v -> c.speed = v));
            addButton(new Slider(lx, y + 96, w, "Smoothness", 0.0, 0.95, c.smoothness, v -> c.smoothness = v));
            toggle(rx, y, w, "Players", () -> c.players, v -> c.players = v);
            toggle(rx, y + 24, w, "Mobs", () -> c.mobs, v -> c.mobs = v);
            toggle(rx, y + 48, w, "Visible only", () -> c.visibleOnly, v -> c.visibleOnly = v);
            toggle(rx, y + 72, w, "Only on attack", () -> c.onlyWhileAttacking, v -> c.onlyWhileAttacking = v);
            cycle(rx, y + 96, w, "Aim at", new String[]{"Head", "Chest"}, () -> c.aimPart, v -> c.aimPart = v);
            rows = 5;
        } else if (page == 1) {
            toggle(lx, y, w, "Trigger Bot (G)", () -> c.triggerEnabled, v -> c.triggerEnabled = v);
            cycle(lx, y + 24, w, "Mode", TriggerBot.MODES, () -> c.triggerMode, v -> c.triggerMode = v);
            addButton(new Slider(lx, y + 48, w, "CPS (1.8 mode)", 1, 20, c.cps, v -> c.cps = v));
            toggle(lx, y + 72, w, "Direct attack", () -> c.directAttack, v -> c.directAttack = v);
            toggle(rx, y, w, "Aura (K)", () -> c.auraEnabled, v -> c.auraEnabled = v);
            toggle(rx, y + 24, w, "Players", () -> c.players, v -> c.players = v);
            toggle(rx, y + 48, w, "Mobs", () -> c.mobs, v -> c.mobs = v);
            rows = 4;
        } else if (page == 2) {
            toggle(lx, y, w, "ESP Box", () -> c.espEnabled, v -> c.espEnabled = v);
            cycle(lx, y + 24, w, "ESP Mode", new String[]{"3D", "2D"}, () -> c.espMode, v -> c.espMode = v);
            toggle(lx, y + 48, w, "Chat Coords", () -> c.chatCoords, v -> c.chatCoords = v);
            toggle(rx, y, w, "ESP Players", () -> c.espPlayers, v -> c.espPlayers = v);
            toggle(rx, y + 24, w, "ESP Mobs", () -> c.espMobs, v -> c.espMobs = v);
            rows = 3;
        } else {
            toggle(lx, y, w, "Auto Ore", () -> c.oreEnabled, v -> c.oreEnabled = v);
            cycle(lx, y + 24, w, "Ore", AutoOre.NAMES, () -> c.oreType, v -> c.oreType = v);
            addButton(new Slider(lx, y + 48, w, "Search radius", 4, 20, c.oreRadius, v -> c.oreRadius = v));
            toggle(rx, y, w, "Debug HUD", () -> c.debug, v -> c.debug = v);
            rows = 3;
        }

        addButton(new ButtonWidget(width / 2 - 100, y + rows * 24 + 4, 200, 20, new LiteralText("Done"), b -> onClose()));
    }

    @Override
    public void render(MatrixStack m, int mx, int my, float d) {
        renderBackground(m);
        drawCenteredText(m, textRenderer, title, width / 2, Math.max(6, height / 2 - 84 - 14), 0xFFFFFF);
        super.render(m, mx, my, d);
    }

    @Override
    public void onClose() {
        Config.save();
        client.openScreen(parent);
    }
}
