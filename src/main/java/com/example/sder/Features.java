package com.example.sder;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public class Features {
    private static int clickWait = 0;
    private static boolean wasFly = false, sneaking = false;

    public static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (Mod.FLY.on) {
            p.getAbilities().flying = true;
            wasFly = true;
        } else if (wasFly) {
            wasFly = false;
            if (!p.isCreative() && !p.isSpectator()) p.getAbilities().flying = false;
        }
        if (mc.currentScreen != null) return;
        if (Mod.XRAY.on) XRay.tick(mc);
        if (Mod.CRYSTAL.on) Crystal.tick(mc);
        Bots.tick(mc);

        if (Mod.TOTEM.on) totem(mc, p);
        if (Mod.BAMBOO.on) bamboo(mc, p);
        LivingEntity target = Mod.AIM.on || Mod.AURA.on ? find(mc, p) : null;
        boolean body = Mod.AURA.on && Mod.AURA.opt(3) != 1;
        boolean old = Mod.AIM.opt(2) == 1;
        smooth = !body && !old ? target : null;   // плавный режим крутит камеру каждый кадр
        if (target != null && !body && old) aim(p, target, (float) (Mod.AURA.on ? Mod.AURA.opt(1) : Mod.AIM.opt(0)));
        if (Mod.ELYTRA.on) elytra(mc, p);
        if (Mod.ARMOR.on) armor(mc, p);
        if (auraWait > 0) auraWait--;
        if (Mod.MACE.on && mace(mc, p)) { smooth = null; return; }   // идёт комбо булавой
        boolean aimed = true;
        if (body && target != null && Mod.AURA.opt(3) == 2) {   // своя ротация по точкам
            if (!bodyActive) { Rotation.yaw = p.getYaw(); Rotation.pitch = p.getPitch(); bodyActive = true; }
            aimed = Rotation.tick(p.getEyePos(), target);
            sendLook(p, Rotation.yaw, Rotation.pitch);
            p.setBodyYaw(Rotation.yaw);
            p.setHeadYaw(Rotation.yaw);
        }
        else if (body && target != null) aimed = turnBody(p, target);   // поворачиваемся каждый тик
        else bodyActive = false;
        if (Mod.AURA.on && target != null && aimed && ready(p, target)) hit(mc, target);
        else if (Mod.TRIGGER.on && p.getAttackCooldownProgress(0f) >= 0.95f
                && mc.crosshairTarget instanceof EntityHitResult h
                && h.getEntity() instanceof LivingEntity e && e.isAlive()) hit(mc, e);

        if (clickWait > 0) clickWait--;
        if (Mod.CLICKER.on && mc.options.attackKey.isPressed() && clickWait == 0
                && mc.crosshairTarget instanceof EntityHitResult h2) {
            hit(mc, h2.getEntity());
            clickWait = Math.max(1, (int) Math.round(20 / Mod.CLICKER.opt(0)));
        }

        boolean moving = mc.options.forwardKey.isPressed();
        if (Mod.SPRINT.on && moving) p.setSprinting(true);
        if (Mod.SPEED.on && moving && p.isOnGround()) {
            double yaw = Math.toRadians(p.getYaw());
            p.setVelocity(-Math.sin(yaw) * Mod.SPEED.opt(0), p.getVelocity().y, Math.cos(yaw) * Mod.SPEED.opt(0));
        }
        if (Mod.HIGHJUMP.on && p.isOnGround() && mc.options.jumpKey.isPressed()) {
            Vec3d v = p.getVelocity();
            p.setVelocity(v.x, Mod.HIGHJUMP.opt(0), v.z);
        }

        // Safe Walk: приседаем у края
        boolean edge = (Mod.SAFEWALK.on || Mod.BRIDGE.on) && p.isOnGround()
                && mc.world.getBlockState(BlockPos.ofFloored(p.getX(), p.getY() - 0.5, p.getZ())).isAir();
        if (edge) {
            mc.options.sneakKey.setPressed(true);
            sneaking = true;
        } else if (sneaking) {
            mc.options.sneakKey.setPressed(false);
            sneaking = false;
        }
        if (Mod.BRIDGE.on) bridge(mc, p);
    }

    /** Бросает все взрывные зелья из хотбара под ноги, потом выключается. */
    private static int potionWait = 0;
    private static void bamboo(MinecraftClient mc, ClientPlayerEntity p) {
        if (potionWait > 0) { potionWait--; return; }
        for (int i = 0; i < 9; i++) {
            if (!p.getInventory().getStack(i).isOf(Items.SPLASH_POTION)) continue;
            p.setPitch(90f);
            p.getInventory().setSelectedSlot(i);
            mc.interactionManager.interactItem(p, Hand.MAIN_HAND);
            potionWait = 4;
            return;
        }
        Mod.BAMBOO.flip();
    }

    private static int auraWait = 0, rocketWait = 0;
    private static LivingEntity smooth;
    private static long frameAt = System.nanoTime();

    /** Вызывается каждый кадр. */
    public static void frame(MinecraftClient mc) {
        long now = System.nanoTime();
        float ticks = Math.min(3f, (now - frameAt) / 50_000_000f);
        frameAt = now;
        if (smooth == null || !smooth.isAlive() || mc.currentScreen != null || !(Mod.AIM.on || Mod.AURA.on)) return;
        double k = Math.min(0.95, Mod.AURA.on ? Mod.AURA.opt(1) : Mod.AIM.opt(0));
        aim(mc.player, smooth, (float) (1 - Math.pow(1 - k, ticks)));
    }

    /** Летит за ближайшим игроком на элитрах, запускает фейерверки и бьёт. */
    private static void elytra(MinecraftClient mc, ClientPlayerEntity p) {
        if (rocketWait > 0) rocketWait--;
        if (!p.isGliding()) return;
        PlayerEntity best = null;
        for (PlayerEntity o : mc.world.getPlayers()) {
            if (o == p || !o.isAlive() || p.squaredDistanceTo(o) > 80 * 80) continue;
            if (best == null || p.squaredDistanceTo(o) < p.squaredDistanceTo(best)) best = o;
        }
        if (best == null) return;
        smooth = null;
        aim(p, best, 0.35f);
        double d = p.squaredDistanceTo(best);
        if (d < 3.5 * 3.5 && p.getAttackCooldownProgress(0f) >= 0.95f) hit(mc, best);
        if (d > 8 * 8 && rocketWait == 0) {
            if (p.getOffHandStack().isOf(Items.FIREWORK_ROCKET)) {
                mc.interactionManager.interactItem(p, Hand.OFF_HAND);
                rocketWait = 40;
            } else for (int i = 0; i < 9; i++) {
                if (!p.getInventory().getStack(i).isOf(Items.FIREWORK_ROCKET)) continue;
                int was = p.getInventory().getSelectedSlot();
                p.getInventory().setSelectedSlot(i);
                mc.interactionManager.interactItem(p, Hand.MAIN_HAND);
                p.getInventory().setSelectedSlot(was);
                rocketWait = 40;
                break;
            }
        }
    }

    /** Режимы удара: 0 = 1.8 спам, 1 = по кулдауну, 2 = криты в прыжке, 3 = комбо издалека. */
    private static boolean ready(ClientPlayerEntity p, LivingEntity t) {
        double range = Mod.AURA.opt(0);
        if (p.squaredDistanceTo(t) > range * range) return false;
        int mode = (int) Mod.AURA.opt(2);
        if (mode == 0) {
            if (auraWait > 0) return false;
            auraWait = 2;
            return true;
        }
        float cd = p.getAttackCooldownProgress(0f);
        if (mode == 2) {
            if (p.isOnGround()) { if (cd > 0.8f) p.jump(); return false; }
            return cd >= 0.95f && p.getVelocity().y < 0;
        }
        if (mode == 3) return cd >= 0.95f && t.hurtTime == 0;
        return cd >= 0.95f;
    }

    private static int maceTicks = 0, maceWait = 0;
    private static double peak = 0;

    private static int hotbarSlot(ClientPlayerEntity p, net.minecraft.item.Item item) {
        for (int i = 0; i < 9; i++) if (p.getInventory().getStack(i).isOf(item)) return i;
        return -1;
    }

    /** Шар ветра под ноги + прыжок, потом удар булавой в падении. true = комбо идёт. */
    private static boolean mace(MinecraftClient mc, ClientPlayerEntity p) {
        double range = Mod.MACE.opt(0);
        LivingEntity t = null;
        double best = (range + 3) * (range + 3);
        for (Entity e : mc.world.getEntities()) {
            if (e == p || !(e instanceof LivingEntity l) || !l.isAlive()) continue;
            boolean ok = Mod.PLAYERS.on && e instanceof PlayerEntity || Mod.MOBS.on && e instanceof MobEntity;
            double d = p.squaredDistanceTo(e);
            if (ok && d < best && p.canSee(e)) { best = d; t = l; }
        }
        if (maceWait > 0) maceWait--;
        int mace = hotbarSlot(p, Items.MACE);
        if (t == null || mace < 0) { maceTicks = 0; return false; }

        if (maceTicks == 0) {                       // старт: бросаем шар и прыгаем
            int charge = hotbarSlot(p, Items.WIND_CHARGE);
            if (charge < 0 || maceWait > 0 || !p.isOnGround() || best > range * range) return false;
            if (p.getItemCooldownManager().isCoolingDown(p.getInventory().getStack(charge))) return false;
            peak = p.getY();
            float pitch = p.getPitch();
            p.getInventory().setSelectedSlot(charge);
            p.setPitch(90f);                        // на один миг смотрим вниз только для броска
            mc.interactionManager.interactItem(p, Hand.MAIN_HAND);
            p.setPitch(pitch);
            p.jump();
            maceTicks = 1;
            return true;
        }

        maceTicks++;
        p.getInventory().setSelectedSlot(mace);     // достаём булаву
        turnBody(p, t);
        double dx = t.getX() - p.getX(), dz = t.getZ() - p.getZ(), len = Math.hypot(dx, dz);
        if (!p.isOnGround() && len > 0.5)           // подруливаем в воздухе к цели
            p.setVelocity(dx / len * Math.min(0.35, len), p.getVelocity().y, dz / len * Math.min(0.35, len));
        peak = Math.max(peak, p.getY());     // считаем высоту сами
        boolean falling = p.getVelocity().y < 0 && peak - p.getY() > 1.5;
        if (falling && p.squaredDistanceTo(t) <= 3.5 * 3.5) {
            hit(mc, t);
            maceTicks = 0;
            maceWait = 30;
            return true;
        }
        if (maceTicks > 60 || maceTicks > 10 && p.isOnGround()) {   // не вышло: сброс
            maceTicks = 0;
            maceWait = 30;
        }
        return true;
    }

    private static float bodyYaw, bodyPitch;
    private static boolean bodyActive = false;

    /** Плавно поворачивает тело и голову к цели, камера не трогается. true = уже смотрим на цель. */
    private static boolean turnBody(ClientPlayerEntity p, LivingEntity t) {
        if (!bodyActive) {
            bodyYaw = p.getYaw();
            bodyPitch = p.getPitch();
            bodyActive = true;
        }
        Vec3d eye = p.getEyePos();
        double dx = t.getX() - eye.x, dz = t.getZ() - eye.z, dy = t.getY() + t.getHeight() * 0.55 - eye.y;
        float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90f;
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        float max = 10f + (float) Mod.AURA.opt(1) * 60f;          // градусов за тик
        float dYaw = MathHelper.wrapDegrees(yaw - bodyYaw), dPitch = pitch - bodyPitch;
        bodyYaw += MathHelper.clamp(dYaw * 0.6f, -max, max);
        bodyPitch += MathHelper.clamp(dPitch * 0.6f, -max, max);
        sendLook(p, bodyYaw, bodyPitch);
        p.setBodyYaw(bodyYaw);
        p.setHeadYaw(bodyYaw);
        return Math.abs(MathHelper.wrapDegrees(yaw - bodyYaw)) < 15f;
    }

    private static void sendLook(ClientPlayerEntity p, float yaw, float pitch) {
        p.networkHandler.sendPacket(new PlayerMoveC2SPacket.LookAndOnGround(yaw, pitch, p.isOnGround(), p.horizontalCollision));
    }

    /** Надевает броню только в пустые слоты. */
    private static int armorWait = 0;
    private static void armor(MinecraftClient mc, ClientPlayerEntity p) {
        if (armorWait > 0) { armorWait--; return; }
        for (int i = 0; i < 36; i++) {
            ItemStack st = p.getInventory().getStack(i);
            if (st.isEmpty()) continue;
            EquipmentSlot slot = p.getPreferredEquipmentSlot(st);
            if (slot.getType() != EquipmentSlot.Type.HUMANOID_ARMOR || !p.getEquippedStack(slot).isEmpty()) continue;
            mc.interactionManager.clickSlot(p.playerScreenHandler.syncId,
                    i < 9 ? 36 + i : i, 0, SlotActionType.QUICK_MOVE, p);
            armorWait = 5;
            return;
        }
    }

    private static void hit(MinecraftClient mc, Entity e) {
        Visuals.onHit(e);
        mc.interactionManager.attackEntity(mc.player, e);
        mc.player.swingHand(Hand.MAIN_HAND);
    }

    private static LivingEntity find(MinecraftClient mc, ClientPlayerEntity p) {
        LivingEntity best = null;
        double range = Mod.AURA.on ? Mod.AURA.opt(0) + 1 : Mod.AIM.opt(1);
        double bestD = range * range;
        for (Entity e : mc.world.getEntities()) {
            if (e == p || !(e instanceof LivingEntity l) || !l.isAlive()) continue;
            boolean ok = Mod.PLAYERS.on && e instanceof PlayerEntity || Mod.MOBS.on && e instanceof MobEntity;
            double d = p.squaredDistanceTo(e);
            if (ok && d < bestD && p.canSee(e)) {
                bestD = d;
                best = l;
            }
        }
        return best;
    }

    private static void aim(ClientPlayerEntity p, LivingEntity t, float k) {
        Vec3d eye = p.getEyePos();
        double dx = t.getX() - eye.x, dz = t.getZ() - eye.z;
        double dy = t.getY() + t.getHeight() * 0.7 - eye.y;
        float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90f;
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        p.setYaw(p.getYaw() + MathHelper.wrapDegrees(yaw - p.getYaw()) * k);
        p.setPitch(p.getPitch() + (pitch - p.getPitch()) * k);
    }

    private static int totemWait = 0;

    private static void totem(MinecraftClient mc, ClientPlayerEntity p) {
        if (totemWait > 0) { totemWait--; return; }
        if (p.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)) return;
        // не трогаем открытые контейнеры и предмет, который держит курсор
        if (p.currentScreenHandler != p.playerScreenHandler || !p.currentScreenHandler.getCursorStack().isEmpty()) return;
        for (int i = 0; i < 36; i++) {
            if (!p.getInventory().getStack(i).isOf(Items.TOTEM_OF_UNDYING)) continue;
            mc.interactionManager.clickSlot(p.playerScreenHandler.syncId,
                    i < 9 ? 36 + i : i, 40, SlotActionType.SWAP, p);
            totemWait = 12;     // ждём, пока игра обновит слот
            return;
        }
    }

    /** Ставит блок под ногами, прицепляя к соседнему. */
    private static void bridge(MinecraftClient mc, ClientPlayerEntity p) {
        if (!(p.getMainHandStack().getItem() instanceof BlockItem)) return;
        BlockPos under = BlockPos.ofFloored(p.getX(), p.getY() - 0.5, p.getZ());
        if (!mc.world.getBlockState(under).isReplaceable()) return;
        for (Direction d : Direction.values()) {
            BlockPos side = under.offset(d);
            if (mc.world.getBlockState(side).isReplaceable()) continue;
            Direction face = d.getOpposite();
            Vec3d at = Vec3d.ofCenter(side).add(face.getOffsetX() * 0.5, face.getOffsetY() * 0.5, face.getOffsetZ() * 0.5);
            mc.interactionManager.interactBlock(p, Hand.MAIN_HAND, new BlockHitResult(at, face, side, false));
            p.swingHand(Hand.MAIN_HAND);
            return;
        }
    }
}
