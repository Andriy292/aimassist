package com.example.aimassist;

import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.LiteralText;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

/** Яблочная ферма: саженец дуба -> костная мука -> рубка -> сбор -> заново. */
public class AutoApple {
    private static BlockPos spot, stand;
    private static int wait = 0, collect = 0;
    public static volatile boolean digging = false;
    private static boolean walking = false;

    /** Поворот только телом и головой: камера остаётся свободной. true = уже смотрим на точку. */
    private static boolean look(ClientPlayerEntity p, double x, double y, double z, boolean walk) {
        float[] a = AimAssist.angles(p.getCameraPosVec(1.0f), x, y, z);
        Silent.aim(p, a[0], walk ? 10.0f : a[1], 60.0f, walk);
        return Silent.errorFromComputed(a[0], walk ? 10.0f : a[1]) < 12;
    }

    private static void walk(MinecraftClient mc, Vec3d t) {
        ClientPlayerEntity p = mc.player;
        boolean ok = look(p, t.x, t.y, t.z, true);
        mc.options.keyForward.setPressed(ok);
        mc.options.keyJump.setPressed(p.horizontalCollision && p.isOnGround());
        walking = true;
    }

    private static void stop(MinecraftClient mc) {
        if (walking) {
            mc.options.keyForward.setPressed(false);
            mc.options.keyJump.setPressed(false);
            walking = false;
        }
        if (digging) {
            digging = false;
            if (mc.interactionManager != null) mc.interactionManager.cancelBlockBreaking();
        }
    }

    /** Листва: ножницы, иначе пустая рука или обычный предмет (кирку и топор не тратим). */
    private static void leafHand(ClientPlayerEntity p) {
        int free = -1;
        for (int i = 0; i < 9; i++) {
            net.minecraft.item.ItemStack st = p.inventory.getStack(i);
            if (st.getItem() == Items.SHEARS) { p.inventory.selectedSlot = i; return; }
            if (free < 0 && (st.isEmpty() || !st.isDamageable())) free = i;
        }
        if (free >= 0) p.inventory.selectedSlot = free;
    }

    public static void tick(MinecraftClient mc) {
        Config c = Config.I;
        ClientPlayerEntity p = mc.player;
        if (!c.appleEnabled || p == null || mc.world == null) {
            if (spot != null) { stop(mc); spot = null; }
            return;
        }
        if (mc.currentScreen != null) { stop(mc); return; }
        if (spot == null) {   // место: 2 блока перед игроком
            stand = p.getBlockPos();
            spot = stand.offset(p.getHorizontalFacing(), 2);
            collect = 0;
        }
        if (wait > 0) wait--;

        BlockPos log = find(mc, p);
        if (log != null) {                       // дерево топором, листву рукой или ножницами
            if (walking) stop(mc);
            if (mc.world.getBlockState(log).getBlock() == Blocks.OAK_LOG) {
                int axe = -1;
                for (int i = 0; i < 36 && axe < 0; i++)
                    if (p.inventory.getStack(i).getItem() instanceof AxeItem) axe = i;
                if (axe < 0) { stop(mc); say(p, "нужен топор"); return; }
                int slot = hotbar(mc, p, p.inventory.getStack(axe).getItem());
                p.inventory.selectedSlot = slot;
                if (!(p.inventory.getStack(slot).getItem() instanceof AxeItem)) return;
            } else {
                leafHand(p);
            }
            Vec3d v = Vec3d.ofCenter(log);
            if (look(p, v.x, v.y, v.z, false)) {
                digging = true;
                mc.interactionManager.updateBlockBreakingProgress(log, Direction.UP);
                p.swingHand(Hand.MAIN_HAND);
            }
            collect = 160;
            return;
        }
        if (digging) stop(mc);
        if (collect > 0) {                       // собираем яблоки и саженцы
            collect--;
            ItemEntity near = null;
            for (ItemEntity e : mc.world.getEntitiesByClass(ItemEntity.class, p.getBoundingBox().expand(7, 3, 7), x -> true)) {
                Item it = e.getStack().getItem();
                if ((it == Items.APPLE || it == Items.OAK_SAPLING) && e.isOnGround()
                        && (near == null || p.squaredDistanceTo(e) < p.squaredDistanceTo(near))) near = e;
            }
            if (near != null) walk(mc, near.getPos());
            else stop(mc);
            return;
        }
        double dx = stand.getX() + 0.5 - p.getX(), dz = stand.getZ() + 0.5 - p.getZ();
        if (dx * dx + dz * dz > 0.3) { walk(mc, Vec3d.ofCenter(stand)); return; }
        stop(mc);

        if (mc.world.getBlockState(spot).isAir()) {          // сажаем
            int s = hotbar(mc, p, Items.OAK_SAPLING);
            if (s < 0) { say(p, "нужны саженцы дуба"); return; }
            p.inventory.selectedSlot = s;
            if (look(p, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, false) && wait == 0) {
                use(mc, p, Hand.MAIN_HAND, spot.down());
                wait = 10;
            }
        } else if (mc.world.getBlockState(spot).getBlock() == Blocks.OAK_SAPLING) {   // удобряем
            if (p.getOffHandStack().getItem() != Items.BONE_MEAL) {
                int inv = invSlot(p, Items.BONE_MEAL);
                if (inv < 0) { say(p, "нет костной муки"); return; }
                if (wait == 0) {
                    mc.interactionManager.clickSlot(p.playerScreenHandler.syncId, inv < 9 ? 36 + inv : inv,
                            40, SlotActionType.SWAP, p);
                    wait = 10;
                }
                return;
            }
            if (look(p, spot.getX() + 0.5, spot.getY() + 0.3, spot.getZ() + 0.5, false) && wait == 0) {
                use(mc, p, Hand.OFF_HAND, spot);
                wait = 5;
            }
        } else {
            say(p, "место занято, посмотри на ровную землю и включи заново");
        }
    }

    private static void use(MinecraftClient mc, ClientPlayerEntity p, Hand hand, BlockPos b) {
        mc.interactionManager.interactBlock(p, mc.world, hand,
                new BlockHitResult(Vec3d.ofCenter(b).add(0, 0.5, 0), Direction.UP, b, false));
        p.swingHand(hand);
    }

    /** Ближайшее бревно, если бревна кончились — листва в пределах руки. */
    private static BlockPos find(MinecraftClient mc, ClientPlayerEntity p) {
        Vec3d eye = p.getCameraPosVec(1.0f);
        BlockPos bestLog = null, bestLeaf = null;
        double dLog = 4.5 * 4.5, dLeaf = 4.5 * 4.5;
        for (int x = -3; x <= 3; x++)
            for (int y = 0; y <= 8; y++)
                for (int z = -3; z <= 3; z++) {
                    BlockPos b = spot.add(x, y, z);
                    net.minecraft.block.Block k = mc.world.getBlockState(b).getBlock();
                    if (k != Blocks.OAK_LOG && k != Blocks.OAK_LEAVES) continue;
                    double d = Vec3d.ofCenter(b).squaredDistanceTo(eye);
                    if (k == Blocks.OAK_LOG && d < dLog) { dLog = d; bestLog = b; }
                    if (k == Blocks.OAK_LEAVES && d < dLeaf) { dLeaf = d; bestLeaf = b; }
                }
        return bestLog != null ? bestLog : bestLeaf;
    }

    private static int axeSlot(ClientPlayerEntity p) {
        for (int i = 0; i < 9; i++) if (p.inventory.getStack(i).getItem() instanceof AxeItem) return i;
        return -1;
    }

    private static int invSlot(ClientPlayerEntity p, Item it) {
        for (int i = 0; i < 36; i++) if (p.inventory.getStack(i).getItem() == it) return i;
        return -1;
    }

    /** Слот хотбара с предметом; если он в рюкзаке, перекладывает в выбранный слот. */
    private static int hotbar(MinecraftClient mc, ClientPlayerEntity p, Item it) {
        int i = invSlot(p, it);
        if (i < 9) return i;
        if (wait == 0) {
            mc.interactionManager.clickSlot(p.playerScreenHandler.syncId, i, p.inventory.selectedSlot,
                    SlotActionType.SWAP, p);
            wait = 10;
        }
        return p.inventory.selectedSlot;
    }

    private static long saidAt = 0;
    private static void say(ClientPlayerEntity p, String s) {
        if (System.currentTimeMillis() - saidAt < 3000) return;
        saidAt = System.currentTimeMillis();
        p.sendMessage(new LiteralText("Auto Apple: " + s), true);
    }
}
