package com.example.sder;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class Sder implements ClientModInitializer {
    private static KeyBinding.Category category;

    private static KeyBinding key(String name, int code) {
        return KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.sderalpha." + name, InputUtil.Type.KEYSYM, code, category));
    }

    @Override
    public void onInitializeClient() {
        category = KeyBinding.Category.create(Identifier.of("sderalpha", "main"));
        KeyBinding menu = key("menu", GLFW.GLFW_KEY_RIGHT_SHIFT);
        KeyBinding aim = key("aim", GLFW.GLFW_KEY_R);
        KeyBinding trigger = key("trigger", GLFW.GLFW_KEY_G);
        KeyBinding aura = key("aura", GLFW.GLFW_KEY_K);

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (menu.wasPressed()) mc.setScreen(new Menu());
            while (aim.wasPressed()) Mod.AIM.flip();
            while (trigger.wasPressed()) Mod.TRIGGER.flip();
            while (aura.wasPressed()) Mod.AURA.flip();
            if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
            Features.tick(mc);
        });

        HudElementRegistry.addLast(Identifier.of("sderalpha", "hud"), (ctx, counter) -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.player == null) return;
            if (Mod.WATERMARK.on) {
                String s = "Sder alpha | " + mc.getCurrentFps() + " fps | "
                        + mc.player.getBlockX() + " " + mc.player.getBlockY() + " " + mc.player.getBlockZ();
                int w = mc.textRenderer.getWidth(s);
                int x = (ctx.getScaledWindowWidth() - w) / 2;
                ctx.fill(x - 5, 3, x + w + 5, 17, 0xD00E0B12);
                ctx.drawTextWithShadow(mc.textRenderer, s, x, 6, 0xFFF06ACD);
            }
            if (Mod.KEYBINDS.on) {
                int y = 40;
                for (Mod m : Mod.values()) {
                    if (!m.on || m == Mod.KEYBINDS || m == Mod.WATERMARK) continue;
                    ctx.drawTextWithShadow(mc.textRenderer, m.title, 4, y, 0xFFF06ACD);
                    y += 10;
                }
            }
        });
    }
}
