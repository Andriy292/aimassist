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
import net.minecraft.item.Item;
import net.minecraft.text.Text;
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

    private static long saidAt = 0;

    private static void say(ClientPlayerEntity p, String why) {
        if (System.currentTimeMillis() - saidAt < 1500) return;
        saidAt = System.currentTimeMillis();
        p.sendMessage(Text.literal("Crystal: " + why), true);
    }

    private static int hotbar(ClientPlayerEntity p, Item item) {
        for (int i = 0; i < 9; i++) if (p.getInventory().getStack(i).isOf(item)) return i;
        return -1;
    }

    private static boolean inReach(ClientPlayerEntity p, Vec3d v) {
        double r = Mod.CRYSTAL.opt(0);
        return p.getEyePos().squaredDistanceTo(v) <= r * r;
    }

    private static boolean free(MinecraftClient mc, BlockPos b) {
        return mc.world.getOtherEntities(null, new Box(b)).isEmpty();
    }

    private static void click(MinecraftClient mc, Hand hand, BlockPos b) {
        Vec3d top = Vec3d.ofCenter(b).add(0, 0.5, 0);
        mc.interactionManager.interactBlock(mc.player, hand, new BlockHitResult(top, Direction.UP, b, false));
        mc.player.swingHand(hand);
        wait = (int) Mod.CRYSTAL.opt(1);
    }

    public static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (wait > 0) { wait--; return; }
        if (p.getHealth() + p.getAbsorptionAmount() <= Mod.CRYSTAL.opt(3)) { say(p, "мало HP, стою"); return; }
        LivingEntity target = null;
        double best = 8 * 8;
        for (Entity e : mc.world.getEntities()) {
            if (e == p || !(e instanceof LivingEntity l) || !l.isAlive()) continue;
            boolean ok = Mod.PLAYERS.on && e instanceof PlayerEntity || Mod.MOBS.on && e instanceof MobEntity;
            if (ok && p.squaredDistanceTo(e) < best) { best = p.squaredDistanceTo(e); target = l; }
        }
        if (target == null) return;
        Sounds.watch(target);

        // 1. взорвать кристалл рядом с целью
        for (Entity e : mc.world.getEntities()) {
            if (!(e instanceof EndCrystalEntity) || e.squaredDistanceTo(target) > 36) continue;
            if (!inReach(p, e.getBoundingBox().getCenter()) || p.squaredDistanceTo(e) < 4) continue;
            mc.interactionManager.attackEntity(p, e);
            p.swingHand(Hand.MAIN_HAND);
            wait = (int) Mod.CRYSTAL.opt(1);
            return;
        }

        boolean off = p.getOffHandStack().isOf(Items.END_CRYSTAL);
        int crystal = hotbar(p, Items.END_CRYSTAL);
        if (!off && crystal < 0) { say(p, "нет кристаллов в хотбаре"); return; }

        // 2. готовый обсидиан или бедрок возле цели
        BlockPos base = null, at = target.getBlockPos();
        double near = 30;
        for (BlockPos b : BlockPos.iterate(at.add(-3, -2, -3), at.add(3, 0, 3))) {
            var st = mc.world.getBlockState(b);
            if (!st.isOf(Blocks.OBSIDIAN) && !st.isOf(Blocks.BEDROCK)) continue;
            if (!mc.world.getBlockState(b.up()).isAir() || !free(mc, b.up())) continue;
            Vec3d top = Vec3d.ofCenter(b).add(0, 0.5, 0);
            if (!inReach(p, top) || p.squaredDistanceTo(top) < 2) continue;
            double d = target.squaredDistanceTo(top);
            if (d < near) { near = d; base = b.toImmutable(); }
        }
        if (base != null) {
            if (!off) p.getInventory().setSelectedSlot(crystal);
            shown = base;
            shownAt = System.currentTimeMillis();
            click(mc, off ? Hand.OFF_HAND : Hand.MAIN_HAND, base);
            return;
        }

        // 3. обсидиана рядом нет: ставим сами на уровне ног цели
        if (Mod.CRYSTAL.opt(2) != 0) { say(p, "рядом нет обсидиана"); return; }
        int obsidian = hotbar(p, Items.OBSIDIAN);
        if (obsidian < 0) { say(p, "нет обсидиана в хотбаре"); return; }
        near = 30;
        BlockPos spot = null;
        for (BlockPos b : BlockPos.iterate(at.add(-2, -1, -2), at.add(2, 0, 2))) {
            if (!mc.world.getBlockState(b).isReplaceable() || mc.world.getBlockState(b.down()).isReplaceable()) continue;
            if (!mc.world.getBlockState(b.up()).isAir() || !free(mc, b) || !free(mc, b.up())) continue;
            Vec3d c = Vec3d.ofCenter(b);
            if (!inReach(p, c) || p.squaredDistanceTo(c) < 2) continue;
            double d = target.squaredDistanceTo(c);
            if (d < near) { near = d; spot = b.toImmutable(); }
        }
        if (spot == null) { say(p, "некуда ставить или далеко"); return; }
        p.getInventory().setSelectedSlot(obsidian);
        click(mc, Hand.MAIN_HAND, spot.down());
    }
}
