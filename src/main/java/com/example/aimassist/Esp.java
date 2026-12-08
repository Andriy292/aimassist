package com.example.aimassist;

import com.example.aimassist.mixin.GameRendererAccessor;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawableHelper;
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

import java.util.ArrayList;
import java.util.List;

/**
 * Все визуалы рисуются на экране: берём камеру и FOV этого же кадра и сами проецируем точки.
 * ESP (3D/2D) + HP слева от бокса + ник, китайская шляпа, след (trail), X-Ray обводка руд.
 */
public class Esp {
    private static final double NEAR = 0.05;

    private static boolean have, thirdPerson;
    private static double camX, camY, camZ, fov;
    private static double fx, fy, fz, rx, ry, rz, ux, uy, uz;
    private static double tanHalf, aspect, sw, sh;
    private static BufferBuilder bb;
    private static Matrix4f mat;

    private static class Label {
        double minX, minY, maxX, maxY;
        String name;
        float hp, max;
    }

    /** Конец отрисовки мира: запоминаем камеру этого кадра. */
    public static void capture(WorldRenderContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Camera cam = ctx.camera();
        Vec3d p = cam.getPos();
        camX = p.x; camY = p.y; camZ = p.z;
        thirdPerson = cam.isThirdPerson();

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

    public static void hud(MatrixStack ms, float td) {
        Config c = Config.I;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!have) return;
        have = false;
        if (mc.world == null || mc.player == null || mc.options.hudHidden) return;
        if (!(c.espEnabled || c.chinaHat || c.trail || c.xray)) return;

        Window w = mc.getWindow();
        sw = w.getScaledWidth();
        sh = w.getScaledHeight();
        aspect = sw / sh;
        tanHalf = Math.tan(Math.toRadians(fov) / 2.0);

        mat = ms.peek().getModel();
        Tessellator tess = Tessellator.getInstance();
        bb = tess.getBuffer();
        List<Label> labels = new ArrayList<>();

        RenderSystem.disableTexture();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.lineWidth(2.0f);
        bb.begin(GL11.GL_LINES, VertexFormats.POSITION_COLOR);

        try {
            if (c.xray) drawXray();
            if (c.trail) drawTrail();
            if (c.espEnabled || c.chinaHat) drawEntities(mc, c, td, labels);
        } catch (Exception ignored) { }

        tess.draw();
        RenderSystem.lineWidth(1.0f);
        RenderSystem.enableTexture();

        drawLabels(ms, mc, c, labels);
    }

    // ---------------- X-Ray ----------------
    private static void drawXray() {
        for (int[] h : XRay.hits()) {
            int col = Ores.COLORS[h[3]];
            Box b = new Box(h[0] - 0.002, h[1] - 0.002, h[2] - 0.002, h[0] + 1.002, h[1] + 1.002, h[2] + 1.002);
            box3d(b, col);
        }
    }

    // ---------------- Trail ----------------
    private static void drawTrail() {
        List<Vec3d> pts = Trail.points();
        float t = Ui.time(3.0);
        for (int i = 1; i < pts.size(); i++) {
            Vec3d a = pts.get(i - 1), b = pts.get(i);
            line3(a.x, a.y, a.z, b.x, b.y, b.z, Ui.hue(t + i * 0.02f));
        }
    }

    // ---------------- Entities ----------------
    private static void drawEntities(MinecraftClient mc, Config c, float td, List<Label> labels) {
        float t = Ui.time(3.0);
        int idx = 0;
        for (Entity e : mc.world.getEntities()) {
            if (!(e instanceof LivingEntity) || !e.isAlive()) continue;
            boolean self = e == mc.player;
            if (self && !thirdPerson) continue;
            if (mc.player.squaredDistanceTo(e) > 128.0 * 128.0) continue;
            boolean pl = e instanceof PlayerEntity;

            double dx = MathHelper.lerp(td, e.lastRenderX, e.getX()) - e.getX();
            double dy = MathHelper.lerp(td, e.lastRenderY, e.getY()) - e.getY();
            double dz = MathHelper.lerp(td, e.lastRenderZ, e.getZ()) - e.getZ();
            Box b = e.getBoundingBox().offset(dx, dy, dz);
            idx++;

            if (c.espEnabled && !self && (pl ? c.espPlayers : c.espMobs)) {
                int col = c.espRainbow ? Ui.hue(t + idx * 0.07f) : (pl ? 0xFF4040 : 0x40FF40);
                double[] bounds;
                if (c.espMode == 0) {
                    box3d(b, col);
                    bounds = bounds(b, false);
                } else {
                    bounds = bounds(b, true);
                    if (bounds != null) rect2d(bounds, col);
                }
                if (bounds != null) {
                    Label l = new Label();
                    l.minX = bounds[0]; l.minY = bounds[1]; l.maxX = bounds[2]; l.maxY = bounds[3];
                    l.name = e.getName().getString();
                    l.hp = ((LivingEntity) e).getHealth();
                    l.max = ((LivingEntity) e).getMaxHealth();
                    labels.add(l);
                }
            }
            if (c.chinaHat && pl) hat(b, t);
        }
    }

    private static void hat(Box b, float t) {
        double cx = (b.minX + b.maxX) / 2.0, cz = (b.minZ + b.maxZ) / 2.0;
        double rimY = b.maxY + 0.02, apexY = b.maxY + 0.42, rad = 0.6;
        int n = 24;
        double px = 0, pz = 0;
        for (int i = 0; i <= n; i++) {
            double a = Math.PI * 2.0 * i / n;
            double x = cx + rad * Math.cos(a), z = cz + rad * Math.sin(a);
            int col = Ui.hue(t + i / (float) n);
            if (i > 0) line3(px, rimY, pz, x, rimY, z, col);
            if (i % 3 == 0) line3(x, rimY, z, cx, apexY, cz, col);
            px = x; pz = z;
        }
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

    private static final int[][] EDGES = {
            {0, 1}, {2, 3}, {4, 5}, {6, 7},
            {0, 2}, {1, 3}, {4, 6}, {5, 7},
            {0, 4}, {1, 5}, {2, 6}, {3, 7}};

    private static void box3d(Box b, int col) {
        double[][] c = corners(b);
        for (int[] e : EDGES) {
            double[] a = c[e[0]], d = c[e[1]];
            line3(a[0], a[1], a[2], d[0], d[1], d[2], col);
        }
    }

    /** Границы бокса на экране {minX, minY, maxX, maxY}. requireAll — все углы должны быть перед камерой. */
    private static double[] bounds(Box b, boolean requireAll) {
        double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
        int seen = 0;
        for (double[] p : corners(b)) {
            double[] s = project(p[0], p[1], p[2]);
            if (s == null) {
                if (requireAll) return null;
                continue;
            }
            seen++;
            minX = Math.min(minX, s[0]); maxX = Math.max(maxX, s[0]);
            minY = Math.min(minY, s[1]); maxY = Math.max(maxY, s[1]);
        }
        return seen >= 2 ? new double[]{minX, minY, maxX, maxY} : null;
    }

    private static void rect2d(double[] r, int col) {
        line2(r[0], r[1], r[2], r[1], col);
        line2(r[2], r[1], r[2], r[3], col);
        line2(r[2], r[3], r[0], r[3], col);
        line2(r[0], r[3], r[0], r[1], col);
    }

    /** 3D-линия с обрезкой по ближней плоскости. */
    private static void line3(double ax, double ay, double az, double bx, double by, double bz, int col) {
        double za = depth(ax, ay, az), zb = depth(bx, by, bz);
        if (za < NEAR && zb < NEAR) return;
        if (za < NEAR) {
            double t = (NEAR + 1e-4 - za) / (zb - za);
            ax += (bx - ax) * t; ay += (by - ay) * t; az += (bz - az) * t;
        } else if (zb < NEAR) {
            double t = (NEAR + 1e-4 - zb) / (za - zb);
            bx += (ax - bx) * t; by += (ay - by) * t; bz += (az - bz) * t;
        }
        double[] pa = project(ax, ay, az), pb = project(bx, by, bz);
        if (pa == null || pb == null) return;
        line2(pa[0], pa[1], pb[0], pb[1], col);
    }

    private static void line2(double x1, double y1, double x2, double y2, int col) {
        float r = ((col >> 16) & 255) / 255.0f, g = ((col >> 8) & 255) / 255.0f, b = (col & 255) / 255.0f;
        bb.vertex(mat, (float) x1, (float) y1, 0.0f).color(r, g, b, 1.0f).next();
        bb.vertex(mat, (float) x2, (float) y2, 0.0f).color(r, g, b, 1.0f).next();
    }

    // ---------------- HP слева от бокса + ник ----------------
    private static void drawLabels(MatrixStack ms, MinecraftClient mc, Config c, List<Label> labels) {
        TextRenderer tr = mc.textRenderer;
        for (Label l : labels) {
            int minX = (int) l.minX, maxX = (int) l.maxX, minY = (int) l.minY, maxY = (int) l.maxY;
            if (c.espHp && l.max > 0) {
                double ratio = Math.max(0, Math.min(1, l.hp / l.max));
                int h = Math.max(4, maxY - minY);
                int x2 = minX - 3, x1 = x2 - 2;
                DrawableHelper.fill(ms, x1 - 1, minY - 1, x2 + 1, minY + h + 1, 0xB0000000);
                int fillH = (int) (h * ratio);
                DrawableHelper.fill(ms, x1, minY + h - fillH, x2, minY + h, 0xFF000000 | Ui.mix(0xFF3030, 0x30FF30, ratio));
            }
            if (c.espName) {
                String s = l.name + " " + (int) Math.ceil(l.hp);
                int w = tr.getWidth(s);
                tr.drawWithShadow(ms, s, (float) ((minX + maxX) / 2.0 - w / 2.0), (float) (minY - 10), 0xFFFFFF);
            }
        }
    }
}
