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
import java.util.Comparator;
import java.util.List;

/**
 * Визуалы рисуются на экране: берём камеру и FOV этого же кадра и сами проецируем точки.
 * Оптимизировано под телефон: список целей обновляется раз в 2 тика (ближайшие, не больше 60),
 * в самой отрисовке нет выделения памяти (нет мусора для GC), поэтому нет подвисаний.
 */
public class Esp {
    private static final double NEAR = 0.05;
    private static final int MAX_TARGETS = 60;

    private static boolean have, thirdPerson;
    private static double camX, camY, camZ, fov;
    private static double fx, fy, fz, rx, ry, rz, ux, uy, uz;
    private static double tanHalf, aspect, sw, sh;
    private static BufferBuilder bb;
    private static Matrix4f mat;

    private static double sx, sy;                              // результат project()
    private static double bx1, by1, bz1, bx2, by2, bz2;        // текущий бокс
    private static double bMinX, bMinY, bMaxX, bMaxY;          // границы бокса на экране

    private static final ArrayList<LivingEntity> targets = new ArrayList<>();
    private static int refresh = 0;

    // пул подписей (HP-полоска + ник)
    private static final double[] lMinX = new double[MAX_TARGETS], lMinY = new double[MAX_TARGETS],
            lMaxX = new double[MAX_TARGETS], lMaxY = new double[MAX_TARGETS];
    private static final float[] lHp = new float[MAX_TARGETS], lMax = new float[MAX_TARGETS];
    private static final Entity[] lEnt = new Entity[MAX_TARGETS];
    private static int lCount = 0;

    // ---------------------------------------------------------------- список целей (раз в 2 тика)
    public static void tick(MinecraftClient mc) {
        Config c = Config.I;
        if (!(c.espEnabled || c.chinaHat) || mc.world == null || mc.player == null) {
            if (!targets.isEmpty()) targets.clear();
            return;
        }
        if (--refresh > 0) return;
        refresh = 2;
        targets.clear();
        double maxD = c.espDistance * c.espDistance;
        for (Entity e : mc.world.getEntities()) {
            if (!(e instanceof LivingEntity) || !e.isAlive()) continue;
            if (mc.player.squaredDistanceTo(e) > maxD) continue;
            boolean pl = e instanceof PlayerEntity;
            boolean self = e == mc.player;
            boolean wantEsp = c.espEnabled && !self && (pl ? c.espPlayers : c.espMobs);
            boolean wantHat = c.chinaHat && pl;
            if (wantEsp || wantHat) targets.add((LivingEntity) e);
        }
        if (targets.size() > MAX_TARGETS) {
            final MinecraftClient m = mc;
            targets.sort(Comparator.comparingDouble(e -> m.player.squaredDistanceTo(e)));
            while (targets.size() > MAX_TARGETS) targets.remove(targets.size() - 1);
        }
    }

    // ---------------------------------------------------------------- камера кадра
    public static void capture(WorldRenderContext ctx) {
        Config cfg = Config.I;
        if (!cfg.overlay || !(cfg.espEnabled || cfg.chinaHat || cfg.trail || cfg.xray)) { have = false; return; }
        MinecraftClient mc = MinecraftClient.getInstance();
        Camera cam = ctx.camera();
        Vec3d p = cam.getPos();
        camX = p.x; camY = p.y; camZ = p.z;
        thirdPerson = cam.isThirdPerson();

        double yaw = Math.toRadians(cam.getYaw()), pitch = Math.toRadians(cam.getPitch());
        double sinY = Math.sin(yaw), cosY = Math.cos(yaw), sinP = Math.sin(pitch), cosP = Math.cos(pitch);
        fx = -sinY * cosP; fy = -sinP; fz = cosY * cosP;
        rx = -cosY;        ry = 0;     rz = -sinY;
        ux = -sinY * sinP; uy = cosP;  uz = cosY * sinP;

        fov = ((GameRendererAccessor) mc.gameRenderer).invokeGetFov(cam, ctx.tickDelta(), true);
        have = true;
    }

    private static double depth(double x, double y, double z) {
        return (x - camX) * fx + (y - camY) * fy + (z - camZ) * fz;
    }

    /** Мировая точка -> экран (sx, sy). false, если точка за камерой. */
    private static boolean project(double x, double y, double z) {
        double dx = x - camX, dy = y - camY, dz = z - camZ;
        double zc = dx * fx + dy * fy + dz * fz;
        if (zc < NEAR) return false;
        double xc = dx * rx + dy * ry + dz * rz;
        double yc = dx * ux + dy * uy + dz * uz;
        sx = (xc / (zc * tanHalf * aspect) + 1.0) / 2.0 * sw;
        sy = (1.0 - yc / (zc * tanHalf)) / 2.0 * sh;
        return true;
    }

    // ---------------------------------------------------------------- кадр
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
        lCount = 0;

        RenderSystem.disableTexture();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.lineWidth(2.0f);
        bb.begin(GL11.GL_LINES, VertexFormats.POSITION_COLOR);

        try {
            if (c.xray) drawXray();
            if (c.trail) drawTrail();
            if (c.espEnabled || c.chinaHat) drawEntities(mc, c, td);
        } catch (Exception ignored) { }

        tess.draw();
        RenderSystem.lineWidth(1.0f);
        RenderSystem.enableTexture();

        drawLabels(ms, mc, c);
    }

    // ---------------------------------------------------------------- X-Ray
    private static void drawXray() {
        List<int[]> hits = XRay.hits();
        for (int i = 0; i < hits.size(); i++) {
            int[] h = hits.get(i);
            bx1 = h[0] - 0.002; by1 = h[1] - 0.002; bz1 = h[2] - 0.002;
            bx2 = h[0] + 1.002; by2 = h[1] + 1.002; bz2 = h[2] + 1.002;
            box3d(Ores.COLORS[h[3]]);
        }
    }

    // ---------------------------------------------------------------- Trail
    private static void drawTrail() {
        List<Vec3d> pts = Trail.points();
        float t = Ui.time(3.0);
        for (int i = 1; i < pts.size(); i++) {
            Vec3d a = pts.get(i - 1), b = pts.get(i);
            line3(a.x, a.y, a.z, b.x, b.y, b.z, Ui.hue(t + i * 0.02f));
        }
    }

    // ---------------------------------------------------------------- сущности
    private static void drawEntities(MinecraftClient mc, Config c, float td) {
        float t = Ui.time(3.0);
        for (int i = 0; i < targets.size(); i++) {
            LivingEntity e = targets.get(i);
            if (e.removed || !e.isAlive()) continue;
            boolean self = e == mc.player;
            if (self && !thirdPerson) continue;
            boolean pl = e instanceof PlayerEntity;

            double dx = MathHelper.lerp(td, e.lastRenderX, e.getX()) - e.getX();
            double dy = MathHelper.lerp(td, e.lastRenderY, e.getY()) - e.getY();
            double dz = MathHelper.lerp(td, e.lastRenderZ, e.getZ()) - e.getZ();
            Box b = e.getBoundingBox();
            bx1 = b.minX + dx; by1 = b.minY + dy; bz1 = b.minZ + dz;
            bx2 = b.maxX + dx; by2 = b.maxY + dy; bz2 = b.maxZ + dz;
            // быстрый отсев: центр бокса далеко позади камеры
            if (depth((bx1 + bx2) / 2, (by1 + by2) / 2, (bz1 + bz2) / 2) < -3.0) continue;

            if (c.espEnabled && !self && (pl ? c.espPlayers : c.espMobs)) {
                int col = c.espRainbow ? Ui.hue(t + i * 0.07f) : (pl ? 0xFF4040 : 0x40FF40);
                boolean ok;
                if (c.espMode == 0) {
                    box3d(col);
                    ok = bounds(false);
                } else {
                    ok = bounds(true);
                    if (ok) rect2d(col);
                }
                if (ok && lCount < MAX_TARGETS) {
                    lMinX[lCount] = bMinX; lMinY[lCount] = bMinY; lMaxX[lCount] = bMaxX; lMaxY[lCount] = bMaxY;
                    lHp[lCount] = e.getHealth();
                    lMax[lCount] = e.getMaxHealth();
                    lEnt[lCount] = e;
                    lCount++;
                }
            }
            if (c.chinaHat && pl) hat(t);
        }
    }

    private static void hat(float t) {
        double cx = (bx1 + bx2) / 2.0, cz = (bz1 + bz2) / 2.0;
        double rimY = by2 + 0.02, apexY = by2 + 0.42, rad = 0.6;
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

    // углы текущего бокса по индексу 0..7
    private static double cX(int i) { return (i & 1) == 0 ? bx1 : bx2; }
    private static double cY(int i) { return (i & 2) == 0 ? by1 : by2; }
    private static double cZ(int i) { return (i & 4) == 0 ? bz1 : bz2; }

    private static final int[] EDGE_A = {0, 2, 4, 6, 0, 1, 4, 5, 0, 1, 2, 3};
    private static final int[] EDGE_B = {1, 3, 5, 7, 2, 3, 6, 7, 4, 5, 6, 7};

    private static void box3d(int col) {
        for (int e = 0; e < 12; e++) {
            int a = EDGE_A[e], b = EDGE_B[e];
            line3(cX(a), cY(a), cZ(a), cX(b), cY(b), cZ(b), col);
        }
    }

    /** Границы бокса на экране (bMinX..bMaxY). requireAll — все углы должны быть перед камерой. */
    private static boolean bounds(boolean requireAll) {
        double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
        int seen = 0;
        for (int i = 0; i < 8; i++) {
            if (!project(cX(i), cY(i), cZ(i))) {
                if (requireAll) return false;
                continue;
            }
            seen++;
            if (sx < minX) minX = sx;
            if (sx > maxX) maxX = sx;
            if (sy < minY) minY = sy;
            if (sy > maxY) maxY = sy;
        }
        if (seen < 2) return false;
        bMinX = minX; bMinY = minY; bMaxX = maxX; bMaxY = maxY;
        return true;
    }

    private static void rect2d(int col) {
        line2(bMinX, bMinY, bMaxX, bMinY, col);
        line2(bMaxX, bMinY, bMaxX, bMaxY, col);
        line2(bMaxX, bMaxY, bMinX, bMaxY, col);
        line2(bMinX, bMaxY, bMinX, bMinY, col);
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
        if (!project(ax, ay, az)) return;
        double x1 = sx, y1 = sy;
        if (!project(bx, by, bz)) return;
        line2(x1, y1, sx, sy, col);
    }

    private static void line2(double x1, double y1, double x2, double y2, int col) {
        float r = ((col >> 16) & 255) / 255.0f, g = ((col >> 8) & 255) / 255.0f, b = (col & 255) / 255.0f;
        bb.vertex(mat, (float) x1, (float) y1, 0.0f).color(r, g, b, 1.0f).next();
        bb.vertex(mat, (float) x2, (float) y2, 0.0f).color(r, g, b, 1.0f).next();
    }

    // ---------------------------------------------------------------- HP слева от бокса + ник
    private static void drawLabels(MatrixStack ms, MinecraftClient mc, Config c) {
        TextRenderer tr = mc.textRenderer;
        for (int i = 0; i < lCount; i++) {
            int minX = (int) lMinX[i], maxX = (int) lMaxX[i], minY = (int) lMinY[i], maxY = (int) lMaxY[i];
            if (c.espHp && lMax[i] > 0) {
                double ratio = Math.max(0, Math.min(1, lHp[i] / lMax[i]));
                int h = Math.max(4, maxY - minY);
                int x2 = minX - 3, x1 = x2 - 2;
                DrawableHelper.fill(ms, x1 - 1, minY - 1, x2 + 1, minY + h + 1, 0xB0000000);
                int fillH = (int) (h * ratio);
                DrawableHelper.fill(ms, x1, minY + h - fillH, x2, minY + h, 0xFF000000 | Ui.mix(0xFF3030, 0x30FF30, ratio));
            }
            if (c.espName && lEnt[i] != null) {
                String s = lEnt[i].getName().getString() + " " + (int) Math.ceil(lHp[i]);
                int w = tr.getWidth(s);
                tr.drawWithShadow(ms, s, (float) ((minX + maxX) / 2.0 - w / 2.0), (float) (minY - 10), 0xFFFFFF);
            }
        }
    }
}
