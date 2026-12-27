package com.example.sder;

import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.realms.gui.screen.RealmsMainScreen;

public class TitleMenu extends PinkScreen {
    public TitleMenu() { super("Sder Client"); }

    @Override
    protected void init() {
        begin();
        float x = 0.27f, w = 0.46f, h = 0.095f;
        button("Singleplayer", "compass", x, 0.34f, w, h, () -> client.setScreen(new SelectWorldScreen(this)));
        button("Multiplayer", "globe", x, 0.455f, w, h, () -> client.setScreen(new MultiplayerScreen(this)));
        button("Minecraft Realms", "crown", x, 0.57f, w, h, () -> client.setScreen(new RealmsMainScreen(this)));
        button("Alt Manager", "people", x, 0.685f, w, h, () -> client.setScreen(new AltScreen(this)));
        button("Options", "gear", x, 0.8f, w / 2 - 0.006f, h, () -> client.setScreen(new OptionsScreen(this, client.options)));
        button("Quit Game", "power", x + w / 2 + 0.006f, 0.8f, w / 2 - 0.006f, h, () -> client.scheduleStop());
    }

    @Override
    protected void paint(Paint p) {
        float size = p.h * 0.11f, y = p.h * 0.11f;
        String t = "SDER CLIENT";
        float x = (p.w - Paint.textWidth(t, size)) / 2;
        p.text(t, x, y + size * 0.06f, size, size * 0.27f, 0x7A1050);
        p.text(t, x, y, size, size * 0.22f, 0xFF5FBF);
        p.text(t, x, y - size * 0.02f, size, size * 0.07f, 0xFFC8EC);
        float s = p.h * 0.035f;
        p.text("V9 ALPHA", (p.w - Paint.textWidth("V9 ALPHA", s)) / 2, p.h * 0.255f, s, s * 0.15f, 0xFFD0EC);
    }

    @Override
    public boolean shouldCloseOnEsc() { return false; }
}
