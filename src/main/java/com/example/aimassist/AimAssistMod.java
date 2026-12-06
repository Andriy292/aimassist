package com.example.aimassist;

import net.fabricmc.api.ClientModInitializer;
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
    private static KeyBinding toggleKey, menuKey, triggerKey, auraKey;

    @Override
    public void onInitializeClient() {
        Config.load();
        toggleKey = reg("key.aimassist.toggle", GLFW.GLFW_KEY_R);
        triggerKey = reg("key.aimassist.trigger", GLFW.GLFW_KEY_G);
        auraKey = reg("key.aimassist.aura", GLFW.GLFW_KEY_K);
        menuKey = reg("key.aimassist.menu", GLFW.GLFW_KEY_RIGHT_SHIFT);

        // Всё, что работает по тикам — в конце тика (как в первой, рабочей версии)
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            handleKeys(mc);
            AimAssist.tick(mc);
            TriggerBot.tick(mc);
            AutoOre.tick(mc);
        });

        // ESP: камера кадра запоминается после мира, рисуется на HUD; рядом экран отладки
        WorldRenderEvents.LAST.register(Esp::capture);
        HudRenderCallback.EVENT.register(Esp::hud);
        HudRenderCallback.EVENT.register((ms, td) -> AimAssist.frame(MinecraftClient.getInstance(), td));
        HudRenderCallback.EVENT.register(Debug::hud);

        // Кнопки в меню паузы (Esc) — для телефона
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (!(screen instanceof GameMenuScreen)) return;
            pauseToggle(screen, 6, "Aim Assist", () -> Config.I.enabled, v -> Config.I.enabled = v);
            pauseToggle(screen, 30, "Trigger", () -> Config.I.triggerEnabled, v -> Config.I.triggerEnabled = v);
            pauseToggle(screen, 54, "Aura", () -> Config.I.auraEnabled, v -> Config.I.auraEnabled = v);
            pauseToggle(screen, 78, "Auto Ore", () -> Config.I.oreEnabled, v -> Config.I.oreEnabled = v);
            Screens.getButtons(screen).add(new ButtonWidget(6, 102, 120, 20,
                    new LiteralText("Settings"), b -> client.openScreen(new SettingsScreen(screen))));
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
        while (auraKey.wasPressed()) flip(mc, "Aura", () -> Config.I.auraEnabled, v -> Config.I.auraEnabled = v);
        while (menuKey.wasPressed()) mc.openScreen(new SettingsScreen(null));
    }
}
