package com.oppencraft.anticheat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.google.gson.JsonObject;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Sends warnings to staff in game, to the log files and to Discord webhooks. Never kicks or bans. */
public final class Alerts {
    private static final Set<UUID> MUTED = ConcurrentHashMap.newKeySet();
    private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "oppencraft-anticheat-io");
        t.setDaemon(true);
        return t;
    });
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private Alerts() {}

    public static boolean toggle(UUID staff) {
        if (MUTED.remove(staff)) return true;
        MUTED.add(staff);
        return false;
    }

    public static boolean isMuted(UUID staff) { return MUTED.contains(staff); }

    /** A check failed and the player's points reached the alert level. */
    public static void violation(ServerPlayer player, String check, double vl, String detail) {
        String plain = player.getGameProfile().getName() + " failed " + check + " (VL " + String.format("%.1f", vl) + ") " + detail;
        MutableComponent msg = prefix()
                .append(Component.literal(player.getGameProfile().getName()).withStyle(ChatFormatting.WHITE))
                .append(Component.literal(" failed ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(check).withStyle(ChatFormatting.RED))
                .append(Component.literal(" VL " + String.format("%.1f", vl) + " ").withStyle(ChatFormatting.DARK_GRAY))
                .append(Component.literal(detail).withStyle(ChatFormatting.GRAY));
        msg.withStyle(Style.EMPTY
                .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/tp " + player.getGameProfile().getName()))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(
                        "At " + (int) player.getX() + " " + (int) player.getY() + " " + (int) player.getZ()
                                + " in " + player.level().dimension().location() + "\nPing " + player.connection.latency()
                                + " ms\nClick to teleport"))));
        send(player.server, msg, plain, "violation", player, check, vl, detail);
    }

    /** Something worth a look that is not proof by itself (e.g. odd mining). */
    public static void notice(ServerPlayer player, String check, String detail) {
        String plain = player.getGameProfile().getName() + " - " + check + ": " + detail;
        MutableComponent msg = prefix()
                .append(Component.literal(player.getGameProfile().getName()).withStyle(ChatFormatting.WHITE))
                .append(Component.literal(" " + check + ": ").withStyle(ChatFormatting.YELLOW))
                .append(Component.literal(detail).withStyle(ChatFormatting.GRAY));
        send(player.server, msg, plain, "notice", player, check, 0, detail);
    }

    private static MutableComponent prefix() {
        return Component.literal("[Anticheat] ").withStyle(ChatFormatting.DARK_RED);
    }

    private static void send(MinecraftServer server, Component msg, String plain, String kind, ServerPlayer player,
                             String check, double vl, String detail) {
        int perm = ACConfig.ALERT_PERMISSION.get();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.hasPermissions(perm) && !MUTED.contains(p.getUUID())) p.sendSystemMessage(msg);
        }
        AntiCheat.LOG.warn("[Anticheat] {}", plain);
        com.oppencraft.anticheat.admin.AdminService.recordAlert(player, kind, check, vl, detail);

        JsonObject json = new JsonObject();
        json.addProperty("time", Instant.now().toString());
        json.addProperty("server", ACConfig.SERVER_NAME.get());
        json.addProperty("type", kind);
        json.addProperty("player", player.getGameProfile().getName());
        json.addProperty("uuid", player.getUUID().toString());
        json.addProperty("check", check);
        json.addProperty("vl", Math.round(vl * 10) / 10.0);
        json.addProperty("detail", detail);
        json.addProperty("dimension", player.level().dimension().location().toString());
        json.addProperty("x", (int) player.getX());
        json.addProperty("y", (int) player.getY());
        json.addProperty("z", (int) player.getZ());
        json.addProperty("ping", player.connection.latency());

        String line = LocalDateTime.now().format(TS) + " " + plain + " @ " + (int) player.getX() + " " + (int) player.getY()
                + " " + (int) player.getZ() + " " + player.level().dimension().location();
        boolean jsonl = ACConfig.WRITE_ALERT_FILE.get();
        var hooks = ACConfig.WEBHOOK_URLS.get();
        String jsonText = json.toString();
        IO.execute(() -> {
            try {
                Path logs = Path.of("logs");
                Files.createDirectories(logs);
                Files.writeString(logs.resolve("oppencraft-anticheat.log"), line + "\n", StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND);
                if (jsonl) Files.writeString(logs.resolve("oppencraft-anticheat-alerts.jsonl"), jsonText + "\n",
                        StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (IOException e) {
                AntiCheat.LOG.error("Could not write anticheat log", e);
            }
            for (String url : hooks) {
                if (url == null || url.isBlank()) continue;
                postWebhook(url.trim(), kind, player.getGameProfile().getName(), check, vl, detail, json);
            }
        });
    }

    private static void postWebhook(String url, String kind, String name, String check, double vl, String detail, JsonObject data) {
        // Discord webhook format with an embed. Other services get the same JSON and can read "oppencraft" from it.
        JsonObject embed = new JsonObject();
        embed.addProperty("title", ("violation".equals(kind) ? "⚠ " : "🔎 ") + name + " - " + check);
        embed.addProperty("description", detail.isEmpty() ? "-" : detail);
        embed.addProperty("color", "violation".equals(kind) ? 0xC0392B : 0xE1A11B);
        com.google.gson.JsonArray fields = new com.google.gson.JsonArray();
        fields.add(field("Location", data.get("x").getAsInt() + " " + data.get("y").getAsInt() + " " + data.get("z").getAsInt()
                + " (" + data.get("dimension").getAsString() + ")"));
        if ("violation".equals(kind)) fields.add(field("Violation level", String.format("%.1f", vl)));
        fields.add(field("Ping", data.get("ping").getAsInt() + " ms"));
        embed.add("fields", fields);
        JsonObject footer = new JsonObject();
        footer.addProperty("text", ACConfig.SERVER_NAME.get() + " anticheat");
        embed.add("footer", footer);
        embed.addProperty("timestamp", data.get("time").getAsString());
        JsonObject body = new JsonObject();
        body.addProperty("username", ACConfig.SERVER_NAME.get() + " Anticheat");
        com.google.gson.JsonArray embeds = new com.google.gson.JsonArray();
        embeds.add(embed);
        body.add("embeds", embeds);
        JsonObject mentions = new JsonObject();
        mentions.add("parse", new com.google.gson.JsonArray());
        body.add("allowed_mentions", mentions);
        body.add("oppencraft", data);
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json")
                    .header("User-Agent", "OppencraftAnticheat/1.0")
                    .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
            HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() == 429) {
                Thread.sleep(2000);
                HTTP.send(req, HttpResponse.BodyHandlers.discarding());
            } else if (res.statusCode() >= 300) {
                AntiCheat.LOG.warn("Anticheat webhook answered {}: {}", res.statusCode(), res.body());
            }
        } catch (Exception e) {
            AntiCheat.LOG.warn("Anticheat webhook failed: {}", e.toString());
        }
    }

    /** A plain Discord message (staff actions, reports, combat logs, raids). Also written to the alert log. */
    public static void discord(String title, String text, int color) {
        var hooks = ACConfig.WEBHOOK_URLS.get();
        String line = LocalDateTime.now().format(TS) + " " + title + ": " + text;
        IO.execute(() -> {
            try {
                Path logs = Path.of("logs");
                Files.createDirectories(logs);
                Files.writeString(logs.resolve("oppencraft-anticheat.log"), line + "\n", StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (IOException ignored) { }
            for (String url : hooks) {
                if (url == null || url.isBlank()) continue;
                JsonObject embed = new JsonObject();
                embed.addProperty("title", title);
                embed.addProperty("description", text.isEmpty() ? "-" : text);
                embed.addProperty("color", color);
                embed.addProperty("timestamp", Instant.now().toString());
                JsonObject body = new JsonObject();
                body.addProperty("username", ACConfig.SERVER_NAME.get() + " Staff");
                com.google.gson.JsonArray embeds = new com.google.gson.JsonArray();
                embeds.add(embed);
                body.add("embeds", embeds);
                JsonObject mentions = new JsonObject();
                mentions.add("parse", new com.google.gson.JsonArray());
                body.add("allowed_mentions", mentions);
                try {
                    HttpRequest req = HttpRequest.newBuilder(URI.create(url.trim())).timeout(Duration.ofSeconds(10))
                            .header("Content-Type", "application/json").header("User-Agent", "OppencraftAnticheat/1.0")
                            .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
                    HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
                    if (res.statusCode() == 429) { Thread.sleep(2000); HTTP.send(req, HttpResponse.BodyHandlers.discarding()); }
                } catch (Exception e) {
                    AntiCheat.LOG.warn("Webhook failed: {}", e.toString());
                }
            }
        });
    }

    private static JsonObject field(String name, String value) {
        JsonObject f = new JsonObject();
        f.addProperty("name", name);
        f.addProperty("value", value);
        f.addProperty("inline", true);
        return f;
    }
}
