package com.example.sder;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;

import java.util.function.BiConsumer;

/** Свой редактор кода: имя файла, код целиком из буфера, задание для нейросети. */
public class EditorScreen extends Screen {
    private final Screen parent;
    private final BiConsumer<String, String> save;
    private final StringBuilder code, name, task = new StringBuilder();
    private StringBuilder focus;
    private int cursor;
    private float scrollY = 0, scrollX = 0;
    private double lastX, lastY, startX, startY;
    private boolean moved, busy = false;
    private String status = "";
    private static final int LINE = 10;

    public EditorScreen(Screen parent, String fileName, String text, BiConsumer<String, String> save) {
        super(Text.literal("Editor"));
        this.parent = parent;
        this.save = save;
        this.name = new StringBuilder(fileName);
        this.code = new StringBuilder(text);
        focus = code;
        cursor = code.length();
    }

    private int left() { return 6; }
    private int w() { return width - 12; }
    private int codeTop() { return 54; }
    private int codeBottom() { return height - 16; }

    private void button(DrawContext c, String label, int x, int y, int bw, int color) {
        R.round(c, x, y, bw, 18, 6, color);
        R.text(c, label, x + (bw - R.width(label, 7)) / 2, y + 6, 7, 0xFFFFFFFF);
    }

    private void field(DrawContext c, StringBuilder f, String hint, int x, int y, int fw) {
        R.round(c, x, y, fw, 18, 6, focus == f ? 0xFF2C2C3A : 0xFF1A1A22);
        String s = f.toString() + (focus == f ? "_" : "");
        while (s.length() > 1 && R.width(s, 7) > fw - 12) s = s.substring(1);
        R.text(c, f.isEmpty() && focus != f ? hint : s, x + 6, y + 6, 7, f.isEmpty() && focus != f ? 0xFF7C7C88 : 0xFFFFFFFF);
    }

    @Override
    public void renderBackground(DrawContext c, int mx, int my, float delta) { }

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        R.k = MinecraftClient.getInstance().getWindow().getFramebufferWidth() / (float) width;
        c.fill(0, 0, width, height, 0xF50D0D11);
        int x = left(), q = (w() - 12) / 4;
        field(c, name, "Имя файла", x, 5, q);
        button(c, "Вставить", x + q + 4, 5, q, 0xFF2E5C9E);
        button(c, "Создать файл", x + (q + 4) * 2, 5, q, 0xFFB03058);
        button(c, "Назад", x + (q + 4) * 3, 5, q, 0xFF26262F);

        field(c, task, "Задание для нейросети: что должен делать скрипт", x, 27, w() - q * 2 - 8);
        button(c, busy ? "Думает..." : "ИИ напишет", x + w() - q * 2 - 4, 27, q, 0xFF6A3CC8);
        button(c, Ai.key().isEmpty() ? "Вставить ключ" : "Новый ключ", x + w() - q, 27, q, 0xFF26262F);

        int top = codeTop(), bottom = codeBottom();
        R.round(c, x, top - 3, w(), bottom - top + 4, 8, 0xFF141419);
        String[] lines = code.toString().split("\n", -1);
        c.enableScissor(x, top, x + w(), bottom);
        int cLine = 0, cCol = 0;
        for (int i = 0; i < cursor; i++) {
            if (code.charAt(i) == '\n') { cLine++; cCol = 0; } else cCol++;
        }
        int first = Math.max(0, (int) (scrollY / LINE));
        for (int i = first; i < lines.length; i++) {
            int y = top + 2 + i * LINE - (int) scrollY;
            if (y > bottom) break;
            String line = lines[i];
            int lx = x + 26 - (int) scrollX;
            c.enableScissor(x + 24, top, x + w(), bottom);
            R.text(c, line, lx, y, 7, line.trim().startsWith("--") ? 0xFF6AA86A : 0xFFE6E6F0);
            if (focus == code && i == cLine && System.currentTimeMillis() % 900 < 550) {
                int cx = lx + R.width(line.substring(0, Math.min(cCol, line.length())), 7);
                c.fill(cx, y - 2, cx + 1, y + 9, 0xFFF06ACD);
            }
            c.disableScissor();
            R.text(c, "" + (i + 1), x + 5, y, 6, 0xFF5C5C6A);
        }
        c.disableScissor();
        R.text(c, status.isEmpty() ? "Строк: " + lines.length + ", символов: " + code.length() : status,
                x + 2, height - 11, 6, 0xFFB4B4C0);
    }

    private void insert(String s) {
        s = s.replace("\r", "").replace("\t", "  ");
        if (focus == code) {
            if (code.length() + s.length() > 60000) { status = "Слишком много кода"; return; }
            code.insert(cursor, s);
            cursor += s.length();
        } else if (focus.length() + s.length() < 300) focus.append(s.replace("\n", " "));
    }

    private void create() {
        String n = name.toString().trim().replaceAll("[^\\p{L}\\p{N}_ -]", "").replaceAll("(?i) ?lua$", "");
        if (n.isEmpty()) { status = "Напиши имя файла"; return; }
        client.setScreen(parent);
        save.accept(n + ".lua", code.toString());
    }

    private void ai() {
        if (busy) return;
        if (Ai.key().isEmpty()) { status = "Сначала скопируй ключ из aistudio.google.com и нажми Вставить ключ"; return; }
        if (task.toString().isBlank()) { status = "Напиши задание для нейросети"; focus = task; return; }
        busy = true;
        status = "Нейросеть пишет код...";
        var mc = client;
        Ai.generate(task.toString(), text -> mc.execute(() -> {
            busy = false;
            code.setLength(0);
            code.append(text);
            cursor = code.length();
            scrollY = scrollX = 0;
            status = "Готово. Проверь код и нажми Создать файл";
        }), err -> mc.execute(() -> { busy = false; status = err; }));
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        startX = lastX = click.x();
        startY = lastY = click.y();
        moved = false;
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        double x = click.x(), y = click.y();
        if (Math.abs(x - startX) + Math.abs(y - startY) > 5) moved = true;
        if (moved && startY > codeTop()) {
            int lines = (int) code.chars().filter(ch -> ch == '\n').count() + 1;
            scrollY = (float) Math.max(0, Math.min(Math.max(0, lines * LINE - 40), scrollY - (y - lastY)));
            scrollX = (float) Math.max(0, Math.min(2000, scrollX - (x - lastX)));
        }
        lastX = x;
        lastY = y;
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (moved) return true;
        double x = click.x() - left(), y = click.y();
        int q = (w() - 12) / 4;
        status = "";
        if (y >= 5 && y < 23) {
            if (x < q) focus = name;
            else if (x < (q + 4) * 2) {      // весь буфер сразу, без потерь
                String clip = client.keyboard.getClipboard();
                focus = code;
                insert(clip);
                status = "Вставлено символов: " + clip.length();
            } else if (x < (q + 4) * 3) create();
            else close();
        } else if (y >= 27 && y < 45) {
            if (x < w() - q * 2 - 8) focus = task;
            else if (x < w() - q - 2) ai();
            else status = Ai.saveKey(client.keyboard.getClipboard()) ? "Ключ сохранён" : "В буфере нет ключа";
        } else if (y >= codeTop()) {         // курсор туда, куда нажали
            focus = code;
            String[] lines = code.toString().split("\n", -1);
            int line = Math.max(0, Math.min(lines.length - 1, (int) ((y - codeTop() + scrollY) / LINE)));
            double want = x - 26 + scrollX;
            int col = 0;
            while (col < lines[line].length() && R.width(lines[line].substring(0, col + 1), 7) <= want) col++;
            cursor = col;
            for (int i = 0; i < line; i++) cursor += lines[i].length() + 1;
        }
        return true;
    }

    @Override
    public boolean charTyped(CharInput input) {
        insert(input.asString());
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (key == 256) { close(); return true; }
        if (key == 86 && (input.modifiers() & 2) != 0) { insert(client.keyboard.getClipboard()); return true; }
        if (key == 259) {
            if (focus == code) { if (cursor > 0) code.deleteCharAt(--cursor); }
            else if (!focus.isEmpty()) focus.setLength(focus.length() - 1);
        } else if (key == 261 && focus == code && cursor < code.length()) code.deleteCharAt(cursor);
        else if (key == 257 || key == 335) { if (focus == code) insert("\n"); else focus = code; }
        else if (key == 258) insert("  ");
        else if (key == 263) cursor = Math.max(0, cursor - 1);
        else if (key == 262) cursor = Math.min(code.length(), cursor + 1);
        else if (key == 265) cursor = Math.max(0, code.lastIndexOf("\n", cursor - 1));
        else if (key == 264) { int n = code.indexOf("\n", cursor); cursor = n < 0 ? code.length() : n + 1; }
        return true;
    }

    @Override
    public void close() { client.setScreen(parent); }
}
