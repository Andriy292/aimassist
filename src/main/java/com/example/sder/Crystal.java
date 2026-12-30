package com.example.sder;

import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

/** Ставит кристаллы на обсидиан рядом с целью и взрывает их. */
public class Crystal {
    private static int wait = 0;
    private static BlockPos shown;
    private static long shownAt = 0;

    /** Рамка на блоке, куда ставится кристалл, и счётчик под прицелом. */
    public static void render(DrawContext c, MinecraftClient mc) {
        int count = mc.player.getOffHandStack().isOf(Items.END_CRYSTAL) ? mc.player.getOffHandStack().getCount() : 0;
        for (int i = 0; i < 36; i++) {
            var st = mc.player.getInventory().getStack(i);
            if (st.isOf(Items.END_CRYSTAL)) count += st.getCount();
        }
        c.drawCenteredTextWithShadow(mc.textRenderer, "Crystals: " + count,
                c.getScaledWindowWidth() / 2, c.getScaledWindowHeight() / 2 + 14, count > 8 ? 0xFFFF80CC : 0xFFFF4040);
        if (shown == null || System.currentTimeMillis() - shownAt > 800) return;
        Vec3d a = new Vec3d(shown.getX(), shown.getY(), shown.getZ());
        for (int i = 0; i < 8; i++)
            for (int bit = 1; bit <= 4; bit <<= 1)
                if ((i & bit) == 0) Visuals.line(c, a.add(i & 1, (i >> 1) & 1, (i >> 2) & 1),
                        a.add((i | bit) & 1, ((i | bit) >> 1) & 1, ((i | bit) >> 2) & 1), 0xFFF06ACD);
    }

    public static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (wait > 0) { wait--; return; }
        double range = Mod.CRYSTAL.opt(0);
        LivingEntity target = null;
        double best = 10 * 10;
        for (Entity e : mc.world.getEntities()) {
            if (e == p || !(e instanceof LivingEntity l) || !l.isAlive()) continue;
            boolean ok = Mod.PLAYERS.on && e instanceof PlayerEntity || Mod.MOBS.on && e instanceof MobEntity;
            if (ok && p.squaredDistanceTo(e) < best) { best = p.squaredDistanceTo(e); target = l; }
        }
        if (target == null) return;

        // 1. взорвать кристалл рядом с целью (но не вплотную к себе)
        for (Entity e : mc.world.getEntities()) {
            if (!(e instanceof EndCrystalEntity) || e.squaredDistanceTo(target) > 36) continue;
            if (p.squaredDistanceTo(e) > range * range || p.squaredDistanceTo(e) < 6) continue;
            mc.interactionManager.attackEntity(p, e);
            p.swingHand(Hand.MAIN_HAND);
            wait = (int) Mod.CRYSTAL.opt(1);
            return;
        }

        // 2. поставить новый
        Hand hand = Hand.OFF_HAND;
        if (!p.getOffHandStack().isOf(Items.END_CRYSTAL)) {
            int slot = -1;
            for (int i = 0; i < 9; i++) if (p.getInventory().getStack(i).isOf(Items.END_CRYSTAL)) { slot = i; break; }
            if (slot < 0) return;
            p.getInventory().setSelectedSlot(slot);
            hand = Hand.MAIN_HAND;
        }
        BlockPos base = null;
        double near = 25;
        BlockPos at = target.getBlockPos();
        for (BlockPos b : BlockPos.iterate(at.add(-3, -2, -3), at.add(3, 0, 3))) {
            var state = mc.world.getBlockState(b);
            if (!state.isOf(Blocks.OBSIDIAN) && !state.isOf(Blocks.BEDROCK)) continue;
            if (!mc.world.getBlockState(b.up()).isAir()) continue;
            Vec3d top = Vec3d.ofCenter(b).add(0, 0.5, 0);
            double self = p.squaredDistanceTo(top);
            if (self > range * range || self < 6) continue;
            if (!mc.world.getOtherEntities(null, new Box(b.up()).stretch(0, 1, 0)).isEmpty()) continue;
            double d = target.squaredDistanceTo(top);
            if (d < near) { near = d; base = b.toImmutable(); }
        }
        if (base == null) return;
        shown = base;
        shownAt = System.currentTimeMillis();
        Vec3d top = Vec3d.ofCenter(base).add(0, 0.5, 0);
        mc.interactionManager.interactBlock(p, hand, new BlockHitResult(top, Direction.UP, base, false));
        p.swingHand(hand);
        wait = (int) Mod.CRYSTAL.opt(1);
    }
}
