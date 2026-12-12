package com.example.aimassist;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Box;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Random;

/** Звук удара и эффект убийства. Следит за тем, кого ты сейчас бьёшь. */
public class Feedback {
    public static final String[] SOUNDS = {"XP Orb", "Level Up", "Arrow Hit", "Anvil", "Crit", "Pling"};
    public static final String[] KILLS = {"Disintegrate", "Explosion", "Flames", "Sparks", "Hearts"};

    public static long lastAttackMs = 0;
    public static LivingEntity tracked;
    public static long trackedMs = 0;
    private static float lastHp = 0;
    private static boolean deathHandled = false;
    private static final Random RND = new Random();

    // история здоровья игроков рядом: id -> список {время мс, hp}
    private static final Map<Integer, ArrayList<float[]>> HIST = new HashMap<>();
    private static int sampleTick = 0;

    private static void sample(MinecraftClient mc, long now) {
        if (++sampleTick < 20) return;
        sampleTick = 0;
        for (net.minecraft.entity.player.PlayerEntity e : mc.world.getPlayers()) {
            ArrayList<float[]> l = HIST.computeIfAbsent(e.getEntityId(), k -> new ArrayList<>());
            l.add(new float[]{(float) ((now / 1000L) % 1000000L), e.getHealth()});
            while (l.size() > 90) l.remove(0);
        }
        Iterator<Map.Entry<Integer, ArrayList<float[]>>> it = HIST.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, ArrayList<float[]>> en = it.next();
            if (mc.world.getEntityById(en.getKey()) == null) it.remove();
        }
    }

    /** HP цели примерно минуту назад, либо -1, если истории ещё нет. */
    public static float hpAgo(Entity e, long nowMs) {
        ArrayList<float[]> l = HIST.get(e.getEntityId());
        if (l == null || l.isEmpty()) return -1;
        float nowS = (float) ((nowMs / 1000L) % 1000000L);
        float[] best = null;
        for (float[] smp : l) {
            float age = nowS - smp[0];
            if (age < 0) age += 1000000f;
            if (age >= 55f && age <= 65f) best = smp;
        }
        return best == null ? -1 : best[1];
    }

    public static void tick(MinecraftClient mc) {
        Config c = Config.I;
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.world == null) { tracked = null; return; }
        long now = System.currentTimeMillis();
        if (mc.options.keyAttack.isPressed()) lastAttackMs = now;
        sample(mc, now);

        // кого сейчас бьём / на кого смотрим
        Entity cand = null;
        if (mc.crosshairTarget instanceof EntityHitResult) cand = ((EntityHitResult) mc.crosshairTarget).getEntity();
        if (cand == null) cand = AimAssist.target();
        if (cand instanceof LivingEntity && cand != p && cand.isAlive()) {
            if (cand != tracked) {
                tracked = (LivingEntity) cand;
                lastHp = tracked.getHealth();
                deathHandled = false;
            }
            trackedMs = now;
        }
        if (tracked == null) return;

        // звук удара: у цели упало здоровье, пока мы били
        float hp = tracked.getHealth();
        if (c.hitSound && hp < lastHp - 0.01f && now - lastAttackMs < 600) playHit(p, c);
        lastHp = hp;

        // эффект убийства
        if (!deathHandled && (tracked.isDead() || tracked.removed)) {
            deathHandled = true;
            if (c.killEffect && now - trackedMs < 6000) spawnKill(mc, tracked, c.killEffectType);
        }
        if (now - trackedMs > 8000) tracked = null;
    }

    private static void playHit(ClientPlayerEntity p, Config c) {
        SoundEvent s;
        switch (c.hitSoundType) {
            case 1: s = SoundEvents.ENTITY_PLAYER_LEVELUP; break;
            case 2: s = SoundEvents.ENTITY_ARROW_HIT_PLAYER; break;
            case 3: s = SoundEvents.BLOCK_ANVIL_LAND; break;
            case 4: s = SoundEvents.ENTITY_PLAYER_ATTACK_CRIT; break;
            case 5: s = SoundEvents.BLOCK_NOTE_BLOCK_PLING; break;
            default: s = SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP; break;
        }
        p.playSound(s, (float) c.hitVolume, 1.0f);
    }

    private static void spawnKill(MinecraftClient mc, Entity e, int type) {
        Box b = e.getBoundingBox();
        double sx = b.maxX - b.minX, sy = b.maxY - b.minY, sz = b.maxZ - b.minZ;
        int count = type == 0 ? 90 : (type == 1 ? 6 : (type == 4 ? 14 : 40));
        for (int i = 0; i < count; i++) {
            double x = b.minX + RND.nextDouble() * sx;
            double y = b.minY + RND.nextDouble() * sy;
            double z = b.minZ + RND.nextDouble() * sz;
            double vx = (RND.nextDouble() - 0.5) * 0.25;
            double vy = RND.nextDouble() * 0.2;
            double vz = (RND.nextDouble() - 0.5) * 0.25;
            ParticleEffect fx;
            switch (type) {
                case 1: fx = ParticleTypes.EXPLOSION; break;
                case 2: fx = ParticleTypes.FLAME; break;
                case 3: fx = ParticleTypes.END_ROD; break;
                case 4: fx = ParticleTypes.HEART; break;
                default: // распад на частицы цвета «пепла»/огня
                    float k = RND.nextFloat();
                    fx = new DustParticleEffect(0.9f * k + 0.1f, 0.2f * k, 0.1f, 1.3f);
                    break;
            }
            mc.world.addParticle(fx, x, y, z, vx, vy, vz);
        }
    }
}
