package com.example.aimassist;

import com.example.aimassist.mixin.GameRendererAccessor;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.Window;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Matrix4f;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;

/**
 * ESP рисуется на экране (HUD), а не в 3D-сцене: берём позицию, углы и FOV камеры
 * этого же кадра и сами проецируем точки. Поэтому боксы не "плавают" при повороте.
 * Режимы: 3D (каркас бокса) и 2D (прямоугольник).
 */
public class Esp {
    private static final double NEAR = 0.05;

    private static boolean have;
    private static double camX, camY, camZ, fov;
    private static double fx, fy, fz, rx, ry, rz, ux, uy, uz;
    private static double tanHalf, aspect, sw, sh;

    /** Вызывается в конце отрисовки мира: запоминаем камеру этого кадра. */
    public static void capture(WorldRenderContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Camera cam = ctx.camera();
        Vec3d p = cam.getPos();
        camX = p.x; camY = p.y; camZ = p.z;

        double yaw = Math.toRadians(cam.getYaw()), pitch = Math.toRadians(cam.getPitch());
        double sinY = Math.sin(yaw), cosY = Math.cos(yaw), sinP = Math.sin(pitch), cosP = Math.cos(pitch);
        fx = -sinY * cosP; fy = -sinP; fz = cosY * cosP;   // вперёд
        rx = -cosY;        ry = 0;     rz = -sinY;         // вправо
        ux = -sinY * sinP; uy = cosP;  uz = cosY * sinP;   // вверх

        fov = ((GameRendererAccessor) mc.gameRenderer).invokeGetFov(cam, ctx.tickDelta(), true);
        have = true;
    }

    private static double depth(double x, double y, double z) {
        return (x - camX) * fx + (y - camY) * fy + (z - camZ) * fz;
    }

    /** Мировая точка -> экран. null, если точка за камерой. */
    private static double[] project(double x, double y, double z) {
        double dx = x - camX, dy = y - camY, dz = z - camZ;
        double zc = dx * fx + dy * fy + dz * fz;
        if (zc < NEAR) return null;
        double xc = dx * rx + dy * ry + dz * rz;
        double yc = dx * ux + dy * uy + dz * uz;
        double nx = xc / (zc * tanHalf * aspect);
        double ny = yc / (zc * tanHalf);
        return new double[]{(nx + 1.0) / 2.0 * sw, (1.0 - ny) / 2.0 * sh};
    }

    public static void hud(MatrixStack ms, float tickDelta) {
        Config c = Config.I;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!have) return;
        have = false;
        if (!c.espEnabled || mc.world == null || mc.player == null || mc.options.hudHidden) return;

        Window w = mc.getWindow();
        sw = w.getScaledWidth();
        sh = w.getScaledHeight();
        aspect = sw / sh;
        tanHalf = Math.tan(Math.toRadians(fov) / 2.0);
        float td = tickDelta;

        Matrix4f m = ms.peek().getModel();
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder bb = tess.getBuffer();

        RenderSystem.disableTexture();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.lineWidth(2.0f);
        bb.begin(GL11.GL_LINES, VertexFormats.POSITION_COLOR);

        for (Entity e : mc.world.getEntities()) {
            if (e == mc.player || !(e instanceof LivingEntity) || !e.isAlive()) continue;
            boolean pl = e instanceof PlayerEntity;
            if (pl ? !c.espPlayers : !c.espMobs) continue;
            if (mc.player.squaredDistanceTo(e) > 128.0 * 128.0) continue;

            double dx = MathHelper.lerp(td, e.lastRenderX, e.getX()) - e.getX();
            double dy = MathHelper.lerp(td, e.lastRenderY, e.getY()) - e.getY();
            double dz = MathHelper.lerp(td, e.lastRenderZ, e.getZ()) - e.getZ();
            Box b = e.getBoundingBox().offset(dx, dy, dz);

            float r = pl ? 1.0f : 0.2f, g = pl ? 0.25f : 1.0f, bl = 0.25f;
            if (c.espMode == 0) box3d(bb, m, b, r, g, bl); else box2d(bb, m, b, r, g, bl);
        }

        tess.draw();
        RenderSystem.lineWidth(1.0f);
        RenderSystem.enableTexture();
    }

    private static double[][] corners(Box b) {
        double[][] c = new double[8][];
        for (int i = 0; i < 8; i++) {
            c[i] = new double[]{
                    (i & 1) == 0 ? b.minX : b.maxX,
                    (i & 2) == 0 ? b.minY : b.maxY,
                    (i & 4) == 0 ? b.minZ : b.maxZ};
        }
        return c;
    }

    // рёбра куба по индексам углов
    private static final int[][] EDGES = {
            {0, 1}, {2, 3}, {4, 5}, {6, 7},
            {0, 2}, {1, 3}, {4, 6}, {5, 7},
            {0, 4}, {1, 5}, {2, 6}, {3, 7}};

    private static void box3d(BufferBuilder bb, Matrix4f m, Box b, float r, float g, float bl) {
        double[][] c = corners(b);
        for (int[] e : EDGES) {
            double[] a = c[e[0]], d = c[e[1]];
            double za = depth(a[0], a[1], a[2]), zb = depth(d[0], d[1], d[2]);
            if (za < NEAR && zb < NEAR) continue;
            // обрезаем ребро по ближней плоскости, чтобы оно не пропадало целиком
            if (za < NEAR) { double t = (NEAR - za) / (zb - za); a = lerp3(a, d, t); }
            else if (zb < NEAR) { double t = (NEAR - zb) / (za - zb); d = lerp3(d, a, t); }
            double[] pa = project(a[0], a[1], a[2]), pb = project(d[0], d[1], d[2]);
            if (pa == null || pb == null) continue;
            line(bb, m, pa[0], pa[1], pb[0], pb[1], r, g, bl);
        }
    }

    private static void box2d(BufferBuilder bb, Matrix4f m, Box b, float r, float g, float bl) {
        double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
        for (double[] p : corners(b)) {
            double[] s = project(p[0], p[1], p[2]);
            if (s == null) return; // слишком близко/за камерой — не рисуем
            minX = Math.min(minX, s[0]); maxX = Math.max(maxX, s[0]);
            minY = Math.min(minY, s[1]); maxY = Math.max(maxY, s[1]);
        }
        line(bb, m, minX, minY, maxX, minY, r, g, bl);
        line(bb, m, maxX, minY, maxX, maxY, r, g, bl);
        line(bb, m, maxX, maxY, minX, maxY, r, g, bl);
        line(bb, m, minX, maxY, minX, minY, r, g, bl);
    }

    private static double[] lerp3(double[] a, double[] b, double t) {
        return new double[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t};
    }

    private static void line(BufferBuilder bb, Matrix4f m, double x1, double y1, double x2, double y2,
                             float r, float g, float b) {
        bb.vertex(m, (float) x1, (float) y1, 0.0f).color(r, g, b, 1.0f).next();
        bb.vertex(m, (float) x2, (float) y2, 0.0f).color(r, g, b, 1.0f).next();
    }
}
