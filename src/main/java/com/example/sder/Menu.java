package com.example.sder;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** Меню колонками. */
public class Menu extends Screen {
    private static final String[] TABS = {"Combat", "Visual", "Misc"};

    public Menu() { super(Text.literal("Sder alpha")); }

    private int colW() { return Math.min(110, (width - 16) / TABS.length); }
    private int left() { return (width - colW() * TABS.length) / 2; }

    @Override
    protected void init() {
        for (int c = 0; c < TABS.length; c++) {
            int y = 40;
            for (Mod m : Mod.values()) {
                if (!m.tab.equals(TABS[c])) continue;
                addDrawableChild(ButtonWidget.builder(label(m), b -> {
                    m.flip();
                    b.setMessage(label(m));
                }).dimensions(left() + c * colW() + 2, y, colW() - 4, 18).build());
                y += 20;
            }
        }
    }

    private static Text label(Mod m) {
        return Text.literal((m.on ? "§d" : "§7") + m.title);
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        for (int c = 0; c < TABS.length; c++) {
            int x = left() + c * colW();
            ctx.fill(x + 1, 22, x + colW() - 1, 40 + 7 * 20 + 4, 0xD80E0B12);
        }
        super.render(ctx, mx, my, delta);
        for (int c = 0; c < TABS.length; c++)
            ctx.drawTextWithShadow(textRenderer, TABS[c], left() + c * colW() + 7, 28, 0xFFFFFFFF);
    }

    @Override
    public boolean shouldPause() { return false; }
}
