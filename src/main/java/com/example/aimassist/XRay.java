package com.example.aimassist;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

/** X-Ray: раз в секунду сканирует блоки рядом и запоминает руды. Рисует их Esp (обводка сквозь стены). */
public class XRay {
    private static volatile List<int[]> hits = new ArrayList<>();
    private static int cooldown = 0;

    public static List<int[]> hits() { return hits; }

    public static void tick(MinecraftClient mc) {
        Config c = Config.I;
        if (!c.xray || mc.player == null || mc.world == null) {
            if (!hits.isEmpty()) hits = new ArrayList<>();
            cooldown = 0;
            return;
        }
        if (--cooldown > 0) return;
        cooldown = 20;

        int r = (int) c.xrayRadius;
        BlockPos o = mc.player.getBlockPos();
        BlockPos.Mutable m = new BlockPos.Mutable();
        List<int[]> out = new ArrayList<>();
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    int x = o.getX() + dx, y = o.getY() + dy, z = o.getZ() + dz;
                    m.set(x, y, z);
                    int idx = Ores.indexOf(mc.world.getBlockState(m).getBlock());
                    if (idx < 0 || !c.xrayOre[idx]) continue;
                    out.add(new int[]{x, y, z, idx, dx * dx + dy * dy + dz * dz});
                }
            }
        }
        out.sort((a, b) -> Integer.compare(a[4], b[4]));
        if (out.size() > 700) out = new ArrayList<>(out.subList(0, 700));
        hits = out;
    }
}
