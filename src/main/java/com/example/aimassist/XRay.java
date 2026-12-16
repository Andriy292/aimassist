package com.example.aimassist;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

/**
 * X-Ray: сканирует блоки рядом и запоминает руды. Сканирование идёт по слоям, по чуть-чуть каждый тик
 * (раньше вся работа делалась за один тик и давала подвисание раз в секунду).
 */
public class XRay {
    private static volatile List<int[]> hits = new ArrayList<>();
    private static int cooldown = 0;
    private static int layer = Integer.MIN_VALUE;
    private static int ox, oy, oz, radius;
    private static List<int[]> building;

    public static List<int[]> hits() { return hits; }

    public static void tick(MinecraftClient mc) {
        Config c = Config.I;
        if (!c.xray || mc.player == null || mc.world == null) {
            if (!hits.isEmpty()) hits = new ArrayList<>();
            layer = Integer.MIN_VALUE;
            cooldown = 0;
            return;
        }
        if (layer == Integer.MIN_VALUE) {
            if (--cooldown > 0) return;
            BlockPos o = mc.player.getBlockPos();
            ox = o.getX(); oy = o.getY(); oz = o.getZ();
            radius = (int) c.xrayRadius;
            layer = -radius;
            building = new ArrayList<>();
        }

        int per = Math.max(1, (2 * radius + 1) / 8);   // весь куб за ~8 тиков
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int k = 0; k < per && layer <= radius; k++, layer++) {
            int dy = layer;
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    m.set(ox + dx, oy + dy, oz + dz);
                    int idx = Ores.indexOf(mc.world.getBlockState(m).getBlock());
                    if (idx < 0 || !c.xrayOre[idx]) continue;
                    building.add(new int[]{ox + dx, oy + dy, oz + dz, idx, dx * dx + dy * dy + dz * dz});
                }
            }
        }
        if (layer > radius) {
            building.sort((a, b) -> Integer.compare(a[4], b[4]));
            if (building.size() > 500) building = new ArrayList<>(building.subList(0, 500));
            hits = building;
            building = null;
            layer = Integer.MIN_VALUE;
            cooldown = 20;
        }
    }
}
