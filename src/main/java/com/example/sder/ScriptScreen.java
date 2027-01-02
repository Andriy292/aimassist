package com.example.sder;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Stream;

/** «Мои функции»: список скриптов, редактор, выбор файла и подсказка для нейросети. */
public class ScriptScreen extends Screen {
    private final Screen parent;
    private List<String> scripts = List.of();
    private List<Path> files = List.of();
    private Path dir = null;
    private int page = 0;
    private String status = "";
    private static final int W = 260, ROWS = 5;

    private static final String EXAMPLE = "-- автоходьба: идёт и прыгает через блоки\n"
            + "function tick()\n  sder.walk()\n  if sder.blocked() and sder.onGround() then sder.jump() end\nend\n\n"
            + "function hud()\n  sder.text(5, 100, \"Автоходьба\", 0xF06ACD)\nend\n";

    private static final String PROMPT = "Напиши скрипт на Lua 5.2 для моего мода. Доступна только таблица sder. "
            + "function tick() вызывается 20 раз в секунду, function hud() каждый кадр. "
            + "Внутри tick: sder.walk() back() left() right() jump() sneak() sprint() attack() use() держат кнопку на этот тик; "
            + "sder.look(yaw,pitch), sder.yaw(), sder.pitch(), sder.x(), sder.y(), sder.z(), sder.hp(), sder.onGround(), "
            + "sder.blocked(), sder.say(text), sder.particle(\"flame\"|\"heart\"|\"crit\"|\"magic\"|\"totem\",dx,dy,dz). "
            + "Внутри hud: sder.text(x,y,text,0xRRGGBB). Нельзя require, io, os. Задача: ";

    public ScriptScreen(Screen parent) {
        super(Text.literal("Scripts"));
        this.parent = parent;
    }

    @Override
    protected void init() { refresh(); }

    private void refresh() {
        scripts = Scripts.list();
        if (dir != null) {
            try (Stream<Path> s = Files.list(dir)) {
                files = s.filter(f -> !f.getFileName().toString().startsWith("."))
                        .sorted(Comparator.comparing((Path f) -> !Files.isDirectory(f)).thenComparing(Path::toString)).toList();
            } catch (IOException | SecurityException e) {
                files = List.of();
                status = "Нет доступа к этой папке";
            }
        }
        int n = dir == null ? scripts.size() : files.size();
        page = Math.max(0, Math.min(page, (n - 1) / ROWS));
    }

    private void save(String name, String code) {
        try {
            Files.writeString(Scripts.folder().resolve(name), code);
            Scripts.stop(name);
            status = "Сохранено: " + name + ". Нажми на него, чтобы включить";
        } catch (IOException e) { status = "Не получилось сохранить"; }
        dir = null;
        refresh();
    }

    private String freeName() {
        for (int i = 1; ; i++) if (!Files.exists(Scripts.folder().resolve("my" + i + ".lua"))) return "my" + i + ".lua";
    }

    private void edit(String name, String code) {
        client.setScreen(new CodeScreen(this, code, text -> save(name, text)));
    }

    private int x() { return (width - W) / 2; }
    private int y() { return Math.max(4, (height - 210) / 2); }

    private void btn(DrawContext c, String s, int x, int y, int w, boolean on) {
        Draw.round(c, x, y, x + w, y + 18, 5, on ? 0xF0803060 : 0xE0221A26);
        c.drawCenteredTextWithShadow(textRenderer, textRenderer.trimToWidth(s, w - 6), x + w / 2, y + 5, 0xFFFFFFFF);
    }

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        int x = x(), y = y();
        Draw.round(c, x - 6, y - 2, x + W + 6, y + 212, 8, 0xF00E0B12);
        c.drawCenteredTextWithShadow(textRenderer, dir == null ? "Мои функции (Lua)" : textRenderer.trimToWidth(dir.toString(), W),
                width / 2, y + 4, 0xFFFF6EC7);
        int n = dir == null ? scripts.size() : files.size();
        for (int i = 0; i < ROWS && page * ROWS + i < n; i++) {
            int row = y + 18 + i * 20;
            if (dir == null) {
                String s = scripts.get(page * ROWS + i);
                btn(c, (Scripts.on(s) ? "[ВКЛ] " : "") + s, x, row, W - 84, Scripts.on(s));
                btn(c, "Код", x + W - 82, row, 60, false);
                btn(c, "X", x + W - 20, row, 20, false);
            } else {
                Path f = files.get(page * ROWS + i);
                btn(c, (Files.isDirectory(f) ? "[папка] " : "") + f.getFileName(), x, row, W, false);
            }
        }
        btn(c, "<", x, y + 120, 40, false);
        btn(c, ">", x + W - 40, y + 120, 40, false);
        if (dir == null) {
            btn(c, "Создать", x, y + 142, W / 2 - 2, true);
            btn(c, "Выбрать файл", x + W / 2 + 2, y + 142, W / 2 - 2, false);
            btn(c, "Скопировать задание для нейросети", x, y + 164, W, false);
        } else {
            btn(c, "Папка выше", x, y + 142, W / 2 - 2, false);
            btn(c, "Download", x + W / 2 + 2, y + 142, W / 2 - 2, false);
        }
        btn(c, "Назад", x + 60, y + 120, W - 120, false);
        String msg = !Scripts.error.isEmpty() ? Scripts.error : status;
        c.drawCenteredTextWithShadow(textRenderer, textRenderer.trimToWidth(msg, W), width / 2, y + 192, 0xFFC0C0C0);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x() - x(), my = click.y() - y();
        if (mx < 0 || mx > W) return true;
        int n = dir == null ? scripts.size() : files.size();
        if (my >= 18 && my < 18 + ROWS * 20) {
            int i = page * ROWS + (int) (my - 18) / 20;
            if (i < n) row(i, mx);
        } else if (my >= 120 && my < 138) {
            if (mx < 40) page--;
            else if (mx > W - 40) page++;
            else if (dir != null) { dir = null; page = 0; }
            else close();
        } else if (my >= 142 && my < 160) {
            status = "";
            if (dir == null) {
                if (mx < W / 2.0) { edit(freeName(), EXAMPLE); return true; }
                dir = Path.of("/sdcard/Download");
                if (!Files.isDirectory(dir)) dir = Path.of(System.getProperty("user.home"));
            } else if (mx < W / 2.0) {
                if (dir.getParent() != null) dir = dir.getParent();
            } else dir = Path.of("/sdcard/Download");
            page = 0;
        } else if (dir == null && my >= 164 && my < 182) {
            client.keyboard.setClipboard(PROMPT);
            status = "Скопировано. Вставь в нейросеть и допиши задачу";
        }
        refresh();
        return true;
    }

    private void row(int i, double mx) {
        status = "";
        Scripts.error = "";
        try {
            if (dir != null) {
                Path f = files.get(i);
                if (Files.isDirectory(f)) { dir = f; page = 0; }
                else if (Files.size(f) < 100_000) {
                    String name = f.getFileName().toString().replaceAll("\\.[^.]*$", "") + ".lua";
                    save(name, Files.readString(f));
                }
                return;
            }
            String s = scripts.get(i);
            if (mx > W - 20) { Scripts.stop(s); Files.delete(Scripts.folder().resolve(s)); }
            else if (mx > W - 82) edit(s, Files.readString(Scripts.folder().resolve(s)));
            else if (Scripts.on(s)) Scripts.stop(s);
            else Scripts.start(s);
        } catch (IOException e) { status = "Ошибка чтения файла"; }
    }

    @Override
    public void close() { client.setScreen(parent); }
}
