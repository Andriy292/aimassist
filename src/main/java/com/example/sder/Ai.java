package com.example.sder;

import com.google.gson.*;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.function.Consumer;

/** Пишет Lua-скрипт через Gemini. Ключ свой, хранится только на телефоне. */
public class Ai {
    private static final String URL = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash:generateContent";

    private static java.nio.file.Path keyFile() { return FabricLoader.getInstance().getConfigDir().resolve("sderalpha-ai.key"); }

    public static String key() {
        try { return Files.readString(keyFile()).trim(); } catch (IOException e) { return ""; }
    }

    public static boolean saveKey(String k) {
        k = k == null ? "" : k.trim();
        if (k.length() < 20 || k.contains(" ") || k.contains("\n")) return false;
        try { Files.writeString(keyFile(), k); return true; } catch (IOException e) { return false; }
    }

    /** Ответ приходит в фоновом потоке. */
    public static void generate(String task, Consumer<String> code, Consumer<String> error) {
        JsonObject part = new JsonObject();
        part.addProperty("text", ScriptScreen.PROMPT + task + "\nОтветь только кодом, без пояснений.");
        JsonArray parts = new JsonArray();
        parts.add(part);
        JsonObject content = new JsonObject();
        content.add("parts", parts);
        JsonArray contents = new JsonArray();
        contents.add(content);
        JsonObject body = new JsonObject();
        body.add("contents", contents);
        HttpRequest request = HttpRequest.newBuilder(URI.create(URL))
                .timeout(Duration.ofSeconds(90))
                .header("Content-Type", "application/json")
                .header("x-goog-api-key", key())
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                .build();
        HttpClient.newHttpClient().sendAsync(request, HttpResponse.BodyHandlers.ofString()).whenComplete((res, ex) -> {
            try {
                if (ex != null) { error.accept("Нет связи с нейросетью"); return; }
                if (res.statusCode() != 200) { error.accept("Ошибка " + res.statusCode() + (res.statusCode() == 429 ? ": лимит, подожди" : ": проверь ключ")); return; }
                var out = new StringBuilder();
                for (JsonElement p : JsonParser.parseString(res.body()).getAsJsonObject().getAsJsonArray("candidates")
                        .get(0).getAsJsonObject().getAsJsonObject("content").getAsJsonArray("parts"))
                    if (p.getAsJsonObject().has("text")) out.append(p.getAsJsonObject().get("text").getAsString());
                String s = out.toString().replaceAll("(?m)^```[a-zA-Z]*\\s*$", "").trim();
                if (s.isEmpty()) error.accept("Пустой ответ"); else code.accept(s + "\n");
            } catch (RuntimeException e) {
                error.accept("Непонятный ответ нейросети");
            }
        });
    }
}
