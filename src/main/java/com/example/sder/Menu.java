package com.example.sder;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.function.BooleanSupplier;

public class Menu extends Screen {
    public Menu() { super(Text.literal("Sder alpha")); }

    @Override
    protected void init() {
        toggle("Trigger Bot", height / 2 - 22, () -> Sder.triggerBot, () -> Sder.triggerBot = !Sder.triggerBot);
        toggle("Auto Totem", height / 2 + 2, () -> Sder.autoTotem, () -> Sder.autoTotem = !Sder.autoTotem);
    }

    private void toggle(String name, int y, BooleanSupplier on, Runnable flip) {
        addDrawableChild(ButtonWidget.builder(label(name, on), b -> {
            flip.run();
            b.setMessage(label(name, on));
        }).dimensions(width / 2 - 75, y, 150, 20).build());
    }

    private static Text label(String name, BooleanSupplier on) {
        return Text.literal(name + ": " + (on.getAsBoolean() ? "ON" : "OFF"));
    }

    @Override
    public boolean shouldPause() { return false; }
}
