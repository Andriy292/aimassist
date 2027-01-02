package com.example.sder;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;

import java.util.*;

/** Выпадающие колонки на своём рендере, с анимациями. */
public class Menu extends Screen {
    private static final String[] TABS = {"Combat", "Visual", "World", "Misc", "Settings"};
    private static final String[] NAMES = {"Combat", "Visual", "World", "Misc", "Configs"};
    private static final int WW = 440, WH = 330, SIDE = 124, COLW = 146, GAP = 8, CARD = 36;
    /** Темы: цвет справа сверху и слева снизу. */
    private static final int[][] THEMES = {{0xD8304A, 0x2E86D8}, {0xF06ACD, 0x6A3CC8}, {0x30D890, 0x2860C8}, {0xF0A030, 0xC83060}};
    private static int tab = 0, theme = 0;
    private static final double[] scroll = new double[5];
    private static final Map<Mod, float[]> anim = new HashMap<>();   // {открытие, включение}
    private static final Map<Mod, String> ABOUT = new EnumMap<>(Mod.class);
    static {
        String[][] d = {{"AURA", "Бьет окружающих", "существ сама"}, {"AIM", "Плавно наводит прицел", "на цель"},
            {"ELYTRA", "Летит за игроком", "на элитрах и бьет"}, {"CRYSTAL", "Ставит обсидиан и", "взрывает кристаллы"},
            {"MACE", "Прыжок на шаре ветра", "и удар булавой"}, {"TRIGGER", "Бьет то на что", "смотрит прицел"},
            {"CLICKER", "Кликает за тебя", ""}, {"TOTEM", "Берет тотем", "в левую руку"}, {"ESP", "Боксы вокруг целей", ""},
            {"SKELETON", "Скелет игроков", "и мобов"}, {"LINES", "Линии до целей", ""}, {"NAMETAG", "Ник броня и", "прочность над головой"},
            {"HPBAR", "Полоска здоровья", "рядом с целью"}, {"XRAY", "Показывает руды", "сквозь стены"},
            {"HITSOUND", "Свой звук удара", ""}, {"KILLSOUND", "Музыка когда убил", "или убили тебя"},
            {"BRIDGE", "Ставит блоки", "под ногами"}, {"ORE", "Сама идет к руде", "и копает"}, {"APPLE", "Ферма яблок", ""},
            {"BAMBOO", "Бросает все зелья", "под ноги"},
            {"HITBOX", "Большие хитбоксы", ""}, {"ZOOM", "Приближение", "кнопка Z"}, {"DANCE", "Танец", "кнопка X"},
            {"COORDS", "Координаты из чата", ""}, {"BOOST", "Больше FPS", ""}, {"DEBUG", "Отладка на экране", ""}, {"ARMOR", "Надевает броню", "сама"}};
        for (String[] r : d) ABOUT.put(Mod.valueOf(r[0]), r[1] + "|" + r[2]);
    }

    private static class Row {
        final Mod m; final Mod.Opt o; final int x, y, h;
        Row(Mod m, Mod.Opt o, int x, int y, int h) { this.m = m; this.o = o; this.x = x; this.y = y; this.h = h; }
        boolean hit(double mx, double my) { return mx >= x && mx < x + COLW && my >= y && my < y + h; }
    }

    private final List<Row> rows = new ArrayList<>();
    private final long openedAt = System.currentTimeMillis();
    private long closingAt = 0, frameAt = System.currentTimeMillis();
    private float scale = 1;       // координаты игры -> координаты окна меню
    private int ox, oy;
    private TextFieldWidget search;
    private Row press, slide;
    private double startX, startY, lastY;
    private boolean moved;
    private long pressedAt = 0;

    public Menu() { super(Text.literal("Sder alpha")); }

    @Override
    protected void init() {
        String keep = search == null ? "" : search.getText();
        search = new TextFieldWidget(textRenderer, 0, 0, 100, 12, Text.literal("Search"));
        search.setText(keep);
        addSelectableChild(search);       // только ввод, буквы рисуем сами
    }

    private static int optH(Mod.Opt o) { return o.values == null ? 32 : 24; }
    private static int argb(float a, int rgb) { return ((int) (Math.max(0, Math.min(1, a)) * 255) << 24) | rgb; }

    private static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        return r << 16 | g << 8 | (int) ((a & 255) * (1 - t) + (b & 255) * t);
    }

    @Override
    public void renderBackground(DrawContext c, int mx, int my, float delta) { }

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        long now = System.currentTimeMillis();
        float dt = Math.min(0.1f, (now - frameAt) / 1000f);
        frameAt = now;
        float out = closingAt == 0 ? 0 : (now - closingAt) / 180f;
        if (out >= 1) { super.close(); return; }
        float in = Math.min(1, (now - openedAt) / 260f);
        float a = (1 - (1 - in) * (1 - in) * (1 - in)) * (1 - out);
        c.fill(0, 0, width, height, argb(0.45f * a, 0x000000));

        var win = MinecraftClient.getInstance().getWindow();
        float px = Math.max(1f, Math.min((win.getFramebufferWidth() - 12f) / WW, (win.getFramebufferHeight() - 12f) / WH));
        px = (float) Math.floor(px * 4) / 4f;
        float gui = win.getFramebufferWidth() / (float) width;
        scale = gui / px;
        ox = (int) ((win.getFramebufferWidth() / px - WW) / 2);
        oy = (int) ((win.getFramebufferHeight() / px - WH) / 2);
        R.k = px;
        c.getMatrices().pushMatrix();
        c.getMatrices().scale(px / gui, px / gui);
        c.getMatrices().translate(ox, oy + (1 - a) * 24);

        int[] th = THEMES[theme];
        R.round(c, -1, -1, WW + 2, WH + 2, 11, argb(a, 0x23232B));
        R.round(c, 0, 0, WW, WH, 10, argb(a, 0x0D0D11));
        c.fill(SIDE, 8, SIDE + 1, WH - 8, argb(a, 0x1E1E26));

        // левая панель
        R.gradient(c, 10, 9, 30, 30, 8, th[0], th[1], a);
        R.text(c, "S", 19, 17, 14, argb(a, 0xFFFFFF));
        R.text(c, "Sder", 48, 18, 13, argb(a, 0xFFFFFF));
        R.text(c, "Основные", 12, 50, 7, argb(a, 0x8A8A96));
        for (int t = 0; t < 5; t++) {
            int y = sideY(t);
            if (t == tab) R.gradient(c, 10, y, SIDE - 20, 24, 8, th[0], th[1], a);
            R.round(c, 18, y + 8, 8, 8, 4, argb(a, t == tab ? 0xFFFFFF : 0x9A9AA6));
            R.text(c, NAMES[t], 34, y + 8, 9, argb(a, t == tab ? 0xFFFFFF : 0xB4B4C0));
        }
        R.text(c, "Другие", 12, 176, 7, argb(a, 0x8A8A96));
        R.round(c, 18, sideY(6) + 8, 8, 8, 4, argb(a, 0x9A9AA6));
        R.text(c, "Мои функции", 34, sideY(6) + 8, 9, argb(a, 0xB4B4C0));
        R.gradient(c, 18, sideY(5) + 8, 8, 8, 4, th[0], th[1], a);
        R.text(c, "Themes", 34, sideY(5) + 8, 9, argb(a, 0xB4B4C0));
        R.text(c, "Выйти", 34, WH - 22, 9, argb(a, 0xB4B4C0));
        R.round(c, 16, WH - 24, 12, 12, 6, argb(a, 0x9A9AA6));

        // поиск
        String q = search.getText();
        R.round(c, SIDE + 10, 9, WW - SIDE - 20, 24, 8, argb(a, search.isFocused() ? 0x26262F : 0x17171D));
        R.text(c, q.isEmpty() ? "Поиск" : q, SIDE + 20, 17, 9, argb(a, q.isEmpty() ? 0x7C7C88 : 0xFFFFFF));

        // карточки в две колонки
        rows.clear();
        int top = 40, high = WH - 8;
        int[] h = {0, 0};
        String find = q.toLowerCase(Locale.ROOT);
        c.enableScissor(SIDE + 4, top, WW - 4, high);
        for (Mod m : Mod.values()) {
            String about = ABOUT.getOrDefault(m, "|");
            if (find.isEmpty() ? !m.tab.equals(TABS[tab])
                    : !(m.title + about).toLowerCase(Locale.ROOT).contains(find)) continue;
            float[] st = anim.computeIfAbsent(m, k -> new float[]{m.open ? 1 : 0, m.on ? 1 : 0});
            st[0] += ((m.open ? 1 : 0) - st[0]) * Math.min(1, dt * 14);
            st[1] += ((m.on ? 1 : 0) - st[1]) * Math.min(1, dt * 12);
            int col = h[1] < h[0] ? 1 : 0;
            int x = SIDE + 10 + col * (COLW + GAP), y = top + h[col] - (int) scroll[tab];
            R.round(c, x, y, COLW, CARD, 8, argb(a, 0x25252E));
            R.round(c, x + 1, y + 1, COLW - 2, CARD - 2, 7, argb(a, 0x121217));
            if (st[1] > 0.02f) R.gradient(c, x, y, COLW, CARD, 8, th[0], th[1], a * st[1]);
            R.text(c, m.title, x + 8, y + 6, 8, argb(a, 0xFFFFFF));
            if (m.opts.length > 0) {       // значок настроек
                R.round(c, x + COLW - 18, y + 5, 10, 10, 5, argb(a, m.open ? 0xFFFFFF : 0xC8C8D4));
                R.round(c, x + COLW - 15, y + 8, 4, 4, 2, argb(a, 0x202028));
            }
            String[] lines = about.split("\\|", -1);
            for (int i = 0; i < lines.length; i++)
                R.text(c, lines[i], x + 8, y + 19 + i * 8, 5, argb(a, st[1] > 0.5f ? 0xF4F4FA : 0xA8A8B4));
            if (y + CARD > top && y < high) rows.add(new Row(m, null, x, y, CARD));
            int used = CARD + 6;
            if (st[0] > 0.02f) {
                int full = 0;
                for (Mod.Opt o : m.opts) full += optH(o);
                int show = Math.round(full * st[0]), yy = y + CARD + 2;
                c.enableScissor(x, yy, x + COLW, yy + show);
                for (Mod.Opt o : m.opts) {
                    option(c, o, x, yy, a);
                    if (m.open && yy + optH(o) > top && yy < high) rows.add(new Row(m, o, x, yy, optH(o)));
                    yy += optH(o);
                }
                c.disableScissor();
                used += show + 2;
            }
            h[col] += used;
        }
        c.disableScissor();
        scroll[tab] = Math.max(0, Math.min(scroll[tab], Math.max(0, Math.max(h[0], h[1]) - (high - top))));
        c.getMatrices().popMatrix();
    }

    private static int sideY(int t) { return t < 4 ? 60 + t * 27 : t == 4 ? 186 : t == 5 ? 213 : 240; }

    private void option(DrawContext c, Mod.Opt o, int x, int y, float a) {
        R.round(c, x + 3, y + 1, COLW - 6, optH(o) - 2, 6, argb(a * 0.9f, 0x0F1218));
        R.text(c, o.name, x + 10, y + 7, 9, argb(a, 0xD8DCE4));
        if (o.values != null) {
            String v = o.values[(int) o.v];
            int rgb = o.isColor ? Colors.get((int) o.v, 0) & 0xFFFFFF : THEMES[theme][1];
            R.text(c, v, x + COLW - 10 - R.width(v, 9), y + 7, 9, argb(a, rgb));
            return;
        }
        String v = String.format(Locale.ROOT, o.max > 9 ? "%.0f" : "%.2f", o.v);
        R.text(c, v, x + COLW - 10 - R.width(v, 9), y + 7, 9, argb(a, 0xF1F3F8));
        double k = (o.v - o.min) / (o.max - o.min);
        int sx = x + 10, sw = COLW - 20, knob = sx + (int) (sw * k);
        R.round(c, sx, y + 22, sw, 4, 2, argb(a, 0x242731));
        R.round(c, sx, y + 22, knob - sx, 4, 2, argb(a, THEMES[theme][0]));
        R.round(c, knob - 5, y + 19, 10, 10, 5, argb(a, 0xF6F7FF));
    }

    private void slide(Row r, double mx) {
        double k = Math.max(0, Math.min(1, (mx - r.x - 10) / (COLW - 20)));
        r.o.v = r.o.min + k * (r.o.max - r.o.min);
        if (r.m == Mod.SLOT) r.o.v = Math.round(r.o.v);
    }

    @Override
    public void close() { if (closingAt == 0) closingAt = System.currentTimeMillis(); }

    private double lx(double gameX) { return gameX * scale - ox; }
    private double ly(double gameY) { return gameY * scale - oy; }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double x = lx(click.x()), y = ly(click.y());
        press = slide = null;
        moved = false;
        pressedAt = System.currentTimeMillis();
        startX = x;
        startY = lastY = y;
        boolean onSearch = x > SIDE + 10 && x < WW - 10 && y > 9 && y < 33;
        setFocused(onSearch ? search : null);
        search.setFocused(onSearch);
        if (x < SIDE) {
            for (int t = 0; t < 5; t++) if (y >= sideY(t) && y < sideY(t) + 24) { tab = t; search.setText(""); }
            if (y >= sideY(5) && y < sideY(5) + 24) theme = (theme + 1) % THEMES.length;
            if (y >= sideY(6) && y < sideY(6) + 24) client.setScreen(new ScriptScreen(this));
            if (y > WH - 30 && y < WH) close();
            return true;
        }
        if (y > 38) for (Row r : rows) if (r.hit(x, y)) press = r;
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        double x = lx(click.x()), y = ly(click.y());
        if (slide == null && !moved && press != null && press.o != null && press.o.values == null
                && Math.abs(x - startX) > 4 && Math.abs(x - startX) > Math.abs(y - startY)) slide = press;
        if (slide != null) { slide(slide, x); return true; }
        if (Math.abs(y - startY) > 5) moved = true;
        if (moved && startX > SIDE) scroll[tab] -= y - lastY;
        lastY = y;
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        double x = lx(click.x()), y = ly(click.y());
        Row r = press;
        boolean tap = slide == null && !moved && r != null;
        press = slide = null;
        if (tap) {
            if (r.o == null) {
                boolean hold = System.currentTimeMillis() - pressedAt > 400;   // держать = настройки
                if (r.m.opts.length > 0 && (hold || x > r.x + COLW - 36)) r.m.open = !r.m.open;
                else r.m.flip();
            } else if (r.o.values != null) {
                r.o.v = ((int) r.o.v + 1) % r.o.values.length;
                if (r.m == Mod.AURA && r.o.name.equals("Look") && r.o.v == 2) {
                    Mod.save();
                    client.setScreen(new RotationScreen(this));
                    return true;
                }
            } else slide(r, x);
        }
        Mod.save();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        scroll[tab] -= vertical * 24;
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == 344) { close(); return true; }   // Right Shift
        return super.keyPressed(input);
    }

    @Override
    public boolean shouldPause() { return false; }
}
