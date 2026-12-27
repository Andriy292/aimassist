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

/** Выбор файлов ротации с телефона или вставка кода из буфера. */
public class RotationScreen extends Screen {
    private final Screen parent;
    private final List<Path> files = new ArrayList<>();
    private final Set<Path> chosen = new LinkedHashSet<>();
    private String pasted = "", status = "";
    private int page = 0;
    private static final int ROWS = 6, W = 230;

    public RotationScreen(Screen parent) {
        super(Text.literal("Rotation"));
        this.parent = parent;
    }

    private static Path folder() { return FabricLoader.getInstance().getConfigDir().resolve("sderalpha-rotations"); }

    @Override
    protected void init() {
        files.clear();
        try { Files.createDirectories(folder()); } catch (IOException ignored) { }
        for (Path dir : new Path[]{folder(), Path.of("/sdcard/Download"), Path.of("/storage/emulated/0/Download")}) {
            try (Stream<Path> s = Files.list(dir)) {
                s.filter(f -> f.toString().toLowerCase().matches(".*\\.(txt|json|java)"))
                        .filter(f -> files.stream().noneMatch(x -> x.getFileName().equals(f.getFileName())))
                        .sorted().forEach(files::add);
            } catch (Exception ignored) { }      // нет папки или доступа
        }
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
        Draw.round(c, x - 6, y - 2, x + W + 6, y + 212, 8, 0xE80E0B12);
        c.drawCenteredTextWithShadow(textRenderer, "Ротация: выбери файлы", width / 2, y + 4, 0xFFFF6EC7);
        for (int i = 0; i < ROWS && page * ROWS + i < files.size(); i++) {
            Path f = files.get(page * ROWS + i);
            btn(c, (chosen.contains(f) ? "[+] " : "") + f.getFileName(), x, y + 18 + i * 20, W, chosen.contains(f));
        }
        if (files.isEmpty()) c.drawCenteredTextWithShadow(textRenderer, "Файлов нет. Вставь код из буфера", width / 2, y + 60, 0xFFC0C0C0);
        btn(c, "<", x, y + 140, 40, false);
        btn(c, "Вставить код из буфера", x + 44, y + 140, W - 88, !pasted.isEmpty());
        btn(c, ">", x + W - 40, y + 140, 40, false);
        btn(c, "Готово", x, y + 162, W / 2 - 2, true);
        btn(c, "Стандартная", x + W / 2 + 2, y + 162, W / 2 - 2, false);
        c.drawCenteredTextWithShadow(textRenderer, textRenderer.trimToWidth(status.isEmpty()
                ? "Выбрано: " + chosen.size() + ", точек сейчас: " + Rotation.count() : status, W), width / 2, y + 190, 0xFFC0C0C0);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x() - x(), my = click.y() - y();
        if (mx < 0 || mx > W) return true;
        if (my >= 18 && my < 18 + ROWS * 20) {
            int i = page * ROWS + (int) (my - 18) / 20;
            if (i < files.size() && !chosen.remove(files.get(i))) chosen.add(files.get(i));
            status = "";
        } else if (my >= 140 && my < 158) {
            if (mx < 40) page = Math.max(0, page - 1);
            else if (mx > W - 40) { if ((page + 1) * ROWS < files.size()) page++; }
            else {
                pasted = client.keyboard.getClipboard();
                status = "Из буфера найдено точек: " + Rotation.parse(pasted).size();
            }
        } else if (my >= 162 && my < 180) {
            if (mx < W / 2.0) done();
            else { Rotation.reset(); close(); }
        }
        return true;
    }

    private void done() {
        StringBuilder all = new StringBuilder(pasted);
        for (Path f : chosen) {
            try {
                if (Files.size(f) < 200_000) all.append('\n').append(Files.readString(f));
            } catch (IOException e) { status = "Не читается: " + f.getFileName(); return; }
        }
        if (all.length() == 0) { close(); return; }
        if (!Rotation.load(all.toString())) { status = "Точек не нашёл. Нужно так: {0.8, 0.1, 0.2}"; return; }
        close();
    }

    @Override
    public void close() { client.setScreen(parent); }
}
