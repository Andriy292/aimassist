package com.example.aimassist;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.PickaxeItem;
import net.minecraft.text.LiteralText;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/**
 * Auto Ore: находит выбранную руду рядом, берёт нужную кирку из хотбара, поворачивается к руде,
 * копает и идёт к ней. Если подходящей кирки нет — ничего не делает и пишет, что нужно.
 */
public class AutoOre {
    public static final String[] NAMES = {"Coal", "Iron", "Gold", "Redstone", "Lapis",
            "Diamond", "Emerald", "Quartz", "Nether Gold", "Ancient Debris"};

    // Какой уровень кирки нужен: 0 = любая, 1 = каменная+, 2 = железная+, 3 = алмазная+
    private static final int[] NEED = {0, 1, 2, 2, 1, 2, 2, 0, 0, 3};
    private static final String[] NEED_NAME = {"любая кирка", "каменная кирка или лучше",
            "железная кирка или лучше", "алмазная кирка или лучше"};

    private static Block[] blocks() {
        return new Block[]{Blocks.COAL_ORE, Blocks.IRON_ORE, Blocks.GOLD_ORE, Blocks.REDSTONE_ORE,
                Blocks.LAPIS_ORE, Blocks.DIAMOND_ORE, Blocks.EMERALD_ORE, Blocks.NETHER_QUARTZ_ORE,
                Blocks.NETHER_GOLD_ORE, Blocks.ANCIENT_DEBRIS};
    }

    private static BlockPos target;
    private static int scanCooldown = 0;
    private static int warnCooldown = 0;
    private static boolean active = false;

    private static int index() {
        return Math.max(0, Math.min(NEED.length - 1, Config.I.oreType));
    }

    /** Ищет в хотбаре подходящую кирку. Возвращает слот или -1. */
    private static int findPickaxe(ClientPlayerEntity p, int need) {
        int cur = p.inventory.selectedSlot;
        if (levelOf(p.inventory.getStack(cur)) >= need) return cur; // уже в руке
        int best = -1, bestLevel = 99;
        for (int i = 0; i < 9; i++) {
            int lv = levelOf(p.inventory.getStack(i));
            if (lv >= need && lv < bestLevel) { best = i; bestLevel = lv; }
        }
        return best;
    }

    /** Уровень кирки (золотая = как деревянная), -1 если это не кирка. */
    private static int levelOf(ItemStack s) {
        if (s == null || s.isEmpty()) return -1;
        Item it = s.getItem();
        if (!(it instanceof PickaxeItem)) return -1;
        return ((PickaxeItem) it).getMaterial().getMiningLevel();
    }

    /** Раз в тик: поиск цели, поворот, копание, ходьба. */
    public static void tick(MinecraftClient mc) {
        Config c = Config.I;
        ClientPlayerEntity p = mc.player;
        if (!c.oreEnabled || p == null || mc.world == null) { Debug.ore = "off"; release(mc); return; }
        if (mc.currentScreen != null) { Debug.ore = "menu open"; release(mc); return; }

        int i = index();
        int slot = findPickaxe(p, NEED[i]);
        if (slot < 0) {
            Debug.ore = "need: " + NEED_NAME[NEED[i]] + " (in hotbar)";
            if (--warnCooldown <= 0) {
                warnCooldown = 60;
                p.sendMessage(new LiteralText("Auto Ore (" + NAMES[i] + "): нужна " + NEED_NAME[NEED[i]]
                        + " в хотбаре"), true);
            }
            release(mc);
            return;
        }
        if (p.inventory.selectedSlot != slot) p.inventory.selectedSlot = slot;

        Block want = blocks()[i];
        if (target != null && mc.world.getBlockState(target).getBlock() != want) target = null;
        if (target == null) target = scanStep(mc, p, want, (int) c.oreRadius);
        if (target == null) { Debug.ore = "no " + NAMES[i] + " ore within " + (int) c.oreRadius; release(mc); return; }

        active = true;
        Vec3d center = Vec3d.ofCenter(target);
        Vec3d eye = p.getCameraPosVec(1.0f);
        double dist = eye.distanceTo(center);
        Debug.ore = NAMES[i] + " at " + target.getX() + " " + target.getY() + " " + target.getZ()
                + " (" + (int) dist + " m)";

        // поворот к руде
        float[] a = AimAssist.angles(eye, center.x, center.y, center.z);
        AimAssist.step(p, a[0], a[1], Math.max(c.speed, 0.3));

        mc.options.keyAttack.setPressed(true);                 // копаем всё, что на линии прицела
        boolean walk = dist > 3.6;                             // далеко — идём вперёд
        mc.options.keyForward.setPressed(walk);
        mc.options.keyJump.setPressed(walk && p.horizontalCollision && p.isOnGround());
    }

    // сканирование по слоям: по чуть-чуть каждый тик, без подвисаний
    private static int sLayer = Integer.MIN_VALUE, sCool = 0;
    private static BlockPos sBest, sOrigin;
    private static double sBestD;

    private static BlockPos scanStep(MinecraftClient mc, ClientPlayerEntity p, Block want, int r) {
        if (sLayer == Integer.MIN_VALUE) {
            if (--sCool > 0) return null;
            sLayer = -r;
            sBest = null;
            sBestD = Double.MAX_VALUE;
            sOrigin = p.getBlockPos();
        }
        Vec3d eye = p.getCameraPosVec(1.0f);
        BlockPos.Mutable m = new BlockPos.Mutable();
        int per = Math.max(1, (2 * r + 1) / 6);
        for (int k = 0; k < per && sLayer <= r; k++, sLayer++) {
            int dy = sLayer;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    m.set(sOrigin.getX() + dx, sOrigin.getY() + dy, sOrigin.getZ() + dz);
                    if (mc.world.getBlockState(m).getBlock() != want) continue;
                    double d = Vec3d.ofCenter(m).squaredDistanceTo(eye);
                    if (d < sBestD) { sBestD = d; sBest = m.toImmutable(); }
                }
            }
        }
        if (sLayer > r) {
            sLayer = Integer.MIN_VALUE;
            sCool = 20;
            return sBest;
        }
        return null;
    }

    private static void release(MinecraftClient mc) {
        if (!active) return;
        active = false;
        target = null;
        mc.options.keyAttack.setPressed(false);
        mc.options.keyForward.setPressed(false);
        mc.options.keyJump.setPressed(false);
    }
}
