package com.example.sder;

import net.fabricmc.loader.api.FabricLoader;
import java.io.*;
import java.nio.file.*;
import java.util.Properties;

public enum Mod {
    AURA("Combat", "Attack Aura", new Opt("Range", 3.2, 1, 6), new Opt("Speed", 1, 0.1, 1),
            Opt.list("Mode", 1, "1.8 Spam", "1.9", "Crits", "Combo"), Opt.list("Look", 0, "Body", "Camera", "Custom")),
    AIM("Combat", "Aim Assist", new Opt("Speed", 0.25, 0.05, 1), new Opt("Range", 4.5, 2, 6), Opt.list("Camera", 0, "Smooth", "Old")),
    ELYTRA("Combat", "Elytra Target"), CRYSTAL("Combat", "Crystal Aura", new Opt("Range", 4.5, 2, 6), new Opt("Delay", 4, 1, 20), Opt.list("Obsidian", 0, "Place", "Off"), new Opt("Min HP", 8, 0, 20)), MACE("Combat", "Aura Mace", new Opt("Range", 5, 3, 8)),
    TRIGGER("Combat", "Trigger Bot"), CLICKER("Combat", "Auto Clicker", new Opt("CPS", 10, 1, 20)),
    TOTEM("Combat", "Auto Totem"),
    ESP("Visual", "ESP Box", Opt.color(2)), SKELETON("Visual", "ESP Skeleton", Opt.color(1)),
    LINES("Visual", "ESP Line", Opt.color(6)), NAMETAG("Visual", "Nametags"), HPBAR("Visual", "ESP HP"), XRAY("Visual", "XRay", new Opt("Radius", 24, 8, 48), Opt.list("Ore", 0, "All", "Diamond", "Iron", "Gold", "Emerald", "Redstone", "Lapis", "Debris")),
    RADAR("World", "Radar"), HITFX("World", "Hit Particles", Opt.list("Type", 0, "Crit", "Magic", "Heart"), new Opt("Count", 8, 2, 30)),
    JUMPFX("World", "Jump Circle", Opt.color(0)),
    HAT("World", "China Hat", Opt.color(0)), TRAIL("World", "Trail", Opt.color(0), new Opt("Length", 40, 10, 100)),
    WATERMARK("World", "Watermark", Opt.color(9)), KEYBINDS("World", "Keybind List"),
    TARGETHUD("World", "Target HUD", Opt.list("Side", 1, "Left", "Right")), HITSOUND("World", "Hit Sound", Opt.list("Sound", 0, "Custom", "Orb", "Arrow", "Pling")),
    KILLSOUND("World", "Kill Sound"),
    KILLFX("World", "Kill Effect", Opt.list("Effect", 0, "Flame", "Heart", "Totem")),
    FPS("World", "FPS Counter"), PING("World", "Ping Counter"),
    SPEED("Misc", "Speed", new Opt("Speed", 0.35, 0.2, 1)), FLY("Misc", "Fly"),
    HIGHJUMP("Misc", "High Jump", new Opt("Power", 0.65, 0.45, 1.5)), SAFEWALK("Misc", "Safe Walk"),
    BRIDGE("Misc", "Auto Bridge"),
    HITBOX("Combat", "Hitboxes", new Opt("Size", 0.3, 0.1, 1)), ZOOM("World", "Zoom", new Opt("Power", 3, 2, 8)),
    DANCE("World", "Dance", new Opt("Speed", 1, 0.3, 3)), COORDS("World", "Chat Coords"), BOOST("World", "FPS Boost"),
    DEBUG("Settings", "Debug HUD"), ORE("Misc", "Auto Ore", Opt.list("Ore", 0, "Diamond", "Iron", "Gold", "Coal", "Debris")), APPLE("Misc", "Auto Apple"), ARMOR("Misc", "Auto Armor"), BAMBOO("Misc", "Auto Bamboo"), SPRINT("Misc", "Auto Sprint"),
    SLOT("Settings", "Config Slot", new Opt("Slot", 1, 1, 5)), SAVE("Settings", "Save Slot"), LOAD("Settings", "Load Slot"),
    PLAYERS("Settings", "Target Players"), MOBS("Settings", "Target Mobs");

    public static class Opt {
        public final String name;
        public final double min, max;
        public double v;
        public boolean isColor;
        public String[] values;
        static Opt list(String name, int i, String... values) { Opt o = new Opt(name, i, 0, values.length - 1); o.values = values; return o; }
        Opt(String name, double v, double min, double max) { this.name = name; this.v = v; this.min = min; this.max = max; }
        static Opt color(int i) { Opt o = list("Color", i, Colors.NAMES); o.isColor = true; return o; }
    }

    public final String tab, title;
    public final Opt[] opts;
    public boolean on, open;

    Mod(String tab, String title, Opt... opts) {
        this.tab = tab;
        this.title = title;
        this.opts = opts;
        this.on = title.equals("Watermark") || title.equals("Kill Sound") || title.startsWith("Target");
    }

    public double opt(int i) { return opts[i].v; }
    public int color(float phase) { return Colors.get((int) opts[0].v, phase); }
    public void flip() {
        if (this == SAVE) { write(slot()); return; }
        if (this == LOAD) { read(slot()); save(); return; }
        on = !on;
        save();
    }

    private static Path slot() {
        return FabricLoader.getInstance().getConfigDir().resolve("sderalpha-slot" + (int) SLOT.opt(0) + ".properties");
    }

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("sderalpha.properties"); }

    public static void save() { write(file()); }
    public static void load() { read(file()); }

    private static void write(Path path) {
        Properties p = new Properties();
        for (Mod m : values()) {
            p.setProperty(m.name(), "" + m.on);
            for (Opt o : m.opts) p.setProperty(m.name() + "." + o.name, "" + o.v);
        }
        try (Writer w = Files.newBufferedWriter(path)) { p.store(w, "Sder alpha"); } catch (IOException ignored) { }
    }

    private static void read(Path path) {
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(path)) { p.load(r); } catch (IOException e) { return; }
        for (Mod m : values()) {
            if (m == SLOT) continue;   // номер слота не меняется при загрузке
            m.on = Boolean.parseBoolean(p.getProperty(m.name(), "" + m.on));
            for (Opt o : m.opts) {
                try { o.v = Math.max(o.min, Math.min(o.max, Double.parseDouble(p.getProperty(m.name() + "." + o.name, "" + o.v)))); }
                catch (NumberFormatException ignored) { }
            }
        }
    }
}
