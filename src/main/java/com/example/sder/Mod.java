package com.example.sder;

public enum Mod {
    AIM("Combat", "Aim Assist"), AURA("Combat", "Attack Aura"), TRIGGER("Combat", "Trigger Bot"),
    CLICKER("Combat", "Auto Clicker"), TOTEM("Combat", "Auto Totem"),
    PLAYERS("Combat", "Target Players"), MOBS("Combat", "Target Mobs"),
    WATERMARK("Visual", "Watermark"), KEYBINDS("Visual", "Keybind List"),
    SPEED("Misc", "Speed"), FLY("Misc", "Fly"), HIGHJUMP("Misc", "High Jump"),
    SAFEWALK("Misc", "Safe Walk"), BRIDGE("Misc", "Auto Bridge"), SPRINT("Misc", "Auto Sprint");

    public final String tab, title;
    public boolean on;

    Mod(String tab, String title) {
        this.tab = tab;
        this.title = title;
        this.on = title.equals("Watermark") || title.equals("Target Mobs") || title.equals("Target Players");
    }

    public void flip() { on = !on; }
}
