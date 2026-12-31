package com.example.aimassist;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.EndCrystalItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.network.packet.c2s.play.HandSwingC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Difficulty;
import net.minecraft.world.RaycastContext;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Crystal Aura: автоматическая установка и подрыв эндер-кристаллов с расчётом урона,
 * инхибитом, анти-слабостью, авто-свичем, фейс-плейсом, пробитием брони и failsafe.
 */
public class CrystalAura {
    public static final String[] SEQUENTIAL = {"Off", "Strong"};
    public static final String[] ROTATE = {"Off", "Silent", "Instant"};
    public static final String[] TARGET_LOGIC = {"Distance", "Health"};
    public static final String[] INTERACT = {"Default", "Strict"};
    public static final String[] SWITCH_MODES = {"NONE", "NORMAL", "SILENT", "INVENTORY"};
    public static final String[] SWING_MODES = {"Both", "Place", "Break", "ServerSide"};

    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private static final Direction[] HORIZONTAL = {
            Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST
    };

    private static final CrystalTracker tracker = new CrystalTracker();
    private static final Map<BlockPos, Long> renderPositions = new ConcurrentHashMap<>();

    private static PlayerEntity target;
    private static BlockHitResult bestPosition;
    private static EndCrystalEntity bestCrystal;
    private static EndCrystalEntity secondaryCrystal;
    private static BlockPos renderPos;

    private static float renderDamage;
    private static float renderSelfDamage;
    private static int placeTicks;
    private static int breakTicks;
    private static int calcTicks;
    private static int lastTargetId = -1;
    private static boolean placedOnSpawn;
    private static boolean rotated = true;
    private static long confirmTime;
    private static long calcTime;
    private static String state = "off";

    public static Map<BlockPos, Long> renderPositions() {
        return renderPositions;
    }

    public static float renderDamage() {
        return renderDamage;
    }

    public static float renderSelfDamage() {
        return renderSelfDamage;
    }

    public static PlayerEntity target() {
        return target;
    }

    public static void reset() {
        target = null;
        bestPosition = null;
        bestCrystal = null;
        secondaryCrystal = null;
        renderPos = null;
        renderDamage = 0.0f;
        renderSelfDamage = 0.0f;
        placeTicks = 0;
        breakTicks = 0;
        calcTicks = 0;
        lastTargetId = -1;
        placedOnSpawn = false;
        rotated = true;
        confirmTime = 0L;
        calcTime = 0L;
        state = "off";
        tracker.reset();
        renderPositions.clear();
        Debug.crystal = "off";
    }

    public static void tick(MinecraftClient mc) {
        Config c = Config.I;
        if (!c.crystalEnabled) {
            if (!"off".equals(state)) reset();
            return;
        }
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.world == null || mc.interactionManager == null) {
            reset();
            return;
        }

        placeTicks++;
        breakTicks++;
        calcTicks++;
        tracker.update();
        cleanupRenderPositions(c);
        processAwaitingSpawnConfirm(mc, c);

        target = findTarget(mc, c);
        if (target == null || !target.isAlive() || target.getHealth() <= 0.0f) {
            target = null;
            lastTargetId = -1;
            clearCombatContext();
            state = "no target";
            Debug.crystal = state;
            return;
        }

        if (placeTicks >= 20) {
            renderDamage = 0.0f;
            renderSelfDamage = 0.0f;
        }

        boolean targetChanged = lastTargetId != target.getId();
        if (targetChanged) {
            lastTargetId = target.getId();
            calcTicks = Integer.MAX_VALUE;
        }

        updateRotation(mc, c);

        int pingGate = Math.max(1, Math.round(getPing(mc) / 25.0f));
        if (targetChanged || bestPosition == null || !c.crystalAwait || placeTicks >= 20 || calcTicks >= pingGate) {
            calcPosition(mc, c);
        }

        updateBestCrystal(mc, c);
        doAction(mc, c);

        Debug.crystal = target.getName().getString() + " [" + state + "] dmg=" + String.format("%.1f", renderDamage)
                + " self=" + String.format("%.1f", renderSelfDamage)
                + (confirmTime > 0 ? " " + confirmTime + "ms" : "")
                + (calcTime > 0 ? " c=" + calcTime + "ms" : "");
    }

    private static void clearCombatContext() {
        bestCrystal = null;
        bestPosition = null;
        secondaryCrystal = null;
        renderPos = null;
    }

    private static void doAction(MinecraftClient mc, Config c) {
        if (target == null) return;
        int brDelay = (int) Math.round(c.crystalBreakDelay);
        int plDelay = (int) Math.round(c.crystalPlaceDelay);

        if (c.crystalSequential == 0) {
            if (bestCrystal != null && breakTicks >= brDelay) {
                attackCrystal(mc, c, bestCrystal);
            } else if (bestPosition != null && placeTicks >= plDelay && !placedOnSpawn) {
                placeCrystal(mc, c, bestPosition, false);
            }
        } else {
            if (bestCrystal != null && breakTicks >= brDelay) {
                attackCrystal(mc, c, bestCrystal);
            }
            if (bestPosition != null && placeTicks >= plDelay && !placedOnSpawn) {
                placeCrystal(mc, c, bestPosition, false);
            }
        }
        placedOnSpawn = false;
    }

    private static void processAwaitingSpawnConfirm(MinecraftClient mc, Config c) {
        Map<BlockPos, CrystalTracker.Attempt> awaiting = tracker.getAwaitingPositions();
        if (awaiting.isEmpty()) return;

        long now = System.currentTimeMillis();
        int brDelay = (int) Math.round(c.crystalBreakDelay);
        for (Map.Entry<BlockPos, CrystalTracker.Attempt> entry : new ArrayList<>(awaiting.entrySet())) {
            BlockPos bp = entry.getKey();
            CrystalTracker.Attempt attempt = entry.getValue();
            Vec3d center = Vec3d.ofCenter(bp);
            Box searchBox = new Box(bp.up()).expand(0.9, 0.8, 0.9);
            List<EndCrystalEntity> nearby = mc.world.getEntitiesByClass(
                    EndCrystalEntity.class,
                    searchBox,
                    e -> e != null && e.isAlive() && e.squaredDistanceTo(center) < 0.3
            );
            if (nearby.isEmpty()) continue;

            EndCrystalEntity crystal = nearby.get(0);
            confirmTime = now - attempt.time;
            tracker.confirmSpawn(bp);

            if (breakTicks >= brDelay) {
                handleSpawn(mc, c, crystal);
            }
        }
    }

    private static void handleSpawn(MinecraftClient mc, Config c, EndCrystalEntity crystal) {
        if (!canAttackCrystal(mc, c, crystal)) return;
        attackCrystal(mc, c, crystal);

        if (c.crystalSequential == 1 && placeTicks >= (int) Math.round(c.crystalPlaceDelay)) {
            calcPosition(mc, c);
            if (bestPosition != null) {
                placeCrystal(mc, c, bestPosition, true);
            }
        }
    }

    private static void updateRotation(MinecraftClient mc, Config c) {
        if (c.crystalRotate == 0 || shouldPause(mc, c)) {
            rotated = true;
            return;
        }
        Vec3d vec = null;
        if (bestPosition != null) vec = bestPosition.getPos();
        else if (bestCrystal != null) vec = bestCrystal.getBoundingBox().getCenter();
        if (vec == null) {
            rotated = true;
            return;
        }
        applyRotation(mc.player, c, vec);
    }

    private static void applyRotation(ClientPlayerEntity p, Config c, Vec3d vec) {
        if (c.crystalRotate == 0) {
            rotated = true;
            return;
        }
        float[] a = AimAssist.angles(p.getCameraPosVec(1.0f), vec.x, vec.y, vec.z);
        if (c.crystalRotate == 2) {
            Silent.aimDirect(p, a[0], a[1], false);
            rotated = true;
        } else {
            Silent.aim(p, a[0], a[1], 75.0f, false);
            rotated = Silent.errorFromComputed(a[0], a[1]) <= 12.0;
        }
    }

    private static void attackCrystal(MinecraftClient mc, Config c, EndCrystalEntity crystal) {
        ClientPlayerEntity p = mc.player;
        if (crystal == null || target == null || shouldPause(mc, c)) return;
        if (tracker.isDead(crystal.getId()) && c.crystalInhibit) return;

        StatusEffectInstance weakness = p.getStatusEffect(StatusEffects.WEAKNESS);
        StatusEffectInstance strength = p.getStatusEffect(StatusEffects.STRENGTH);
        int prevSlot = -1;
        if (c.crystalAntiWeakness != 0
                && weakness != null
                && (strength == null || strength.getAmplifier() < weakness.getAmplifier())) {
            int hotbar = findAntiWeaknessHotbar(p);
            int inv = findAntiWeaknessInventory(p);
            prevSlot = switchTo(mc, hotbar, inv, c.crystalAntiWeakness);
        }

        if (c.crystalRotate != 0) {
            applyRotation(p, c, crystal.getBoundingBox().getCenter());
        }

        sendPacket(mc, PlayerInteractEntityC2SPacket.attack(crystal, p.isSneaking()));
        swingHand(mc, c, false, true);

        breakTicks = 0;
        tracker.onAttack(crystal, c.crystalBreakFailsafe, (int) Math.round(c.crystalMaxAttempts));

        long now = System.currentTimeMillis();
        for (Entity entity : mc.world.getEntities()) {
            if (entity instanceof EndCrystalEntity ex
                    && ex.squaredDistanceTo(crystal.getX(), crystal.getY(), crystal.getZ()) <= 144.0
                    && !tracker.isDead(ex.getId())) {
                tracker.setDead(ex.getId(), now);
            }
        }

        restoreSlot(mc, prevSlot, c.crystalAntiWeakness);
        state = "break";
    }

    private static void placeCrystal(MinecraftClient mc, Config c, BlockHitResult bhr, boolean onSpawn) {
        ClientPlayerEntity p = mc.player;
        if (bhr == null || shouldPause(mc, c)) return;

        boolean offhand = p.getOffHandStack().getItem() instanceof EndCrystalItem;
        boolean holding = p.getMainHandStack().getItem() instanceof EndCrystalItem || offhand;

        if (c.crystalRotate != 0) {
            applyRotation(p, c, bhr.getPos());
            if (!rotated) return;
        }

        if (isPositionBlockedByEntity(mc, c, bhr.getBlockPos(), false)) return;

        int prevSlot = -1;
        if (c.crystalSwitch != 0 && !holding) {
            int hotbar = findInHotbar(p, Items.END_CRYSTAL);
            int inv = findInInventory(p, Items.END_CRYSTAL);
            prevSlot = switchTo(mc, hotbar, inv, c.crystalSwitch);
        }

        boolean nowHolding = p.getMainHandStack().getItem() instanceof EndCrystalItem || offhand;
        if (!nowHolding && c.crystalSwitch != 2) return;

        Hand hand = offhand ? Hand.OFF_HAND : Hand.MAIN_HAND;
        if (!mc.interactionManager.interactBlock(p, hand, bhr).isAccepted()) {
            if (prevSlot != -1) restoreSlot(mc, prevSlot, c.crystalSwitch);
            return;
        }

        swingHand(mc, c, offhand, false);
        placeTicks = 0;

        BlockPos pos = bhr.getBlockPos().toImmutable();
        renderPos = pos;
        tracker.addAwaitingPos(pos, c.crystalPlaceFailsafe);
        renderPositions.put(pos, System.currentTimeMillis());

        restoreSlot(mc, prevSlot, c.crystalSwitch);
        if (onSpawn) placedOnSpawn = true;
        state = "place";
    }

    private static void calcPosition(MinecraftClient mc, Config c) {
        long start = System.currentTimeMillis();
        calcTicks = 0;
        if (target == null) {
            renderPos = null;
            bestPosition = null;
            return;
        }

        ClientPlayerEntity p = mc.player;
        Vec3d center = p.getEntityPos();
        BlockPos playerPos = BlockPos.ofFloored(center);
        Vec3d eyePos = p.getEyePos();
        float range = (float) c.crystalPlaceRange;
        int r = (int) Math.ceil(range);
        double scanRangeSq = sq(range + 1.0);

        List<PlaceData> list = new ArrayList<>();
        BlockPos.Mutable mut = new BlockPos.Mutable();
        for (int x = playerPos.getX() - r; x <= playerPos.getX() + r; x++) {
            for (int y = playerPos.getY() - r; y <= playerPos.getY() + r; y++) {
                for (int z = playerPos.getZ() - r; z <= playerPos.getZ() + r; z++) {
                    mut.set(x, y, z);
                    if (sq(x + 0.5 - center.x) + sq(y + 0.5 - center.y) + sq(z + 0.5 - center.z) > scanRangeSq) {
                        continue;
                    }
                    Block base = mc.world.getBlockState(mut).getBlock();
                    if (base != Blocks.OBSIDIAN && base != Blocks.BEDROCK) continue;

                    BlockPos bp = mut.toImmutable();
                    PlaceData data = getPlaceData(mc, c, bp, target, eyePos);
                    if (data != null && isSafe(mc, c, data.damage, data.selfDamage, data.overrideDamage)) {
                        list.add(data);
                    }
                }
            }
        }

        bestPosition = list.isEmpty() ? null : filterPositions(c, list);
        calcTime = System.currentTimeMillis() - start;
    }

    private static PlaceData getPlaceData(MinecraftClient mc, Config c, BlockPos bp, PlayerEntity t, Vec3d eyePos) {
        if (tracker.isPositionBlocked(bp, c.crystalPlaceFailsafe, (int) Math.round(c.crystalMaxAttempts))) {
            return null;
        }

        Vec3d predictedCrystal = new Vec3d(bp.getX() + 0.5, bp.getY() + 1.5, bp.getZ() + 0.5);
        double explodeDistSq = eyePos.squaredDistanceTo(predictedCrystal);
        double maxBreakSq = canSee(mc, predictedCrystal) ? sq(c.crystalBreakRange) : sq(c.crystalBreakWallRange);
        if (explodeDistSq > maxBreakSq) return null;

        if (t.getEntityPos().squaredDistanceTo(bp.getX() + 0.5, bp.getY() + 1.0, bp.getZ() + 0.5) > 144.0) {
            return null;
        }

        if (!mc.world.isAir(bp.up())) return null;
        if (isPositionBlockedByEntity(mc, c, bp, true)) return null;

        Vec3d crystalVec = new Vec3d(bp.getX() + 0.5, bp.getY() + 1.0, bp.getZ() + 0.5);
        BlockHitResult interact = c.crystalInteract == 1
                ? getStrictInteract(mc, c, bp)
                : getDefaultInteract(mc, c, crystalVec, bp);
        if (interact == null) return null;

        float damage = crystalDamage(mc, c, crystalVec, t);
        if (damage < 1.5f) return null;

        float selfDamage = crystalDamage(mc, c, crystalVec, mc.player);
        boolean override = shouldOverrideMaxSelfDmg(mc, c, damage, selfDamage);
        if (selfDamage > c.crystalMaxSelfDamage && !override) return null;

        return new PlaceData(interact, damage, selfDamage, override);
    }

    private static void updateBestCrystal(MinecraftClient mc, Config c) {
        if (target == null) {
            bestCrystal = null;
            return;
        }
        if (secondaryCrystal != null) {
            bestCrystal = canAttackCrystal(mc, c, secondaryCrystal) ? secondaryCrystal : null;
            secondaryCrystal = null;
            return;
        }

        List<CrystalData> list = new ArrayList<>();
        Vec3d eyePos = mc.player.getEyePos();
        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof EndCrystalEntity crystal)) continue;
            if (!crystal.isAlive()) continue;
            if (tracker.isBlocked(crystal.getId())) continue;
            if (tracker.isDead(crystal.getId()) && c.crystalInhibit) continue;

            Vec3d cPos = crystal.getEntityPos();
            double maxRangeSq = canSee(mc, cPos) ? sq(c.crystalBreakRange) : sq(c.crystalBreakWallRange);
            if (eyePos.squaredDistanceTo(crystal.getBoundingBox().getCenter()) > maxRangeSq) continue;

            float damage = crystalDamage(mc, c, cPos, target);
            if (damage < 1.5f) continue;

            float selfDamage = crystalDamage(mc, c, cPos, mc.player);
            boolean override = shouldOverrideMaxSelfDmg(mc, c, damage, selfDamage);
            if (selfDamage > c.crystalMaxSelfDamage && !override) continue;
            if (!isSafe(mc, c, damage, selfDamage, override)) continue;

            list.add(new CrystalData(crystal, damage, selfDamage, override));
        }

        bestCrystal = list.isEmpty() ? null : filterCrystals(c, list);
    }

    private static boolean canAttackCrystal(MinecraftClient mc, Config c, EndCrystalEntity crystal) {
        if (crystal == null || target == null || !crystal.isAlive()) return false;
        Vec3d cPos = crystal.getEntityPos();
        double maxRangeSq = canSee(mc, cPos) ? sq(c.crystalBreakRange) : sq(c.crystalBreakWallRange);
        if (mc.player.getEyePos().squaredDistanceTo(crystal.getBoundingBox().getCenter()) > maxRangeSq) {
            return false;
        }
        float damage = crystalDamage(mc, c, cPos, target);
        float selfDamage = crystalDamage(mc, c, cPos, mc.player);
        return selfDamage <= c.crystalMaxSelfDamage || shouldOverrideMaxSelfDmg(mc, c, damage, selfDamage);
    }

    private static boolean isSafe(MinecraftClient mc, Config c, float damage, float selfDamage, boolean override) {
        if (override) return true;
        return selfDamage + 0.5f <= mc.player.getHealth() + mc.player.getAbsorptionAmount();
    }

    private static BlockHitResult filterPositions(Config c, List<PlaceData> list) {
        PlaceData best = null;
        float bestVal = 0.0f;
        float tHp = target.getHealth() + target.getAbsorptionAmount();
        for (PlaceData data : list) {
            if (!(shouldOverrideMinDmg(c, data.damage) || data.damage > c.crystalMinDamage)) continue;
            if (best != null && data.overrideDamage && tHp < best.damage && best.selfDamage < data.selfDamage) continue;
            boolean stopOverride = best != null && best.overrideDamage && data.damage > tHp && data.selfDamage < best.selfDamage;
            float delta = stopOverride ? 10.0f : 1.0f;
            if (best != null && Math.abs(best.damage - data.damage) < delta && Math.abs(best.selfDamage - data.selfDamage) > 1.0f) {
                if (best.selfDamage >= data.selfDamage) {
                    best = data;
                    bestVal = data.damage;
                }
            } else if (bestVal < data.damage) {
                best = data;
                bestVal = data.damage;
            }
        }
        if (best == null) return null;
        renderDamage = best.damage;
        renderSelfDamage = best.selfDamage;
        return best.bhr;
    }

    private static EndCrystalEntity filterCrystals(Config c, List<CrystalData> list) {
        CrystalData best = null;
        float bestVal = 0.0f;
        float tHp = target.getHealth() + target.getAbsorptionAmount();
        for (CrystalData data : list) {
            if (!(shouldOverrideMinDmg(c, data.damage) || data.damage > c.crystalMinDamage)) continue;
            if (best != null && data.overrideDamage && tHp < best.damage && best.selfDamage < data.selfDamage) continue;
            boolean stopOverride = best != null && best.overrideDamage && data.damage > tHp && data.selfDamage < best.selfDamage;
            float delta = stopOverride ? 10.0f : 1.0f;
            if (best != null && Math.abs(best.damage - data.damage) < delta && Math.abs(best.selfDamage - data.selfDamage) > 1.0f) {
                if (best.selfDamage >= data.selfDamage) {
                    best = data;
                    bestVal = data.damage;
                }
            } else if (bestVal < data.damage) {
                best = data;
                bestVal = data.damage;
            }
        }
        if (best == null) return null;
        renderDamage = best.damage;
        renderSelfDamage = best.selfDamage;
        return best.crystal;
    }

    private static boolean isPositionBlockedByEntity(MinecraftClient mc, Config c, BlockPos base, boolean calcPhase) {
        Box box = new Box(base.up()).expand(0.0, 1.0, 0.0);
        for (Entity entity : mc.world.getEntities()) {
            if (entity == null || !entity.isAlive() || !entity.getBoundingBox().intersects(box)) continue;
            if (entity instanceof ExperienceOrbEntity) continue;
            if (entity instanceof EndCrystalEntity crystal) {
                if (tracker.isDead(crystal.getId())) continue;
                if (tracker.isBlocked(crystal.getId())) return true;
                if (calcPhase) {
                    if (canAttackCrystal(mc, c, crystal)) continue;
                } else if (crystal.getEntityPos().squaredDistanceTo(box.getCenter()) > 0.3) {
                    secondaryCrystal = crystal;
                }
            }
            return true;
        }
        return false;
    }

    private static boolean shouldOverrideMaxSelfDmg(MinecraftClient mc, Config c, float damage, float selfDamage) {
        if (!c.crystalOverrideSelf || target == null) return false;
        boolean targetTotem = target.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING) || target.getMainHandStack().isOf(Items.TOTEM_OF_UNDYING);
        boolean selfTotem = mc.player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING) || mc.player.getMainHandStack().isOf(Items.TOTEM_OF_UNDYING);
        float tHp = target.getHealth() + target.getAbsorptionAmount();
        float pHp = mc.player.getHealth() + mc.player.getAbsorptionAmount();
        boolean canPop = damage > tHp && targetTotem;
        boolean canKill = damage > tHp && !targetTotem;
        boolean canPopSelf = selfDamage > pHp && selfTotem;
        boolean canKillSelf = selfDamage > pHp && !selfTotem;
        if (canPopSelf && canKill && c.crystalSacrificeTotem) return true;
        return selfDamage > c.crystalMaxSelfDamage && (canPop || canKill) && !canKillSelf && !canPopSelf;
    }

    private static boolean shouldOverrideMinDmg(Config c, float damage) {
        if (target == null) return false;
        float tHp = target.getHealth() + target.getAbsorptionAmount();
        if (tHp - damage < 0.0f) return true;
        if (c.crystalArmorBreaker) {
            for (EquipmentSlot slot : ARMOR_SLOTS) {
                ItemStack armor = target.getEquippedStack(slot);
                if (armor.isEmpty() || !armor.isDamageable()) continue;
                float pct = ((armor.getMaxDamage() - armor.getDamage()) / (float) armor.getMaxDamage()) * 100.0f;
                if (pct < c.crystalArmorScale) return true;
            }
        }
        return tHp <= c.crystalFacePlaceHp;
    }

    private static BlockHitResult getDefaultInteract(MinecraftClient mc, Config c, Vec3d crystalVec, BlockPos bp) {
        Vec3d eyePos = mc.player.getEyePos();
        if (eyePos.squaredDistanceTo(crystalVec) > sq(c.crystalPlaceRange)) return null;
        HitResult wallCheck = mc.world.raycast(new RaycastContext(
                eyePos, crystalVec, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player
        ));
        if (wallCheck instanceof BlockHitResult bh
                && bh.getType() == HitResult.Type.BLOCK
                && !bh.getBlockPos().equals(bp)
                && eyePos.squaredDistanceTo(crystalVec) > sq(c.crystalPlaceWallRange)) {
            return null;
        }
        Direction side = bp.up().getY() <= mc.world.getTopYInclusive() ? Direction.UP : Direction.DOWN;
        return new BlockHitResult(crystalVec, side, bp, false);
    }

    private static BlockHitResult getStrictInteract(MinecraftClient mc, Config c, BlockPos bp) {
        Vec3d eyePos = mc.player.getEyePos();
        double bestDist = Double.MAX_VALUE;
        Direction bestDir = null;
        Vec3d bestVec = null;

        Direction vertical = null;
        if (eyePos.y > bp.getY() + 0.5) vertical = Direction.UP;
        else if (eyePos.y < bp.getY() && mc.world.isAir(bp.down())) vertical = Direction.DOWN;

        List<Direction> dirs = new ArrayList<>(5);
        for (Direction d : HORIZONTAL) dirs.add(d);
        if (vertical != null) dirs.add(vertical);

        Vec3d center = Vec3d.ofCenter(bp);
        for (Direction dir : dirs) {
            if (!mc.world.getBlockState(bp.offset(dir)).isReplaceable()) continue;
            Vec3d vec = center.add(dir.getOffsetX() * 0.5, dir.getOffsetY() * 0.5, dir.getOffsetZ() * 0.5);
            double distSq = eyePos.squaredDistanceTo(vec);
            double maxSq = canSee(mc, vec) ? sq(c.crystalPlaceRange) : sq(c.crystalPlaceWallRange);
            if (distSq > maxSq) continue;
            if (distSq < bestDist) {
                bestDist = distSq;
                bestDir = dir;
                bestVec = vec;
            }
        }
        return bestDir == null ? null : new BlockHitResult(bestVec, bestDir, bp, false);
    }

    private static boolean shouldPause(MinecraftClient mc, Config c) {
        ClientPlayerEntity p = mc.player;
        boolean offhand = p.getOffHandStack().getItem() instanceof EndCrystalItem;
        boolean mainHand = p.getMainHandStack().getItem() instanceof EndCrystalItem;

        if (mc.interactionManager.isBreakingBlock() && !offhand && c.crystalPauseMining) {
            state = "mining";
            return true;
        }
        if (c.crystalSwitch == 0 && !offhand && !mainHand) {
            state = "no crystals";
            return true;
        }
        if ((c.crystalSwitch == 1 || c.crystalSwitch == 2) && findInHotbar(p, Items.END_CRYSTAL) == -1 && !offhand) {
            state = "no crystals";
            return true;
        }
        if (c.crystalSwitch == 3 && findInHotbar(p, Items.END_CRYSTAL) == -1 && findInInventory(p, Items.END_CRYSTAL) == -1 && !offhand) {
            state = "no crystals";
            return true;
        }
        if (p.isUsingItem() && c.crystalPauseEating) {
            state = "eating";
            return true;
        }
        if (c.crystalPauseInventory && mc.currentScreen != null) {
            state = "gui open";
            return true;
        }
        if (p.getHealth() + p.getAbsorptionAmount() < c.crystalPauseHp) {
            state = "low hp";
            return true;
        }
        return false;
    }

    private static PlayerEntity findTarget(MinecraftClient mc, Config c) {
        double maxSq = sq(c.crystalTargetRange);
        PlayerEntity best = null;
        double bestMetric = Double.MAX_VALUE;
        for (PlayerEntity pl : mc.world.getPlayers()) {
            if (pl == null || pl == mc.player || !pl.isAlive() || pl.isSpectator()) continue;
            double dSq = mc.player.squaredDistanceTo(pl);
            if (dSq > maxSq) continue;
            double metric = c.crystalTargetLogic == 1 ? (pl.getHealth() + pl.getAbsorptionAmount()) : dSq;
            if (metric < bestMetric) {
                bestMetric = metric;
                best = pl;
            }
        }
        return best;
    }

    private static int switchTo(MinecraftClient mc, int hotbarSlot, int invSlot, int mode) {
        ClientPlayerEntity p = mc.player;
        int prev = p.getInventory().getSelectedSlot();
        if (mode == 3) {
            if (invSlot != -1) {
                mc.interactionManager.clickSlot(p.currentScreenHandler.syncId, invSlot, prev, SlotActionType.SWAP, p);
                sendPacket(mc, new CloseHandledScreenC2SPacket(p.currentScreenHandler.syncId));
                return invSlot;
            }
            return -1;
        }
        if (hotbarSlot == -1 || hotbarSlot == prev) return -1;
        if (mode == 1) {
            p.getInventory().setSelectedSlot(hotbarSlot);
            sendPacket(mc, new UpdateSelectedSlotC2SPacket(hotbarSlot));
            return -1;
        }
        if (mode == 2) {
            p.getInventory().setSelectedSlot(hotbarSlot);
            sendPacket(mc, new UpdateSelectedSlotC2SPacket(hotbarSlot));
            return prev;
        }
        return -1;
    }

    private static void restoreSlot(MinecraftClient mc, int prevSlot, int mode) {
        if (prevSlot == -1) return;
        ClientPlayerEntity p = mc.player;
        if (mode == 2) {
            p.getInventory().setSelectedSlot(prevSlot);
            sendPacket(mc, new UpdateSelectedSlotC2SPacket(prevSlot));
        } else if (mode == 3) {
            mc.interactionManager.clickSlot(p.currentScreenHandler.syncId, prevSlot, p.getInventory().getSelectedSlot(), SlotActionType.SWAP, p);
            sendPacket(mc, new CloseHandledScreenC2SPacket(p.currentScreenHandler.syncId));
        }
    }

    private static int findInHotbar(ClientPlayerEntity p, Item item) {
        for (int i = 0; i < 9; i++) {
            ItemStack st = p.getInventory().getStack(i);
            if (!st.isEmpty() && st.getItem() == item) return i;
        }
        return -1;
    }

    private static int findInInventory(ClientPlayerEntity p, Item item) {
        for (int i = 9; i < 36; i++) {
            ItemStack st = p.getInventory().getStack(i);
            if (!st.isEmpty() && st.getItem() == item) return i;
        }
        return -1;
    }

    private static boolean isAntiWeaknessTool(ItemStack st) {
        return !st.isEmpty() && (st.isIn(ItemTags.SWORDS) || st.isIn(ItemTags.PICKAXES)
                || st.isIn(ItemTags.AXES) || st.isIn(ItemTags.SHOVELS));
    }

    private static int findAntiWeaknessHotbar(ClientPlayerEntity p) {
        for (int i = 0; i < 9; i++) {
            if (isAntiWeaknessTool(p.getInventory().getStack(i))) return i;
        }
        return -1;
    }

    private static int findAntiWeaknessInventory(ClientPlayerEntity p) {
        for (int i = 9; i < 36; i++) {
            if (isAntiWeaknessTool(p.getInventory().getStack(i))) return i;
        }
        return -1;
    }

    private static void swingHand(MinecraftClient mc, Config c, boolean offHand, boolean attack) {
        Hand hand = offHand ? Hand.OFF_HAND : Hand.MAIN_HAND;
        switch (c.crystalSwing) {
            case 1:
                if (!attack) mc.player.swingHand(hand);
                else sendPacket(mc, new HandSwingC2SPacket(hand));
                break;
            case 2:
                if (attack) mc.player.swingHand(Hand.MAIN_HAND);
                else sendPacket(mc, new HandSwingC2SPacket(Hand.MAIN_HAND));
                break;
            case 3:
                sendPacket(mc, new HandSwingC2SPacket(hand));
                break;
            default:
                mc.player.swingHand(hand);
                break;
        }
    }

    private static boolean canSee(MinecraftClient mc, Vec3d pos) {
        HitResult hr = mc.world.raycast(new RaycastContext(
                mc.player.getEyePos(), pos, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player
        ));
        return hr.getType() == HitResult.Type.MISS;
    }

    private static void sendPacket(MinecraftClient mc, Packet<?> packet) {
        if (mc.getNetworkHandler() != null && packet != null) {
            mc.getNetworkHandler().sendPacket(packet);
        }
    }

    private static float getPing(MinecraftClient mc) {
        if (mc.getNetworkHandler() == null || mc.player == null) return 0f;
        PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        return entry == null ? 0f : entry.getLatency();
    }

    private static void cleanupRenderPositions(Config c) {
        long now = System.currentTimeMillis();
        long holdMs = Math.max(100L, (long) c.crystalRenderHoldMs);
        renderPositions.entrySet().removeIf(e -> now - e.getValue() > holdMs);
    }

    private static double sq(double v) {
        return v * v;
    }

    // ---------------------------------------------------------------- расчёт урона от взрыва кристалла (сила 6.0)
    private static float crystalDamage(MinecraftClient mc, Config c, Vec3d crystalPos, LivingEntity entity) {
        double doublePower = 12.0;
        double dist = entity.getEntityPos().distanceTo(crystalPos);
        if (dist > doublePower) return 0.0f;

        double distFactor = (1.0 - dist / doublePower);
        double exposure = getExposure(mc, crystalPos, entity, c.crystalIgnoreTerrain);
        double impact = distFactor * exposure;
        float damage = (float) Math.floor((impact * impact + impact) / 2.0 * 7.0 * doublePower + 1.0);

        Difficulty diff = mc.world.getDifficulty();
        if (diff == Difficulty.PEACEFUL) return 0.0f;
        if (diff == Difficulty.EASY) damage = Math.min(damage / 2.0f + 1.0f, damage);
        else if (diff == Difficulty.HARD) damage *= 1.5f;

        // броня и твёрдость
        float armor = (float) entity.getAttributeValue(EntityAttributes.ARMOR);
        float toughness = (float) entity.getAttributeValue(EntityAttributes.ARMOR_TOUGHNESS);
        float f = 2.0f + toughness / 4.0f;
        float g = MathHelper.clamp(armor - damage / f, armor * 0.2f, 20.0f);
        damage *= 1.0f - g / 25.0f;

        // сопротивление
        StatusEffectInstance res = entity.getStatusEffect(StatusEffects.RESISTANCE);
        if (res != null) {
            damage = Math.max(0.0f, damage * (1.0f - (res.getAmplifier() + 1) * 0.2f));
        }

        // зачарования Protection / Blast Protection
        int epf = 0;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack st = entity.getEquippedStack(slot);
            if (st.isEmpty()) continue;
            ItemEnchantmentsComponent ench = st.get(DataComponentTypes.ENCHANTMENTS);
            if (ench == null) continue;
            for (RegistryEntry<Enchantment> e : ench.getEnchantments()) {
                int lvl = ench.getLevel(e);
                if (e.matchesKey(Enchantments.BLAST_PROTECTION)) epf += lvl * 2;
                else if (e.matchesKey(Enchantments.PROTECTION)) epf += lvl;
            }
        }
        epf = Math.min(20, epf);
        damage *= (1.0f - epf / 25.0f);

        return Math.max(0.0f, damage);
    }

    private static double getExposure(MinecraftClient mc, Vec3d source, Entity entity, boolean ignoreTerrain) {
        Box box = entity.getBoundingBox();
        double stepX = 1.0 / ((box.maxX - box.minX) * 2.0 + 1.0);
        double stepY = 1.0 / ((box.maxY - box.minY) * 2.0 + 1.0);
        double stepZ = 1.0 / ((box.maxZ - box.minZ) * 2.0 + 1.0);
        double offX = (1.0 - Math.floor(1.0 / stepX) * stepX) / 2.0;
        double offZ = (1.0 - Math.floor(1.0 / stepZ) * stepZ) / 2.0;
        if (stepX < 0 || stepY < 0 || stepZ < 0) return 0.0;

        int clear = 0, total = 0;
        for (double fx = 0.0; fx <= 1.0; fx += stepX) {
            for (double fy = 0.0; fy <= 1.0; fy += stepY) {
                for (double fz = 0.0; fz <= 1.0; fz += stepZ) {
                    Vec3d pt = new Vec3d(
                            MathHelper.lerp(fx, box.minX, box.maxX) + offX,
                            MathHelper.lerp(fy, box.minY, box.maxY),
                            MathHelper.lerp(fz, box.minZ, box.maxZ) + offZ
                    );
                    if (!blockedForExplosion(mc, pt, source, entity, ignoreTerrain)) clear++;
                    total++;
                }
            }
        }
        return total == 0 ? 0.0 : (double) clear / (double) total;
    }

    private static boolean blockedForExplosion(MinecraftClient mc, Vec3d start, Vec3d end, Entity entity, boolean ignoreTerrain) {
        BlockHitResult hit = mc.world.raycast(new RaycastContext(
                start, end, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, entity
        ));
        if (hit.getType() != HitResult.Type.BLOCK) return false;
        if (!ignoreTerrain) return true;
        BlockState st = mc.world.getBlockState(hit.getBlockPos());
        return st.getBlock().getBlastResistance() >= 600.0f;
    }

    private static final class PlaceData {
        final BlockHitResult bhr;
        final float damage, selfDamage;
        final boolean overrideDamage;

        PlaceData(BlockHitResult bhr, float damage, float selfDamage, boolean overrideDamage) {
            this.bhr = bhr;
            this.damage = damage;
            this.selfDamage = selfDamage;
            this.overrideDamage = overrideDamage;
        }
    }

    private static final class CrystalData {
        final EndCrystalEntity crystal;
        final float damage, selfDamage;
        final boolean overrideDamage;

        CrystalData(EndCrystalEntity crystal, float damage, float selfDamage, boolean overrideDamage) {
            this.crystal = crystal;
            this.damage = damage;
            this.selfDamage = selfDamage;
            this.overrideDamage = overrideDamage;
        }
    }

    private static final class CrystalTracker {
        private final Map<Integer, Long> deadCrystals = new ConcurrentHashMap<>();
        private final Map<Integer, Integer> attackAttempts = new ConcurrentHashMap<>();
        private final Map<Integer, Long> blockedCrystals = new ConcurrentHashMap<>();
        private final Map<BlockPos, Attempt> awaitingPositions = new ConcurrentHashMap<>();

        void reset() {
            deadCrystals.clear();
            attackAttempts.clear();
            blockedCrystals.clear();
            awaitingPositions.clear();
        }

        void update() {
            long now = System.currentTimeMillis();
            deadCrystals.entrySet().removeIf(e -> now - e.getValue() > 1800L);
            blockedCrystals.entrySet().removeIf(e -> now - e.getValue() > 1800L);
            awaitingPositions.entrySet().removeIf(e -> now - e.getValue().time > 2500L);
        }

        void onAttack(EndCrystalEntity crystal, boolean breakFailsafe, int maxAttempts) {
            if (crystal == null) return;
            int id = crystal.getId();
            setDead(id, System.currentTimeMillis());
            if (breakFailsafe) {
                int count = attackAttempts.getOrDefault(id, 0) + 1;
                attackAttempts.put(id, count);
                if (count >= Math.max(1, maxAttempts)) {
                    blockedCrystals.put(id, System.currentTimeMillis());
                }
            }
        }

        boolean isDead(int id) { return deadCrystals.containsKey(id); }
        void setDead(int id, long time) { deadCrystals.put(id, time); }
        boolean isBlocked(int id) { return blockedCrystals.containsKey(id); }

        void addAwaitingPos(BlockPos pos, boolean placeFailsafe) {
            Attempt prev = awaitingPositions.get(pos);
            int next = prev == null ? 1 : prev.attempts + 1;
            awaitingPositions.put(pos.toImmutable(), new Attempt(System.currentTimeMillis(), placeFailsafe ? next : 1));
        }

        boolean isPositionBlocked(BlockPos pos, boolean placeFailsafe, int maxAttempts) {
            if (!placeFailsafe) return false;
            Attempt a = awaitingPositions.get(pos);
            return a != null && a.attempts >= Math.max(1, maxAttempts);
        }

        void confirmSpawn(BlockPos pos) { awaitingPositions.remove(pos); }
        Map<BlockPos, Attempt> getAwaitingPositions() { return awaitingPositions; }

        static final class Attempt {
            final long time;
            final int attempts;
            Attempt(long time, int attempts) { this.time = time; this.attempts = attempts; }
        }
    }
}
