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

import java.util.HashSet;
import java.util.Set;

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
    private static int warnCooldown = 0, stuck = 0, fails = 0, collect = 0;
    private static boolean active = false;
    private static Path path;
    private static int node = 0;
    private static BlockPos broken;
    private static final Set<BlockPos> skip = new HashSet<>();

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
        active = true;

        // подобрать выпавшую руду
        if (collect > 0) {
            collect--;
            double dx = broken.getX() + 0.5 - p.getX(), dz = broken.getZ() + 0.5 - p.getZ();
            if (dx * dx + dz * dz > 0.2 && Math.abs(broken.getY() - p.getY()) < 2 && !Path.liquid(mc, broken.down()))
                Walk.toward(mc, Vec3d.ofCenter(broken));
            else Walk.keys(mc, false, false, false);
            return;
        }
        if (target != null && mc.world.getBlockState(target).getBlock() != want) {
            broken = target;
            collect = 15;
            target = null;
            return;
        }
        if (target == null) {
            Walk.keys(mc, false, false, false);
            target = scanStep(mc, p, want);
            path = null;
            fails = 0;
            if (target == null) Debug.ore = "scanning " + NAMES[i] + " (4 chunks)";
            return;
        }
        Debug.ore = NAMES[i] + " at " + target.getX() + " " + target.getY() + " " + target.getZ();

        Vec3d center = Vec3d.ofCenter(target);
        if (p.getCameraPosVec(1.0f).distanceTo(center) <= 3.6) {   // достаём: копаем
            boolean ok = Walk.look(p, center.x, center.y, center.z) < 20;
            Walk.keys(mc, false, false, ok);
            if (++stuck > 200) giveUp(mc);
            return;
        }
        if (path == null) { path = new Path(p.getBlockPos(), target); node = 0; stuck = 0; }
        if (path.result == null) { Walk.keys(mc, false, false, false); path.step(mc); return; }
        if (node >= path.result.size()) {       // конец участка: строим следующий
            if (path.result.isEmpty() || ++fails > 12) giveUp(mc); else path = null;
            return;
        }
        follow(mc, p, path.result.get(node));
    }

    private static void follow(MinecraftClient mc, ClientPlayerEntity p, BlockPos next) {
        double dx = next.getX() + 0.5 - p.getX(), dz = next.getZ() + 0.5 - p.getZ();
        if (dx * dx + dz * dz < 0.16 && Math.abs(p.getY() - next.getY()) < 0.9) { node++; stuck = 0; return; }
        if (++stuck > 160) { if (++fails > 3) giveUp(mc); else path = null; return; }

        boolean up = next.getY() > p.getY() + 0.5, down = next.getY() < p.getY() - 0.5;
        BlockPos[] check = {up ? p.getBlockPos().up(2) : null, next.up(2), next.up(), next};
        for (BlockPos b : check) {
            if (b == null || b.equals(next.up(2)) && !down) continue;
            if (Path.passable(mc, b)) continue;
            if (Path.liquid(mc, b.up())) { giveUp(mc); return; }
            selectTool(mc, p, b);
            Vec3d c = Vec3d.ofCenter(b);
            Walk.keys(mc, false, false, Walk.look(p, c.x, c.y, c.z) < 25);
            return;
        }
        if (mc.world.getBlockState(next.down()).getFluidState().isEmpty()) {
            float err = Walk.look(p, next.getX() + 0.5, p.getCameraPosVec(1.0f).y - 0.4, next.getZ() + 0.5);
            Walk.keys(mc, err < 35, up && p.isOnGround() && err < 35, false);
        } else giveUp(mc);
    }

    private static void selectTool(MinecraftClient mc, ClientPlayerEntity p, BlockPos b) {
        int best = p.inventory.selectedSlot;
        float speed = p.inventory.getStack(best).getMiningSpeedMultiplier(mc.world.getBlockState(b));
        for (int i = 0; i < 9; i++) {
            float v = p.inventory.getStack(i).getMiningSpeedMultiplier(mc.world.getBlockState(b));
            if (v > speed) { speed = v; best = i; }
        }
        p.inventory.selectedSlot = best;
    }

    private static void giveUp(MinecraftClient mc) {
        if (target != null) skip.add(target);
        target = null;
        path = null;
        stuck = 0;
        Walk.keys(mc, false, false, false);
    }

    // сканирование 4 чанка во все стороны, понемногу каждый тик
    private static int sx = Integer.MIN_VALUE;
    private static BlockPos sBest, sOrigin;
    private static double sBestD;

    private static BlockPos scanStep(MinecraftClient mc, ClientPlayerEntity p, Block want) {
        int r = (int) Config.I.oreRange;
        if (sx == Integer.MIN_VALUE) {
            sx = -r;
            sBest = null;
            sBestD = Double.MAX_VALUE;
            sOrigin = p.getBlockPos();
        }
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int k = 0; k < 4 && sx <= r; k++, sx++) {
            for (int dy = -32; dy <= 32; dy++) {
                int y = sOrigin.getY() + dy;
                if (y < 1 || y > 255) continue;
                for (int dz = -r; dz <= r; dz++) {
                    m.set(sOrigin.getX() + sx, y, sOrigin.getZ() + dz);
                    if (mc.world.getBlockState(m).getBlock() != want || skip.contains(m)) continue;
                    double d = m.getSquaredDistance(sOrigin);
                    if (d < sBestD) { sBestD = d; sBest = m.toImmutable(); }
                }
            }
        }
        if (sx > r) { sx = Integer.MIN_VALUE; return sBest; }
        return null;
    }

    private static void release(MinecraftClient mc) {
        if (!active) return;
        active = false;
        target = null;
        path = null;
        collect = 0;
        sx = Integer.MIN_VALUE;
        skip.clear();
        Walk.keys(mc, false, false, false);
    }
}
