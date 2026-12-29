package com.example.sder;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Stream;

/** Вкладки с ротациями (вставленный код или файлы) и свой проводник по телефону. */
public class RotationScreen extends Screen {
    private final Screen parent;
    private final List<Path> list = new ArrayList<>();
    private static final Set<String> chosen = new LinkedHashSet<>();
    private Path dir = null;       // null = экран вкладок, иначе открыта папка
    private String status = "";
    private int page = 0;
    private static final int ROWS = 6, W = 240;

    public RotationScreen(Screen parent) {
        super(Text.literal("Rotation"));
        this.parent = parent;
    }

    private static Path tabs() { return FabricLoader.getInstance().getConfigDir().resolve("sderalpha-rotations"); }

    @Override
    protected void init() { refresh(); }

    private void refresh() {
        list.clear();
        Path from = dir == null ? tabs() : dir;
        try {
            if (dir == null) Files.createDirectories(from);
            try (Stream<Path> s = Files.list(from)) {
                s.filter(f -> !f.getFileName().toString().startsWith("."))
                        .filter(f -> Files.isDirectory(f) ? dir != null
                                : dir != null || f.toString().toLowerCase().matches(".*\\.(txt|json|java)"))
                        .sorted(Comparator.comparing((Path f) -> !Files.isDirectory(f))
                                .thenComparing(f -> f.getFileName().toString().toLowerCase()))
                        .forEach(list::add);
            }
        } catch (IOException | SecurityException e) {
            status = "Нет доступа к этой папке";
        }
        page = Math.max(0, Math.min(page, (list.size() - 1) / ROWS));
    }

    /** Свободное имя для новой вкладки. */
    private static Path free(String name) {
        Path f = tabs().resolve(name);
        for (int i = 2; Files.exists(f); i++) f = tabs().resolve(i + "_" + name);
        return f;
    }

    /** Новая вкладка применяется сразу. */
    private void addTab(String name, String code) {
        if (!Rotation.load(code)) {
            status = "Нет команд. Пример: speed=20";
            return;
        }
        try {
            Path f = free(name);
            Files.writeString(f, code);
            chosen.clear();
            chosen.add(f.getFileName().toString());
            dir = null;
            page = 0;
            status = "Применено! Точек: " + Rotation.count();
        } catch (IOException e) { status = "Применено, но не сохранено"; }
    }

    private int x() { return (width - W) / 2; }
    private int y() { return Math.max(4, (height - 212) / 2); }

    private void btn(DrawContext c, String s, int x, int y, int w, boolean on) {
        Draw.round(c, x, y, x + w, y + 18, 5, on ? 0xF0803060 : 0xE0221A26);
        c.drawCenteredTextWithShadow(textRenderer, textRenderer.trimToWidth(s, w - 6), x + w / 2, y + 5, 0xFFFFFFFF);
    }

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        int x = x(), y = y();
        Draw.round(c, x - 6, y - 2, x + W + 6, y + 212, 8, 0xE80E0B12);
        String title = dir == null ? "Вкладки ротации" : textRenderer.trimToWidth(dir.toString(), W);
        c.drawCenteredTextWithShadow(textRenderer, title, width / 2, y + 4, 0xFFFF6EC7);
        for (int i = 0; i < ROWS && page * ROWS + i < list.size(); i++) {
            Path f = list.get(page * ROWS + i);
            String name = f.getFileName().toString();
            if (dir == null) {
                btn(c, (chosen.contains(name) ? "[+] " : "") + name, x, y + 18 + i * 20, W - 22, chosen.contains(name));
                btn(c, "X", x + W - 20, y + 18 + i * 20, 20, false);
            } else btn(c, (Files.isDirectory(f) ? "[папка] " : "") + name, x, y + 18 + i * 20, W, false);
        }
        if (list.isEmpty()) c.drawCenteredTextWithShadow(textRenderer,
                dir == null ? "Пусто. Напиши код или открой файл" : "Нет подходящих файлов", width / 2, y + 60, 0xFFC0C0C0);
        btn(c, "<", x, y + 140, 40, false);
        btn(c, dir == null ? "Написать код" : "Назад", x + 44, y + 140, W - 88, false);
        btn(c, ">", x + W - 40, y + 140, 40, false);
        if (dir == null) {
            btn(c, "Файлы", x, y + 162, W / 3 - 2, false);
            btn(c, "Готово", x + W / 3 + 1, y + 162, W / 3 - 2, true);
            btn(c, "Стандарт", x + W * 2 / 3 + 2, y + 162, W / 3 - 2, false);
        } else {
            btn(c, "На папку выше", x, y + 162, W / 2 - 2, false);
            btn(c, "Download", x + W / 2 + 2, y + 162, W / 2 - 2, false);
        }
        c.drawCenteredTextWithShadow(textRenderer, textRenderer.trimToWidth(status.isEmpty()
                ? "Выбрано: " + chosen.size() + ", точек сейчас: " + Rotation.count() : status, W), width / 2, y + 190, 0xFFC0C0C0);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x() - x(), my = click.y() - y();
        if (mx < 0 || mx > W) return true;
        if (my >= 18 && my < 18 + ROWS * 20) {
            int i = page * ROWS + (int) (my - 18) / 20;
            if (i < list.size()) tap(list.get(i), mx);
        } else if (my >= 140 && my < 158) {
            if (mx < 40) page = Math.max(0, page - 1);
            else if (mx > W - 40) { if ((page + 1) * ROWS < list.size()) page++; }
            else if (dir == null) { client.setScreen(new CodeScreen(this, code -> addTab("code.txt", code))); return true; }
            else { dir = null; page = 0; }
            refresh();
        } else if (my >= 162 && my < 180) {
            status = "";
            if (dir == null) {
                if (mx < W / 3.0) { dir = Path.of("/sdcard"); if (!Files.isDirectory(dir)) dir = Path.of(System.getProperty("user.home")); page = 0; }
                else if (mx < W * 2 / 3.0) done();
                else { Rotation.reset(); close(); }
            } else {
                if (mx < W / 2.0) { if (dir.getParent() != null) dir = dir.getParent(); }
                else dir = Path.of("/sdcard/Download");
                page = 0;
            }
            refresh();
        }
        return true;
    }

    private void tap(Path f, double mx) {
        status = "";
        String name = f.getFileName().toString();
        try {
            if (dir == null) {
                if (mx > W - 22) { Files.delete(f); chosen.remove(name); }     // удаляется только копия во вкладках
                else if (!chosen.remove(name)) chosen.add(name);
            } else if (Files.isDirectory(f)) {
                dir = f;
                page = 0;
            } else if (Files.size(f) < 200_000) addTab(name, Files.readString(f));
            else status = "Файл слишком большой";
        } catch (IOException e) { status = "Не читается: " + name; }
        refresh();
    }

    private void done() {
        StringBuilder all = new StringBuilder();
        for (String name : chosen) {
            try { all.append(Files.readString(tabs().resolve(name))).append('\n'); }
            catch (IOException ignored) { }
        }
        if (all.length() == 0) { close(); return; }
        if (Rotation.load(all.toString())) close();
    }

    @Override
    public void close() { client.setScreen(parent); }
}
