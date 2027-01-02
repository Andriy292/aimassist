package com.example.sder;

import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.util.ActionResult;
import net.minecraft.client.gui.screen.TitleScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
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
        Mod.load();
        Rotation.restore();
        category = KeyBinding.Category.create(Identifier.of("sderalpha", "main"));
        KeyBinding menu = key("menu", GLFW.GLFW_KEY_RIGHT_SHIFT);
        KeyBinding aim = key("aim", GLFW.GLFW_KEY_R);
        KeyBinding trigger = key("trigger", GLFW.GLFW_KEY_G);
        KeyBinding aura = key("aura", GLFW.GLFW_KEY_K);
        KeyBinding zoom = key("zoom", GLFW.GLFW_KEY_Z);
        KeyBinding dance = key("dance", GLFW.GLFW_KEY_X);
        Extras.init();
        // любой удар игрока (рукой или модулем): звук, Target HUD, частицы
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient()) Visuals.onHit(entity);
            return ActionResult.PASS;
        });
        KeyBinding crystal = key("crystal", GLFW.GLFW_KEY_UNKNOWN);   // назначается в управлении

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.currentScreen instanceof TitleScreen) mc.setScreen(new TitleMenu());
            while (menu.wasPressed()) mc.setScreen(new Menu());
            while (aim.wasPressed()) Mod.AIM.flip();
            while (trigger.wasPressed()) Mod.TRIGGER.flip();
            while (aura.wasPressed()) Mod.AURA.flip();
            while (dance.wasPressed()) Mod.DANCE.flip();
            Extras.zoomKey = zoom.isPressed();
            Extras.tick(mc);
            while (crystal.wasPressed()) Mod.CRYSTAL.flip();
            if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
            Sounds.tick(mc);
            Features.tick(mc);
            Scripts.tick(mc);
        });

        HudElementRegistry.addLast(Identifier.of("sderalpha", "hud"),
                (ctx, counter) -> Visuals.render(ctx, counter.getTickProgress(false)));
    }
}
