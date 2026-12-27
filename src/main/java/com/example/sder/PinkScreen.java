package com.example.sder;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/** Экран на своём рендере: картинка считается в Paint и показывается целиком. */
public abstract class PinkScreen extends Screen {
    private record Btn(String label, String icon, float x, float y, float w, float h, Runnable run) { }

    private static final Identifier ID = Identifier.of("sderalpha", "screen");
    private final List<Btn> buttons = new ArrayList<>();
    private static NativeImageBackedTexture texture;
    private static int tw, th;
    private static PinkScreen owner;
    private static String shown = "";
    private int[] back;

    protected PinkScreen(String title) { super(Text.literal(title)); }

    protected void begin() { buttons.clear(); back = null; shown = ""; }

    /** Координаты в долях экрана (0..1). */
    protected void button(String label, String icon, float x, float y, float w, float h, Runnable run) {
        buttons.add(new Btn(label, icon, x, y, w, h, run));
    }

    /** Что ещё нарисовать поверх фона; key меняется, когда надо перерисовать. */
    protected void paint(Paint p) { }
    protected String key() { return ""; }

    private boolean over(Btn b, double mx, double my) {
        return mx >= b.x * width && mx < (b.x + b.w) * width && my >= b.y * height && my < (b.y + b.h) * height;
    }

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        int w = Math.min(1600, mc.getWindow().getFramebufferWidth());
        int h = Math.max(1, w * height / width);
        int hover = -1;
        for (int i = 0; i < buttons.size(); i++) if (over(buttons.get(i), mx, my)) hover = i;
        String state = w + "x" + h + ":" + hover + ":" + key();
        if (owner != this || !state.equals(shown)) {
            owner = this;
            shown = state;
            draw(mc, w, h, hover);
        }
        c.drawTexture(RenderPipelines.GUI_TEXTURED, ID, 0, 0, 0f, 0f, width, height, tw, th, tw, th);
    }

    private void draw(MinecraftClient mc, int w, int h, int hover) {
        Paint p = new Paint(w, h);
        if (back == null || back.length != w * h) {
            p.background();
            back = p.px.clone();
        } else System.arraycopy(back, 0, p.px, 0, back.length);

        for (int i = 0; i < buttons.size(); i++) {
            Btn b = buttons.get(i);
            float x = b.x * w, y = b.y * h, bw = b.w * w, bh = b.h * h;
            p.panel(x, y, bw, bh, bh * 0.2f, 0x3A2438, 0.82f, 0xFF5FBF, i == hover ? 0.8f : 0.35f);
            for (int n = 0; n < 2; n++) {   // косые блики
                float gx = x + bw - bh * (1.5f - n * 0.4f);
                p.line(gx, y + bh * 0.88f, gx + bh * 0.6f, y + bh * 0.12f, bh * 0.035f, 0xFF8AD8, 0.5f);
            }
            float size = bh * 0.32f;
            p.text(b.label, x + (bw - Paint.textWidth(b.label, size)) / 2 + (b.icon.isEmpty() ? 0 : bh * 0.3f),
                    y + (bh - size) / 2, size, size * 0.16f, 0xFFFFFF);
            icon(p, b.icon, x + bh * 0.62f, y + bh / 2, bh * 0.22f);
        }
        paint(p);

        if (texture == null || tw != w || th != h) {
            tw = w;
            th = h;
            texture = new NativeImageBackedTexture(() -> "sder screen", new NativeImage(w, h, false));
            mc.getTextureManager().registerTexture(ID, texture);
        }
        NativeImage img = texture.getImage();
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) img.setColorArgb(x, y, p.px[y * w + x]);
        texture.upload();
    }

    private void icon(Paint p, String id, float x, float y, float s) {
        int c = 0xFF80CC;
        float r = s * 0.13f;
        switch (id) {
            case "compass" -> { p.ring(x, y, s, r, c); p.line(x - s * .4f, y + s * .4f, x + s * .4f, y - s * .4f, r * 1.8f, c, 1); }
            case "globe" -> { p.ring(x, y, s, r, c); p.line(x - s, y, x + s, y, r, c, 1); p.line(x, y - s, x, y + s, r, c, 1); }
            case "crown" -> {
                float[] v = {-1, .7f, -1, -.6f, -.45f, 0, 0, -.8f, .45f, 0, 1, -.6f, 1, .7f, -1, .7f};
                for (int i = 0; i + 3 < v.length; i += 2) p.line(x + v[i] * s, y + v[i + 1] * s, x + v[i + 2] * s, y + v[i + 3] * s, r, c, 1);
            }
            case "people" -> { p.ring(x - s * .2f, y - s * .45f, s * .4f, r, c); p.ring(x + s * .65f, y - s * .25f, s * .28f, r, c);
                p.line(x - s, y + s * .8f, x - s * .55f, y + s * .3f, r, c, 1); p.line(x - s * .55f, y + s * .3f, x + s * .15f, y + s * .3f, r, c, 1);
                p.line(x + s * .15f, y + s * .3f, x + s * .6f, y + s * .8f, r, c, 1); }
            case "gear" -> { p.ring(x, y, s * .35f, r, c); p.ring(x, y, s * .72f, r, c);
                for (int i = 0; i < 8; i++) { double a = i * Math.PI / 4;
                    p.line(x + (float) Math.cos(a) * s * .72f, y + (float) Math.sin(a) * s * .72f,
                            x + (float) Math.cos(a) * s, y + (float) Math.sin(a) * s, r * 1.6f, c, 1); } }
            case "power" -> { p.ring(x, y + s * .15f, s * .8f, r, c); p.line(x, y - s, x, y, r * 1.4f, c, 1); }
            default -> { }
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        for (Btn b : buttons) if (over(b, click.x(), click.y())) { b.run.run(); return true; }
        return super.mouseClicked(click, doubled);
    }
}
