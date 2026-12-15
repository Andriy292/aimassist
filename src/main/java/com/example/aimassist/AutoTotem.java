package com.example.aimassist;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;

/** Auto Totem: если в левой руке нет тотема (и HP не выше порога) — берёт тотем из инвентаря в левую руку. */
public class AutoTotem {
    private static int cooldown = 0;

    public static void tick(MinecraftClient mc) {
        Config c = Config.I;
        ClientPlayerEntity p = mc.player;
        if (!c.totemEnabled || p == null || mc.world == null || mc.currentScreen != null) return;
        if (--cooldown > 0) return;
        if (p.getOffHandStack().getItem() == Items.TOTEM_OF_UNDYING) return;
        if (p.getHealth() > c.totemHealth) return;

        ScreenHandler h = p.playerScreenHandler;
        for (int i = 9; i <= 44; i++) { // основной инвентарь и хотбар
            if (h.getSlot(i).getStack().getItem() == Items.TOTEM_OF_UNDYING) {
                // кнопка 40 = "поменять местами с левой рукой"
                mc.interactionManager.clickSlot(h.syncId, i, 40, SlotActionType.SWAP, p);
                cooldown = 4;
                return;
            }
        }
    }
}
