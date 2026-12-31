package com.example.aimassist;

import com.example.aimassist.mixin.GameRendererAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.Window;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.AbstractSkeletonEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3x2fStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Визуалы рисуются поверх мира через DrawContext: берём камеру и FOV этого же кадра и сами проецируем точки.
 * Работает нативно с GuiRenderState в 1.21.11 (без устаревших OpenGL-вызовов и шейдеров).
 */
public class Esp {
    private static final double NEAR = 0.05;
    private static final int MAX_TARGETS = 60;

    private static boolean have, thirdPerson;
    private static double camX, camY, camZ, fov;
    private static double fx, fy, fz, rx, ry, rz, ux, uy, uz;
    private static double tanHalf, aspect, sw, sh;
    private static DrawContext drawCtx;

    private static double sx, sy;                              // результат project()
    private static double bx1, by1, bz1, bx2, by2, bz2;        // текущий бокс
    private static double bMinX, bMinY, bMaxX, bMaxY;          // границы бокса на экране

    private static final ArrayList<LivingEntity> targets = new ArrayList<>();
    private static final ArrayList<ItemEntity> itemTargets = new ArrayList<>();
    private static int refresh = 0;

    // пул подписей (HP-полоска + ник / предмет)
    private static final double[] lMinX = new double[MAX_TARGETS], lMinY = new double[MAX_TARGETS],
            lMaxX = new double[MAX_TARGETS], lMaxY = new double[MAX_TARGETS];
    private static final float[] lHp = new float[MAX_TARGETS], lMax = new float[MAX_TARGETS];
    private static final Entity[] lEnt = new Entity[MAX_TARGETS];
    private static int lCount = 0;

    // ---------------------------------------------------------------- список целей (раз в 2 тика)
    public static void tick(MinecraftClient mc) {
        Config c = Config.I;
        if (!(c.espEnabled || c.espItems || c.chinaHat || c.skeleton) || mc.world == null || mc.player == null) {
            if (!targets.isEmpty()) targets.clear();
            if (!itemTargets.isEmpty()) itemTargets.clear();
            return;
        }
        if (--refresh > 0) return;
        refresh = 2;
        targets.clear();
        itemTargets.clear();
        double maxD = c.espDistance * c.espDistance;
        for (Entity e : mc.world.getEntities()) {
            if (mc.player.squaredDistanceTo(e) > maxD) continue;
            if (c.espItems && e instanceof ItemEntity && !e.isRemoved()) {
                itemTargets.add((ItemEntity) e);
                continue;
            }
            if (!(e instanceof LivingEntity) || !e.isAlive()) continue;
            boolean pl = e instanceof PlayerEntity;
            boolean self = e == mc.player;
            boolean wantEsp = (c.espEnabled || c.skeleton) && !self && (pl ? c.espPlayers : c.espMobs);
            boolean wantHat = c.chinaHat && pl;
            if (wantEsp || wantHat) targets.add((LivingEntity) e);
        }
        if (targets.size() > MAX_TARGETS) {
            final MinecraftClient m = mc;
            targets.sort(Comparator.comparingDouble(e -> m.player.squaredDistanceTo(e)));
            while (targets.size() > MAX_TARGETS) targets.remove(targets.size() - 1);
        }
        if (itemTargets.size() > MAX_TARGETS) {
            final MinecraftClient m = mc;
            itemTargets.sort(Comparator.comparingDouble(e -> m.player.squaredDistanceTo(e)));
            while (itemTargets.size() > MAX_TARGETS) itemTargets.remove(itemTargets.size() - 1);
        }
    }

    // ---------------------------------------------------------------- камера кадра
    public static void capture() {
        Config cfg = Config.I;
        boolean wantCrystal = cfg.crystalEnabled && cfg.crystalRender;
        if (!cfg.overlay || !(cfg.espEnabled || cfg.espItems || cfg.chinaHat || cfg.skeleton || cfg.trail || cfg.xray || wantCrystal)) {
            have = false;
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.gameRenderer == null || mc.world == null || mc.player == null) { have = false; return; }
        Camera cam = mc.gameRenderer.getCamera();
        float td = mc.getRenderTickCounter().getTickProgress(true);
        Vec3d p = cam.getCameraPos();
        camX = p.x; camY = p.y; camZ = p.z;
        thirdPerson = cam.isThirdPerson();

        double yaw = Math.toRadians(cam.getYaw()), pitch = Math.toRadians(cam.getPitch());
        double sinY = Math.sin(yaw), cosY = Math.cos(yaw), sinP = Math.sin(pitch), cosP = Math.cos(pitch);
        fx = -sinY * cosP; fy = -sinP; fz = cosY * cosP;
        rx = -cosY;        ry = 0;     rz = -sinY;
        ux = -sinY * sinP; uy = cosP;  uz = cosY * sinP;

        fov = ((GameRendererAccessor) mc.gameRenderer).invokeGetFov(cam, td, true);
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
    public static void hud(DrawContext ctx, float td) {
        Config c = Config.I;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!have) return;
        have = false;
        if (mc.world == null || mc.player == null || mc.options.hudHidden) return;
        boolean wantCrystal = c.crystalEnabled && c.crystalRender;
        if (!(c.espEnabled || c.espItems || c.chinaHat || c.skeleton || c.trail || c.xray || wantCrystal)) return;

        Window w = mc.getWindow();
        sw = w.getScaledWidth();
        sh = w.getScaledHeight();
        aspect = sw / sh;
        tanHalf = Math.tan(Math.toRadians(fov) / 2.0);

        drawCtx = ctx;
        lCount = 0;

        try {
            if (c.chinaHat) drawHats(mc, c, td);
            if (c.xray) drawXray();
            if (wantCrystal) drawCrystals(c);
            if (c.trail) drawTrail(mc, c, td);
            if (c.espEnabled || c.skeleton) drawEntities(mc, c, td);
            if (c.espItems) drawItems(mc, c, td);
        } catch (Exception ignored) { }

        drawCtx = null;
        drawLabels(ctx, mc, c);
    }

    private static void drawCrystals(Config c) {
        long now = System.currentTimeMillis();
        long holdMs = Math.max(100L, (long) c.crystalRenderHoldMs);
        int col = Colors.get(c.crystalColor, 0.0f);
        for (java.util.Map.Entry<net.minecraft.util.math.BlockPos, Long> e : new ArrayList<>(CrystalAura.renderPositions().entrySet())) {
            long elapsed = now - e.getValue();
            if (elapsed > holdMs) continue;
            net.minecraft.util.math.BlockPos pos = e.getKey();
            bx1 = pos.getX() - 0.002; by1 = pos.getY() - 0.002; bz1 = pos.getZ() - 0.002;
            bx2 = pos.getX() + 1.002; by2 = pos.getY() + 1.002; bz2 = pos.getZ() + 1.002;
            box3d(col);
        }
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

    // ---------------------------------------------------------------- Trail: голова, тело, ноги
    private static void drawTrail(MinecraftClient mc, Config c, float td) {
        List<Vec3d> pts = Trail.points();
        if (pts.isEmpty()) return;
        double h = mc.player.getHeight();
        if (c.trailHead) trailLine(mc, c, pts, td, h * 0.9);
        if (c.trailBody) trailLine(mc, c, pts, td, h * 0.55);
        if (c.trailFeet) trailLine(mc, c, pts, td, 0.1);
    }

    private static void trailLine(MinecraftClient mc, Config c, List<Vec3d> pts, float td, double off) {
        double nx = MathHelper.lerp(td, mc.player.lastRenderX, mc.player.getX());
        double ny = MathHelper.lerp(td, mc.player.lastRenderY, mc.player.getY());
        double nz = MathHelper.lerp(td, mc.player.lastRenderZ, mc.player.getZ());
        double px = nx, py = ny, pz = nz;
        for (int i = pts.size() - 2; i >= 0; i--) {
            Vec3d a = pts.get(i);
            double ddx = a.x - camX, ddz = a.z - camZ;
            if (thirdPerson || ddx * ddx + ddz * ddz > 1.0)
                line3(a.x, a.y + off, a.z, px, py + off, pz, Colors.get(c.trailColor, i * 0.02f));
            px = a.x; py = a.y; pz = a.z;
        }
    }

    // ---------------------------------------------------------------- сущности
    private static boolean entityBox(Entity e, float td) {
        double dx = MathHelper.lerp(td, e.lastRenderX, e.getX()) - e.getX();
        double dy = MathHelper.lerp(td, e.lastRenderY, e.getY()) - e.getY();
        double dz = MathHelper.lerp(td, e.lastRenderZ, e.getZ()) - e.getZ();
        Box b = e.getBoundingBox();
        bx1 = b.minX + dx; by1 = b.minY + dy; bz1 = b.minZ + dz;
        bx2 = b.maxX + dx; by2 = b.maxY + dy; bz2 = b.maxZ + dz;
        return depth((bx1 + bx2) / 2, (by1 + by2) / 2, (bz1 + bz2) / 2) >= -3.0;
    }

    private static void drawEntities(MinecraftClient mc, Config c, float td) {
        for (int i = 0; i < targets.size(); i++) {
            LivingEntity e = targets.get(i);
            if (e.isRemoved() || !e.isAlive() || e == mc.player && !thirdPerson) continue;
            boolean pl = e instanceof PlayerEntity;
            if (!(pl ? c.espPlayers : c.espMobs) || !entityBox(e, td)) continue;

            if (c.skeleton && mc.player.squaredDistanceTo(e) < 32 * 32)
                skeleton(e, td, Colors.get(c.skeletonColor, i * 0.07f));

            if (!c.espEnabled || e == mc.player) continue;
            int col = Colors.get(pl ? c.espColor : c.mobColor, i * 0.07f);
            boolean ok;
            if (c.espMode == 0) {
                box3dFacing(col);
                ok = bounds(false);
            } else {
                ok = bounds2d();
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
    }

    private static void drawItems(MinecraftClient mc, Config c, float td) {
        for (int i = 0; i < itemTargets.size(); i++) {
            ItemEntity item = itemTargets.get(i);
            if (item.isRemoved() || !entityBox(item, td)) continue;
            int col = Colors.get(c.itemColor, i * 0.07f);
            boolean ok;
            if (c.espMode == 0) {
                box3d(col);
                ok = bounds(false);
            } else {
                ok = bounds2d();
                if (ok) rect2d(col);
            }
            if (ok && c.itemEspName && lCount < MAX_TARGETS) {
                lMinX[lCount] = bMinX; lMinY[lCount] = bMinY; lMaxX[lCount] = bMaxX; lMaxY[lCount] = bMaxY;
                lHp[lCount] = 0;
                lMax[lCount] = 0;
                lEnt[lCount] = item;
                lCount++;
            }
        }
    }

    private static boolean bounds2d() {
        double cx = (bx1 + bx2) / 2, cz = (bz1 + bz2) / 2;
        double zc = depth(cx, (by1 + by2) / 2, cz);
        if (zc < 0.3 || !project(cx, by2 + 0.1, cz)) return false;
        double topX = sx, topY = sy;
        if (!project(cx, by1, cz)) return false;
        double half = (bx2 - bx1) * 0.65 * sh / (2.0 * tanHalf * zc);
        double mid = (topX + sx) / 2;
        bMinX = mid - half; bMaxX = mid + half;
        bMinY = Math.min(topY, sy); bMaxY = Math.max(topY, sy);
        return true;
    }

    private static void box3dFacing(int col) {
        double cx = (bx1 + bx2) / 2, cz = (bz1 + bz2) / 2, half = (bx2 - bx1) / 2;
        double len = Math.sqrt(rx * rx + rz * rz);
        double ax = rx / len * half, az = rz / len * half;
        double cxx = -az, czz = ax;
        double x0 = cx - ax - cxx, z0 = cz - az - czz, x1 = cx + ax - cxx, z1 = cz + az - czz;
        double x2 = cx + ax + cxx, z2 = cz + az + czz, x3 = cx - ax + cxx, z3 = cz - az + czz;
        ring(by1, x0, z0, x1, z1, x2, z2, x3, z3, col);
        ring(by2, x0, z0, x1, z1, x2, z2, x3, z3, col);
        line3(x0, by1, z0, x0, by2, z0, col); line3(x1, by1, z1, x1, by2, z1, col);
        line3(x2, by1, z2, x2, by2, z2, col); line3(x3, by1, z3, x3, by2, z3, col);
    }

    private static void ring(double y, double x0, double z0, double x1, double z1,
                             double x2, double z2, double x3, double z3, int col) {
        line3(x0, y, z0, x1, y, z1, col); line3(x1, y, z1, x2, y, z2, col);
        line3(x2, y, z2, x3, y, z3, col); line3(x3, y, z3, x0, y, z0, col);
    }

    // ---------------------------------------------------------------- скелет
    private static double skX, skY, skZ, skSin, skCos;

    private static void bone(double s1, double u1, double f1, double s2, double u2, double f2, int col) {
        line3(skX + skCos * s1 - skSin * f1, skY + u1, skZ + skSin * s1 + skCos * f1,
              skX + skCos * s2 - skSin * f2, skY + u2, skZ + skSin * s2 + skCos * f2, col);
    }

    private static void skeleton(LivingEntity e, float td, int col) {
        double yaw = Math.toRadians(MathHelper.lerpAngleDegrees(td, e.lastBodyYaw, e.bodyYaw));
        skSin = Math.sin(yaw); skCos = Math.cos(yaw);
        skX = (bx1 + bx2) / 2; skY = by1; skZ = (bz1 + bz2) / 2;
        double h = by2 - by1, w = bx2 - bx1;
        double amp = Math.min(1.0, e.limbAnimator.getAmplitude(td));
        double swing = Math.sin(e.limbAnimator.getAnimationProgress(td) * 0.6662) * amp;

        boolean human = e instanceof PlayerEntity || e instanceof ZombieEntity || e instanceof AbstractSkeletonEntity;
        if (human) {
            double hip = h * 0.4, neck = h * 0.75, sh2 = w * 0.55, leg = w * 0.2, st = swing * h * 0.22;
            bone(0, hip, 0, 0, neck, 0, col);
            bone(0, neck, 0, 0, h * 0.95, 0, col);
            bone(-sh2, neck, 0, sh2, neck, 0, col);
            bone(-leg, hip, 0, leg, hip, 0, col);
            bone(-leg, hip, 0, -leg, 0, st, col);
            bone(leg, hip, 0, leg, 0, -st, col);
            bone(-sh2, neck, 0, -sh2, h * 0.4, -st * 0.8, col);
            bone(sh2, neck, 0, sh2, h * 0.4, st * 0.8, col);
        } else {
            double back = h * 0.6, len = w * 0.5, side = w * 0.3, st = swing * h * 0.2;
            bone(0, back, -len, 0, back, len, col);
            bone(0, back, len, 0, h * 0.9, len * 1.4, col);
            bone(-side, back, len, side, back, len, col);
            bone(-side, back, -len, side, back, -len, col);
            bone(-side, back, len, -side, 0, len + st, col);
            bone(side, back, len, side, 0, len - st, col);
            bone(-side, back, -len, -side, 0, -len - st, col);
            bone(side, back, -len, side, 0, -len + st, col);
        }
    }

    // ---------------------------------------------------------------- China Hat (конус из рёбер и кольца)
    private static void drawHats(MinecraftClient mc, Config c, float td) {
        int n = 24;
        for (int i = 0; i < targets.size(); i++) {
            LivingEntity e = targets.get(i);
            if (e.isRemoved() || !(e instanceof PlayerEntity) || e == mc.player && !thirdPerson || !entityBox(e, td)) continue;
            double cx = (bx1 + bx2) / 2, cz = (bz1 + bz2) / 2;
            double rimY = by2 - 0.04, apexY = by2 + 0.32, rad = 0.62;
            if (depth(cx, apexY, cz) < 1.0) continue;
            for (int k = 0; k < n; k++) {
                double a1 = Math.PI * 2 * k / n, a2 = Math.PI * 2 * (k + 1) / n;
                int c1 = Colors.get(c.hatColor, k / (float) n);
                double x1 = cx + rad * Math.cos(a1), z1 = cz + rad * Math.sin(a1);
                double x2 = cx + rad * Math.cos(a2), z2 = cz + rad * Math.sin(a2);
                line3(x1, rimY, z1, x2, rimY, z2, c1);
                line3(cx, apexY, cz, x1, rimY, z1, c1);
            }
        }
    }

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
        if (drawCtx == null) return;
        int argb = 0xFF000000 | (col & 0xFFFFFF);
        double dx = x2 - x1, dy = y2 - y1;
        double len = Math.hypot(dx, dy);
        if (len < 0.25) return;
        if (Math.abs(dy) < 0.5) {
            int ix1 = (int) Math.round(Math.min(x1, x2));
            int ix2 = (int) Math.round(Math.max(x1, x2));
            int iy = (int) Math.round((y1 + y2) * 0.5);
            drawCtx.fill(ix1, iy, ix2, iy + 1, argb);
            return;
        }
        if (Math.abs(dx) < 0.5) {
            int ix = (int) Math.round((x1 + x2) * 0.5);
            int iy1 = (int) Math.round(Math.min(y1, y2));
            int iy2 = (int) Math.round(Math.max(y1, y2));
            drawCtx.fill(ix, iy1, ix + 1, iy2, argb);
            return;
        }
        Matrix3x2fStack m = drawCtx.getMatrices();
        m.pushMatrix();
        m.translate((float) x1, (float) y1);
        m.rotate((float) Math.atan2(dy, dx));
        drawCtx.fill(0, 0, Math.max(1, (int) Math.round(len)), 1, argb);
        m.popMatrix();
    }

    // ---------------------------------------------------------------- HP слева от бокса + ник / предмет
    private static void drawLabels(DrawContext ctx, MinecraftClient mc, Config c) {
        TextRenderer tr = mc.textRenderer;
        for (int i = 0; i < lCount; i++) {
            int minX = (int) lMinX[i], maxX = (int) lMaxX[i], minY = (int) lMinY[i], maxY = (int) lMaxY[i];
            if (c.espHp && lMax[i] > 0) {
                double ratio = Math.max(0, Math.min(1, lHp[i] / lMax[i]));
                int h = Math.max(4, maxY - minY);
                int x2 = minX - 3, x1 = x2 - 2;
                ctx.fill(x1 - 1, minY - 1, x2 + 1, minY + h + 1, 0xB0000000);
                int fillH = (int) (h * ratio);
                ctx.fill(x1, minY + h - fillH, x2, minY + h, 0xFF000000 | Ui.mix(0xFF3030, 0x30FF30, ratio));
            }
            if (lEnt[i] instanceof ItemEntity) {
                if (c.itemEspName) {
                    ItemStack stack = ((ItemEntity) lEnt[i]).getStack();
                    String s = stack.getName().getString() + (stack.getCount() > 1 ? " x" + stack.getCount() : "");
                    int w = tr.getWidth(s);
                    ctx.drawTextWithShadow(tr, s, (int) ((minX + maxX) / 2.0 - w / 2.0), minY - 10, 0xFFFFFFFF);
                }
            } else if (c.espName && lEnt[i] != null) {
                String s = lEnt[i].getName().getString() + " " + (int) Math.ceil(lHp[i]);
                int w = tr.getWidth(s);
                ctx.drawTextWithShadow(tr, s, (int) ((minX + maxX) / 2.0 - w / 2.0), minY - 10, 0xFFFFFFFF);
            }
        }
    }
}
