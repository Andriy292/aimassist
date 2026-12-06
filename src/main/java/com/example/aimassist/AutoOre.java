package com.example.aimassist;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Auto Ore: находит выбранную руду рядом, поворачивается к ней, держит кнопку атаки (копает),
 * идёт к ней и прорывает блоки на пути. Добив жилы: после разрушения берёт следующую ближайшую.
 */
public class AutoOre {
    public static final String[] NAMES = {"Coal", "Iron", "Gold", "Redstone", "Lapis",
            "Diamond", "Emerald", "Quartz", "Nether Gold", "Ancient Debris"};

    private static Block[] blocks() {
        return new Block[]{Blocks.COAL_ORE, Blocks.IRON_ORE, Blocks.GOLD_ORE, Blocks.REDSTONE_ORE,
                Blocks.LAPIS_ORE, Blocks.DIAMOND_ORE, Blocks.EMERALD_ORE, Blocks.NETHER_QUARTZ_ORE,
                Blocks.NETHER_GOLD_ORE, Blocks.ANCIENT_DEBRIS};
    }

    private static BlockPos target;
    private static int scanCooldown = 0;
    private static boolean active = false;

    private static Block want() {
        Block[] b = blocks();
        int i = Math.max(0, Math.min(b.length - 1, Config.I.oreType));
        return b[i];
    }

    /** Раз в тик: поиск цели, копание, ходьба. */
    public static void tick(MinecraftClient mc) {
        Config c = Config.I;
        ClientPlayerEntity p = mc.player;
        if (!c.oreEnabled || p == null || mc.world == null || mc.currentScreen != null) { release(mc); return; }

        Block want = want();
        if (target != null && mc.world.getBlockState(target).getBlock() != want) target = null;
        if (target == null && --scanCooldown <= 0) {
            scanCooldown = 10;
            target = scan(mc, p, want, (int) c.oreRadius);
        }
        if (target == null) { release(mc); return; }

        active = true;
        Vec3d center = Vec3d.ofCenter(target);
        double dist = p.getCameraPosVec(1.0f).distanceTo(center);

        mc.options.keyAttack.setPressed(true);                 // копаем всё, что на линии прицела
        boolean walk = dist > 3.6;                             // далеко — идём вперёд
        mc.options.keyForward.setPressed(walk);
        mc.options.keyJump.setPressed(walk && p.horizontalCollision && p.isOnGround());
    }

    /** Каждый кадр: плавно смотрим на руду. */
    public static void frame(MinecraftClient mc, float td, double dt) {
        Config c = Config.I;
        ClientPlayerEntity me = mc.player;
        if (!c.oreEnabled || target == null || me == null || mc.world == null || mc.currentScreen != null) return;

        Vec3d eye = me.getCameraPosVec(td);
        Vec3d ctr = Vec3d.ofCenter(target);
        float[] a = AimAssist.angles(eye, ctr.x, ctr.y, ctr.z);
        float vy = MathHelper.lerp(td, me.prevYaw, me.yaw);
        float vp = MathHelper.lerp(td, me.prevPitch, me.pitch);
        AimAssist.rotateTo(me, vy, vp, a[0], a[1], dt, c.smooth, c.maxSpeed);
    }

    private static BlockPos scan(MinecraftClient mc, ClientPlayerEntity p, Block want, int r) {
        BlockPos o = p.getBlockPos();
        Vec3d eye = p.getCameraPosVec(1.0f);
        BlockPos.Mutable m = new BlockPos.Mutable();
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    m.set(o.getX() + dx, o.getY() + dy, o.getZ() + dz);
                    if (mc.world.getBlockState(m).getBlock() != want) continue;
                    double d = Vec3d.ofCenter(m).squaredDistanceTo(eye);
                    if (d < bestD) { bestD = d; best = m.toImmutable(); }
                }
            }
        }
        return best;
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
