package com.example.aimassist;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/** След за игроком: запоминает последние позиции, рисует Esp. */
public class Trail {
    private static final ArrayList<Vec3d> pts = new ArrayList<>();

    public static List<Vec3d> points() { return pts; }

    public static void tick(MinecraftClient mc) {
        Config c = Config.I;
        if (!c.trail || mc.player == null) { pts.clear(); return; }
        Vec3d pos = mc.player.getPos().add(0, 0.1, 0);
        boolean moved = pts.isEmpty() || pts.get(pts.size() - 1).squaredDistanceTo(pos) > 0.0004;
        if (moved) pts.add(pos);
        else if (!pts.isEmpty()) pts.remove(0); // стоим на месте — след постепенно тает
        while (pts.size() > (int) c.trailLength) pts.remove(0);
    }
}
