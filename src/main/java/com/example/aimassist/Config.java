package com.example.aimassist;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

public class Config {
    public boolean enabled = false;
    public double range = 4.5;
    public double fov = 60;
    public double speed = 0.25;
    public boolean players = true;
    public boolean mobs = false;
    public boolean visibleOnly = true;
    public boolean onlyWhileAttacking = true;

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
