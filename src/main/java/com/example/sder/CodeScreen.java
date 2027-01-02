package com.example.sder;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.EditBoxWidget;
import net.minecraft.text.Text;

import java.util.function.Consumer;

/** Большое поле: код пишется или вставляется прямо в игре. */
public class CodeScreen extends Screen {
    private final Screen parent;
    private final Consumer<String> done;
    private EditBoxWidget box;
    private String text = "speed=30\nheight=0.6\nside=0\nspin=0\nevery=100\nhold=2\n";

    public CodeScreen(Screen parent, Consumer<String> done) {
        super(Text.literal("Code"));
        this.parent = parent;
        this.done = done;
    }

    public CodeScreen(Screen parent, String start, Consumer<String> done) {
        this(parent, done);
        text = start;
    }

    @Override
    protected void init() {
        if (box != null) text = box.getText();
        int w = Math.min(360, width - 16), x = (width - w) / 2;
        box = EditBoxWidget.builder().x(x).y(20).placeholder(Text.literal("Пиши или вставляй код сюда"))
                .build(textRenderer, w, height - 50, Text.literal("Code"));
        box.setMaxLength(30000);
        box.setText(text);
        addDrawableChild(box);
        setInitialFocus(box);
        addDrawableChild(ButtonWidget.builder(Text.literal("Сохранить"), b -> {
            client.setScreen(parent);
            done.accept(box.getText());
        }).dimensions(x, height - 26, w / 2 - 2, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Отмена"), b -> close())
                .dimensions(x + w / 2 + 2, height - 26, w / 2 - 2, 20).build());
    }

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        super.render(c, mx, my, delta);
        c.drawCenteredTextWithShadow(textRenderer, "Редактор кода", width / 2, 7, 0xFFFF6EC7);
    }

    @Override
    public void close() { client.setScreen(parent); }
}
