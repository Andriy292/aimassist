package com.example.aimassist;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;

import java.util.HashMap;

/** Список руд 1.16.5 и их цвета (для X-Ray). Порядок такой же, как в Auto Ore. */
public class Ores {
    public static final String[] NAMES = {"Coal", "Iron", "Gold", "Redstone", "Lapis",
            "Diamond", "Emerald", "Quartz", "Nether Gold", "Ancient Debris"};

    // уголь — серый, железо — розово-бежевое, золото — жёлтое, редстоун — красный, лазурит — синий,
    // алмаз — голубой, изумруд — зелёный, кварц — белый, незер-золото — оранжевый, обломки — коричневые
    public static final int[] COLORS = {0x8A8A8A, 0xE0B090, 0xFFD700, 0xFF2020, 0x2850FF,
            0x40E8FF, 0x20E040, 0xF0F0F0, 0xFFAA00, 0xA0662E};

    private static HashMap<Block, Integer> map;

    private static void init() {
        if (map != null) return;
        Block[] b = {Blocks.COAL_ORE, Blocks.IRON_ORE, Blocks.GOLD_ORE, Blocks.REDSTONE_ORE,
                Blocks.LAPIS_ORE, Blocks.DIAMOND_ORE, Blocks.EMERALD_ORE, Blocks.NETHER_QUARTZ_ORE,
                Blocks.NETHER_GOLD_ORE, Blocks.ANCIENT_DEBRIS};
        map = new HashMap<>();
        for (int i = 0; i < b.length; i++) map.put(b[i], i);
    }

    /** Индекс руды или -1. */
    public static int indexOf(Block block) {
        init();
        Integer i = map.get(block);
        return i == null ? -1 : i;
    }
}
