package com.example.aimassist;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Каждый модуль запускается изолированно: если в нём ошибка, игра не падает и остальные модули работают.
 * Заодно считаем, сколько миллисекунд тратит каждый модуль (смотри Settings -> Diagnostics).
 */
public class Modules {
    public static class Stat {
        public String name;
        public double ms, max;
        public int errors, skip;
        public String error = "";
    }

    public static final Map<String, Stat> STATS = new LinkedHashMap<>();

    public static Stat stat(String name) {
        Stat s = STATS.get(name);
        if (s == null) {
            s = new Stat();
            s.name = name;
            STATS.put(name, s);
        }
        return s;
    }

    public static void run(String name, Runnable r) {
        Stat s = stat(name);
        if (s.skip > 0) { s.skip--; return; }
        long t0 = System.nanoTime();
        try {
            r.run();
        } catch (Throwable e) {
            s.errors++;
            s.error = e.getClass().getSimpleName() + (e.getMessage() == null ? "" : ": " + e.getMessage());
            s.skip = 100; // после ошибки модуль отдыхает ~5 сек, чтобы не спамить ошибками и не тормозить
        }
        double ms = (System.nanoTime() - t0) / 1.0e6;
        s.ms += (ms - s.ms) * 0.05;
        s.max = Math.max(s.max * 0.995, ms);
    }
}
