package com.example.sder;

import com.example.sder.mixin.SessionAccessor;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.session.Session;
import net.minecraft.text.Text;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

/** Новый офлайн-аккаунт: ввёл ник, нажал Done. Лицензионные сервера такой ник не пускают. */
public class AltScreen extends PinkScreen {
    private final Screen parent;
    private TextFieldWidget name;
    private String error = "";

    public AltScreen(Screen parent) {
        super("Alt Manager");
        this.parent = parent;
    }

    @Override
    protected void init() {
        int w = 180, x = (width - w) / 2, y = height / 2 - 20;
        name = new TextFieldWidget(textRenderer, x + 8, y + 7, w - 16, 12, Text.literal("Nick"));
        name.setDrawsBackground(false);
        name.setMaxLength(16);
        name.setText(client.getSession().getUsername());
        addDrawableChild(name);
        setInitialFocus(name);
        button("Done", "", x, y + 34, w, 22, this::done);
    }

    private void done() {
        String nick = name.getText().trim();
        if (!nick.matches("[A-Za-z0-9_]{3,16}")) {
            error = "Ник: 3-16 символов, латиница, цифры и _";
            return;
        }
        if (!nick.equals(client.getSession().getUsername())) {
            UUID id = UUID.nameUUIDFromBytes(("OfflinePlayer:" + nick).getBytes(StandardCharsets.UTF_8));
            ((SessionAccessor) client).sder$setSession(new Session(nick, id, "0", Optional.empty(), Optional.empty()));
        }
        client.setScreen(parent);
    }

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        int x = (width - 180) / 2, y = height / 2 - 20;
        Draw.round(c, x - 1, y - 1, x + 181, y + 25, 5, 0xC0F06ACD);
        Draw.round(c, x, y, x + 180, y + 24, 5, 0xE0181018);
        super.render(c, mx, my, delta);
        c.drawCenteredTextWithShadow(textRenderer, "Новый аккаунт", width / 2, y - 16, 0xFFFF6EC7);
        c.drawCenteredTextWithShadow(textRenderer, error, width / 2, y + 62, 0xFFFF6060);
    }

    @Override
    public void close() { client.setScreen(parent); }
}
