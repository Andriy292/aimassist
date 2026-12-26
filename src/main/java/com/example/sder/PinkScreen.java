package com.example.sder;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/** Основа наших экранов: свои розовые кнопки вместо кнопок Minecraft. */
public abstract class PinkScreen extends Screen {
    private record Btn(String label, String icon, int x, int y, int w, int h, Runnable run) {
        boolean hit(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private final List<Btn> buttons = new ArrayList<>();

    protected PinkScreen(String title) { super(Text.literal(title)); }

    @Override
    protected void clearAndInit() {
        buttons.clear();
        super.clearAndInit();
    }

    protected void button(String label, String icon, int x, int y, int w, int h, Runnable run) {
        buttons.add(new Btn(label, icon, x, y, w, h, run));
    }

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        c.fillGradient(0, 0, width, height, 0x30201030, 0x80100818);
        for (Btn b : buttons) {
            boolean hover = b.hit(mx, my);
            Draw.round(c, b.x - 1, b.y - 1, b.x + b.w + 1, b.y + b.h + 1, 5, hover ? 0xFFFF8AD8 : 0xC0F06ACD);
            Draw.round(c, b.x, b.y, b.x + b.w, b.y + b.h, 5, hover ? 0xE0603050 : 0xD0322230);
            // косые блики у краёв
            for (int i = 0; i < 2; i++) {
                int gx = b.x + b.w - 30 + i * 9;
                Draw.line(c, gx, b.y + b.h - 2, gx + 14, b.y + 2, 0x90FF70C8);
                Draw.line(c, b.x + 24 + i * 9, b.y + 2, b.x + 14 + i * 9, b.y + 10, 0x60FF70C8);
            }
            icon(c, b.icon, b.x + 14, b.y + b.h / 2);
            c.drawCenteredTextWithShadow(textRenderer, b.label, b.x + b.w / 2 + (b.icon.isEmpty() ? 0 : 5), b.y + b.h / 2 - 4, 0xFFFFFFFF);
        }
        super.render(c, mx, my, delta);   // поля ввода
    }

    private void icon(DrawContext c, String id, int x, int y) {
        int p = 0xFFFF80CC;
        switch (id) {
            case "compass" -> { ring(c, x, y, 6, p); Draw.line(c, x - 2, y + 2, x + 3, y - 3, p); }
            case "globe" -> { ring(c, x, y, 6, p); Draw.line(c, x - 6, y, x + 6, y, p); Draw.line(c, x, y - 6, x, y + 6, p); }
            case "crown" -> {
                Draw.line(c, x - 6, y + 4, x + 6, y + 4, p); Draw.line(c, x - 6, y + 4, x - 6, y - 4, p);
                Draw.line(c, x - 6, y - 4, x - 3, y, p); Draw.line(c, x - 3, y, x, y - 5, p);
                Draw.line(c, x, y - 5, x + 3, y, p); Draw.line(c, x + 3, y, x + 6, y - 4, p); Draw.line(c, x + 6, y - 4, x + 6, y + 4, p);
            }
            case "people" -> { ring(c, x - 2, y - 3, 3, p); ring(c, x + 4, y - 2, 2, p);
                Draw.line(c, x - 7, y + 6, x - 4, y + 2, p); Draw.line(c, x - 4, y + 2, x + 1, y + 2, p); Draw.line(c, x + 1, y + 2, x + 4, y + 6, p); }
            case "gear" -> { ring(c, x, y, 3, p);
                for (int i = 0; i < 8; i++) { double a = i * Math.PI / 4;
                    Draw.line(c, x + Math.cos(a) * 4, y + Math.sin(a) * 4, x + Math.cos(a) * 7, y + Math.sin(a) * 7, p); } }
            case "power" -> { ring(c, x, y + 1, 5, p); Draw.line(c, x, y - 7, x, y, p); }
            default -> { }
        }
    }

    private void ring(DrawContext c, int x, int y, int r, int color) {
        for (int i = 0; i < 10; i++) {
            double a = i * Math.PI / 5, b = (i + 1) * Math.PI / 5;
            Draw.line(c, x + Math.cos(a) * r, y + Math.sin(a) * r, x + Math.cos(b) * r, y + Math.sin(b) * r, color);
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        for (Btn b : buttons) if (b.hit(click.x(), click.y())) { b.run.run(); return true; }
        return super.mouseClicked(click, doubled);
    }
}
