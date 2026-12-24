package com.example.aimassist;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SplashPotionItem;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;

import java.util.ArrayList;
import java.util.List;

/**
 * Auto Bamboo: по клавише (или кнопке в меню) бросает ВСЕ взрывные зелья из хотбара тебе под ноги за ~2 секунды.
 * Смотрит вниз "телом" (silent) — камера на экране остаётся твоей. После броска возвращает прежний слот.
 */
public class AutoBamboo {
    private static boolean running = false;
    private static final List<Integer> queue = new ArrayList<>();
    private static int stage = 0, wait = 0, spacing = 5, prevSlot = -1;

    public static boolean running() { return running; }

    public static void start(MinecraftClient mc) {
        Config c = Config.I;
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.world == null || running) return;
        if (!c.bambooEnabled) {
            p.sendMessage(Text.literal("Auto Bamboo выключен (включи в Misc)"), true);
            return;
        }
        queue.clear();
        for (int i = 0; i < 9; i++) {
            ItemStack s = p.getInventory().getStack(i);
            if (!s.isEmpty() && s.getItem() instanceof SplashPotionItem) queue.add(i);
        }
        if (queue.isEmpty()) {
            p.sendMessage(Text.literal("Auto Bamboo: нет взрывных зелий в хотбаре"), true);
            return;
        }
        prevSlot = p.getInventory().getSelectedSlot();
        int total = (int) (c.bambooSeconds * 20);
        spacing = Math.max(5, total / queue.size());
        running = true;
        stage = 0;
        wait = 2;
        p.sendMessage(Text.literal("Auto Bamboo: бросаю зелья (" + queue.size() + ")"), true);
    }

    public static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (!running) return;
        if (p == null || mc.world == null || !Config.I.bambooEnabled) { finish(p); return; }

        Silent.aim(p, p.getYaw(), 90.0f, 90.0f, false);
        if (wait > 0) { wait--; return; }

        if (stage == 0) {
            if (queue.isEmpty()) { finish(p); return; }
            p.getInventory().setSelectedSlot(queue.remove(0));
            stage = 1;
            wait = 1;
        } else {
            mc.interactionManager.interactItem(p, Hand.MAIN_HAND);
            p.swingHand(Hand.MAIN_HAND);
            stage = 0;
            wait = Math.max(0, spacing - 2);
        }
    }

    private static void finish(ClientPlayerEntity p) {
        running = false;
        queue.clear();
        if (p != null && prevSlot >= 0) p.getInventory().setSelectedSlot(prevSlot);
        prevSlot = -1;
    }
}
