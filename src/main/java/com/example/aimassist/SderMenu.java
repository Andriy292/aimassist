package com.example.aimassist;

import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.LiteralText;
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
        super(new LiteralText("Sder alpha"));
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

    private void txt(MatrixStack ms, String s, int x, int y, int rgb) {
        textRenderer.draw(ms, s, x, y, col(255, rgb));
    }

    // ------------------------------------------------------------------ строки
    private abstract class Row {
        int h = 18, x, y, w;
        abstract void draw(MatrixStack ms, int mx, int my);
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

        @Override void draw(MatrixStack ms, int mx, int my) {
            boolean on = get.get();
            if (anim < 0) anim = on ? 1 : 0;
            anim += ((on ? 1 : 0) - anim) * 0.3;
            Ui.rounded(ms, x, y, x + w, y + h - 2, 4, col(hover(mx, my) ? 0xFF : 0xE6, hover(mx, my) ? 0x242424 : 0x1A1A1A));
            txt(ms, label, x + 6, y + 4, rgb);
            int tx = x + w - 30, ty = y + 4;
            Ui.rounded(ms, tx, ty, tx + 22, ty + 8, 4, col(255, Ui.mix(0x3A3A3A, Ui.ACCENT, anim)));
            int kx = tx + 1 + (int) Math.round(anim * 14);
            Ui.rounded(ms, kx, ty + 1, kx + 6, ty + 7, 3, col(255, 0xFFFFFF));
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

        @Override void draw(MatrixStack ms, int mx, int my) {
            double v = get.get();
            double ratio = Math.max(0, Math.min(1, (v - min) / (max - min)));
            Ui.rounded(ms, x, y, x + w, y + h - 2, 4, col(0xE6, 0x1A1A1A));
            int fw = (int) (w * ratio);
            if (fw > 4) Ui.rounded(ms, x, y, x + fw, y + h - 2, 4, col(0xB0, Ui.ACCENT));
            txt(ms, label, x + 6, y + 4, 0xFFFFFF);
            String s = String.format("%." + dec + "f", v);
            txt(ms, s, x + w - 6 - textRenderer.getWidth(s), y + 4, 0xFFFFFF);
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

        @Override void draw(MatrixStack ms, int mx, int my) {
            Ui.rounded(ms, x, y, x + w, y + h - 2, 4, col(hover(mx, my) ? 0xFF : 0xE6, hover(mx, my) ? 0x242424 : 0x1A1A1A));
            txt(ms, label, x + 6, y + 4, 0xE0E0E0);
            String s = values[Math.max(0, Math.min(values.length - 1, get.get()))];
            txt(ms, s, x + w - 6 - textRenderer.getWidth(s), y + 4, Ui.ACCENT);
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

        @Override void draw(MatrixStack ms, int mx, int my) {
            Ui.rounded(ms, x, y, x + w, y + h - 2, 4, col(0xFF, Ui.mix(0x1A1A1A, Ui.ACCENT, hover(mx, my) ? 0.7 : 0.45)));
            txt(ms, label, x + (w - textRenderer.getWidth(label)) / 2, y + 4, 0xFFFFFF);
        }

        @Override boolean press(int mx, int my, int btn) { action.run(); return true; }
    }

    private class TextRow extends Row {
        final Supplier<String> text;

        TextRow(Supplier<String> text) { this.text = text; h = 14; }

        @Override void draw(MatrixStack ms, int mx, int my) { txt(ms, text.get(), x + 4, y + 2, 0x8A8A8A); }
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
        double anim = -1;

        Header(Module m) { this.m = m; h = 20; }

        @Override void draw(MatrixStack ms, int mx, int my) {
            Ui.rounded(ms, x, y, x + w, y + h - 2, 5, col(0xFF, hover(mx, my) ? 0x2E2E2E : 0x262626));
            txt(ms, m.expanded ? "v" : ">", x + 6, y + 5, 0x8A8A8A);
            txt(ms, m.name, x + 18, y + 5, 0xFFFFFF);
            if (m.get != null) {
                boolean on = m.get.get();
                if (anim < 0) anim = on ? 1 : 0;
                anim += ((on ? 1 : 0) - anim) * 0.3;
                int tx = x + w - 30, ty = y + 5;
                Ui.rounded(ms, tx, ty, tx + 22, ty + 8, 4, col(255, Ui.mix(0x3A3A3A, Ui.ACCENT, anim)));
                int kx = tx + 1 + (int) Math.round(anim * 14);
                Ui.rounded(ms, kx, ty + 1, kx + 6, ty + 7, 3, col(255, 0xFFFFFF));
            }
        }

        @Override boolean press(int mx, int my, int btn) {
            if (m.get != null && mx >= x + w - 36) {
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
                cy("Rotation", new String[]{"Silent (body)", "Camera"}, () -> Config.I.auraMode, v -> Config.I.auraMode = v),
                sl("Range (blocks)", 1, 6, 1, () -> Config.I.auraRange, v -> Config.I.auraRange = v),
                sl("FOV (Camera)", 30, 360, 0, () -> Config.I.auraFov, v -> Config.I.auraFov = v),
                sl("CPS (1.8 / Combo)", 1, 20, 0, () -> Config.I.cps, v -> Config.I.cps = v),
                new TextRow(() -> "Silent = torso, Camera/Legit = head")));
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
        visual.add(mod("China Hat", () -> Config.I.chinaHat, v -> Config.I.chinaHat = v,
                cy("Color", Colors.NAMES, () -> Config.I.hatColor, v -> Config.I.hatColor = v)));
        visual.add(mod("Target HUD", () -> Config.I.targetHud, v -> Config.I.targetHud = v));
        visual.add(mod("Hit Sound", () -> Config.I.hitSound, v -> Config.I.hitSound = v,
                cy("Sound", Feedback.SOUNDS, () -> Config.I.hitSoundType, v -> Config.I.hitSoundType = v),
                sl("Volume", 0, 2, 1, () -> Config.I.hitVolume, v -> Config.I.hitVolume = v)));
        visual.add(mod("Kill Effect", () -> Config.I.killEffect, v -> Config.I.killEffect = v,
                cy("Effect", Feedback.KILLS, () -> Config.I.killEffectType, v -> Config.I.killEffectType = v)));
        visual.add(mod("Dance (X)", () -> Config.I.danceEnabled, v -> Config.I.danceEnabled = v,
                sl("Speed", 0.5, 2.0, 1, () -> Config.I.danceSpeed, v -> Config.I.danceSpeed = v),
                new ButtonRow("Start / stop dance", () -> { if (Config.I.danceEnabled) Dance.toggle(); }),
                new TextRow(() -> "Visible in 3rd person (F5), only on your screen")));
        visual.add(mod("Chat Coords", () -> Config.I.chatCoords, v -> Config.I.chatCoords = v));
        visual.add(mod("Zoom (Z)", () -> Config.I.zoomEnabled, v -> Config.I.zoomEnabled = v,
                sl("Factor", 1.5, 10, 1, () -> Config.I.zoomFactor, v -> Config.I.zoomFactor = v)));
        visual.add(mod("Watermark", () -> Config.I.watermark, v -> Config.I.watermark = v,
                cy("HUD color", Colors.NAMES, () -> Config.I.hudColor, v -> Config.I.hudColor = v)));
        visual.add(mod("FPS Counter", () -> Config.I.fpsCounter, v -> Config.I.fpsCounter = v));
        visual.add(mod("Ping Counter", () -> Config.I.pingCounter, v -> Config.I.pingCounter = v));
        visual.add(mod("Keybind List", () -> Config.I.keybindHud, v -> Config.I.keybindHud = v));
        t.add(visual);

        // ---------------- World ----------------
        List<Module> world = new ArrayList<>();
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
                sl("Radius", 4, 20, 0, () -> Config.I.oreRadius, v -> Config.I.oreRadius = v)));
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
        String[] names = {"Keys", "SafeWalk", "AutoBridge", "AimAssist", "Aura", "ElytraTarget", "TriggerBot", "AutoOre",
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
                new TextRow(() -> "Sder alpha  -  Fabric 1.16.5")));
        t.add(settings);

        return t;
    }

    // ------------------------------------------------------------------ рендер
    @Override
    public void render(MatrixStack ms, int mx, int my, float delta) {
        long now = System.currentTimeMillis();
        double p = Math.min(1.0, (now - openedAt) / 260.0);
        p = 1.0 - Math.pow(1.0 - p, 3.0);
        panelAlpha = Math.max(0.03, p);
        float scale = (float) (0.92 + 0.08 * p);
        fade = 1.0;

        pw = Math.min(width - 12, 440);
        ph = Math.min(height - 12, 250);
        px = (width - pw) / 2;
        py = (height - ph) / 2;

        ms.push();
        ms.translate(width / 2.0, height / 2.0, 0.0);
        ms.scale(scale, scale, 1.0f);
        ms.translate(-width / 2.0, -height / 2.0, 0.0);

        // чёрная скруглённая панель с тонкой рамкой (экран не затемняем)
        Ui.rounded(ms, px - 1, py - 1, px + pw + 1, py + ph + 1, 11, col(0x40, 0xFFFFFF));
        Ui.rounded(ms, px, py, px + pw, py + ph, 10, col(0xF4, 0x050505));

        txt(ms, "Sder", px + 12, py + 10, Ui.ACCENT);
        txt(ms, "alpha", px + 12 + textRenderer.getWidth("Sder "), py + 10, 0x9A9A9A);

        // вкладки слева, активная плавно "переезжает"
        int tx = px + 10, ty = py + 28, tabH = 24, gap = 4;
        double targetY = ty + tabIndex * (tabH + gap);
        if (indY < 0) indY = targetY;
        indY += (targetY - indY) * 0.28;
        for (int i = 0; i < TAB_NAMES.length; i++) {
            int by = ty + i * (tabH + gap);
            boolean over = mx >= tx && mx < tx + tabW && my >= by && my < by + tabH;
            Ui.rounded(ms, tx, by, tx + tabW, by + tabH, 6, col(0xE0, over ? 0x262626 : 0x141414));
        }
        Ui.rounded(ms, tx, (float) indY, tx + tabW, (float) indY + tabH, 6, col(0xFF, Ui.ACCENT));
        for (int i = 0; i < TAB_NAMES.length; i++) {
            int by = ty + i * (tabH + gap);
            String s = TAB_NAMES[i];
            txt(ms, s, tx + (tabW - textRenderer.getWidth(s)) / 2, by + 8, i == tabIndex ? 0xFFFFFF : 0xB0B0B0);
        }

        // содержимое; при смене вкладки плавно выезжает и проявляется
        cx = px + 10 + tabW + 12;
        cy = py + 28;
        cw = pw - tabW - 42;
        ch = ph - 38;
        double sw = Math.min(1.0, (now - tabSwitchAt) / 220.0);
        sw = 1.0 - Math.pow(1.0 - sw, 3.0);
        int slide = (int) ((1.0 - sw) * 18);

        List<Module> mods = tabs.get(tabIndex);
        List<Row> flat = new ArrayList<>();
        for (Module m : mods) {
            flat.add(m.header);
            if (m.expanded) flat.addAll(m.rows);
        }
        int cur = 0;
        for (Row r : flat) {
            boolean indent = !(r instanceof Header);
            r.x = cx + (indent ? 8 : 0) + slide;
            r.w = cw - (indent ? 8 : 0);
            r.y = cy + cur - (int) scroll;
            cur += r.h + 2;
        }
        double maxScroll = Math.max(0, cur - ch);
        scrollTarget = Math.max(0, Math.min(maxScroll, scrollTarget));
        scroll += (scrollTarget - scroll) * 0.3;

        fade = Math.max(0.05, sw);
        visible.clear();
        for (Row r : flat) {
            if (r.y >= cy && r.y + r.h <= cy + ch) {
                r.draw(ms, mx, my);
                visible.add(r);
            }
        }
        fade = 1.0;
        if (maxScroll > 0) {
            int barH = Math.max(12, (int) (ch * (ch / (double) cur)));
            int barY = cy + (int) ((ch - barH) * (scroll / maxScroll));
            Ui.rounded(ms, cx + cw + 4, barY, cx + cw + 6, barY + barH, 1, col(0xC0, Ui.ACCENT));
        }
        ms.pop();
    }

    // ------------------------------------------------------------------ ввод
    private Row pressRow = null;
    private int pressBtn = 0;
    private double pressX, pressY;
    private boolean moved = false;

    @Override
    public boolean mouseClicked(double mxD, double myD, int btn) {
        int mx = (int) mxD, my = (int) myD;
        int tx = px + 10, ty = py + 28, tabH = 24, gap = 4;
        for (int i = 0; i < TAB_NAMES.length; i++) {
            int by = ty + i * (tabH + gap);
            if (mx >= tx && mx < tx + tabW && my >= by && my < by + tabH) {
                if (tabIndex != i) {
                    tabIndex = i;
                    scroll = 0;
                    scrollTarget = 0;
                    tabSwitchAt = System.currentTimeMillis();
                }
                return true;
            }
        }
        pressRow = null;
        dragScroll = false;
        if (mx >= cx && mx < cx + cw + 8 && my >= cy && my < cy + ch) {
            for (Row r : visible) {
                if (r.hit(mx, my)) { pressRow = r; break; }
            }
            pressBtn = btn;
            pressX = mxD;
            pressY = myD;
            moved = false;
            dragScroll = true; // палец вниз по списку = прокрутка, нажатие срабатывает только при отпускании без сдвига
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int btn, double dx, double dy) {
        if (dragging != null) { dragging.update((int) mx); return true; }
        if (!dragScroll) return true;
        double tdx = mx - pressX, tdy = my - pressY;
        // горизонтальный сдвиг по слайдеру = перетаскивание слайдера
        if (!moved && pressRow instanceof SliderRow && Math.abs(tdx) > 3 && Math.abs(tdx) > Math.abs(tdy)) {
            dragging = (SliderRow) pressRow;
            pressRow = null;
            dragging.update((int) mx);
            return true;
        }
        if (Math.abs(tdy) > 4) { moved = true; pressRow = null; }
        if (moved) scrollTarget -= dy;
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int btn) {
        if (dragging == null && pressRow != null && !moved && pressRow.hit((int) mx, (int) my)) {
            Row r = pressRow;
            if (r instanceof SliderRow) ((SliderRow) r).update((int) mx);
            else r.press((int) mx, (int) my, pressBtn);
        }
        dragging = null;
        pressRow = null;
        dragScroll = false;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double amount) {
        scrollTarget -= amount * 24.0;
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        Config.save();
        client.openScreen(parent);
    }
}
