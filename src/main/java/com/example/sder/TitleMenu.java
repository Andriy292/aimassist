package com.example.sder;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.realms.gui.screen.RealmsMainScreen;

public class TitleMenu extends PinkScreen {
    public TitleMenu() { super("Sder Client"); }

    private int rowH() { return Math.min(26, (height - 70) / 5 - 4); }

    @Override
    protected void init() {
        int w = Math.min(260, width - 40), x = (width - w) / 2, h = rowH(), y = 64;
        button("Singleplayer", "compass", x, y, w, h, () -> client.setScreen(new SelectWorldScreen(this)));
        button("Multiplayer", "globe", x, y += h + 4, w, h, () -> client.setScreen(new MultiplayerScreen(this)));
        button("Minecraft Realms", "crown", x, y += h + 4, w, h, () -> client.setScreen(new RealmsMainScreen(this)));
        button("Alt Manager", "people", x, y += h + 4, w, h, () -> client.setScreen(new AltScreen(this)));
        y += h + 4;
        button("Options...", "gear", x, y, w / 2 - 2, h, () -> client.setScreen(new OptionsScreen(this, client.options)));
        button("Quit Game", "power", x + w / 2 + 2, y, w / 2 - 2, h, () -> client.scheduleStop());
    }

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        super.render(c, mx, my, delta);
        String t = "SDER CLIENT";
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(width / 2f - textRenderer.getWidth(t) * 1.5f, 14);
        c.getMatrices().scale(3f, 3f);
        c.drawText(textRenderer, t, 1, 1, 0xFF7A1050, false);
        c.drawText(textRenderer, t, 0, 0, 0xFFFF6EC7, false);
        c.getMatrices().popMatrix();
        c.drawCenteredTextWithShadow(textRenderer, "V9 ALPHA", width / 2, 46, 0xFFFFC0E8);
    }

    @Override
    public boolean shouldCloseOnEsc() { return false; }
}
