package com.example.aimassist;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

public class Config {
    // ---------- Combat ----------
    public boolean enabled = false;          // Aim Assist
    public double range = 4.5;
    public double fov = 60;
    public double speed = 0.25;
    public double smoothness = 0.65;
    public int aimPart = 0;                  // 0 = голова, 1 = грудь
    public boolean players = true;
    public boolean mobs = false;
    public boolean visibleOnly = true;
    public boolean onlyWhileAttacking = true;

    public boolean triggerEnabled = false;
    public int triggerMode = 0;              // 0 = 1.8 spam, 1 = 1.9 cooldown, 2 = 1.9 crits
    public double cps = 10;
    public boolean directAttack = false;
    public boolean triggerJump = false;      // Trigger Bot: сам прыгает для крита в режиме 1.9 Crits

    public boolean auraEnabled = false;
    public int auraMode = 0;                 // поворот: 0 = Silent (body), 1 = Camera, 2 = Matrix
    public int auraAttack = 1;               // 0 = 1.8 Spam, 1 = 1.9, 2 = 1.9 Crits, 3 = Jump Crits, 4 = Combo, 5 = Legit (без пакета)
    public double auraRange = 3.0;           // в блоках
    public double auraFov = 360;

    public boolean crystalEnabled = false;   // Crystal Aura
    public boolean crystalAwait = true;
    public int crystalSequential = 1;        // 0 = Off, 1 = Strong
    public int crystalRotate = 1;            // 0 = Off, 1 = Silent, 2 = Instant
    public int crystalTargetLogic = 0;       // 0 = Distance, 1 = Health
    public double crystalTargetRange = 10.0;
    public int crystalInteract = 0;          // 0 = Default, 1 = Strict
    public double crystalPlaceDelay = 0;
    public double crystalPlaceRange = 5.0;
    public double crystalPlaceWallRange = 3.5;
    public boolean crystalInhibit = true;
    public double crystalBreakDelay = 0;
    public double crystalBreakRange = 5.0;
    public double crystalBreakWallRange = 3.5;
    public double crystalMinDamage = 6.0;
    public double crystalMaxSelfDamage = 10.0;
    public boolean crystalOverrideSelf = true;
    public boolean crystalSacrificeTotem = true;
    public boolean crystalArmorBreaker = true;
    public double crystalArmorScale = 5.0;
    public double crystalFacePlaceHp = 5.0;
    public boolean crystalIgnoreTerrain = true;
    public int crystalSwitch = 1;            // 0 = NONE, 1 = NORMAL, 2 = SILENT, 3 = INVENTORY
    public int crystalAntiWeakness = 2;      // 0 = NONE, 1 = NORMAL, 2 = SILENT, 3 = INVENTORY
    public boolean crystalPauseMining = true;
    public boolean crystalPauseEating = true;
    public boolean crystalPauseInventory = false;
    public double crystalPauseHp = 8.0;
    public boolean crystalPlaceFailsafe = true;
    public boolean crystalBreakFailsafe = true;
    public double crystalMaxAttempts = 5;
    public int crystalSwing = 1;             // 0 = Both, 1 = Place, 2 = Break, 3 = ServerSide
    public boolean crystalRender = true;
    public double crystalRenderHoldMs = 500;
    public int crystalColor = 9;             // Pink default

    public boolean targetHud = true;
    public boolean hitboxEnabled = false;    // Hitboxes: увеличенный хитбокс игроков (видно на F3+B)
    public double hitboxWidth = 0.3;
    public double hitboxHeight = 0.0;
    public boolean clickerEnabled = false;   // Auto Clicker
    public double clickerCps = 10;
    public boolean clickerOnlyEntity = true;
    public boolean totemEnabled = false;     // Auto Totem
    public double totemHealth = 20;          // брать тотем в левую руку, когда HP <= этого (20 = всегда)
    public boolean hitSound = false;
    public int hitSoundType = 0;
    public double hitVolume = 1.0;
    public boolean killEffect = false;
    public int killEffectType = 0;

    // ---------- Visual ----------
    public boolean espEnabled = false;
    public int espMode = 0;                  // 0 = 3D, 1 = 2D
    public boolean espPlayers = true;
    public boolean espMobs = false;
    public boolean espItems = false;
    public boolean espHp = true;
    public boolean espName = true;
    public boolean itemEspName = true;
    public boolean espRainbow = false;
    public double espDistance = 64;          // дальность ESP (меньше = быстрее)
    public boolean chinaHat = false;
    public boolean skeleton = false;
    public boolean trailHead = true, trailBody = true, trailFeet = true;
    public int espColor = 2, mobColor = 5, itemColor = 4, skeletonColor = 1, hatColor = 0, trailColor = 0, hudColor = 10;
    public boolean chatCoords = false;
    public boolean fpsCounter = true;
    public boolean watermark = true;
    public boolean overlay = true;           // общий выключатель оверлеев (HUD и ESP) — удобно проверять FPS
    public boolean danceEnabled = false;     // Dance (клавиша X)
    public double danceSpeed = 1.0;
    public boolean pingCounter = true;
    public boolean keybindHud = true;
    public boolean zoomEnabled = true;
    public double zoomFactor = 4.0;          // клавиша Z

    // ---------- World ----------
    public boolean xray = false;
    public double xrayRadius = 16;
    public boolean[] xrayOre = {true, true, true, true, true, true, true, true, true, true};
    public boolean trail = false;
    public double trailLength = 40;
    public boolean fogEnabled = false;
    public double fogR = 120, fogG = 60, fogB = 200;
    public boolean fpsBoost = false;

    // ---------- Misc ----------
    public boolean oreEnabled = false;
    public int oreType = 5;
    public double oreRadius = 10;
    public double oreRange = 64;
    public boolean appleEnabled = false;
    public boolean speedEnabled = false;
    public double speedMult = 1.5;
    public boolean flyEnabled = false;
    public double flySpeed = 1.0;
    public boolean jumpEnabled = false;
    public double jumpMult = 1.5;
    public boolean bridgeEnabled = false;    // Auto Bridge
    public int bridgeMode = 1;               // 0 = Legit, 1 = Normal, 2 = Super
    public double bridgeLook = 1000;         // сколько мс голова смотрит на поставленный блок
    public boolean bridgeDirect = false;     // запасной способ, если нажатием кнопки не попасть в грань
    public boolean bridgeBody = true;        // Auto Bridge: поворот телом (silent), а не камерой
    public boolean safeWalk = false;
    public boolean bambooEnabled = false;    // Auto Bamboo: бросок всех взрывных зелий под ноги
    public double bambooSeconds = 2.0;
    public boolean autoArmor = false;
    public boolean elytraTarget = false;
    public double elytraRange = 60;
    public boolean elytraAutoFirework = true;
    public double elytraMinSpeed = 1.0;      // блоков за тик
    public boolean elytraAutoSword = true;
    public boolean elytraAttack = true;

    // ---------- Settings ----------
    public boolean debug = false;

    /** Aura крутит камеру (режим Camera или Legit), а не тело. */
    public boolean auraCamera() { return auraEnabled && (auraMode == 1 || auraAttack == 5); }

    public static Config I = new Config();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static Path dir() { return FabricLoader.getInstance().getConfigDir(); }
    private static Path mainPath() { return dir().resolve("aimassist.json"); }
    private static Path slotPath(int n) { return dir().resolve("sderalpha-slot" + (n + 1) + ".json"); }

    private static double cl(double v, double lo, double hi, double def) {
        return (Double.isNaN(v) || v < lo || v > hi) ? def : v;
    }

    /** Защита от старых/битых значений. */
    private static void validate(Config c) {
        c.range = cl(c.range, 1, 6, 4.5);
        c.fov = cl(c.fov, 10, 360, 60);
        c.speed = cl(c.speed, 0.02, 1.0, 0.25);
        c.smoothness = cl(c.smoothness, 0, 0.95, 0.65);
        c.cps = cl(c.cps, 1, 20, 10);
        c.auraRange = cl(c.auraRange, 1, 6, 3.0);
        c.auraFov = cl(c.auraFov, 30, 360, 360);
        c.crystalTargetRange = cl(c.crystalTargetRange, 1, 15, 10.0);
        c.crystalPlaceDelay = cl(c.crystalPlaceDelay, 0, 20, 0);
        c.crystalPlaceRange = cl(c.crystalPlaceRange, 1, 6, 5.0);
        c.crystalPlaceWallRange = cl(c.crystalPlaceWallRange, 0, 6, 3.5);
        c.crystalBreakDelay = cl(c.crystalBreakDelay, 0, 20, 0);
        c.crystalBreakRange = cl(c.crystalBreakRange, 1, 6, 5.0);
        c.crystalBreakWallRange = cl(c.crystalBreakWallRange, 0, 6, 3.5);
        c.crystalMinDamage = cl(c.crystalMinDamage, 1, 20, 6.0);
        c.crystalMaxSelfDamage = cl(c.crystalMaxSelfDamage, 1, 20, 10.0);
        c.crystalArmorScale = cl(c.crystalArmorScale, 0, 40, 5.0);
        c.crystalFacePlaceHp = cl(c.crystalFacePlaceHp, 0, 20, 5.0);
        c.crystalPauseHp = cl(c.crystalPauseHp, 2, 10, 8.0);
        c.crystalMaxAttempts = cl(c.crystalMaxAttempts, 1, 30, 5);
        c.crystalRenderHoldMs = cl(c.crystalRenderHoldMs, 100, 1000, 500);
        if (c.crystalSequential < 0 || c.crystalSequential > 1) c.crystalSequential = 1;
        if (c.crystalRotate < 0 || c.crystalRotate > 2) c.crystalRotate = 1;
        if (c.crystalTargetLogic < 0 || c.crystalTargetLogic > 1) c.crystalTargetLogic = 0;
        if (c.crystalInteract < 0 || c.crystalInteract > 1) c.crystalInteract = 0;
        if (c.crystalSwitch < 0 || c.crystalSwitch > 3) c.crystalSwitch = 1;
        if (c.crystalAntiWeakness < 0 || c.crystalAntiWeakness > 3) c.crystalAntiWeakness = 2;
        if (c.crystalSwing < 0 || c.crystalSwing > 3) c.crystalSwing = 1;
        c.hitVolume = cl(c.hitVolume, 0, 2, 1.0);
        c.xrayRadius = cl(c.xrayRadius, 6, 24, 16);
        c.trailLength = cl(c.trailLength, 10, 100, 40);
        c.fogR = cl(c.fogR, 0, 255, 120);
        c.fogG = cl(c.fogG, 0, 255, 60);
        c.fogB = cl(c.fogB, 0, 255, 200);
        c.oreRadius = cl(c.oreRadius, 4, 20, 10);
        c.oreRange = cl(c.oreRange, 16, 64, 64);
        c.speedMult = cl(c.speedMult, 1, 3, 1.5);
        c.flySpeed = cl(c.flySpeed, 0.5, 5, 1.0);
        c.jumpMult = cl(c.jumpMult, 1, 3, 1.5);
        c.zoomFactor = cl(c.zoomFactor, 1.5, 10, 4.0);
        c.bridgeLook = cl(c.bridgeLook, 0, 2000, 1000);
        c.elytraRange = cl(c.elytraRange, 10, 100, 60);
        c.elytraMinSpeed = cl(c.elytraMinSpeed, 0.3, 2.0, 1.0);
        if (c.bridgeMode < 0 || c.bridgeMode > 2) c.bridgeMode = 1;
        if (c.auraMode < 0 || c.auraMode > 2) c.auraMode = 0;
        if (c.auraAttack < 0 || c.auraAttack > 5) c.auraAttack = 1;
        c.hitboxWidth = cl(c.hitboxWidth, 0, 1.0, 0.3);
        c.hitboxHeight = cl(c.hitboxHeight, 0, 0.5, 0.0);
        c.clickerCps = cl(c.clickerCps, 1, 20, 10);
        c.totemHealth = cl(c.totemHealth, 1, 20, 20);
        c.espDistance = cl(c.espDistance, 16, 128, 64);
        c.danceSpeed = cl(c.danceSpeed, 0.5, 2.0, 1.0);
        c.bambooSeconds = cl(c.bambooSeconds, 1, 4, 2.0);
        if (c.triggerMode < 0 || c.triggerMode > 2) c.triggerMode = 0;
        if (c.espMode < 0 || c.espMode > 1) c.espMode = 0;
        if (c.aimPart < 0 || c.aimPart > 1) c.aimPart = 0;
        if (c.oreType < 0 || c.oreType > 9) c.oreType = 5;
        if (c.hitSoundType < 0 || c.hitSoundType > 5) c.hitSoundType = 0;
        if (c.killEffectType < 0 || c.killEffectType > 4) c.killEffectType = 0;
        if (c.xrayOre == null || c.xrayOre.length != 10) c.xrayOre = new Config().xrayOre;
    }

    private static Config read(Path p) {
        try (Reader r = Files.newBufferedReader(p)) {
            Config c = GSON.fromJson(r, Config.class);
            if (c != null) { validate(c); return c; }
        } catch (Exception ignored) { }
        return null;
    }

    private static void write(Path p, Config c) {
        try (Writer w = Files.newBufferedWriter(p)) {
            GSON.toJson(c, w);
        } catch (Exception ignored) { }
    }

    public static void load() {
        Config c = read(mainPath());
        if (c != null) {
            I = c;
            // «опасные» режимы всегда стартуют выключенными
            I.oreEnabled = false;
            I.appleEnabled = false;
            I.flyEnabled = false;
            I.fpsBoost = false;
            I.bridgeEnabled = false;
            I.elytraTarget = false;
            I.crystalEnabled = false;
        }
    }

    public static void save() { write(mainPath(), I); }

    public static boolean slotExists(int n) { return Files.exists(slotPath(n)); }
    public static void saveSlot(int n) { write(slotPath(n), I); }
    public static boolean loadSlot(int n) {
        Config c = read(slotPath(n));
        if (c == null) return false;
        I = c;
        save();
        return true;
    }
    public static void deleteSlot(int n) {
        try { Files.deleteIfExists(slotPath(n)); } catch (Exception ignored) { }
    }
}
