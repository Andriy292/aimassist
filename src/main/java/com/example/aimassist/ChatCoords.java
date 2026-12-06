package com.example.aimassist;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.LiteralText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.Optional;

/** Дописывает координаты игрока рядом с его ником в чате (если игрок загружен рядом с тобой). */
public class ChatCoords {
    private static int calls = 0, matched = 0;

    public static Text process(Text message) {
        Config c = Config.I;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!c.chatCoords || mc.world == null || message == null) return message;
        calls++;
        try {
            final String s = message.getString();
            PlayerEntity best = null;
            int bestIdx = Integer.MAX_VALUE, bestLen = 0;
            for (PlayerEntity p : mc.world.getPlayers()) {
                String name = p.getGameProfile().getName();
                int idx = indexOfWord(s, name);
                if (idx < 0) continue;
                if (idx < bestIdx || (idx == bestIdx && name.length() > bestLen)) {
                    best = p; bestIdx = idx; bestLen = name.length();
                }
            }
            if (best == null) {
                Debug.chat = "messages " + calls + ", no nearby player in text";
                return message;
            }

            final int cut = bestIdx + bestLen;
            final String coord = " [" + best.getBlockPos().getX() + ", "
                    + best.getBlockPos().getY() + ", " + best.getBlockPos().getZ() + "]";

            final LiteralText out = new LiteralText("");
            final int[] pos = {0};
            message.visit((style, str) -> {
                int start = pos[0], end = start + str.length();
                if (cut > start && cut < end) {
                    int k = cut - start;
                    out.append(new LiteralText(str.substring(0, k)).setStyle(style));
                    out.append(new LiteralText(coord).formatted(Formatting.GRAY));
                    out.append(new LiteralText(str.substring(k)).setStyle(style));
                } else {
                    out.append(new LiteralText(str).setStyle(style));
                    if (cut == end) out.append(new LiteralText(coord).formatted(Formatting.GRAY));
                }
                pos[0] = end;
                return Optional.empty();
            }, Style.EMPTY);
            matched++;
            Debug.chat = "messages " + calls + ", coords added " + matched;
            return out;
        } catch (Exception e) {
            Debug.chat = "error: " + e.getClass().getSimpleName();
            return message;
        }
    }

    private static int indexOfWord(String s, String name) {
        if (name == null || name.isEmpty()) return -1;
        int from = 0;
        while (true) {
            int i = s.indexOf(name, from);
            if (i < 0) return -1;
            boolean okL = i == 0 || !isNickChar(s.charAt(i - 1));
            int e = i + name.length();
            boolean okR = e >= s.length() || !isNickChar(s.charAt(e));
            if (okL && okR) return i;
            from = i + 1;
        }
    }

    private static boolean isNickChar(char ch) {
        return Character.isLetterOrDigit(ch) || ch == '_';
    }
}
