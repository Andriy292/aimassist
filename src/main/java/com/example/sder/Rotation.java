package com.example.sder;

import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Своя ротация по точкам (из редактора). Меняет только тело и голову. */
public final class Rotation {
    // {доля высоты, вправо, вперёд}
    private static final double[][] DEFAULT = {
        {0.868, -0.034, 0.22}, {0.649, -0.016, 0.12}, {0.413, -0.012, 0.12}, {0.56, -0.269, 0.11},
        {0.547, 0.276, 0.11}, {0.224, 0.119, 0.11}, {0.886, 0.22, 0.095}, {0.612, 0.41, 0.014},
        {0.194, 0.225, 0.007}, {0.877, 0.027, -0.22}, {0.579, -0.108, -0.12}, {0.531, -0.352, -0.11},
        {0.395, -0.047, -0.12}, {0.218, 0.159, -0.11}, {0.176, -0.141, -0.11}, {0.198, -0.225, 0.047},
        {0.608, -0.41, -0.001}
    };
    private static java.util.List<double[]> points = java.util.List.of(DEFAULT);
    private static float maxYaw = 90, maxPitch = 45, spin = 45;
    private static int every = 108, hold = 2;
    private static int ticks, index, held;
    private static float spinLeft;
    public static float yaw, pitch;

    /** Раз в тик. false = идёт разворот на 360, бить не надо. */
    public static boolean tick(Vec3d eye, LivingEntity target) {
        ticks++;
        if (every > 0 && ticks % every == 0) spinLeft = 360f;
        if (spinLeft > 0) {
            float s = Math.min(spin, spinLeft);
            yaw += s;
            spinLeft -= s;
            return false;
        }
        double[] p = points.get(index % points.size());
        double a = Math.toRadians(target.getYaw());
        double x = target.getX() + Math.cos(a) * p[1] - Math.sin(a) * p[2] - eye.x;
        double z = target.getZ() + Math.sin(a) * p[1] + Math.cos(a) * p[2] - eye.z;
        double y = target.getY() + p[0] * target.getHeight() - eye.y;
        float wantYaw = (float) Math.toDegrees(Math.atan2(z, x)) - 90f;
        float wantPitch = (float) -Math.toDegrees(Math.atan2(y, Math.sqrt(x * x + z * z)));
        yaw += MathHelper.clamp(MathHelper.wrapDegrees(wantYaw - yaw), -maxYaw, maxYaw);
        pitch = MathHelper.clamp(pitch + MathHelper.clamp(wantPitch - pitch, -maxPitch, maxPitch), -90f, 90f);
        if (++held >= hold) { held = 0; index++; }
        return true;
    }

    // -------------------------------------------------------- загрузка из файлов
    private static final String NUM = "\\s*(-?\\d*\\.?\\d+)[fFdD]?\\s*";

    public static int count() { return points.size(); }

    /** Терпеливый разбор: берёт все тройки чисел в скобках, остальные ошибки кода не мешают. */
    public static java.util.List<double[]> parse(String text) {
        var out = new java.util.ArrayList<double[]>();
        var m = java.util.regex.Pattern.compile("[\\[{(]" + NUM + "," + NUM + "," + NUM).matcher(text);
        while (m.find() && out.size() < 500) {
            double h = Double.parseDouble(m.group(1)), r = Double.parseDouble(m.group(2)), f = Double.parseDouble(m.group(3));
            if (h < 0 || h > 1.2 || Math.abs(r) > 1 || Math.abs(f) > 1) continue;   // это не точка
            out.add(new double[]{h, r, f});
        }
        return out;
    }

    private static int number(String text, String regex, int def, int min, int max) {
        var m = java.util.regex.Pattern.compile(regex).matcher(text);
        if (!m.find() || m.group(1).length() > 4) return def;
        return Math.max(min, Math.min(max, Integer.parseInt(m.group(1))));
    }

    public static java.util.Map<String, Double> settings(String text) {
        var out = new java.util.HashMap<String, Double>();
        var m = java.util.regex.Pattern.compile("(?mi)^\\s*(speed|height|side|spin|every|hold)\\s*=\\s*(-?\\d*\\.?\\d+)").matcher(text);
        while (m.find()) out.put(m.group(1).toLowerCase(), Double.parseDouble(m.group(2)));
        return out;
    }

    private static boolean apply(String text) {
        var found = parse(text);
        var set = settings(text);
        if (found.isEmpty() && set.isEmpty()) return false;
        if (found.isEmpty())        // точек нет: одна точка из height и side
            found.add(new double[]{Math.max(0, Math.min(1.2, set.getOrDefault("height", 0.6))),
                    Math.max(-1, Math.min(1, set.getOrDefault("side", 0.0))), 0});
        points = found;
        maxYaw = number(text, "\"yaw\"\\s*:\\s*(\\d+)", 90, 1, 180);
        maxPitch = number(text, "\"pitch\"\\s*:\\s*(\\d+)", 45, 1, 90);
        spin = number(text, "\"speed\"\\s*:\\s*(\\d+)", 45, 1, 180);
        every = number(text, "(?:\"every\"\\s*:\\s*|ticks\\s*%\\s*)(\\d+)", 108, 0, 9999);
        hold = number(text, "(?:\"hold\"\\s*:\\s*|held\\s*>=\\s*)(\\d+)", 2, 1, 200);
        // простые команды вида speed=40 сильнее всего остального
        if (set.containsKey("speed")) maxYaw = maxPitch = (float) Math.max(1, Math.min(180, set.get("speed")));
        if (set.containsKey("every")) every = (int) Math.max(0, Math.min(9999, set.get("every")));
        if (set.containsKey("hold")) hold = (int) Math.max(1, Math.min(200, set.get("hold")));
        if (set.containsKey("spin")) {
            spin = (float) Math.max(0, Math.min(180, set.get("spin")));
            if (spin == 0) every = 0;
        }
        index = held = ticks = 0;
        spinLeft = 0;
        return true;
    }

    private static java.nio.file.Path saved() {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("sderalpha-rotation.txt");
    }

    public static boolean load(String text) {
        if (!apply(text)) return false;
        try { java.nio.file.Files.writeString(saved(), text); } catch (java.io.IOException ignored) { }
        return true;
    }

    public static void restore() {
        try { apply(java.nio.file.Files.readString(saved())); } catch (java.io.IOException ignored) { }
    }

    public static void reset() {
        points = java.util.List.of(DEFAULT);
        maxYaw = 90; maxPitch = 45; spin = 45; every = 108; hold = 2;
        try { java.nio.file.Files.deleteIfExists(saved()); } catch (java.io.IOException ignored) { }
    }
}
