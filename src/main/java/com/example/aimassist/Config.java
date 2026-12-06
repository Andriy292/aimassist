package com.example.aimassist;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

public class Config {
    // Aim Assist (настройки как в первой версии)
    public boolean enabled = false;
    public double range = 4.5;
    public double fov = 60;
    public double speed = 0.25;      // доля угла, которую доворачиваем за тик (0.02 - 1.0)
    public double smoothness = 0.65;
    public int aimPart = 0;
    public boolean players = true;
    public boolean mobs = false;
    public boolean visibleOnly = true;
    public boolean onlyWhileAttacking = true;

    // Trigger Bot / Aura
    public boolean triggerEnabled = false;
    public int triggerMode = 0;      // 0 = 1.8 spam, 1 = 1.9 cooldown, 2 = 1.9 crits
    public double cps = 10;
    public boolean directAttack = false; // запасной способ, если нажатие кнопки не срабатывает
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

    // Экран отладки (справа сверху)
    public boolean debug = true;

    public static Config I = new Config();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Path path() { return FabricLoader.getInstance().getConfigDir().resolve("aimassist.json"); }

    public static void load() {
        try (Reader r = Files.newBufferedReader(path())) {
            Config c = GSON.fromJson(r, Config.class);
            if (c != null) {
                I = c;
                // защита от старых/битых значений
                if (I.speed < 0.02 || I.speed > 1.0) I.speed = 0.25;
                if (I.range < 1 || I.range > 6) I.range = 4.5;
                if (I.fov < 10 || I.fov > 360) I.fov = 60;
                if (I.triggerMode < 0 || I.triggerMode > 2) I.triggerMode = 0;
                if (I.espMode < 0 || I.espMode > 1) I.espMode = 0;
                if (I.aimPart < 0 || I.aimPart > 1) I.aimPart = 0;
                if (I.oreType < 0 || I.oreType > 9) I.oreType = 5;
                if (I.oreRadius < 4 || I.oreRadius > 20) I.oreRadius = 10;
                if (I.cps < 1 || I.cps > 20) I.cps = 10;
                I.oreEnabled = false; // Auto Ore всегда стартует выключенным
            }
        } catch (Exception ignored) { }
    }

    public static void save() {
        try (Writer w = Files.newBufferedWriter(path())) {
            GSON.toJson(I, w);
        } catch (Exception ignored) { }
    }
}
