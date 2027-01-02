package com.example.sder;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.text.Text;
import org.luaj.vm2.*;
import org.luaj.vm2.compiler.LuaC;
import org.luaj.vm2.lib.*;
import org.luaj.vm2.lib.jse.JseBaseLib;
import org.luaj.vm2.lib.jse.JseMathLib;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Stream;

/** Свои функции на Lua. Скрипт видит только таблицу sder: ни файлов, ни Java. */
public class Scripts {
    private static final Map<String, Globals> running = new LinkedHashMap<>();
    private static final Set<KeyBinding> held = new HashSet<>(), wanted = new HashSet<>();
    private static DrawContext canvas;
    private static int steps = 0;
    public static String error = "";

    private static class Stop extends Error { Stop() { super("слишком долгий цикл"); } }

    public static Path folder() {
        Path p = FabricLoader.getInstance().getConfigDir().resolve("sderalpha-scripts");
        try { Files.createDirectories(p); } catch (IOException ignored) { }
        return p;
    }

    public static List<String> list() {
        try (Stream<Path> s = Files.list(folder())) {
            return s.map(f -> f.getFileName().toString()).filter(n -> n.endsWith(".lua")).sorted().toList();
        } catch (IOException e) { return List.of(); }
    }

    public static boolean on(String name) { return running.containsKey(name); }

    public static void stop(String name) {
        running.remove(name);
        if (running.isEmpty()) release();
    }

    private static void release() {
        for (KeyBinding k : held) k.setPressed(false);
        held.clear();
    }

    public static void start(String name) {
        error = "";
        try {
            Globals g = new Globals();
            g.load(new JseBaseLib());
            g.load(new PackageLib());
            g.load(new TableLib());
            g.load(new StringLib());
            g.load(new JseMathLib());
            g.load(new DebugLib() {
                @Override
                public void onInstruction(int pc, Varargs v, int top) {
                    if (++steps > 200_000) throw new Stop();   // защита от зависания
                }
            });
            LoadState.install(g);
            LuaC.install(g);
            String code = Files.readString(folder().resolve(name));
            for (String bad : new String[]{"package", "require", "dofile", "loadfile", "load", "loadstring", "debug"})
                g.set(bad, LuaValue.NIL);
            g.set("sder", api());
            steps = 0;
            new LuaClosureRunner().run(g, code, name);
            running.put(name, g);
        } catch (IOException | LuaError | Stop e) {
            error = name + ": " + e.getMessage();
        }
    }

    /** Компилятор берём напрямую: функция load скрипту уже недоступна. */
    private static class LuaClosureRunner {
        void run(Globals g, String code, String name) {
            try {
                Prototype p = LuaC.instance.compile(new java.io.ByteArrayInputStream(
                        code.getBytes(java.nio.charset.StandardCharsets.UTF_8)), name);
                new LuaClosure(p, g).call();
            } catch (IOException e) { throw new LuaError(e.getMessage()); }
        }
    }

    private static void call(String func) {
        for (var it = running.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            try {
                LuaValue f = e.getValue().get(func);
                steps = 0;
                if (f.isfunction()) f.call();
            } catch (LuaError | Stop ex) {
                error = e.getKey() + ": " + ex.getMessage();
                it.remove();
                var p = MinecraftClient.getInstance().player;
                if (p != null) p.sendMessage(Text.literal("Lua " + error), false);
            }
        }
    }

    public static void tick(MinecraftClient mc) {
        wanted.clear();
        if (mc.currentScreen == null) call("tick");
        for (KeyBinding k : held) if (!wanted.contains(k)) k.setPressed(false);
        held.clear();
        held.addAll(wanted);
    }

    public static void hud(DrawContext c) {
        canvas = c;
        call("hud");
        canvas = null;
    }

    private static LuaValue fn(Function<Varargs, LuaValue> body) {
        return new VarArgFunction() {
            @Override
            public Varargs invoke(Varargs a) { return body.apply(a); }
        };
    }

    private static void key(LuaTable t, String name, KeyBinding k) {
        t.set(name, fn(a -> {
            if (a.narg() == 0 || a.toboolean(1)) { k.setPressed(true); wanted.add(k); }
            return LuaValue.NIL;
        }));
    }

    private static LuaTable api() {
        MinecraftClient mc = MinecraftClient.getInstance();
        LuaTable t = new LuaTable();
        key(t, "walk", mc.options.forwardKey);
        key(t, "back", mc.options.backKey);
        key(t, "left", mc.options.leftKey);
        key(t, "right", mc.options.rightKey);
        key(t, "jump", mc.options.jumpKey);
        key(t, "sneak", mc.options.sneakKey);
        key(t, "sprint", mc.options.sprintKey);
        key(t, "attack", mc.options.attackKey);
        key(t, "use", mc.options.useKey);
        t.set("look", fn(a -> {
            mc.player.setYaw((float) a.checkdouble(1));
            mc.player.setPitch((float) Math.max(-90, Math.min(90, a.optdouble(2, mc.player.getPitch()))));
            return LuaValue.NIL;
        }));
        t.set("yaw", fn(a -> LuaValue.valueOf(mc.player.getYaw())));
        t.set("pitch", fn(a -> LuaValue.valueOf(mc.player.getPitch())));
        t.set("x", fn(a -> LuaValue.valueOf(mc.player.getX())));
        t.set("y", fn(a -> LuaValue.valueOf(mc.player.getY())));
        t.set("z", fn(a -> LuaValue.valueOf(mc.player.getZ())));
        t.set("hp", fn(a -> LuaValue.valueOf(mc.player.getHealth())));
        t.set("onGround", fn(a -> LuaValue.valueOf(mc.player.isOnGround())));
        t.set("blocked", fn(a -> LuaValue.valueOf(mc.player.horizontalCollision)));
        t.set("say", fn(a -> {
            mc.player.sendMessage(Text.literal(a.tojstring(1)), true);
            return LuaValue.NIL;
        }));
        t.set("particle", fn(a -> {     // sder.particle("heart", dx, dy, dz) рядом с игроком
            var type = switch (a.optjstring(1, "flame")) {
                case "heart" -> ParticleTypes.HEART;
                case "crit" -> ParticleTypes.CRIT;
                case "magic" -> ParticleTypes.ENCHANTED_HIT;
                case "totem" -> ParticleTypes.TOTEM_OF_UNDYING;
                default -> ParticleTypes.FLAME;
            };
            mc.world.addParticleClient(type, false, false, mc.player.getX() + a.optdouble(2, 0),
                    mc.player.getY() + a.optdouble(3, 1), mc.player.getZ() + a.optdouble(4, 0), 0, 0, 0);
            return LuaValue.NIL;
        }));
        t.set("text", fn(a -> {         // только внутри hud()
            if (canvas != null) canvas.drawTextWithShadow(mc.textRenderer, a.tojstring(3),
                    a.checkint(1), a.checkint(2), 0xFF000000 | a.optint(4, 0xFFFFFF));
            return LuaValue.NIL;
        }));
        return t;
    }
}
