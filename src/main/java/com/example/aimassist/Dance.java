package com.example.aimassist;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.Input;
import net.minecraft.client.network.ClientPlayerEntity;

/** Dance (клавиша X): клиентская анимация танца модели твоего игрока. Видно в третьем лице (F5). */
public class Dance {
    public static boolean active = false;
    public static int ticks = 0;

    /** Сколько тиков длится один ключевой кадр (20 = 1 секунда). */
    public static final float FRAME_TICKS = 20f;

    /**
     * Позы в градусах. Порядок: 0 голова pitch, 1 голова yaw, 2 торс yaw,
     * 3-5 правая рука (pitch, yaw, roll), 6-8 левая рука, 9-11 правая нога, 12-14 левая нога.
     */
    public static final float[][] K = {
        {10,  0,   0,  -100,   0, 10,    0,  0, -25,     0, 0,  0,     0, 0,   0},
        { 0, 15,  10,   -60,   0, 10,  -10,  0, -40,     0, 0,  0,     0, 0,   0},
        { 0,-10, -10,     0,   0, 10,  -10,  0, -30,     0, 0,  2,     0, 0,  -2},
        { 0,  0,   0,   -70, -40,  0,  -70, 40,   0,     0, 0,  3,     0, 0,  -3},
        { 5,  0,   0,   -50, -30,  0,  -50, 30,   0,     0, 0,  3,     0, 0,  -3},
        { 0, 10,   0,   -70, -20,  0,  -60, 20,   0,   -70, 0,  0,     0, 0,   0},
        { 0,-10, -15,   -30,   0, 30,  -10,  0, -40,     0, 0,  0,   -80, 0, -25},
        { 0, 10,  15,   -40,   0, 10,  -30,  0, -20,   -50, 0,  0,     0, 0,   0},
        { 0,  0,   0,     0,   0,  8,    0,  0,  -8,     0, 0,  0,     0, 0,   0},
        { 0,-15,   0,     0,   0, 85,    0,  0, -10,     0, 0,  0,     0, 0,   0},
        { 0,  0,   0,   -20,   0, 70,  -40,  0, -80,     0, 0,  5,     0, 0,  -5},
        { 0,  0,   0,   -20,   0, 80,  -40,  0, -90,     0, 0,  5,     0, 0,  -5},
        { 0,  0,   0,     0,   0, 10,    0,  0, -10,     0, 0, 10,     0, 0, -10},
        {10,  0,   0,   -30,   0, 20,  -30,  0, -20,   -50, 0, 35,   -50, 0, -35},
    };

    private static final float[] OUT = new float[15]; // без выделения памяти каждый кадр

    public static void toggle() {
        active = !active;
        ticks = 0;
    }

    /** Поза в момент time (в тиках), с плавной интерполяцией между ключевыми кадрами. */
    public static float[] pose(float time) {
        float t = time * (float) Config.I.danceSpeed / FRAME_TICKS;
        int i = (int) Math.floor(t);
        float f = t - i;
        f = f * f * (3 - 2 * f);
        float[] a = K[Math.floorMod(i, K.length)], b = K[Math.floorMod(i + 1, K.length)];
        for (int j = 0; j < OUT.length; j++) OUT[j] = a[j] + (b[j] - a[j]) * f;
        return OUT;
    }

    public static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p == null || !Config.I.danceEnabled) { active = false; return; }
        if (!active) return;
        ticks++;
        Input in = p.input;
        // танец прерывается, если ты пошёл, прыгнул или присел
        if (in.pressingForward || in.pressingBack || in.pressingLeft || in.pressingRight || in.jumping || in.sneaking) {
            active = false;
        }
    }
}
