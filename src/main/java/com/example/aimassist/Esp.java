package com.example.aimassist;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Matrix4f;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;

/** Подсветка боксов вокруг игроков/мобов (видно сквозь стены). */
public class Esp {
    public static void render(WorldRenderContext ctx) {
        Config c = Config.I;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!c.espEnabled || mc.world == null || mc.player == null) return;

        MatrixStack ms = ctx.matrixStack();
        Vec3d cam = ctx.camera().getPos();
        float td = ctx.tickDelta();
        Matrix4f m = ms.peek().getModel();

        Tessellator tess = Tessellator.getInstance();
        BufferBuilder bb = tess.getBuffer();

        RenderSystem.disableDepthTest();
        RenderSystem.disableTexture();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.lineWidth(2.0f);

        bb.begin(GL11.GL_LINES, VertexFormats.POSITION_COLOR);
        for (Entity e : mc.world.getEntities()) {
            if (e == mc.player || !(e instanceof LivingEntity) || !e.isAlive()) continue;
            boolean pl = e instanceof PlayerEntity;
            if (pl ? !c.espPlayers : !c.espMobs) continue;

            double dx = MathHelper.lerp(td, e.lastRenderX, e.getX()) - e.getX();
            double dy = MathHelper.lerp(td, e.lastRenderY, e.getY()) - e.getY();
            double dz = MathHelper.lerp(td, e.lastRenderZ, e.getZ()) - e.getZ();
            Box b = e.getBoundingBox().offset(dx, dy, dz);

            float r = pl ? 1.0f : 0.2f, g = pl ? 0.2f : 1.0f, bl = 0.2f;
            box(bb, m, b, cam, r, g, bl);
        }
        tess.draw();

        RenderSystem.lineWidth(1.0f);
        RenderSystem.enableTexture();
        RenderSystem.disableBlend();
        RenderSystem.enableDepthTest();
    }

    private static void box(BufferBuilder bb, Matrix4f m, Box b, Vec3d cam, float r, float g, float bl) {
        float x1 = (float) (b.minX - cam.x), y1 = (float) (b.minY - cam.y), z1 = (float) (b.minZ - cam.z);
        float x2 = (float) (b.maxX - cam.x), y2 = (float) (b.maxY - cam.y), z2 = (float) (b.maxZ - cam.z);
        // нижняя грань
        line(bb, m, x1, y1, z1, x2, y1, z1, r, g, bl);
        line(bb, m, x2, y1, z1, x2, y1, z2, r, g, bl);
        line(bb, m, x2, y1, z2, x1, y1, z2, r, g, bl);
        line(bb, m, x1, y1, z2, x1, y1, z1, r, g, bl);
        // верхняя грань
        line(bb, m, x1, y2, z1, x2, y2, z1, r, g, bl);
        line(bb, m, x2, y2, z1, x2, y2, z2, r, g, bl);
        line(bb, m, x2, y2, z2, x1, y2, z2, r, g, bl);
        line(bb, m, x1, y2, z2, x1, y2, z1, r, g, bl);
        // вертикальные рёбра
        line(bb, m, x1, y1, z1, x1, y2, z1, r, g, bl);
        line(bb, m, x2, y1, z1, x2, y2, z1, r, g, bl);
        line(bb, m, x2, y1, z2, x2, y2, z2, r, g, bl);
        line(bb, m, x1, y1, z2, x1, y2, z2, r, g, bl);
    }

    private static void line(BufferBuilder bb, Matrix4f m, float x1, float y1, float z1,
                             float x2, float y2, float z2, float r, float g, float b) {
        bb.vertex(m, x1, y1, z1).color(r, g, b, 1.0f).next();
        bb.vertex(m, x2, y2, z2).color(r, g, b, 1.0f).next();
    }
}
