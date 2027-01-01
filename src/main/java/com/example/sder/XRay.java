package com.example.sder;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.*;

/** Подсветка руд боксами сквозь стены. Сканирует понемногу. */
public class XRay {
    private static final Map<Block, Integer> ORES = new HashMap<>();
    static {
        add(0xFF30E8FF, Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE);
        add(0xFFE0B090, Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE);
        add(0xFFFFE030, Blocks.GOLD_ORE, Blocks.DEEPSLATE_GOLD_ORE);
        add(0xFF40FF60, Blocks.EMERALD_ORE, Blocks.DEEPSLATE_EMERALD_ORE);
        add(0xFFFF4040, Blocks.REDSTONE_ORE, Blocks.DEEPSLATE_REDSTONE_ORE);
        add(0xFF4070FF, Blocks.LAPIS_ORE, Blocks.DEEPSLATE_LAPIS_ORE);
        add(0xFFA05030, Blocks.ANCIENT_DEBRIS);
    }
    private static void add(int color, Block... blocks) { for (Block b : blocks) ORES.put(b, color); }

    private record Ore(BlockPos pos, int color) { }
    private static List<Ore> shown = List.of();
    private static final List<Ore> found = new ArrayList<>();
    private static BlockPos origin;
    private static int x;

    private static final int[] FILTER = {0, 0xFF30E8FF, 0xFFE0B090, 0xFFFFE030, 0xFF40FF60, 0xFFFF4040, 0xFF4070FF, 0xFFA05030};

    private static boolean wanted(int color) {
        int f = (int) Mod.XRAY.opt(1);
        return f == 0 || FILTER[f] == color;
    }

    public static void tick(MinecraftClient mc) {
        int r = (int) Mod.XRAY.opt(0);
        if (origin == null) { origin = mc.player.getBlockPos(); x = -r; found.clear(); }
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int k = 0; k < 2 && x <= r; k++, x++)
            for (int y = -r; y <= r; y++)
                for (int z = -r; z <= r; z++) {
                    m.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
                    Integer color = ORES.get(mc.world.getBlockState(m).getBlock());
                    if (color != null && wanted(color)) found.add(new Ore(m.toImmutable(), color));
                }
        if (x > r) {
            BlockPos at = mc.player.getBlockPos();
            found.sort(Comparator.comparingDouble(o -> o.pos.getSquaredDistance(at)));
            shown = new ArrayList<>(found.subList(0, Math.min(40, found.size())));
            origin = null;
        }
    }

    public static void render(DrawContext c) {
        for (Ore o : shown) {
            Vec3d a = new Vec3d(o.pos.getX(), o.pos.getY(), o.pos.getZ());
            for (int i = 0; i < 8; i++)
                for (int bit = 1; bit <= 4; bit <<= 1)
                    if ((i & bit) == 0) Visuals.line(c, corner(a, i), corner(a, i | bit), o.color);
        }
    }

    private static Vec3d corner(Vec3d a, int i) { return a.add(i & 1, (i >> 1) & 1, (i >> 2) & 1); }
}
