package com.example.aimassist;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.joml.Matrix3x2fStack;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Sder alpha — чёрное скруглённое меню. Вкладки справа: Combat, Visual, World, Misc, Settings.
 * Открывается на Right Shift. Прокрутка: колесо мыши или перетаскивание по пустому месту.
 */
public class SderMenu extends Screen {
    private static final String[] TAB_NAMES = {"Combat", "Visual", "World", "Misc", "Settings"};
    private static int tabIndex = 0;
    private static int slot = 0;
    private static String status = "";
    private static final Set<String> expandedSet = new HashSet<>(java.util.Collections.singleton("Attack Aura (K)"));

    private final Screen parent;
    private List<List<Module>> tabs;
    private long openedAt;
    private double scroll = 0, scrollTarget = 0;
    private SliderRow dragging = null;
    private boolean dragScroll = false;
    private final double[] tabAnim = new double[5];
    private double panelAlpha = 1.0;
    private double fade = 1.0;
    private long tabSwitchAt = 0;
    private double indY = -1;

    private int px, py, pw, ph, cx, cy, cw, ch;
    private final int tabW = 74;
    private final List<Row> visible = new ArrayList<>();

    public SderMenu(Screen parent) {
        super(Text.literal("Sder alpha"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        openedAt = System.currentTimeMillis();
        tabs = build();
    }

    // ------------------------------------------------------------------ рисование помощники
    private int col(int alpha, int rgb) {
        return Ui.argb(Math.max(8, (int) (alpha * panelAlpha * fade)), rgb);
    }

    private void txt(DrawContext ctx, String s, int x, int y, int rgb) {
        ctx.drawText(textRenderer, s, x, y, col(255, rgb), false);
    }

    private void fit(DrawContext ctx, String str, int x, int y, int maxW, int rgb) {
        int w = textRenderer.getWidth(str);
        if (w <= maxW || w == 0) { txt(ctx, str, x, y, rgb); return; }
        float k = Math.max(0.4f, maxW / (float) w);
        Matrix3x2fStack m = ctx.getMatrices();
        m.pushMatrix();
        m.translate(x, y + 4 * (1 - k));
        m.scale(k, k);
        txt(ctx, str, 0, 0, rgb);
        m.popMatrix();
    }

    // ------------------------------------------------------------------ строки
    private abstract class Row {
        int h = 18, x, y, w;
        abstract void draw(DrawContext ctx, int mx, int my);
        boolean press(int mx, int my, int btn) { return false; }
        boolean hit(int mx, int my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
        boolean hover(int mx, int my) { return hit(mx, my); }
    }

    private class ToggleRow extends Row {
        final String label;
        final Supplier<Boolean> get;
        final Consumer<Boolean> set;
        int rgb = 0xE0E0E0;
        double anim = -1;

        ToggleRow(String label, Supplier<Boolean> get, Consumer<Boolean> set) {
            this.label = label; this.get = get; this.set = set;
        }

        @Override void draw(DrawContext ctx, int mx, int my) {
            boolean on = get.get();
            if (anim < 0) anim = on ? 1 : 0;
            anim += ((on ? 1 : 0) - anim) * 0.3;
            Ui.rounded(ctx, x, y, x + w, y + h - 2, 4, col(hover(mx, my) ? 0xFF : 0xE6, hover(mx, my) ? 0x242424 : 0x1A1A1A));
            fit(ctx, label, x + 4, y + 4, w - 36, rgb);
            int tx = x + w - 30, ty = y + 4;
            Ui.rounded(ctx, tx, ty, tx + 22, ty + 8, 4, col(255, Ui.mix(0x3A3A3A, Ui.ACCENT, anim)));
            int kx = tx + 1 + (int) Math.round(anim * 14);
            Ui.rounded(ctx, kx, ty + 1, kx + 6, ty + 7, 3, col(255, 0xFFFFFF));
        }

        @Override boolean press(int mx, int my, int btn) { set.accept(!get.get()); return true; }
    }

    private class SliderRow extends Row {
        final String label;
        final double min, max;
        final int dec;
        final Supplier<Double> get;
        final Consumer<Double> set;

        SliderRow(String label, double min, double max, int dec, Supplier<Double> get, Consumer<Double> set) {
            this.label = label; this.min = min; this.max = max; this.dec = dec; this.get = get; this.set = set;
        }

        @Override void draw(DrawContext ctx, int mx, int my) {
            double v = get.get();
            double ratio = Math.max(0, Math.min(1, (v - min) / (max - min)));
            Ui.rounded(ctx, x, y, x + w, y + h - 2, 4, col(0xE6, 0x1A1A1A));
            int fw = (int) (w * ratio);
            if (fw > 4) Ui.rounded(ctx, x, y, x + fw, y + h - 2, 4, col(0xB0, Ui.ACCENT));
            String s = String.format("%." + dec + "f", v);
            fit(ctx, label, x + 4, y + 4, w - 14 - textRenderer.getWidth(s), 0xFFFFFF);
            txt(ctx, s, x + w - 4 - textRenderer.getWidth(s), y + 4, 0xFFFFFF);
        }

        void update(int mx) {
            double r = Math.max(0, Math.min(1, (mx - x) / (double) w));
            double v = min + (max - min) * r;
            double step = Math.pow(10, -dec);
            set.accept(Math.round(v / step) * step);
        }

        @Override boolean press(int mx, int my, int btn) { dragging = this; update(mx); return true; }
    }

    private class CycleRow extends Row {
        final String label;
        final String[] values;
        final Supplier<Integer> get;
        final Consumer<Integer> set;

        CycleRow(String label, String[] values, Supplier<Integer> get, Consumer<Integer> set) {
            this.label = label; this.values = values; this.get = get; this.set = set;
        }

        @Override void draw(DrawContext ctx, int mx, int my) {
            Ui.rounded(ctx, x, y, x + w, y + h - 2, 4, col(hover(mx, my) ? 0xFF : 0xE6, hover(mx, my) ? 0x242424 : 0x1A1A1A));
            String s = values[Math.max(0, Math.min(values.length - 1, get.get()))];
            int vw = Math.min(textRenderer.getWidth(s), w / 2);
            fit(ctx, label, x + 4, y + 4, w - vw - 12, 0xE0E0E0);
            fit(ctx, s, x + w - 4 - vw, y + 4, vw, Ui.ACCENT);
        }

        @Override boolean press(int mx, int my, int btn) {
            int n = values.length;
            set.accept(btn == 1 ? (get.get() + n - 1) % n : (get.get() + 1) % n);
            return true;
        }
    }

    private class ButtonRow extends Row {
        final String label;
        final Runnable action;

        ButtonRow(String label, Runnable action) { this.label = label; this.action = action; }

        @Override void draw(DrawContext ctx, int mx, int my) {
            Ui.rounded(ctx, x, y, x + w, y + h - 2, 4, col(0xFF, Ui.mix(0x1A1A1A, Ui.ACCENT, hover(mx, my) ? 0.7 : 0.45)));
            fit(ctx, label, x + Math.max(3, (w - textRenderer.getWidth(label)) / 2), y + 4, w - 6, 0xFFFFFF);
        }

        @Override boolean press(int mx, int my, int btn) { action.run(); return true; }
    }

    private class TextRow extends Row {
        final Supplier<String> text;

        TextRow(Supplier<String> text) { this.text = text; h = 14; }

        @Override void draw(DrawContext ctx, int mx, int my) { fit(ctx, text.get(), x + 2, y + 2, w - 4, 0x8A8A8A); }
    }

    private class Module {
        final String name;
        final Supplier<Boolean> get;
        final Consumer<Boolean> set;
        boolean expanded;
        final List<Row> rows = new ArrayList<>();
        final Header header = new Header(this);

        Module(String name, Supplier<Boolean> get, Consumer<Boolean> set) {
            this.name = name; this.get = get; this.set = set;
            this.expanded = expandedSet.contains(name);
        }
    }

    private class Header extends Row {
        final Module m;

        Header(Module m) { this.m = m; h = 18; }

        @Override void draw(DrawContext ctx, int mx, int my) {
            boolean on = m.get != null && m.get.get();
            Ui.rounded(ctx, x, y, x + w, y + h - 2, 5, col(0xE0, on ? Ui.mix(0x1C1620, Ui.ACCENT, 0.35) : 0x1C1820));
            fit(ctx, m.name, x + 5, y + 4, w - 24, on ? Ui.mix(0xFFFFFF, Ui.ACCENT, 0.4) : 0xC8C8C8);
            if (!m.rows.isEmpty()) txt(ctx, m.expanded ? "v" : ">", x + w - 10, y + 4, 0xA0A0A0);
        }

        @Override boolean press(int mx, int my, int btn) {
            if (m.get != null && (m.rows.isEmpty() || btn == 0 && mx < x + w - 22)) {
                m.set.accept(!m.get.get());
            } else {
                m.expanded = !m.expanded;
                if (m.expanded) expandedSet.add(m.name); else expandedSet.remove(m.name);
            }
            return true;
        }
    }

    // ------------------------------------------------------------------ сборка вкладок
    private Module mod(String name, Supplier<Boolean> get, Consumer<Boolean> set, Row... rows) {
        Module m = new Module(name, get, set);
        for (Row r : rows) m.rows.add(r);
        return m;
    }

    private ToggleRow tg(String l, Supplier<Boolean> g, Consumer<Boolean> s) { return new ToggleRow(l, g, s); }

    private SliderRow sl(String l, double min, double max, int dec, Supplier<Double> g, Consumer<Double> s) {
        return new SliderRow(l, min, max, dec, g, s);
    }

    private CycleRow cy(String l, String[] v, Supplier<Integer> g, Consumer<Integer> s) { return new CycleRow(l, v, g, s); }

    private List<List<Module>> build() {
        List<List<Module>> t = new ArrayList<>();

        // ---------------- Combat ----------------
        List<Module> combat = new ArrayList<>();
        combat.add(mod("Targets", null, null,
                tg("Players", () -> Config.I.players, v -> Config.I.players = v),
                tg("Mobs", () -> Config.I.mobs, v -> Config.I.mobs = v),
                tg("Visible only", () -> Config.I.visibleOnly, v -> Config.I.visibleOnly = v)));
        combat.add(mod("Attack Aura (K)", () -> Config.I.auraEnabled, v -> Config.I.auraEnabled = v,
                cy("Attack", Aura.ATTACK, () -> Config.I.auraAttack, v -> Config.I.auraAttack = v),
                cy("Rotation", Aura.ROTATIONS, () -> Config.I.auraMode, v -> Config.I.auraMode = v),
                sl("Range (blocks)", 1, 6, 1, () -> Config.I.auraRange, v -> Config.I.auraRange = v),
                sl("FOV (Camera)", 30, 360, 0, () -> Config.I.auraFov, v -> Config.I.auraFov = v),
                sl("CPS (1.8 / Combo)", 1, 20, 0, () -> Config.I.cps, v -> Config.I.cps = v),
                new TextRow(() -> "Silent/Matrix = body aim, Camera/Legit = head")));
        combat.add(mod("Crystal Aura", () -> Config.I.crystalEnabled, v -> { Config.I.crystalEnabled = v; if (!v) CrystalAura.reset(); },
                cy("Rotate", CrystalAura.ROTATE, () -> Config.I.crystalRotate, v -> Config.I.crystalRotate = v),
                cy("Sequential", CrystalAura.SEQUENTIAL, () -> Config.I.crystalSequential, v -> Config.I.crystalSequential = v),
                tg("Await", () -> Config.I.crystalAwait, v -> Config.I.crystalAwait = v),
                cy("Target", CrystalAura.TARGET_LOGIC, () -> Config.I.crystalTargetLogic, v -> Config.I.crystalTargetLogic = v),
                sl("Target range", 1, 15, 1, () -> Config.I.crystalTargetRange, v -> Config.I.crystalTargetRange = v),
                cy("Interact", CrystalAura.INTERACT, () -> Config.I.crystalInteract, v -> Config.I.crystalInteract = v),
                sl("Place range", 1, 6, 1, () -> Config.I.crystalPlaceRange, v -> Config.I.crystalPlaceRange = v),
                sl("Place wall", 0, 6, 1, () -> Config.I.crystalPlaceWallRange, v -> Config.I.crystalPlaceWallRange = v),
                sl("Place delay", 0, 20, 0, () -> Config.I.crystalPlaceDelay, v -> Config.I.crystalPlaceDelay = v),
                tg("Inhibit", () -> Config.I.crystalInhibit, v -> Config.I.crystalInhibit = v),
                sl("Break range", 1, 6, 1, () -> Config.I.crystalBreakRange, v -> Config.I.crystalBreakRange = v),
                sl("Break wall", 0, 6, 1, () -> Config.I.crystalBreakWallRange, v -> Config.I.crystalBreakWallRange = v),
                sl("Break delay", 0, 20, 0, () -> Config.I.crystalBreakDelay, v -> Config.I.crystalBreakDelay = v),
                sl("Min damage", 1, 20, 1, () -> Config.I.crystalMinDamage, v -> Config.I.crystalMinDamage = v),
                sl("Max self dmg", 1, 20, 1, () -> Config.I.crystalMaxSelfDamage, v -> Config.I.crystalMaxSelfDamage = v),
                tg("Override self", () -> Config.I.crystalOverrideSelf, v -> Config.I.crystalOverrideSelf = v),
                tg("Sacrifice totem", () -> Config.I.crystalSacrificeTotem, v -> Config.I.crystalSacrificeTotem = v),
                tg("Armor breaker", () -> Config.I.crystalArmorBreaker, v -> Config.I.crystalArmorBreaker = v),
                sl("Armor %", 0, 40, 1, () -> Config.I.crystalArmorScale, v -> Config.I.crystalArmorScale = v),
                sl("FacePlace HP", 0, 20, 1, () -> Config.I.crystalFacePlaceHp, v -> Config.I.crystalFacePlaceHp = v),
                tg("Ignore terrain", () -> Config.I.crystalIgnoreTerrain, v -> Config.I.crystalIgnoreTerrain = v),
                cy("Switch", CrystalAura.SWITCH_MODES, () -> Config.I.crystalSwitch, v -> Config.I.crystalSwitch = v),
                cy("AntiWeakness", CrystalAura.SWITCH_MODES, () -> Config.I.crystalAntiWeakness, v -> Config.I.crystalAntiWeakness = v),
                tg("Pause mining", () -> Config.I.crystalPauseMining, v -> Config.I.crystalPauseMining = v),
                tg("Pause eating", () -> Config.I.crystalPauseEating, v -> Config.I.crystalPauseEating = v),
                tg("Pause inv", () -> Config.I.crystalPauseInventory, v -> Config.I.crystalPauseInventory = v),
                sl("Pause HP", 2, 10, 1, () -> Config.I.crystalPauseHp, v -> Config.I.crystalPauseHp = v),
                tg("Place failsafe", () -> Config.I.crystalPlaceFailsafe, v -> Config.I.crystalPlaceFailsafe = v),
                tg("Break failsafe", () -> Config.I.crystalBreakFailsafe, v -> Config.I.crystalBreakFailsafe = v),
                sl("Max attempts", 1, 30, 0, () -> Config.I.crystalMaxAttempts, v -> Config.I.crystalMaxAttempts = v),
                cy("Swing", CrystalAura.SWING_MODES, () -> Config.I.crystalSwing, v -> Config.I.crystalSwing = v),
                tg("Render box", () -> Config.I.crystalRender, v -> Config.I.crystalRender = v),
                cy("Box color", Colors.NAMES, () -> Config.I.crystalColor, v -> Config.I.crystalColor = v),
                sl("Hold (ms)", 100, 1000, 0, () -> Config.I.crystalRenderHoldMs, v -> Config.I.crystalRenderHoldMs = v)));
        combat.add(mod("Aim Assist", () -> Config.I.enabled, v -> Config.I.enabled = v,
                sl("Range", 1, 6, 1, () -> Config.I.range, v -> Config.I.range = v),
                sl("FOV", 10, 360, 0, () -> Config.I.fov, v -> Config.I.fov = v),
                sl("Speed", 0.02, 1.0, 2, () -> Config.I.speed, v -> Config.I.speed = v),
                sl("Smoothness", 0.0, 0.95, 2, () -> Config.I.smoothness, v -> Config.I.smoothness = v),
                cy("Aim at", new String[]{"Head", "Chest"}, () -> Config.I.aimPart, v -> Config.I.aimPart = v),
                tg("Only on attack", () -> Config.I.onlyWhileAttacking, v -> Config.I.onlyWhileAttacking = v)));
        combat.add(mod("Trigger Bot", () -> Config.I.triggerEnabled, v -> Config.I.triggerEnabled = v,
                cy("Mode", TriggerBot.MODES, () -> Config.I.triggerMode, v -> Config.I.triggerMode = v),
                sl("CPS (1.8 mode)", 1, 20, 0, () -> Config.I.cps, v -> Config.I.cps = v),
                tg("Jump (1.9 Crits)", () -> Config.I.triggerJump, v -> Config.I.triggerJump = v),
                tg("Direct attack", () -> Config.I.directAttack, v -> Config.I.directAttack = v)));
        combat.add(mod("Auto Clicker", () -> Config.I.clickerEnabled, v -> Config.I.clickerEnabled = v,
                sl("CPS", 1, 20, 0, () -> Config.I.clickerCps, v -> Config.I.clickerCps = v),
                tg("Only on entity", () -> Config.I.clickerOnlyEntity, v -> Config.I.clickerOnlyEntity = v)));
        combat.add(mod("Hitboxes (F3+B)", () -> Config.I.hitboxEnabled, v -> Config.I.hitboxEnabled = v,
                sl("Width", 0, 1.0, 2, () -> Config.I.hitboxWidth, v -> Config.I.hitboxWidth = v),
                sl("Height", 0, 0.5, 2, () -> Config.I.hitboxHeight, v -> Config.I.hitboxHeight = v)));
        combat.add(mod("Auto Totem", () -> Config.I.totemEnabled, v -> Config.I.totemEnabled = v,
                sl("Take when HP <=", 1, 20, 0, () -> Config.I.totemHealth, v -> Config.I.totemHealth = v)));
        combat.add(mod("Elytra Target", () -> Config.I.elytraTarget, v -> Config.I.elytraTarget = v,
                sl("Range", 10, 100, 0, () -> Config.I.elytraRange, v -> Config.I.elytraRange = v),
                tg("Auto firework", () -> Config.I.elytraAutoFirework, v -> Config.I.elytraAutoFirework = v),
                sl("Min speed", 0.3, 2.0, 1, () -> Config.I.elytraMinSpeed, v -> Config.I.elytraMinSpeed = v),
                tg("Auto sword", () -> Config.I.elytraAutoSword, v -> Config.I.elytraAutoSword = v),
                tg("Attack on pass", () -> Config.I.elytraAttack, v -> Config.I.elytraAttack = v),
                new TextRow(() -> "Firework key: Controls -> Sder alpha")));
        t.add(combat);

        // ---------------- Visual ----------------
        List<Module> visual = new ArrayList<>();
        visual.add(mod("ESP Box", () -> Config.I.espEnabled, v -> Config.I.espEnabled = v,
                cy("Mode", new String[]{"3D", "2D"}, () -> Config.I.espMode, v -> Config.I.espMode = v),
                tg("Players", () -> Config.I.espPlayers, v -> Config.I.espPlayers = v),
                tg("Mobs", () -> Config.I.espMobs, v -> Config.I.espMobs = v),
                tg("HP bar", () -> Config.I.espHp, v -> Config.I.espHp = v),
                tg("Nick", () -> Config.I.espName, v -> Config.I.espName = v),
                cy("Player color", Colors.NAMES, () -> Config.I.espColor, v -> Config.I.espColor = v),
                cy("Mob color", Colors.NAMES, () -> Config.I.mobColor, v -> Config.I.mobColor = v),
                sl("Distance", 16, 128, 0, () -> Config.I.espDistance, v -> Config.I.espDistance = v)));
        visual.add(mod("ESP Skeleton", () -> Config.I.skeleton, v -> Config.I.skeleton = v,
                cy("Color", Colors.NAMES, () -> Config.I.skeletonColor, v -> Config.I.skeletonColor = v),
                new TextRow(() -> "Players/Mobs: switches in ESP Box")));
        visual.add(mod("Item ESP", () -> Config.I.espItems, v -> Config.I.espItems = v,
                cy("Color", Colors.NAMES, () -> Config.I.itemColor, v -> Config.I.itemColor = v),
                tg("Name", () -> Config.I.itemEspName, v -> Config.I.itemEspName = v)));
        List<Module> world = new ArrayList<>();
        world.add(mod("China Hat", () -> Config.I.chinaHat, v -> Config.I.chinaHat = v,
                cy("Color", Colors.NAMES, () -> Config.I.hatColor, v -> Config.I.hatColor = v)));
        world.add(mod("Target HUD", () -> Config.I.targetHud, v -> Config.I.targetHud = v));
        world.add(mod("Hit Sound", () -> Config.I.hitSound, v -> Config.I.hitSound = v,
                cy("Sound", Feedback.SOUNDS, () -> Config.I.hitSoundType, v -> Config.I.hitSoundType = v),
                sl("Volume", 0, 2, 1, () -> Config.I.hitVolume, v -> Config.I.hitVolume = v)));
        world.add(mod("Kill Effect", () -> Config.I.killEffect, v -> Config.I.killEffect = v,
                cy("Effect", Feedback.KILLS, () -> Config.I.killEffectType, v -> Config.I.killEffectType = v)));
        world.add(mod("Dance (X)", () -> Config.I.danceEnabled, v -> Config.I.danceEnabled = v,
                sl("Speed", 0.5, 2.0, 1, () -> Config.I.danceSpeed, v -> Config.I.danceSpeed = v),
                new ButtonRow("Start / stop dance", () -> { if (Config.I.danceEnabled) Dance.toggle(); }),
                new TextRow(() -> "Visible in 3rd person (F5), only on your screen")));
        world.add(mod("Chat Coords", () -> Config.I.chatCoords, v -> Config.I.chatCoords = v));
        world.add(mod("Zoom (Z)", () -> Config.I.zoomEnabled, v -> Config.I.zoomEnabled = v,
                sl("Factor", 1.5, 10, 1, () -> Config.I.zoomFactor, v -> Config.I.zoomFactor = v)));
        world.add(mod("Watermark", () -> Config.I.watermark, v -> Config.I.watermark = v,
                cy("HUD color", Colors.NAMES, () -> Config.I.hudColor, v -> Config.I.hudColor = v)));
        world.add(mod("FPS Counter", () -> Config.I.fpsCounter, v -> Config.I.fpsCounter = v));
        world.add(mod("Ping Counter", () -> Config.I.pingCounter, v -> Config.I.pingCounter = v));
        world.add(mod("Keybind List", () -> Config.I.keybindHud, v -> Config.I.keybindHud = v));
        t.add(visual);

        // ---------------- World ----------------
        world.add(mod("X-Ray", () -> Config.I.xray, v -> Config.I.xray = v,
                sl("Radius", 6, 24, 0, () -> Config.I.xrayRadius, v -> Config.I.xrayRadius = v)));
        List<Row> oreRows = new ArrayList<>();
        for (int i = 0; i < Ores.NAMES.length; i++) {
            final int k = i;
            ToggleRow r = tg(Ores.NAMES[k], () -> Config.I.xrayOre[k], v -> Config.I.xrayOre[k] = v);
            r.rgb = Ores.COLORS[k];
            oreRows.add(r);
        }
        Module oreFilter = mod("Ore Filter", null, null);
        oreFilter.rows.addAll(oreRows);
        world.add(oreFilter);
        world.add(mod("Trail", () -> Config.I.trail, v -> Config.I.trail = v,
                sl("Length", 10, 100, 0, () -> Config.I.trailLength, v -> Config.I.trailLength = v),
                cy("Color", Colors.NAMES, () -> Config.I.trailColor, v -> Config.I.trailColor = v),
                tg("Head", () -> Config.I.trailHead, v -> Config.I.trailHead = v),
                tg("Body", () -> Config.I.trailBody, v -> Config.I.trailBody = v),
                tg("Feet", () -> Config.I.trailFeet, v -> Config.I.trailFeet = v)));
        world.add(mod("Fog Color", () -> Config.I.fogEnabled, v -> Config.I.fogEnabled = v,
                sl("Red", 0, 255, 0, () -> Config.I.fogR, v -> Config.I.fogR = v),
                sl("Green", 0, 255, 0, () -> Config.I.fogG, v -> Config.I.fogG = v),
                sl("Blue", 0, 255, 0, () -> Config.I.fogB, v -> Config.I.fogB = v)));
        world.add(mod("FPS Boost", () -> Config.I.fpsBoost, v -> Config.I.fpsBoost = v));
        t.add(world);

        // ---------------- Misc ----------------
        List<Module> misc = new ArrayList<>();
        misc.add(mod("Auto Ore", () -> Config.I.oreEnabled, v -> Config.I.oreEnabled = v,
                cy("Ore", Ores.NAMES, () -> Config.I.oreType, v -> Config.I.oreType = v),
                sl("Radius", 16, 64, 0, () -> Config.I.oreRange, v -> Config.I.oreRange = v)));
        misc.add(mod("Auto Apple", () -> Config.I.appleEnabled, v -> { Config.I.appleEnabled = v; if (v) Config.I.oreEnabled = false; },
                new TextRow(() -> "Look at flat ground, then on"),
                new TextRow(() -> "Need: oak sapling, bone meal, axe")));
        misc.add(mod("Speed", () -> Config.I.speedEnabled, v -> Config.I.speedEnabled = v,
                sl("Multiplier", 1, 3, 1, () -> Config.I.speedMult, v -> Config.I.speedMult = v)));
        misc.add(mod("Fly", () -> Config.I.flyEnabled, v -> Config.I.flyEnabled = v,
                sl("Speed", 0.5, 5, 1, () -> Config.I.flySpeed, v -> Config.I.flySpeed = v)));
        misc.add(mod("High Jump", () -> Config.I.jumpEnabled, v -> Config.I.jumpEnabled = v,
                sl("Multiplier", 1, 3, 1, () -> Config.I.jumpMult, v -> Config.I.jumpMult = v)));
        misc.add(mod("Auto Bridge", () -> Config.I.bridgeEnabled, v -> Config.I.bridgeEnabled = v,
                cy("Mode", AutoBridge.MODES, () -> Config.I.bridgeMode, v -> Config.I.bridgeMode = v),
                cy("Rotation", new String[]{"Body (silent)", "Camera"}, () -> Config.I.bridgeBody ? 0 : 1, v -> Config.I.bridgeBody = (v == 0)),
                sl("Look time (ms)", 0, 2000, 0, () -> Config.I.bridgeLook, v -> Config.I.bridgeLook = v),
                tg("Direct fallback", () -> Config.I.bridgeDirect, v -> Config.I.bridgeDirect = v)));
        misc.add(mod("Auto Bamboo (B)", () -> Config.I.bambooEnabled, v -> Config.I.bambooEnabled = v,
                sl("Time (sec)", 1, 4, 1, () -> Config.I.bambooSeconds, v -> Config.I.bambooSeconds = v),
                new ButtonRow("Throw now", () -> AutoBamboo.start(net.minecraft.client.MinecraftClient.getInstance())),
                new TextRow(() -> "Throws all splash potions in hotbar at your feet")));
        misc.add(mod("Safe Walk", () -> Config.I.safeWalk, v -> Config.I.safeWalk = v));
        misc.add(mod("Auto Armor", () -> Config.I.autoArmor, v -> Config.I.autoArmor = v));
        misc.add(mod("Coming soon", null, null,
                new TextRow(() -> "MP3 hit sounds and in-game music"),
                new TextRow(() -> "Baritone AI (auto walk to ores)")));
        t.add(misc);

        // ---------------- Settings ----------------
        List<Module> settings = new ArrayList<>();
        settings.add(mod("Config", null, null,
                cy("Slot", new String[]{"1", "2", "3", "4", "5"}, () -> slot, v -> slot = v),
                new TextRow(() -> "Slot " + (slot + 1) + ": " + (Config.slotExists(slot) ? "saved" : "empty")
                        + (status.isEmpty() ? "" : "  |  " + status)),
                new ButtonRow("Save", () -> { Config.saveSlot(slot); status = "saved"; }),
                new ButtonRow("Load", () -> { status = Config.loadSlot(slot) ? "loaded" : "slot is empty"; }),
                new ButtonRow("Delete", () -> { Config.deleteSlot(slot); status = "deleted"; }),
                new ButtonRow("Reset to defaults", () -> { Config.I = new Config(); Config.save(); status = "reset"; })));
        List<Row> diagRows = new ArrayList<>();
        String[] names = {"Keys", "SafeWalk", "AutoBridge", "AimAssist", "Aura", "CrystalAura", "ElytraTarget", "TriggerBot", "AutoOre",
                "AutoClicker", "AutoBamboo", "Dance", "PlayerMods", "AutoArmor", "AutoTotem", "XRay", "Trail", "FpsBoost", "Feedback",
                "ESP-targets", "ESP", "AimFrame", "HUD", "Zoom"};
        for (final String n : names) {
            diagRows.add(new TextRow(() -> {
                Modules.Stat st = Modules.STATS.get(n);
                if (st == null) return n + ": -";
                return n + ": " + String.format("%.2f", st.ms) + " ms" + (st.errors > 0 ? "  ERROR: " + st.error : "");
            }));
        }
        diagRows.add(new TextRow(() -> {
            double sum = 0;
            for (String nm : new String[]{"ESP-capture", "ESP", "AimFrame", "HUD", "Zoom", "Debug"}) {
                Modules.Stat st = Modules.STATS.get(nm);
                if (st != null) sum += st.ms;
            }
            return "FRAME COST of mod: " + String.format("%.2f", sum) + " ms";
        }));
        diagRows.add(new TextRow(() -> "Mixin silent (packet): " + (Diag.silentPacket ? "OK" : "NOT APPLIED")));
        diagRows.add(new TextRow(() -> "Mixin silent (tick): " + (Diag.silentTick ? "OK" : "NOT APPLIED")));
        diagRows.add(new TextRow(() -> "Mixin player model (F5/dance): " + (Diag.playerModel ? "OK" : "NOT APPLIED")));
        diagRows.add(new TextRow(() -> "Mixin hitbox: " + (Diag.hitbox ? "OK" : "NOT APPLIED")));
        diagRows.add(new TextRow(() -> "Mixin zoom: " + (Diag.zoom ? "OK" : "NOT APPLIED")));
        diagRows.add(new TextRow(() -> "Mixin fog: " + (Diag.fog ? "OK" : "NOT APPLIED")));
        diagRows.add(new TextRow(() -> "Mixin chat: " + (Diag.chat ? "OK" : "waiting for a chat message")));
        Module diag = mod("Diagnostics", null, null);
        diag.rows.addAll(diagRows);
        settings.add(diag);
        settings.add(mod("Interface", null, null,
                tg("Overlay (HUD + ESP)", () -> Config.I.overlay, v -> Config.I.overlay = v),
                tg("Debug HUD", () -> Config.I.debug, v -> Config.I.debug = v),
                new TextRow(() -> "Menu key: Right Shift (Controls)")));
        settings.add(mod("About", null, null,
                new TextRow(() -> "Sder alpha  -  Fabric 1.21.11")));
        t.add(settings);

        return t;
    }

    // ------------------------------------------------------------------ рендер: 5 колонок
    private static final int COLW = 100, GAP = 5, HEAD = 22;
    private static final double[] colScroll = new double[5], colTarget = new double[5];
    private float ui = 1f;
    private int top, panelH, left;

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        double p = Math.min(1.0, (System.currentTimeMillis() - openedAt) / 220.0);
        p = 1.0 - Math.pow(1.0 - p, 3.0);
        panelAlpha = Math.max(0.03, p);
        fade = 1.0;

        int total = 5 * COLW + 4 * GAP;
        ui = Math.min(1f, (width - 8) / (float) total);
        int vw = (int) (width / ui), vh = (int) (height / ui);
        panelH = Math.min(vh - 30, 260);
        left = (vw - total) / 2;
        top = (vh - panelH) / 2;
        int smx = (int) (mx / ui), smy = (int) (my / ui);

        Matrix3x2fStack m = ctx.getMatrices();
        m.pushMatrix();
        m.scale(ui, ui);
        m.translate(0, (float) ((1.0 - p) * 14));
        visible.clear();
        for (int c = 0; c < 5; c++) {
            int x = left + c * (COLW + GAP);
            Ui.rounded(ctx, x, top, x + COLW, top + panelH, 8, col(0xD8, 0x0E0B12));
            txt(ctx, TAB_NAMES[c], x + 7, top + 7, 0xFFFFFF);
            Ui.rounded(ctx, x + COLW - 14, top + 7, x + COLW - 7, top + 14, 3, col(0xFF, Ui.ACCENT));

            int areaY = top + HEAD, areaH = panelH - HEAD - 4;
            List<Row> flat = new ArrayList<>();
            for (Module mod : tabs.get(c)) {
                flat.add(mod.header);
                if (mod.expanded) flat.addAll(mod.rows);
            }
            int total_h = 0;
            for (Row r : flat) total_h += r.h + 1;
            double max = Math.max(0, total_h - areaH);
            colTarget[c] = Math.max(0, Math.min(max, colTarget[c]));
            colScroll[c] += (colTarget[c] - colScroll[c]) * 0.35;

            int cur = 0;
            for (Row r : flat) {
                boolean indent = !(r instanceof Header);
                r.x = x + (indent ? 7 : 4);
                r.w = COLW - (indent ? 11 : 8);
                r.y = areaY + cur - (int) colScroll[c];
                cur += r.h + 1;
                if (r.y >= areaY && r.y + r.h <= areaY + areaH) {
                    r.draw(ctx, smx, smy);
                    visible.add(r);
                }
            }
        }
        m.popMatrix();
    }

    // ------------------------------------------------------------------ ввод
    private Row pressRow = null;
    private int pressBtn = 0, dragCol = -1;
    private double pressX, pressY;
    private boolean moved = false;

    private int columnAt(double x) {
        int c = (int) Math.floor((x - left) / (COLW + GAP));
        return c >= 0 && c < 5 ? c : -1;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double x = click.x() / ui, y = click.y() / ui;
        pressRow = null;
        dragScroll = false;
        dragCol = columnAt(x);
        if (dragCol < 0 || y < top || y > top + panelH) return true;
        for (Row r : visible) {
            if (r.hit((int) x, (int) y)) { pressRow = r; break; }
        }
        pressBtn = click.button();
        pressX = x;
        pressY = y;
        moved = false;
        dragScroll = true;
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        double x = click.x() / ui, y = click.y() / ui;
        if (dragging != null) { dragging.update((int) x); return true; }
        if (!dragScroll) return true;
        double tdx = x - pressX, tdy = y - pressY;
        if (!moved && pressRow instanceof SliderRow && Math.abs(tdx) > 3 && Math.abs(tdx) > Math.abs(tdy)) {
            dragging = (SliderRow) pressRow;
            pressRow = null;
            dragging.update((int) x);
            return true;
        }
        if (Math.abs(tdy) > 4) { moved = true; pressRow = null; }
        if (moved) colTarget[dragCol] -= dy / ui;
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        int x = (int) (click.x() / ui), y = (int) (click.y() / ui);
        if (dragging == null && pressRow != null && !moved && pressRow.hit(x, y)) {
            Row r = pressRow;
            if (r instanceof SliderRow) ((SliderRow) r).update(x);
            else r.press(x, y, pressBtn);
        }
        dragging = null;
        pressRow = null;
        dragScroll = false;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double hAmount, double vAmount) {
        int c = columnAt(mx / ui);
        if (c >= 0) colTarget[c] -= vAmount * 24.0;
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public void close() {
        Config.save();
        client.setScreen(parent);
    }
}
