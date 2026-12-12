package com.example.aimassist;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.ElytraItem;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;

/** Auto Armor: надевает лучшую броню из инвентаря (элитры на груди не снимает). */
public class AutoArmor {
    private static int cooldown = 0;
    private static final EquipmentSlot[] TYPES = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final int[] ARMOR_SLOTS = {5, 6, 7, 8};

    private static double score(ItemStack s) {
        if (s == null || s.isEmpty() || !(s.getItem() instanceof ArmorItem)) return -1;
        ArmorItem a = (ArmorItem) s.getItem();
        double dur = s.getMaxDamage() <= 0 ? 1.0 : (s.getMaxDamage() - s.getDamage()) / (double) s.getMaxDamage();
        return a.getProtection() + a.getMaterial().getToughness() * 0.5
                + EnchantmentHelper.getLevel(Enchantments.PROTECTION, s) * 0.5 + dur * 0.3;
    }

    private static void click(MinecraftClient mc, ClientPlayerEntity p, int slotId) {
        mc.interactionManager.clickSlot(p.playerScreenHandler.syncId, slotId, 0, SlotActionType.QUICK_MOVE, p);
    }

    public static void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (!Config.I.autoArmor || p == null || mc.world == null || mc.currentScreen != null) return;
        if (--cooldown > 0) return;

        ScreenHandler h = p.playerScreenHandler;
        for (int t = 0; t < 4; t++) {
            ItemStack worn = h.getSlot(ARMOR_SLOTS[t]).getStack();
            if (worn.getItem() instanceof ElytraItem) continue;
            double best = worn.isEmpty() ? -0.5 : score(worn);
            int bestSlot = -1;
            for (int i = 9; i <= 44; i++) {
                ItemStack s = h.getSlot(i).getStack();
                if (!(s.getItem() instanceof ArmorItem)) continue;
                if (((ArmorItem) s.getItem()).getSlotType() != TYPES[t]) continue;
                double sc = score(s);
                if (sc > best + 0.01) { best = sc; bestSlot = i; }
            }
            if (bestSlot < 0) continue;
            if (!worn.isEmpty()) {
                click(mc, p, ARMOR_SLOTS[t]);   // сначала снимаем худшую броню в инвентарь
            } else {
                click(mc, p, bestSlot);         // потом быстро надеваем лучшую
            }
            cooldown = 6;
            return;
        }
    }
}
