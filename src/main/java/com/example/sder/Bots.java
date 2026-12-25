package com.example.sder;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.HashSet;
import java.util.Set;

/** Auto Ore и Auto Apple. Камера остаётся свободной: поворачиваются только тело и голова. */
public class Bots {
    public static volatile boolean digging = false;
    private static MinecraftClient mc;
    private static ClientPlayerEntity p;

    public static void tick(MinecraftClient client) {
        mc = client;
        p = mc.player;
        if (Mod.APPLE.on) apple(); else spot = null;
        if (Mod.ORE.on && !Mod.APPLE.on) ore(); else resetOre();
        if (!Mod.APPLE.on && !Mod.ORE.on) stop();
    }

    // ---------------------------------------------------------------- общее
    private static void look(Vec3d t) {
        Vec3d eye = p.getEyePos();
        double dx = t.x - eye.x, dy = t.y - eye.y, dz = t.z - eye.z;
        float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90f;
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        p.networkHandler.sendPacket(new PlayerMoveC2SPacket.LookAndOnGround(yaw, pitch, p.isOnGround(), p.horizontalCollision));
        p.setBodyYaw(yaw);
        p.setHeadYaw(yaw);
    }

    private static void walk(double x, double z, boolean jump) {
        double dx = x - p.getX(), dz = z - p.getZ(), len = Math.hypot(dx, dz);
        if (len < 0.05) return;
        double s = Math.min(0.2, len);
        p.setVelocity(dx / len * s, p.getVelocity().y, dz / len * s);
        float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90f;
        p.setBodyYaw(yaw);
        p.setHeadYaw(yaw);
        if (p.isOnGround() && (jump || p.horizontalCollision)) p.jump();
    }

    private static void dig(BlockPos b) {
        look(Vec3d.ofCenter(b));
        digging = true;
        mc.interactionManager.updateBlockBreakingProgress(b, Direction.UP);
        p.swingHand(Hand.MAIN_HAND);
    }

    private static void stop() {
        if (!digging) return;
        digging = false;
        mc.interactionManager.cancelBlockBreaking();
    }

    private static void say(String s) { p.sendMessage(Text.literal(s), true); }

    private static int slotOf(Item it) {
        for (int i = 0; i < 36; i++) if (p.getInventory().getStack(i).isOf(it)) return i;
        return -1;
    }

    private static int wait = 0;

    /** Берёт в руку предмет из слота 0..35; из рюкзака сначала перекладывает. */
    private static boolean hold(int i) {
        if (i < 9) { p.getInventory().setSelectedSlot(i); return true; }
        if (wait == 0) {
            mc.interactionManager.clickSlot(p.playerScreenHandler.syncId, i,
                    p.getInventory().getSelectedSlot(), SlotActionType.SWAP, p);
            wait = 8;
        }
        return false;
    }

    private static void bestTool(BlockPos b) {
        var state = mc.world.getBlockState(b);
        int best = p.getInventory().getSelectedSlot();
        float speed = p.getInventory().getStack(best).getMiningSpeedMultiplier(state);
        for (int i = 0; i < 9; i++) {
            float v = p.getInventory().getStack(i).getMiningSpeedMultiplier(state);
            if (v > speed) { speed = v; best = i; }
        }
        p.getInventory().setSelectedSlot(best);
    }

    // ---------------------------------------------------------------- Auto Ore
    private static final Block[][] ORES = {
            {Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE}, {Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE},
            {Blocks.GOLD_ORE, Blocks.DEEPSLATE_GOLD_ORE}, {Blocks.COAL_ORE, Blocks.DEEPSLATE_COAL_ORE},
            {Blocks.ANCIENT_DEBRIS, Blocks.ANCIENT_DEBRIS}};
    private static final Set<BlockPos> skip = new HashSet<>();
    private static BlockPos target, origin;
    private static Route path;
    private static int node, stuck, fails, scanX = Integer.MIN_VALUE, collect, pause;
    private static BlockPos found, broken;
    private static double foundD;

    private static boolean wanted(BlockPos b) {
        Block[] o = ORES[(int) Mod.ORE.opt(0)];
        var s = mc.world.getBlockState(b);
        return s.isOf(o[0]) || s.isOf(o[1]);
    }

    private static void resetOre() {
        target = null;
        path = null;
        scanX = Integer.MIN_VALUE;
        collect = 0;
        skip.clear();
    }

    private static void giveUp() {
        if (target != null) skip.add(target);
        target = null;
        path = null;
        stuck = 0;
        stop();
    }

    private static void ore() {
        if (collect > 0) {
            collect--;
            if (Math.abs(broken.getY() - p.getY()) < 2 && !Route.liquid(mc.world, broken.down()))
                walk(broken.getX() + 0.5, broken.getZ() + 0.5, false);
            return;
        }
        if (target != null && !wanted(target)) {
            broken = target;
            collect = 15;
            target = null;
            stop();
            return;
        }
        if (target == null) { scan(); return; }
        if (p.getEyePos().distanceTo(Vec3d.ofCenter(target)) <= 4.0) {
            bestTool(target);
            dig(target);
            if (++stuck > 300) giveUp();
            return;
        }
        if (path == null) { path = new Route(p.getBlockPos(), target); node = 0; stuck = 0; }
        if (path.result == null) { path.step(mc.world); return; }
        if (node >= path.result.size()) {
            if (path.result.isEmpty() || ++fails > 12) giveUp(); else path = null;
            return;
        }
        follow(path.result.get(node));
    }

    private static void follow(BlockPos next) {
        double dx = next.getX() + 0.5 - p.getX(), dz = next.getZ() + 0.5 - p.getZ();
        if (dx * dx + dz * dz < 0.12 && Math.abs(p.getY() - next.getY()) < 0.9) { node++; stuck = 0; return; }
        if (++stuck > 300) { if (++fails > 3) giveUp(); else path = null; return; }
        boolean up = next.getY() > p.getY() + 0.5, down = next.getY() < p.getY() - 0.5;
        BlockPos[] check = {up ? p.getBlockPos().up(2) : null, down ? next.up(2) : null, next.up(), next};
        for (BlockPos b : check) {
            if (b == null || Route.passable(mc.world, b)) continue;
            if (Route.liquid(mc.world, b.up())) { giveUp(); return; }
            bestTool(b);
            dig(b);
            return;
        }
        stop();
        if (Route.liquid(mc.world, next.down())) { giveUp(); return; }
        walk(next.getX() + 0.5, next.getZ() + 0.5, up);
    }

    /** 4 чанка во все стороны, понемногу каждый тик. */
    private static void scan() {
        if (pause > 0) { pause--; return; }
        int r = 64;
        if (scanX == Integer.MIN_VALUE) {
            scanX = -r;
            found = null;
            foundD = Double.MAX_VALUE;
            origin = p.getBlockPos();
            say("Auto Ore: ищу руду...");
        }
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int k = 0; k < 1 && scanX <= r; k++, scanX++)
            for (int dy = -32; dy <= 32; dy++)
                for (int dz = -r; dz <= r; dz++) {
                    m.set(origin.getX() + scanX, origin.getY() + dy, origin.getZ() + dz);
                    if (!wanted(m) || skip.contains(m)) continue;
                    double d = m.getSquaredDistance(origin);
                    if (d < foundD) { foundD = d; found = m.toImmutable(); }
                }
        if (scanX > r) {
            scanX = Integer.MIN_VALUE;
            target = found;
            if (found == null) pause = 200;   // не сканировать без остановки
            path = null;
            fails = 0;
        }
    }

    // ---------------------------------------------------------------- Auto Apple
    private static BlockPos spot, stand;

    private static void apple() {
        if (spot == null) {
            stand = p.getBlockPos();
            spot = stand.offset(p.getHorizontalFacing(), 2);
            collect = 0;
        }
        if (wait > 0) wait--;
        BlockPos wood = tree();
        if (wood != null) {
            if (mc.world.getBlockState(wood).isOf(Blocks.OAK_LOG)) {
                int axe = -1;
                for (int i = 0; i < 36 && axe < 0; i++) if (p.getInventory().getStack(i).isIn(ItemTags.AXES)) axe = i;
                if (axe < 0) { stop(); say("Auto Apple: нужен топор"); return; }
                if (!hold(axe)) return;
            } else {
                for (int i = 0; i < 9; i++) {   // листву рукой или обычным предметом
                    ItemStack st = p.getInventory().getStack(i);
                    if (st.isEmpty() || !st.isDamageable()) { p.getInventory().setSelectedSlot(i); break; }
                }
            }
            dig(wood);
            collect = 160;
            return;
        }
        stop();
        if (collect > 0) {
            collect--;
            ItemEntity near = null;
            for (ItemEntity e : mc.world.getEntitiesByClass(ItemEntity.class, p.getBoundingBox().expand(7, 3, 7), x -> true)) {
                if ((e.getStack().isOf(Items.APPLE) || e.getStack().isOf(Items.OAK_SAPLING))
                        && (near == null || p.squaredDistanceTo(e) < p.squaredDistanceTo(near))) near = e;
            }
            if (near != null) walk(near.getX(), near.getZ(), false);
            return;
        }
        if (Math.hypot(stand.getX() + 0.5 - p.getX(), stand.getZ() + 0.5 - p.getZ()) > 0.4) {
            walk(stand.getX() + 0.5, stand.getZ() + 0.5, false);
            return;
        }
        var at = mc.world.getBlockState(spot);
        if (at.isReplaceable() && at.getFluidState().isEmpty()) {
            int s = slotOf(Items.OAK_SAPLING);
            if (s < 0) { say("Auto Apple: нужны саженцы дуба"); return; }
            if (!hold(s)) return;
            look(Vec3d.ofCenter(spot));
            if (wait == 0) { use(Hand.MAIN_HAND, spot.down()); wait = 10; }
        } else if (at.isOf(Blocks.OAK_SAPLING)) {
            if (!p.getOffHandStack().isOf(Items.BONE_MEAL)) {
                int i = slotOf(Items.BONE_MEAL);
                if (i < 0) { say("Auto Apple: нет костной муки"); return; }
                if (wait == 0) {
                    mc.interactionManager.clickSlot(p.playerScreenHandler.syncId, i < 9 ? 36 + i : i, 40, SlotActionType.SWAP, p);
                    wait = 10;
                }
                return;
            }
            look(Vec3d.ofCenter(spot));
            if (wait == 0) { use(Hand.OFF_HAND, spot); wait = 5; }
        } else say("Auto Apple: место занято, включи заново на ровной земле");
    }

    private static void use(Hand hand, BlockPos b) {
        mc.interactionManager.interactBlock(p, hand,
                new BlockHitResult(Vec3d.ofCenter(b).add(0, 0.5, 0), Direction.UP, b, false));
        p.swingHand(hand);
    }

    private static BlockPos tree() {
        BlockPos log = null, leaf = null;
        double dLog = 20, dLeaf = 20;
        for (BlockPos b : BlockPos.iterate(spot.add(-3, 0, -3), spot.add(3, 8, 3))) {
            var s = mc.world.getBlockState(b);
            if (!s.isOf(Blocks.OAK_LOG) && !s.isOf(Blocks.OAK_LEAVES)) continue;
            double d = Vec3d.ofCenter(b).squaredDistanceTo(p.getEyePos());
            if (s.isOf(Blocks.OAK_LOG) && d < dLog) { dLog = d; log = b.toImmutable(); }
            if (s.isOf(Blocks.OAK_LEAVES) && d < dLeaf) { dLeaf = d; leaf = b.toImmutable(); }
        }
        return log != null ? log : leaf;
    }
}
