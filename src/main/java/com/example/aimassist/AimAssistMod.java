package com.example.aimassist;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.LiteralText;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;
import java.util.function.Supplier;

public class AimAssistMod implements ClientModInitializer {
    public static KeyBinding toggleKey, menuKey, triggerKey, auraKey, zoomKey, fireworkKey, bambooKey, danceKey;

    @Override
    public void onInitializeClient() {
        Config.load();
        toggleKey = reg("key.aimassist.toggle", GLFW.GLFW_KEY_R);
        triggerKey = reg("key.aimassist.trigger", GLFW.GLFW_KEY_G);
        auraKey = reg("key.aimassist.aura", GLFW.GLFW_KEY_K);
        zoomKey = reg("key.aimassist.zoom", GLFW.GLFW_KEY_Z);
        fireworkKey = reg("key.aimassist.firework", GLFW.GLFW_KEY_V);
        bambooKey = reg("key.aimassist.bamboo", GLFW.GLFW_KEY_B);
        danceKey = reg("key.aimassist.dance", GLFW.GLFW_KEY_X);
        menuKey = reg("key.aimassist.menu", GLFW.GLFW_KEY_RIGHT_SHIFT);
        Zoom.key = zoomKey;

        // Всё, что работает по тикам. Каждый модуль запускается отдельно (Modules.run): ошибка в одном не ломает остальные.
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            Modules.run("Keys", () -> handleKeys(mc));
            Silent.tickStart();
            Sneak.begin();
            Modules.run("SafeWalk", () -> SafeWalk.tick(mc));
            Modules.run("AutoBridge", () -> AutoBridge.tick(mc));
            Modules.run("AimAssist", () -> AimAssist.tick(mc));
            Modules.run("Aura", () -> Aura.tick(mc));
            Modules.run("ElytraTarget", () -> ElytraTarget.tick(mc));
            Modules.run("AutoBamboo", () -> AutoBamboo.tick(mc));
            Modules.run("TriggerBot", () -> TriggerBot.tick(mc));
            Modules.run("AutoApple", () -> AutoApple.tick(mc));
            Modules.run("AutoOre", () -> AutoOre.tick(mc));
            Modules.run("AutoClicker", () -> AutoClicker.tick(mc));
            Sneak.apply(mc);
            Jump.apply(mc);
            Silent.tickEnd();
            Modules.run("PlayerMods", () -> PlayerMods.tick(mc));
            Modules.run("AutoArmor", () -> AutoArmor.tick(mc));
            Modules.run("AutoTotem", () -> AutoTotem.tick(mc));
            Modules.run("XRay", () -> XRay.tick(mc));
            Modules.run("Trail", () -> Trail.tick(mc));
            Modules.run("FpsBoost", () -> FpsBoost.tick(mc));
            Modules.run("Feedback", () -> Feedback.tick(mc));
            Modules.run("Dance", () -> Dance.tick(mc));
            Modules.run("ESP-targets", () -> Esp.tick(mc));
        });

        // Покадровые вещи: камера кадра для оверлея, плавная наводка, zoom, HUD
        WorldRenderEvents.LAST.register(ctx -> Modules.run("ESP-capture", () -> Esp.capture(ctx)));
        HudRenderCallback.EVENT.register((ms, td) -> Modules.run("Zoom", () -> Zoom.frame(MinecraftClient.getInstance())));
        HudRenderCallback.EVENT.register((ms, td) -> Modules.run("ESP", () -> { if (Config.I.overlay) Esp.hud(ms, td); }));
        HudRenderCallback.EVENT.register((ms, td) -> Modules.run("AimFrame", () -> AimAssist.frame(MinecraftClient.getInstance(), td)));
        HudRenderCallback.EVENT.register((ms, td) -> Modules.run("HUD", () -> { if (Config.I.overlay) Hud.hud(ms, td); }));
        HudRenderCallback.EVENT.register((ms, td) -> Modules.run("Debug", () -> Debug.hud(ms, td)));

        // При выходе возвращаем настройки графики (если был FPS Boost)
        ClientLifecycleEvents.CLIENT_STOPPING.register(c -> FpsBoost.restore(c, false));

        // Кнопки в меню паузы (Esc) — для телефона
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (!(screen instanceof GameMenuScreen)) return;
            Screens.getButtons(screen).add(new ButtonWidget(6, 6, 120, 20,
                    new LiteralText("Sder alpha"), b -> client.openScreen(new SderMenu(screen))));
            pauseToggle(screen, 30, "Aim Assist", () -> Config.I.enabled, v -> Config.I.enabled = v);
            pauseToggle(screen, 54, "Trigger", () -> Config.I.triggerEnabled, v -> Config.I.triggerEnabled = v);
            pauseToggle(screen, 78, "Attack Aura", () -> Config.I.auraEnabled, v -> Config.I.auraEnabled = v);
            pauseToggle(screen, 102, "Auto Bridge", () -> Config.I.bridgeEnabled, v -> Config.I.bridgeEnabled = v);
            pauseToggle(screen, 126, "Auto Clicker", () -> Config.I.clickerEnabled, v -> Config.I.clickerEnabled = v);
            pauseToggle(screen, 150, "Auto Ore", () -> Config.I.oreEnabled, v -> Config.I.oreEnabled = v);
        });
    }

    private static KeyBinding reg(String name, int key) {
        return KeyBindingHelper.registerKeyBinding(
                new KeyBinding(name, InputUtil.Type.KEYSYM, key, "category.aimassist"));
    }

    private static void pauseToggle(Screen screen, int y, String name,
                                    Supplier<Boolean> get, Consumer<Boolean> set) {
        Screens.getButtons(screen).add(new ButtonWidget(6, y, 120, 20, label(name, get.get()), b -> {
            set.accept(!get.get());
            Config.save();
            b.setMessage(label(name, get.get()));
        }));
    }

    private static LiteralText label(String n, boolean v) {
        return new LiteralText(n + ": " + (v ? "ON" : "OFF"));
    }

    private void flip(MinecraftClient mc, String name, Supplier<Boolean> get, Consumer<Boolean> set) {
        set.accept(!get.get());
        Config.save();
        if (mc.player != null) mc.player.sendMessage(label(name, get.get()), true);
    }

    private void handleKeys(MinecraftClient mc) {
        while (toggleKey.wasPressed()) flip(mc, "Aim Assist", () -> Config.I.enabled, v -> Config.I.enabled = v);
        while (triggerKey.wasPressed()) flip(mc, "Trigger Bot", () -> Config.I.triggerEnabled, v -> Config.I.triggerEnabled = v);
        while (auraKey.wasPressed()) flip(mc, "Attack Aura", () -> Config.I.auraEnabled, v -> Config.I.auraEnabled = v);
        while (fireworkKey.wasPressed()) ElytraTarget.fireworkRequested = true;
        while (bambooKey.wasPressed()) AutoBamboo.start(mc);
        while (danceKey.wasPressed()) {
            if (Config.I.danceEnabled) Dance.toggle();
            else if (mc.player != null) mc.player.sendMessage(new LiteralText("Dance выключен (включи в Visual)"), true);
        }
        while (menuKey.wasPressed()) mc.openScreen(new SderMenu(null));
    }
}
