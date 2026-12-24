package com.example.aimassist;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;

/** Auto Armor: надевает лучшую броню из инвентаря (элитры на груди не снимает). */
public class AutoArmor {
    private static int cooldown = 0;
    private static final EquipmentSlot[] TYPES = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final int[] ARMOR_SLOTS = {5, 6, 7, 8};

    private static EquipmentSlot armorSlot(ItemStack s) {
        if (s == null || s.isEmpty()) return null;
        EquippableComponent eq = s.get(DataComponentTypes.EQUIPPABLE);
        if (eq == null) return null;
        return eq.slot();
    }

    private static double attrSum(ItemStack s, RegistryEntry<?> attr) {
        AttributeModifiersComponent mods = s.get(DataComponentTypes.ATTRIBUTE_MODIFIERS);
        if (mods == null) return 0;
        double sum = 0;
        for (AttributeModifiersComponent.Entry e : mods.modifiers()) {
            if (e.attribute().equals(attr)) sum += e.modifier().value();
        }
        return sum;
    }

    private static int protLevel(ItemStack s) {
        ItemEnchantmentsComponent ench = s.get(DataComponentTypes.ENCHANTMENTS);
        if (ench == null) return 0;
        for (RegistryEntry<Enchantment> e : ench.getEnchantments()) {
            if (e.matchesKey(Enchantments.PROTECTION)) return ench.getLevel(e);
        }
        return 0;
    }

    private static double score(ItemStack s) {
        if (armorSlot(s) == null) return -1;
        double armor = attrSum(s, EntityAttributes.ARMOR);
        double tough = attrSum(s, EntityAttributes.ARMOR_TOUGHNESS);
        if (armor <= 0 && tough <= 0 && !s.contains(DataComponentTypes.ENCHANTMENTS)) return -1;
        double dur = s.getMaxDamage() <= 0 ? 1.0 : (s.getMaxDamage() - s.getDamage()) / (double) s.getMaxDamage();
        return armor + tough * 0.5 + protLevel(s) * 0.5 + dur * 0.3;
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
            if (worn.contains(DataComponentTypes.GLIDER)) continue;
            double best = worn.isEmpty() ? -0.5 : score(worn);
            int bestSlot = -1;
            for (int i = 9; i <= 44; i++) {
                ItemStack s = h.getSlot(i).getStack();
                if (s.contains(DataComponentTypes.GLIDER)) continue;
                if (armorSlot(s) != TYPES[t]) continue;
                double sc = score(s);
                if (sc > best + 0.01) { best = sc; bestSlot = i; }
            }
            if (bestSlot < 0) continue;
            if (!worn.isEmpty()) click(mc, p, ARMOR_SLOTS[t]);
            else click(mc, p, bestSlot);
            cooldown = 6;
            return;
        }
    }
}
