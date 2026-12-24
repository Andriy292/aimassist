package com.example.aimassist;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;

import java.util.HashMap;

/** Список руд 1.21.11 (включая глубинные) и их цвета для X-Ray. */
public class Ores {
    public static final String[] NAMES = {"Coal", "Iron", "Gold", "Redstone", "Lapis",
            "Diamond", "Emerald", "Quartz", "Nether Gold", "Ancient Debris"};

    public static final int[] COLORS = {0x8A8A8A, 0xE0B090, 0xFFD700, 0xFF2020, 0x2850FF,
            0x40E8FF, 0x20E040, 0xF0F0F0, 0xFFAA00, 0xA0662E};

    private static HashMap<Block, Integer> map;

    private static void init() {
        if (map != null) return;
        map = new HashMap<>();
        map.put(Blocks.COAL_ORE, 0);          map.put(Blocks.DEEPSLATE_COAL_ORE, 0);
        map.put(Blocks.IRON_ORE, 1);          map.put(Blocks.DEEPSLATE_IRON_ORE, 1);
        map.put(Blocks.GOLD_ORE, 2);          map.put(Blocks.DEEPSLATE_GOLD_ORE, 2);
        map.put(Blocks.REDSTONE_ORE, 3);      map.put(Blocks.DEEPSLATE_REDSTONE_ORE, 3);
        map.put(Blocks.LAPIS_ORE, 4);         map.put(Blocks.DEEPSLATE_LAPIS_ORE, 4);
        map.put(Blocks.DIAMOND_ORE, 5);       map.put(Blocks.DEEPSLATE_DIAMOND_ORE, 5);
        map.put(Blocks.EMERALD_ORE, 6);       map.put(Blocks.DEEPSLATE_EMERALD_ORE, 6);
        map.put(Blocks.NETHER_QUARTZ_ORE, 7);
        map.put(Blocks.NETHER_GOLD_ORE, 8);
        map.put(Blocks.ANCIENT_DEBRIS, 9);
    }

    public static int indexOf(Block block) {
        init();
        Integer i = map.get(block);
        return i == null ? -1 : i;
    }
}
