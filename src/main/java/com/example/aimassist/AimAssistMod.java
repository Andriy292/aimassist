package com.example.aimassist;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.options.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.LiteralText;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

public class AimAssistMod implements ClientModInitializer {
    private static KeyBinding toggleKey, menuKey;

    @Override
    public void onInitializeClient() {
        Config.load();
        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.aimassist.toggle", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, "category.aimassist"));
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.aimassist.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "category.aimassist"));
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);

        // Кнопки в меню паузы (Esc) — для телефона, где нет клавиатуры
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (!(screen instanceof GameMenuScreen)) return;
            ButtonWidget toggle = new ButtonWidget(6, 6, 110, 20, stateText(), b -> {
                Config.I.enabled = !Config.I.enabled;
                Config.save();
                b.setMessage(stateText());
            });
            Screens.getButtons(screen).add(toggle);
            Screens.getButtons(screen).add(new ButtonWidget(6, 30, 110, 20,
                    new LiteralText("Aim Settings"), b -> client.openScreen(new SettingsScreen(screen))));
        });
    }

    private static LiteralText stateText() {
        return new LiteralText("Aim Assist: " + (Config.I.enabled ? "ON" : "OFF"));
    }

    private void tick(MinecraftClient mc) {
        while (toggleKey.wasPressed()) {
            Config.I.enabled = !Config.I.enabled;
            Config.save();
            if (mc.player != null)
                mc.player.sendMessage(new LiteralText("AimAssist: " + (Config.I.enabled ? "ON" : "OFF")), true);
        }
        while (menuKey.wasPressed()) mc.openScreen(new SettingsScreen(null));

        Config c = Config.I;
        if (!c.enabled || mc.player == null || mc.world == null || mc.currentScreen != null) return;
        if (c.onlyWhileAttacking && !mc.options.keyAttack.isPressed()) return;

        PlayerEntity me = mc.player;
        Vec3d eye = me.getCameraPosVec(1f);
        Entity best = null;
        double bestAngle = c.fov / 2.0;
        float bestYaw = 0, bestPitch = 0;

        for (Entity e : mc.world.getEntities()) {
            if (e == me || !(e instanceof LivingEntity) || !e.isAlive()) continue;
            boolean isPlayer = e instanceof PlayerEntity;
            if (isPlayer ? !c.players : !c.mobs) continue;
            if (me.distanceTo(e) > c.range) continue;
            if (c.visibleOnly && !me.canSee(e)) continue;

            Vec3d t = new Vec3d(e.getX(), e.getY() + e.getHeight() * 0.85, e.getZ());
            double dx = t.x - eye.x, dy = t.y - eye.y, dz = t.z - eye.z;
            float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
            float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
            float dyaw = MathHelper.wrapDegrees(yaw - me.yaw);
            float dpitch = pitch - me.pitch;
            double angle = Math.sqrt(dyaw * dyaw + dpitch * dpitch);
            if (angle < bestAngle) {
                bestAngle = angle; best = e; bestYaw = yaw; bestPitch = pitch;
            }
        }
        if (best == null) return;

        float dyaw = MathHelper.wrapDegrees(bestYaw - me.yaw);
        float dpitch = bestPitch - me.pitch;
        float k = (float) c.speed;
        me.yaw += dyaw * k;
        me.pitch = MathHelper.clamp(me.pitch + dpitch * k, -90f, 90f);
    }
}
