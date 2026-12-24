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
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.AbstractSkeletonEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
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
    private static final ArrayList<ItemEntity> itemTargets = new ArrayList<>();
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
            if (c.espItems && e instanceof ItemEntity && !e.removed) {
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
    public static void capture(WorldRenderContext ctx) {
        Config cfg = Config.I;
        if (!cfg.overlay || !(cfg.espEnabled || cfg.espItems || cfg.chinaHat || cfg.skeleton || cfg.trail || cfg.xray)) { have = false; return; }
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
        if (!(c.espEnabled || c.espItems || c.chinaHat || c.skeleton || c.trail || c.xray)) return;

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
        if (c.chinaHat) drawHats(mc, c, td);
        RenderSystem.lineWidth(2.0f);
        bb.begin(GL11.GL_LINES, VertexFormats.POSITION_COLOR);

        try {
            if (c.xray) drawXray();
            if (c.trail) drawTrail(mc, c, td);
            if (c.espEnabled || c.skeleton) drawEntities(mc, c, td);
            if (c.espItems) drawItems(mc, c, td);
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
        // последний отрезок тянется к плавной позиции игрока в этом кадре
        double nx = MathHelper.lerp(td, mc.player.lastRenderX, mc.player.getX());
        double ny = MathHelper.lerp(td, mc.player.lastRenderY, mc.player.getY());
        double nz = MathHelper.lerp(td, mc.player.lastRenderZ, mc.player.getZ());
        double px = nx, py = ny, pz = nz;
        for (int i = pts.size() - 2; i >= 0; i--) {   // самую новую точку пропускаем: она впереди модели
            Vec3d a = pts.get(i);
            // от первого лица не рисуем у самой камеры
            double ddx = a.x - camX, ddz = a.z - camZ;
            if (thirdPerson || ddx * ddx + ddz * ddz > 1.0)
                line3(a.x, a.y + off, a.z, px, py + off, pz, Colors.get(c.trailColor, i * 0.02f));
            px = a.x; py = a.y; pz = a.z;
        }
    }

    // ---------------------------------------------------------------- сущности
    /** Бокс сущности в этом кадре (bx1..bz2). false — позади камеры. */
    private static boolean entityBox(LivingEntity e, float td) {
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
            if (e.removed || !e.isAlive() || e == mc.player && !thirdPerson) continue;
            boolean pl = e instanceof PlayerEntity;
            if (!(pl ? c.espPlayers : c.espMobs) || !entityBox(e, td)) continue;

            // скелет: только ближе 32 блоков, чтобы не лагало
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
            if (item.removed || !entityBox(item, td)) continue;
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

    /** 2D-бокс: ширина зависит только от расстояния, поэтому не растёт при повороте. */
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

    /** 3D-бокс, повёрнутый к камере: ширина не меняется от угла взгляда. */
    private static void box3dFacing(int col) {
        double cx = (bx1 + bx2) / 2, cz = (bz1 + bz2) / 2, half = (bx2 - bx1) / 2;
        double len = Math.sqrt(rx * rx + rz * rz);
        double ax = rx / len * half, az = rz / len * half;   // вправо
        double cxx = -az, czz = ax;                          // вперёд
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

    /** Линия в координатах модели: вбок, вверх, вперёд. */
    private static void bone(double s1, double u1, double f1, double s2, double u2, double f2, int col) {
        line3(skX + skCos * s1 - skSin * f1, skY + u1, skZ + skSin * s1 + skCos * f1,
              skX + skCos * s2 - skSin * f2, skY + u2, skZ + skSin * s2 + skCos * f2, col);
    }

    private static void skeleton(LivingEntity e, float td, int col) {
        double yaw = Math.toRadians(MathHelper.lerpAngleDegrees(td, e.prevBodyYaw, e.bodyYaw));
        skSin = Math.sin(yaw); skCos = Math.cos(yaw);
        skX = (bx1 + bx2) / 2; skY = by1; skZ = (bz1 + bz2) / 2;
        double h = by2 - by1, w = bx2 - bx1;
        double amp = Math.min(1.0, MathHelper.lerp(td, e.lastLimbDistance, e.limbDistance));
        double swing = Math.sin((e.limbAngle - e.limbDistance * (1.0f - td)) * 0.6662) * amp;

        boolean human = e instanceof PlayerEntity || e instanceof ZombieEntity || e instanceof AbstractSkeletonEntity;
        if (human) {
            double hip = h * 0.4, neck = h * 0.75, sh2 = w * 0.55, leg = w * 0.2, st = swing * h * 0.22;
            bone(0, hip, 0, 0, neck, 0, col);                      // позвоночник
            bone(0, neck, 0, 0, h * 0.95, 0, col);                 // голова
            bone(-sh2, neck, 0, sh2, neck, 0, col);                // плечи
            bone(-leg, hip, 0, leg, hip, 0, col);                  // таз
            bone(-leg, hip, 0, -leg, 0, st, col);                  // ноги
            bone(leg, hip, 0, leg, 0, -st, col);
            bone(-sh2, neck, 0, -sh2, h * 0.4, -st * 0.8, col);    // руки
            bone(sh2, neck, 0, sh2, h * 0.4, st * 0.8, col);
        } else {
            // животные и прочие мобы: спина, голова и четыре ноги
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

    // ---------------------------------------------------------------- China Hat (сплошная шляпа)
    private static void drawHats(MinecraftClient mc, Config c, float td) {
        RenderSystem.disableCull();
        RenderSystem.shadeModel(GL11.GL_SMOOTH);
        bb.begin(GL11.GL_QUADS, VertexFormats.POSITION_COLOR);
        int n = 24;
        for (int i = 0; i < targets.size(); i++) {
            LivingEntity e = targets.get(i);
            if (e.removed || !(e instanceof PlayerEntity) || e == mc.player && !thirdPerson || !entityBox(e, td)) continue;
            double cx = (bx1 + bx2) / 2, cz = (bz1 + bz2) / 2;
            double rimY = by2 - 0.04, apexY = by2 + 0.32, rad = 0.62;
            if (depth(cx, apexY, cz) < 1.0) continue;
            for (int k = 0; k < n; k++) {
                double a1 = Math.PI * 2 * k / n, a2 = Math.PI * 2 * (k + 1) / n;
                int c1 = Colors.get(c.hatColor, k / (float) n), c2 = Colors.get(c.hatColor, (k + 1) / (float) n);
                if (!project(cx, apexY, cz)) continue;
                double tx = sx, ty = sy;
                if (!project(cx + rad * Math.cos(a1), rimY, cz + rad * Math.sin(a1))) continue;
                double x1 = sx, y1 = sy;
                if (!project(cx + rad * Math.cos(a2), rimY, cz + rad * Math.sin(a2))) continue;
                vert(tx, ty, c1, 0.85f);
                vert(x1, y1, c1, 0.55f);
                vert(sx, sy, c2, 0.55f);
                vert(sx, sy, c2, 0.55f);
            }
        }
        Tessellator.getInstance().draw();
        RenderSystem.shadeModel(GL11.GL_FLAT);
        RenderSystem.enableCull();
    }

    private static void vert(double x, double y, int col, float a) {
        bb.vertex(mat, (float) x, (float) y, 0.0f)
          .color(((col >> 16) & 255) / 255.0f, ((col >> 8) & 255) / 255.0f, (col & 255) / 255.0f, a).next();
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
            if (lEnt[i] instanceof ItemEntity) {
                if (c.itemEspName) {
                    ItemStack stack = ((ItemEntity) lEnt[i]).getStack();
                    String s = stack.getName().getString() + (stack.getCount() > 1 ? " x" + stack.getCount() : "");
                    int w = tr.getWidth(s);
                    tr.drawWithShadow(ms, s, (float) ((minX + maxX) / 2.0 - w / 2.0), (float) (minY - 10), 0xFFFFFF);
                }
            } else if (c.espName && lEnt[i] != null) {
                String s = lEnt[i].getName().getString() + " " + (int) Math.ceil(lHp[i]);
                int w = tr.getWidth(s);
                tr.drawWithShadow(ms, s, (float) ((minX + maxX) / 2.0 - w / 2.0), (float) (minY - 10), 0xFFFFFF);
            }
        }
    }
}
