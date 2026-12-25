package com.example.sder;

import net.fabricmc.loader.api.FabricLoader;
import java.io.*;
import java.nio.file.*;
import java.util.Properties;

public enum Mod {
    AURA("Combat", "Attack Aura", new Opt("Range", 3.2, 1, 6), new Opt("Speed", 1, 0.1, 1)),
    AIM("Combat", "Aim Assist", new Opt("Speed", 0.25, 0.05, 1), new Opt("Range", 4.5, 2, 6)),
    TRIGGER("Combat", "Trigger Bot"), CLICKER("Combat", "Auto Clicker", new Opt("CPS", 10, 1, 20)),
    TOTEM("Combat", "Auto Totem"),
    ESP("Visual", "ESP Box", Opt.color(2)), SKELETON("Visual", "ESP Skeleton", Opt.color(1)),
    HAT("World", "China Hat", Opt.color(0)), TRAIL("World", "Trail", Opt.color(0), new Opt("Length", 40, 10, 100)),
    WATERMARK("World", "Watermark", Opt.color(9)), KEYBINDS("World", "Keybind List"),
    SPEED("Misc", "Speed", new Opt("Speed", 0.35, 0.2, 1)), FLY("Misc", "Fly"),
    HIGHJUMP("Misc", "High Jump", new Opt("Power", 0.65, 0.45, 1.5)), SAFEWALK("Misc", "Safe Walk"),
    BRIDGE("Misc", "Auto Bridge"), BAMBOO("Misc", "Auto Bamboo"), SPRINT("Misc", "Auto Sprint"),
    PLAYERS("Settings", "Target Players"), MOBS("Settings", "Target Mobs");

    public static class Opt {
        public final String name;
        public final double min, max;
        public double v;
        public boolean isColor;
        Opt(String name, double v, double min, double max) { this.name = name; this.v = v; this.min = min; this.max = max; }
        static Opt color(int i) { Opt o = new Opt("Color", i, 0, Colors.NAMES.length - 1); o.isColor = true; return o; }
    }

    public final String tab, title;
    public final Opt[] opts;
    public boolean on, open;

    Mod(String tab, String title, Opt... opts) {
        this.tab = tab;
        this.title = title;
        this.opts = opts;
        this.on = title.equals("Watermark") || title.startsWith("Target");
    }

    public double opt(int i) { return opts[i].v; }
    public int color(float phase) { return Colors.get((int) opts[0].v, phase); }
    public void flip() { on = !on; save(); }

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("sderalpha.properties"); }

    public static void save() {
        Properties p = new Properties();
        for (Mod m : values()) {
            p.setProperty(m.name(), "" + m.on);
            for (Opt o : m.opts) p.setProperty(m.name() + "." + o.name, "" + o.v);
        }
        try (Writer w = Files.newBufferedWriter(file())) { p.store(w, "Sder alpha"); } catch (IOException ignored) { }
    }

    public static void load() {
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(file())) { p.load(r); } catch (IOException e) { return; }
        for (Mod m : values()) {
            m.on = Boolean.parseBoolean(p.getProperty(m.name(), "" + m.on));
            for (Opt o : m.opts) {
                try { o.v = Math.max(o.min, Math.min(o.max, Double.parseDouble(p.getProperty(m.name() + "." + o.name, "" + o.v)))); }
                catch (NumberFormatException ignored) { }
            }
        }
    }
}
