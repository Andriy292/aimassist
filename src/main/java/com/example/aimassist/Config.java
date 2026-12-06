package com.example.aimassist;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

public class Config {
    // Aim Assist
    public boolean enabled = false;
    public double range = 4.5;
    public double fov = 60;
    public double smooth = 6.0;      // скорость сглаживания (больше = быстрее подтягивает)
    public double maxSpeed = 240;    // максимум градусов в секунду
    public boolean players = true;
    public boolean mobs = false;
    public boolean visibleOnly = true;
    public boolean onlyWhileAttacking = true;

    // Trigger Bot / Aura
    public boolean triggerEnabled = false;
    public int triggerMode = 0;      // 0 = 1.8 spam, 1 = 1.9 cooldown, 2 = 1.9 crits
    public double cps = 10;
    public boolean auraEnabled = false;

    // Visual
    public boolean espEnabled = false;
    public int espMode = 0;          // 0 = 3D box, 1 = 2D box
    public boolean espPlayers = true;
    public boolean espMobs = false;
    public boolean chatCoords = false;

    // Auto Ore
    public boolean oreEnabled = false;
    public int oreType = 5;          // индекс в AutoOre.NAMES (5 = алмазы)
    public double oreRadius = 10;

    public static Config I = new Config();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Path path() { return FabricLoader.getInstance().getConfigDir().resolve("aimassist.json"); }

    public static void load() {
        try (Reader r = Files.newBufferedReader(path())) {
            Config c = GSON.fromJson(r, Config.class);
            if (c != null) I = c;
        } catch (Exception ignored) { }
    }

    public static void save() {
        try (Writer w = Files.newBufferedWriter(path())) {
            GSON.toJson(I, w);
        } catch (Exception ignored) { }
    }
}
