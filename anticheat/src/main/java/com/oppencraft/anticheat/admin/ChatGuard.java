package com.oppencraft.anticheat.admin;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.CommandEvent;
import net.neoforged.neoforge.event.ServerChatEvent;

import com.oppencraft.anticheat.ACConfig;
import com.oppencraft.anticheat.Alerts;

/**
 * Chat protection for a busy public server: message rate, repeats, CAPS, links/invites, filtered words,
 * command spam. Breaking a rule blocks the message and gives a strike; too many strikes = automatic mute
 * (5 min, then 15, then 60). Staff (ops) are never filtered.
 */
public final class ChatGuard {
    private static final class State {
        final ArrayDeque<Long> msgs = new ArrayDeque<>();
        final ArrayDeque<Long> cmds = new ArrayDeque<>();
        final ArrayDeque<Long> strikes = new ArrayDeque<>();
        String lastMsg = ""; long lastMsgTime;
        long mutedUntil; int autoMutes;
    }
    private static final Map<UUID, State> STATE = new HashMap<>();
    private static final Pattern LINK = Pattern.compile(
            "(https?://|www\\.|discord\\.gg|discord(app)?\\.com/invite|dsc\\.gg|\\b[a-z0-9-]{2,}\\s*(\\.|\\(dot\\)|\\[dot\\])\\s*(com|net|org|gg|io|xyz|me|co|tk|ru|de|uk|us)\\b)",
            Pattern.CASE_INSENSITIVE);
    private static final java.util.Set<String> MSG_COMMANDS = java.util.Set.of("msg", "tell", "w", "me", "teammsg", "tm", "r", "reply");

    private ChatGuard() {}

    private static State st(ServerPlayer p) { return STATE.computeIfAbsent(p.getUUID(), u -> new State()); }

    public static long mutedUntil(ServerPlayer p) {
        State s = STATE.get(p.getUUID());
        return s == null ? 0 : s.mutedUntil;
    }

    /** Staff mute with an end time. */
    public static void muteFor(ServerPlayer p, long minutes) {
        st(p).mutedUntil = System.currentTimeMillis() + minutes * 60_000L;
    }

    public static void unmute(ServerPlayer p) {
        State s = STATE.get(p.getUUID());
        if (s != null) { s.mutedUntil = 0; s.strikes.clear(); }
    }

    public static void forget(ServerPlayer p) {
        State s = STATE.get(p.getUUID());
        if (s != null && s.mutedUntil < System.currentTimeMillis()) STATE.remove(p.getUUID());   // keep mutes across relogs
    }

    /** Normal chat. */
    public static void onChat(ServerChatEvent e) {
        ServerPlayer p = e.getPlayer();
        if (!ACConfig.CHAT_FILTER.get() || AdminService.isAdmin(p)) return;
        String msg = e.getRawText();
        String why = check(p, msg, true);
        if (why != null) {
            e.setCanceled(true);
            if (!why.isEmpty()) strike(p, why, msg);
            return;
        }
        if (ACConfig.CHAT_CAPS.get() && msg.length() >= 8) {
            int up = 0, letters = 0;
            for (char c : msg.toCharArray()) if (Character.isLetter(c)) { letters++; if (Character.isUpperCase(c)) up++; }
            if (letters >= 6 && up > letters * 0.7) e.setMessage(Component.literal(msg.toLowerCase(Locale.ROOT)));
        }
    }

    /** Private messages and command spam. */
    public static void onCommand(CommandEvent e) {
        ServerPlayer p = e.getParseResults().getContext().getSource().getPlayer();
        if (p == null || !ACConfig.CHAT_FILTER.get() || AdminService.isAdmin(p)) return;
        String input = e.getParseResults().getReader().getString().trim();
        if (input.startsWith("/")) input = input.substring(1);
        long now = System.currentTimeMillis();
        State s = st(p);
        s.cmds.addLast(now);
        while (!s.cmds.isEmpty() && now - s.cmds.peekFirst() > 3000) s.cmds.pollFirst();
        if (s.cmds.size() > 8) {
            e.setCanceled(true);
            p.displayClientMessage(Component.literal("Slow down with commands.").withStyle(ChatFormatting.RED), true);
            if (s.cmds.size() == 9) strike(p, "command spam", input);
            return;
        }
        int sp = input.indexOf(' ');
        String cmd = (sp < 0 ? input : input.substring(0, sp)).toLowerCase(Locale.ROOT);
        if (cmd.contains(":")) cmd = cmd.substring(cmd.indexOf(':') + 1);
        if (!MSG_COMMANDS.contains(cmd) || sp < 0) return;
        String why = check(p, input.substring(sp + 1), false);
        if (why != null) {
            e.setCanceled(true);
            if (!why.isEmpty()) strike(p, why, input);
        }
    }

    /** @return null = fine, "" = blocked without a strike, else the rule broken */
    private static String check(ServerPlayer p, String msg, boolean publicChat) {
        long now = System.currentTimeMillis();
        State s = st(p);
        if (s.mutedUntil > now) {
            tell(p, "You are muted for " + ((s.mutedUntil - now) / 60000 + 1) + " more minute(s).");
            return "";
        }
        s.msgs.addLast(now);
        while (!s.msgs.isEmpty() && now - s.msgs.peekFirst() > 5000) s.msgs.pollFirst();
        if (s.msgs.size() > ACConfig.CHAT_MAX_PER_5S.get()) { tell(p, "You are sending messages too fast."); return "spam"; }
        String norm = msg.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
        if (publicChat && norm.length() > 2 && norm.equals(s.lastMsg) && now - s.lastMsgTime < 30_000) {
            tell(p, "Please don't repeat the same message.");
            return "repeating";
        }
        if (publicChat) { s.lastMsg = norm; s.lastMsgTime = now; }
        if (ACConfig.CHAT_BLOCK_LINKS.get() && LINK.matcher(msg).find()) { tell(p, "Links and server invites are not allowed in chat."); return "link"; }
        String bad = badWord(msg);
        if (bad != null) { tell(p, "Your message was blocked (filtered word)."); return "filtered word"; }
        return null;
    }

    static String badWord(String msg) {
        String low = msg.toLowerCase(Locale.ROOT)
                .replace('4', 'a').replace('@', 'a').replace('1', 'i').replace('!', 'i').replace('0', 'o')
                .replace('3', 'e').replace('5', 's').replace('$', 's').replace('7', 't');
        String spaced = " " + low.replaceAll("[^a-z]+", " ").trim() + " ";
        String joined = low.replaceAll("[^a-z]", "");
        // letters repeated for effect ("niiiice") are squashed, so "faaag" matches too
        String squashedSpaced = spaced.replaceAll("(.)\\1+", "$1");
        for (String w0 : ACConfig.CHAT_WORDS.get()) {
            String w = w0.toLowerCase(Locale.ROOT).trim();
            if (w.isEmpty()) continue;
            boolean prefix = w.endsWith("*");
            if (prefix) w = w.substring(0, w.length() - 1);
            String sq = w.replaceAll("(.)\\1+", "$1");
            for (String hay : new String[]{spaced, squashedSpaced}) {
                String needle = hay == spaced ? w : sq;
                if (hay.contains(" " + needle + (prefix ? "" : " "))) return w0;
            }
            if (prefix && w.length() >= 5 && joined.contains(w)) return w0;       // "n i g g e r" style
        }
        return null;
    }

    private static void strike(ServerPlayer p, String why, String msg) {
        long now = System.currentTimeMillis();
        State s = st(p);
        s.strikes.addLast(now);
        while (!s.strikes.isEmpty() && now - s.strikes.peekFirst() > 600_000) s.strikes.pollFirst();
        if (s.strikes.size() < ACConfig.CHAT_STRIKES_TO_MUTE.get()) return;
        s.strikes.clear();
        int min = switch (s.autoMutes++) { case 0 -> 5; case 1 -> 15; default -> 60; };
        s.mutedUntil = now + min * 60_000L;
        p.sendSystemMessage(Component.literal("You were muted for " + min + " minutes for breaking the chat rules (" + why + ").")
                .withStyle(ChatFormatting.RED));
        String name = p.getGameProfile().getName();
        AdminService.history(p.getStringUUID(), name, "mute", "auto, " + min + " min for " + why, "chat filter");
        AdminService.staffNote(name + " was auto-muted for " + min + " min (" + why + "). Last message: " + cut(msg));
        Alerts.discord("🔇 Auto-mute: " + name, min + " minutes for " + why + ".\nLast message: " + cut(msg), 0x95A5A6);
    }

    private static String cut(String s) { return s.length() > 120 ? s.substring(0, 120) + "..." : s; }

    private static void tell(ServerPlayer p, String s) {
        p.displayClientMessage(Component.literal(s).withStyle(ChatFormatting.RED), false);
    }
}
