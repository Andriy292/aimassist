package com.example.sder;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.entity.LivingEntity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/** Свои звуки: удар и убийство/смерть. */
public class Sounds {
    private static LivingEntity victim;
    private static long hitAt = 0;
    private static boolean dead = false;

    private static void play(String name) {
        MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.ui(
                SoundEvent.of(Identifier.of("sderalpha", name)), 1f, 1f));
    }

    /** Цель без прямого удара (кристалл): следим, не умрёт ли она. */
    public static void watch(LivingEntity e) {
        victim = e;
        hitAt = System.currentTimeMillis();
    }

    public static void hit(LivingEntity e) {
        victim = e;
        hitAt = System.currentTimeMillis();
        if (Mod.HITSOUND.on && Mod.HITSOUND.opt(0) == 0) play("hit");
    }

    /** Каждый тик: умер тот, кого били, или умер сам игрок. */
    public static void tick(MinecraftClient mc) {
        boolean iDied = mc.player.getHealth() <= 0;
        if (iDied && !dead && Mod.KILLSOUND.on) play("kill");
        dead = iDied;
        if (victim != null && System.currentTimeMillis() - hitAt < 5000
                && (victim.isDead() || victim.getHealth() <= 0 || victim.deathTime > 0)) {
            if (Mod.KILLSOUND.on && !iDied) play("kill");
            victim = null;
        }
    }
}
