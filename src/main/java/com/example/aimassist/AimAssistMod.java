package com.example.aimassist;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.LiteralText;
import org.lwjgl.glfw.GLFW;

public class AimAssistMod implements ClientModInitializer {
    private static KeyBinding toggleKey, menuKey, triggerKey;

    @Override
    public void onInitializeClient() {
        Config.load();
        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.aimassist.toggle", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, "category.aimassist"));
        triggerKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.aimassist.trigger", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, "category.aimassist"));
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.aimassist.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "category.aimassist"));

        // Бинды + Trigger Bot (в начале тика, чтобы нажатие атаки обработалось в этом же тике)
        ClientTickEvents.START_CLIENT_TICK.register(mc -> {
            handleKeys(mc);
            TriggerBot.tick(mc);
        });

        // Aim Assist — каждый кадр (плавно), ESP — после отрисовки мира
        WorldRenderEvents.START.register(ctx -> AimAssist.frame(MinecraftClient.getInstance(), ctx.tickDelta()));
        WorldRenderEvents.LAST.register(Esp::render);

        // Кнопки в меню паузы (Esc) — для телефона, где нет клавиатуры
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (!(screen instanceof GameMenuScreen)) return;
            Screens.getButtons(screen).add(new ButtonWidget(6, 6, 120, 20, aimText(), b -> {
                Config.I.enabled = !Config.I.enabled;
                Config.save();
                b.setMessage(aimText());
            }));
            Screens.getButtons(screen).add(new ButtonWidget(6, 30, 120, 20, trigText(), b -> {
                Config.I.triggerEnabled = !Config.I.triggerEnabled;
                Config.save();
                b.setMessage(trigText());
            }));
            Screens.getButtons(screen).add(new ButtonWidget(6, 54, 120, 20,
                    new LiteralText("Settings"), b -> client.openScreen(new SettingsScreen(screen))));
        });
    }

    private static LiteralText aimText() {
        return new LiteralText("Aim Assist: " + (Config.I.enabled ? "ON" : "OFF"));
    }

    private static LiteralText trigText() {
        return new LiteralText("Trigger: " + (Config.I.triggerEnabled ? "ON" : "OFF"));
    }

    private void handleKeys(MinecraftClient mc) {
        while (toggleKey.wasPressed()) {
            Config.I.enabled = !Config.I.enabled;
            Config.save();
            if (mc.player != null)
                mc.player.sendMessage(new LiteralText("Aim Assist: " + (Config.I.enabled ? "ON" : "OFF")), true);
        }
        while (triggerKey.wasPressed()) {
            Config.I.triggerEnabled = !Config.I.triggerEnabled;
            Config.save();
            if (mc.player != null)
                mc.player.sendMessage(new LiteralText("Trigger Bot: " + (Config.I.triggerEnabled ? "ON" : "OFF")), true);
        }
        while (menuKey.wasPressed()) mc.openScreen(new SettingsScreen(null));
    }
}
