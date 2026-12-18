package com.oppencraft.anticheat.admin;

import java.util.ArrayDeque;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.CommandEvent;
import net.neoforged.neoforge.event.ServerChatEvent;

/** The last 300 chat lines (public, private /msg, and messages the filter blocked) for the panel's Chat page. */
final class ChatLog {
    private static final ArrayDeque<JsonObject> LINES = new ArrayDeque<>();
    private static final java.util.Set<String> MSG = java.util.Set.of("msg", "tell", "w", "me", "teammsg", "tm", "r", "reply");
    private ChatLog() {}

    static void register(IEventBus bus) {
        bus.addListener(EventPriority.LOWEST, true, ServerChatEvent.class, e -> {
            ServerPlayer p = e.getPlayer();
            String kind = !e.isCanceled() ? "chat" : StaffChat.isOn(p) ? "staff" : "blocked";
            add(p, kind, e.getRawText());
        });
        bus.addListener(EventPriority.LOWEST, true, CommandEvent.class, e -> {
            ServerPlayer p = e.getParseResults().getContext().getSource().getPlayer();
            if (p == null) return;
            String in = e.getParseResults().getReader().getString().trim();
            if (in.startsWith("/")) in = in.substring(1);
            String cmd = in.split(" ", 2)[0].toLowerCase(java.util.Locale.ROOT);
            if (cmd.contains(":")) cmd = cmd.substring(cmd.indexOf(':') + 1);
            if (MSG.contains(cmd)) add(p, e.isCanceled() ? "blocked" : "private", "/" + in);
            else if (cmd.equals("sc") && in.contains(" ")) add(p, "staff", in.substring(in.indexOf(' ') + 1));
        });
    }

    private static synchronized void add(ServerPlayer p, String kind, String text) {
        JsonObject j = new JsonObject();
        j.addProperty("time", System.currentTimeMillis());
        j.addProperty("name", p.getGameProfile().getName());
        j.addProperty("uuid", p.getStringUUID());
        j.addProperty("kind", kind);
        j.addProperty("text", text.length() > 256 ? text.substring(0, 256) : text);
        LINES.addLast(j);
        while (LINES.size() > 300) LINES.pollFirst();
    }

    /** Newest first. */
    static synchronized JsonArray json(int max) {
        JsonArray a = new JsonArray();
        var it = LINES.descendingIterator();
        for (int n = 0; it.hasNext() && n < max; n++) a.add(it.next());
        return a;
    }
}
