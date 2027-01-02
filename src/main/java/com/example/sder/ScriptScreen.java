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
    private static final int W = 270, ROWS = 5;

    private static final String EXAMPLE = "-- автоходьба: идёт и прыгает через блоки\n"
            + "function tick()\n  sder.walk()\n  if sder.blocked() and sder.onGround() then sder.jump() end\nend\n\n"
            + "function hud()\n  sder.text(5, 100, \"Автоходьба\", 0xF06ACD)\nend\n";

    static final String PROMPT = "Напиши скрипт на Lua 5.2 для моего мода. Доступна только таблица sder. "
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
        client.setScreen(new EditorScreen(this, name.replaceAll("\\.lua$", ""), code, this::save));
    }

    private int x() { return (width - W) / 2; }
    private int y() { return Math.max(4, (height - 210) / 2); }

    private void btn(DrawContext c, String label, int x, int y, int w, int color) {
        R.round(c, x, y, w, 18, 6, color);
        while (label.length() > 1 && R.width(label, 7) > w - 8) label = label.substring(0, label.length() - 1);
        R.text(c, label, x + (w - R.width(label, 7)) / 2, y + 6, 7, 0xFFFFFFFF);
    }

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        R.k = client.getWindow().getFramebufferWidth() / (float) width;
        int x = x(), y = y(), grey = 0xFF26262F;
        R.round(c, x - 7, y - 3, W + 14, 214, 10, 0xFF23232B);
        R.round(c, x - 6, y - 2, W + 12, 212, 9, 0xFF0D0D11);
        String title = dir == null ? "Мои функции" : dir.toString();
        R.text(c, title, x + 2, y + 5, 8, 0xFFFFFFFF);
        int n = dir == null ? scripts.size() : files.size();
        for (int i = 0; i < ROWS && page * ROWS + i < n; i++) {
            int row = y + 18 + i * 20;
            if (dir == null) {
                String s = scripts.get(page * ROWS + i);
                boolean on = Scripts.on(s);
                btn(c, s, x, row, W - 136, grey);
                btn(c, on ? "Выключить" : "Активировать", x + W - 134, row, 64, on ? 0xFF2E86D8 : 0xFF2E8A50);
                btn(c, "Код", x + W - 68, row, 24, grey);
                btn(c, "Удалить", x + W - 42, row, 42, 0xFF8A2438);
            } else {
                Path f = files.get(page * ROWS + i);
                btn(c, (Files.isDirectory(f) ? "[папка] " : "") + f.getFileName(), x, row, W, grey);
            }
        }
        if (n == 0) R.text(c, "Пока пусто", x + 100, y + 60, 7, 0xFF7C7C88);
        btn(c, "<", x, y + 120, 40, grey);
        btn(c, "Назад", x + 60, y + 120, W - 120, grey);
        btn(c, ">", x + W - 40, y + 120, 40, grey);
        if (dir == null) {
            btn(c, "Создать файл", x, y + 142, W / 2 - 2, 0xFFB03058);
            btn(c, "Выбрать файл", x + W / 2 + 2, y + 142, W / 2 - 2, 0xFF6A3CC8);
            btn(c, "Открыть папку в Файлах", x, y + 164, W, 0xFF2E5C9E);
        } else {
            btn(c, "Папка выше", x, y + 142, W / 2 - 2, grey);
            btn(c, "Download", x + W / 2 + 2, y + 142, W / 2 - 2, grey);
        }
        R.text(c, !Scripts.error.isEmpty() ? Scripts.error : status, x + 2, y + 192, 6, 0xFFB4B4C0);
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
                if (mx < W / 2.0) { edit(freeName(), ""); return true; }
                dir = Path.of("/sdcard/Download");
                if (!Files.isDirectory(dir)) dir = Path.of(System.getProperty("user.home"));
            } else if (mx < W / 2.0) {
                if (dir.getParent() != null) dir = dir.getParent();
            } else dir = Path.of("/sdcard/Download");
            page = 0;
        } else if (dir == null && my >= 164 && my < 182) {
            try {
                net.minecraft.util.Util.getOperatingSystem().open(Scripts.folder().toFile());
                status = "Если не открылось: клади файлы в config/sderalpha-scripts";
            } catch (Exception e) { status = "Лаунчер не даёт открыть приложение"; }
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
            if (mx > W - 43) { Scripts.stop(s); Files.delete(Scripts.folder().resolve(s)); }
            else if (mx > W - 69) edit(s, Files.readString(Scripts.folder().resolve(s)));
            else if (Scripts.on(s)) Scripts.stop(s);
            else Scripts.start(s);
        } catch (IOException e) { status = "Ошибка чтения файла"; }
    }

    @Override
    public void close() { client.setScreen(parent); }
}
