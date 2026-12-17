package com.example.aimassist;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.FallingBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.text.LiteralText;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.EmptyBlockView;
import net.minecraft.world.RaycastContext;

import java.util.ArrayList;
import java.util.List;

/**
 * Auto Bridge: ставит блоки под тобой. Голова (камера) поворачивается к блоку и держит на нём взгляд.
 * Блок ставится нажатием кнопки "использовать" — без отправки пакета; запасной прямой способ включается в меню.
 * Режимы: Legit (с задержкой), Normal (быстрее + шифт на краю), Super (каждый тик, без остановок).
 */
public class AutoBridge {
    public static final String[] MODES = {"Legit", "Normal", "Super"};

    private static final Direction[] ORDER = {Direction.DOWN, Direction.NORTH, Direction.SOUTH,
            Direction.EAST, Direction.WEST, Direction.UP};

    private static long lastPlaceMs = 0, lookUntil = 0, warnMs = 0;
    private static Vec3d lookPoint = null;
    private static int slotWait = 0, prevSlot = -1;

    private static class Place {
        BlockPos support;
        Direction side;
        Vec3d point;
        boolean viaKey;
        Place(BlockPos s, Direction d, Vec3d p, boolean k) { support = s; side = d; point = p; viaKey = k; }
    }

    private static boolean replaceable(MinecraftClient mc, BlockPos pos) {
        BlockState s = mc.world.getBlockState(pos);
        return s.isAir() || s.getMaterial().isReplaceable();
    }

    private static boolean placeable(ItemStack s) {
        if (s == null || s.isEmpty()) return false;
        Item it = s.getItem();
        if (!(it instanceof BlockItem)) return false;
        Block b = ((BlockItem) it).getBlock();
        if (b instanceof BlockWithEntity || b instanceof FallingBlock) return false;
        return b.getDefaultState().isFullCube(EmptyBlockView.INSTANCE, BlockPos.ORIGIN);
    }

    private static int findSlot(ClientPlayerEntity p) {
        int cur = p.inventory.selectedSlot;
        if (placeable(p.inventory.getStack(cur))) return cur;
        for (int i = 0; i < 9; i++) if (placeable(p.inventory.getStack(i))) return i;
        return -1;
    }

    private static Vec3d tangent(Vec3d c, Direction side, double a, double b) {
        if (side.getOffsetX() != 0) return c.add(0, a, b);
        if (side.getOffsetY() != 0) return c.add(a, 0, b);
        return c.add(a, b, 0);
    }

    /** Ищем, к какому соседнему блоку и с какой грани можно поставить блок в позицию t. */
    private static Place findPlace(MinecraftClient mc, ClientPlayerEntity p, Vec3d eye, BlockPos t) {
        double[][] offs = {{0, 0}, {0.3, 0}, {-0.3, 0}, {0, 0.3}, {0, -0.3}, {0.3, 0.3}, {-0.3, -0.3}};
        for (Direction d : ORDER) {
            BlockPos n = t.offset(d);
            if (replaceable(mc, n)) continue;
            Direction side = d.getOpposite();
            Vec3d center = Vec3d.ofCenter(n).add(side.getOffsetX() * 0.5, side.getOffsetY() * 0.5, side.getOffsetZ() * 0.5);
            for (double[] o : offs) {
                Vec3d pt = tangent(center, side, o[0], o[1]);
                if (eye.squaredDistanceTo(pt) > 4.5 * 4.5) continue;
                Vec3d dir = pt.subtract(eye).normalize();
                Vec3d end = pt.add(dir.multiply(0.25));
                BlockHitResult hit = mc.world.raycast(new RaycastContext(eye, end,
                        RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, p));
                if (hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(n) && hit.getSide() == side) {
                    return new Place(n, side, pt, true); // камерой попасть в эту грань можно -> ставим кнопкой
                }
            }
        }
        if (Config.I.bridgeDirect) { // запасной вариант: центр грани, прямой способ
            for (Direction d : ORDER) {
                BlockPos n = t.offset(d);
                if (replaceable(mc, n)) continue;
                Direction side = d.getOpposite();
                Vec3d center = Vec3d.ofCenter(n).add(side.getOffsetX() * 0.5, side.getOffsetY() * 0.5, side.getOffsetZ() * 0.5);
                if (eye.squaredDistanceTo(center) <= 4.5 * 4.5) return new Place(n, side, center, false);
            }
        }
        return null;
    }

    private static void release(ClientPlayerEntity p) {
        lookPoint = null;
        slotWait = 0;
        if (prevSlot >= 0 && p != null) p.inventory.selectedSlot = prevSlot;
        prevSlot = -1;
    }

    public static void tick(MinecraftClient mc) {
        Config c = Config.I;
        ClientPlayerEntity p = mc.player;
        if (AutoBamboo.running()) return;
        if (!c.bridgeEnabled || p == null || mc.world == null || mc.currentScreen != null) {
            release(p);
            Debug.bridge = "off";
            return;
        }
        int mode = c.bridgeMode;
        long delay = mode == 0 ? 220 : (mode == 1 ? 90 : 0);
        double speed = mode == 0 ? 0.55 : (mode == 1 ? 0.75 : 0.95);
        double tol = mode == 0 ? 6 : (mode == 1 ? 14 : 360);
        double lead = mode == 0 ? 1.5 : (mode == 1 ? 2.5 : 4.0);

        // нужен блок в хотбаре
        int slot = findSlot(p);
        long now = System.currentTimeMillis();
        if (slot < 0) {
            Debug.bridge = "need blocks in hotbar";
            if (now - warnMs > 3000) {
                warnMs = now;
                p.sendMessage(new LiteralText("Auto Bridge: нужны блоки в хотбаре"), true);
            }
            return;
        }
        if (p.inventory.selectedSlot != slot) {
            if (prevSlot < 0) prevSlot = p.inventory.selectedSlot;
            p.inventory.selectedSlot = slot;
            slotWait = 1; // даём серверу узнать о смене слота
        }
        if (slotWait > 0) { slotWait--; return; }

        // шифт на краю (Legit и Normal) — чтобы не упасть, пока ставим
        if (mode != 2 && p.isOnGround() && SafeWalk.unsupportedAhead(mc, p, 2.0)) Sneak.want();

        Vec3d eye = p.getCameraPosVec(1.0f);
        Vec3d v = p.getVelocity();
        int by = MathHelper.floor(p.getY() + 1.0E-4) - 1;

        // куда нужен блок: под ногами и чуть впереди по движению
        List<BlockPos> cand = new ArrayList<>();
        double[] fr = {0.0, 0.35, 0.7, 1.0};
        for (double f : fr) {
            BlockPos t = new BlockPos(MathHelper.floor(p.getX() + v.x * lead * f), by, MathHelper.floor(p.getZ() + v.z * lead * f));
            if (!cand.contains(t)) cand.add(t);
        }
        Place found = null;
        for (BlockPos t : cand) {
            if (!replaceable(mc, t)) continue;
            found = findPlace(mc, p, eye, t);
            if (found != null) break;
        }

        if (found == null) {
            // ставить нечего — держим взгляд на последнем поставленном блоке
            if (lookPoint != null && now < lookUntil) {
                float[] a = AimAssist.angles(eye, lookPoint.x, lookPoint.y, lookPoint.z);
                if (c.bridgeBody) Silent.aim(p, a[0], a[1], 70.0f, false);   // тело и голова смотрят на блок, камера твоя
                else AimAssist.step(p, a[0], a[1], speed);
                Debug.bridge = "looking at placed block";
            } else {
                lookPoint = null;
                Debug.bridge = "ok (nothing to place)";
            }
            return;
        }

        // голова поворачивается к грани
        float[] a = AimAssist.angles(eye, found.point.x, found.point.y, found.point.z);
        double err;
        if (c.bridgeBody) {
            // Body aim: поворачиваем тело и голову (silent), камера остаётся там, куда смотришь ты
            Silent.aim(p, a[0], a[1], 70.0f, false);
            boolean mixinOk = Diag.silentPacket || Diag.silentTick;
            err = Silent.applied ? Silent.errorFromApplied(a[0], a[1]) : (mixinOk ? 999 : Silent.errorFromComputed(a[0], a[1]));
        } else {
            err = AimAssist.step(p, a[0], a[1], speed);
        }
        lookPoint = found.point;
        lookUntil = now + (long) c.bridgeLook;

        if (now - lastPlaceMs < delay || err > tol) {
            Debug.bridge = "aiming (" + (int) err + " deg)";
            return;
        }

        if (found.viaKey && !c.bridgeBody) {
            // нажимаем кнопку "использовать", когда прицел уже на нужной грани
            if (mc.crosshairTarget instanceof BlockHitResult) {
                BlockHitResult cr = (BlockHitResult) mc.crosshairTarget;
                if (cr.getType() == HitResult.Type.BLOCK && cr.getBlockPos().equals(found.support) && cr.getSide() == found.side) {
                    KeyBinding.onKeyPressed(KeyBindingHelper.getBoundKeyOf(mc.options.keyUse));
                    lastPlaceMs = now;
                    Debug.bridge = "placed (key)";
                    return;
                }
            }
            Debug.bridge = "aiming at face";
        } else {
            BlockHitResult hit = new BlockHitResult(found.point, found.side, found.support, false);
            ActionResult r = mc.interactionManager.interactBlock(p, mc.world, Hand.MAIN_HAND, hit);
            if (r.isAccepted()) {
                p.swingHand(Hand.MAIN_HAND);
                lastPlaceMs = now;
                Debug.bridge = "placed (direct)";
            }
        }
    }
}
