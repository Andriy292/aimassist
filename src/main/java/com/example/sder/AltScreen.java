package com.example.sder;

import com.example.sder.mixin.SessionAccessor;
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
        begin();
        String keep = name == null ? client.getSession().getUsername() : name.getText();
        name = new TextFieldWidget(textRenderer, 0, 0, 100, 12, Text.literal("Nick"));
        name.setMaxLength(16);
        name.setText(keep);
        addSelectableChild(name);      // только ввод: буквы рисуем сами
        setInitialFocus(name);
        button("Done", "", 0.35f, 0.56f, 0.3f, 0.11f, this::done);
    }

    @Override
    protected String key() { return name.getText() + error; }

    @Override
    protected void paint(Paint p) {
        float s = p.h * 0.055f;
        p.text("NEW ACCOUNT", (p.w - Paint.textWidth("NEW ACCOUNT", s)) / 2, p.h * 0.27f, s, s * 0.18f, 0xFF80CC);
        p.panel(p.w * 0.3f, p.h * 0.39f, p.w * 0.4f, p.h * 0.11f, p.h * 0.022f, 0x181018, 0.92f, 0xFF5FBF, 0.3f);
        String n = name.getText();
        float ns = p.h * 0.042f, nx = (p.w - Paint.textWidth(n, ns)) / 2;
        p.text(n, nx, p.h * 0.424f, ns, ns * 0.14f, 0xFFFFFF);
        float cx = nx + Math.max(0, Paint.textWidth(n, ns)) + ns * 0.4f;
        p.line(cx, p.h * 0.415f, cx, p.h * 0.475f, ns * 0.06f, 0xFF80CC, 1);
        if (!error.isEmpty()) {
            float e = p.h * 0.028f;
            p.text(error, (p.w - Paint.textWidth(error, e)) / 2, p.h * 0.71f, e, e * 0.16f, 0xFF7070);
        }
    }

    private void done() {
        String nick = name.getText().trim();
        if (!nick.matches("[A-Za-z0-9_]{3,16}")) {
            error = "USE 3 16 LETTERS A Z 0 9 _";
            return;
        }
        if (!nick.equals(client.getSession().getUsername())) {
            UUID id = UUID.nameUUIDFromBytes(("OfflinePlayer:" + nick).getBytes(StandardCharsets.UTF_8));
            ((SessionAccessor) client).sder$setSession(new Session(nick, id, "0", Optional.empty(), Optional.empty()));
        }
        client.setScreen(parent);
    }

    @Override
    public void close() { client.setScreen(parent); }
}
