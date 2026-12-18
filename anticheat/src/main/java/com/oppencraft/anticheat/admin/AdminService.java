package com.oppencraft.anticheat.admin;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.IpBanListEntry;
import net.minecraft.server.players.UserBanListEntry;
import net.minecraft.world.Container;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;

import com.oppencraft.anticheat.ACConfig;
import com.oppencraft.anticheat.AntiCheat;
import com.oppencraft.anticheat.PlayerData;
import com.oppencraft.anticheat.admin.AdminStore.Base;
import com.oppencraft.anticheat.admin.AdminStore.HwidBan;
import com.oppencraft.anticheat.admin.AdminStore.PlayerRec;
import com.oppencraft.anticheat.admin.AdminStore.Warn;
import com.oppencraft.anticheat.compat.ModCompat;

/** Server side of the admin panel. The client mod only draws; every action is checked and done here. */
public final class AdminService {
    private AdminService() {}

    // ---- live state (not saved)
    private static final Map<UUID, Long> AWAITING_GUARD = new HashMap<>();
    private static final Map<UUID, Vec3> FROZEN = new HashMap<>();
    public static final Set<UUID> VANISHED = new HashSet<>();
    public static final Set<UUID> GOD = new HashSet<>();
    public static final Set<UUID> MUTED = new HashSet<>();
    private static final Map<UUID, Set<String>> ESP = new HashMap<>();
    private static final ArrayDeque<JsonObject> RECENT_ALERTS = new ArrayDeque<>();
    private static MinecraftServer server;

    /** Only players on the server's operator list (ops.json / the /op command) can use the admin panel. */
    public static boolean isAdmin(ServerPlayer p) {
        return p.server != null && p.server.getPlayerList().isOp(p.getGameProfile());
    }

    public static void onServerStart(MinecraftServer s) {
        server = s;
        AdminStore.load(s);
    }

    public static void onServerStop() {
        AdminStore.save();
        server = null;
    }

    // ------------------------------------------------------------------ join / verification

    public static void onLogin(ServerPlayer p) {
        PlayerRec r = AdminStore.player(p.getStringUUID(), p.getGameProfile().getName());
        long now = System.currentTimeMillis();
        if (r.firstSeen == 0) r.firstSeen = now;
        r.lastSeen = now;
        r.ips.add(p.getIpAddress());
        AdminStore.markDirty();
        AWAITING_GUARD.put(p.getUUID(), now + 20_000);
        hideVanishedFrom(p);
        // alts by IP
        List<String> alts = alts(p.getStringUUID(), r);
        if (!alts.isEmpty()) staffNote(p.getGameProfile().getName() + " shares an IP or computer with: " + String.join(", ", alts));
    }

    public static void onLogout(ServerPlayer p) {
        VANISHED.remove(p.getUUID());
        AWAITING_GUARD.remove(p.getUUID());
        FROZEN.remove(p.getUUID());
        ESP.remove(p.getUUID());
        PlayerRec r = AdminStore.player(p.getStringUUID(), null);
        r.lastSeen = System.currentTimeMillis();
        AdminStore.markDirty();
    }

    private static void hello(ServerPlayer p, JsonObject o) {
        AWAITING_GUARD.remove(p.getUUID());
        if (ACConfig.REQUIRE_GUARD.get() && olderThan(str(o, "v"), MIN_GUARD)) {
            p.connection.disconnect(Component.literal("Your Oppencraft modpack is out of date.\nPlease update it (re-import the newest pack) and join again."));
            return;
        }
        String hwid = str(o, "hwid");
        if (hwid.isEmpty()) return;
        PlayerRec r = AdminStore.player(p.getStringUUID(), p.getGameProfile().getName());
        r.hwids.add(hwid);
        AdminStore.markDirty();
        long now = System.currentTimeMillis();
        for (HwidBan b : AdminStore.data.hwidBans) {
            if (!b.hwid.equals(hwid) || b.expires != 0 && b.expires < now) continue;
            AntiCheat.LOG.warn("[Anticheat] {} joined from a banned computer (ban of {}), disconnecting", p.getGameProfile().getName(), b.name);
            staffNote(p.getGameProfile().getName() + " tried to join from the banned computer of " + b.name + " - kicked");
            p.connection.disconnect(banMessage(b.reason, b.expires));
            return;
        }
        try { ModCheck.onHello(p, o); } catch (Throwable t) { AntiCheat.oops(t); }
    }

    // ------------------------------------------------------------------ ticking

    public static void tick(MinecraftServer s) {
        long now = System.currentTimeMillis();
        int tick = s.getTickCount();
        if (ACConfig.REQUIRE_GUARD.get() && tick % 20 == 0) {
            for (var it = AWAITING_GUARD.entrySet().iterator(); it.hasNext(); ) {
                var e = it.next();
                if (e.getValue() > now) continue;
                it.remove();
                ServerPlayer p = s.getPlayerList().getPlayer(e.getKey());
                if (p != null) p.connection.disconnect(Component.literal(
                        "Please join with the Oppencraft modpack.\n(The Oppencraft Guard mod did not answer.)"));
            }
        }
        for (var e : FROZEN.entrySet()) {
            ServerPlayer p = s.getPlayerList().getPlayer(e.getKey());
            if (p != null && p.position().distanceToSqr(e.getValue()) > 0.04) {
                p.connection.teleport(e.getValue().x, e.getValue().y, e.getValue().z, p.getYRot(), p.getXRot());
                if (tick % 40 == 0) p.displayClientMessage(Component.literal("You are frozen by staff.").withStyle(ChatFormatting.RED), true);
            }
        }
        if (tick % 10 == 0) {
            for (ServerPlayer a : s.getPlayerList().getPlayers()) {
                Set<String> esp = ESP.get(a.getUUID());
                if (esp == null || esp.isEmpty()) continue;
                if (isAdmin(a)) sendEsp(a, esp, tick % 40 == 0);
                else revokePanel(a); // lost op while using the panel
            }
            for (UUID id : new ArrayList<>(VANISHED)) {
                ServerPlayer v = s.getPlayerList().getPlayer(id);
                if (v != null && !isAdmin(v)) { setVanished(v, false); GOD.remove(id); }
            }
        }
        if (tick % 1200 == 0) {
            for (ServerPlayer p : s.getPlayerList().getPlayers()) {
                AdminStore.player(p.getStringUUID(), p.getGameProfile().getName()).playMinutes++;
                if (ACConfig.BASE_FINDER.get()) BaseTracker.minute(p);
            }
            AdminStore.markDirty();
        }
        if (tick % 600 == 0) AdminStore.saveIfDirty();
    }

    /** Alerts.java calls this for every warning so the panel can list them. */
    public static synchronized void recordAlert(ServerPlayer p, String kind, String check, double vl, String detail) {
        JsonObject a = new JsonObject();
        a.addProperty("time", System.currentTimeMillis());
        a.addProperty("player", p.getGameProfile().getName());
        a.addProperty("uuid", p.getStringUUID());
        a.addProperty("kind", kind);
        a.addProperty("check", check);
        a.addProperty("vl", Math.round(vl * 10) / 10.0);
        a.addProperty("detail", detail);
        a.addProperty("dim", p.level().dimension().location().toString());
        a.addProperty("x", (int) p.getX()); a.addProperty("y", (int) p.getY()); a.addProperty("z", (int) p.getZ());
        RECENT_ALERTS.addFirst(a);
        while (RECENT_ALERTS.size() > 150) RECENT_ALERTS.removeLast();
    }

    public static boolean isMuted(ServerPlayer p) { return MUTED.contains(p.getUUID()); }   // staff mute (auto-mutes: ChatGuard)

    // ------------------------------------------------------------------ actions

    /** Closes the panel and clears ESP on a player who is no longer an operator. */
    static void revokePanel(ServerPlayer p) {
        ESP.remove(p.getUUID());
        JsonObject c = new JsonObject();
        c.addProperty("t", "close");
        GuardNet.send(p, c);
    }

    /**
     * Vanish: invisible, gone from everyone's Tab list, and a fake "left the game" message.
     * Operators still see vanished staff (they also get a note).
     */
    public static void setVanished(ServerPlayer p, boolean on) {
        if (on == VANISHED.contains(p.getUUID())) return;
        var list = p.server.getPlayerList();
        if (on) VANISHED.add(p.getUUID()); else VANISHED.remove(p.getUUID());
        p.setInvisible(on);
        Component msg = Component.translatable(on ? "multiplayer.player.left" : "multiplayer.player.joined", p.getDisplayName())
                .withStyle(ChatFormatting.YELLOW);
        for (ServerPlayer other : list.getPlayers()) {
            if (other == p) continue;
            if (isAdmin(other)) {
                other.sendSystemMessage(Component.literal("[Staff] " + p.getGameProfile().getName() + (on ? " vanished" : " is visible again"))
                        .withStyle(ChatFormatting.GRAY));
                continue;
            }
            if (on) other.connection.send(new net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket(java.util.List.of(p.getUUID())));
            else other.connection.send(net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(java.util.List.of(p)));
            other.sendSystemMessage(msg);
        }
        tell(p, on ? "You are vanished: players see you as logged out (not in Tab, invisible)." : "You are visible again.", ChatFormatting.AQUA);
    }

    /** A new player joined: hide vanished staff from their Tab list. */
    public static void hideVanishedFrom(ServerPlayer joiner) {
        if (VANISHED.isEmpty() || isAdmin(joiner)) return;
        java.util.List<UUID> ids = new ArrayList<>(VANISHED);
        ids.remove(joiner.getUUID());
        if (!ids.isEmpty()) joiner.connection.send(new net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket(ids));
    }

    static void handle(ServerPlayer p, JsonObject o) {
        String a = str(o, "a");
        if (a.equals("hello")) { hello(p, o); return; }
        if (!isAdmin(p)) {
            if (a.equals("open")) p.displayClientMessage(Component.literal("Only operators can open the admin panel.").withStyle(ChatFormatting.RED), true);
            else revokePanel(p);
            return;
        }
        ServerPlayer t = target(o);
        String targetName = t != null ? t.getGameProfile().getName() : str(o, "name");
        switch (a) {
            case "open", "refresh" -> { }
            case "tp_to" -> { if (t != null) teleport(p, t.serverLevel(), t.position()); }
            case "tp_here" -> { if (t != null) teleport(t, p.serverLevel(), p.position()); }
            case "spectate" -> { if (t != null) { p.setGameMode(GameType.SPECTATOR); teleport(p, t.serverLevel(), t.position()); p.setCamera(t); } }
            case "tp_pos" -> {
                ServerLevel lvl = level(str(o, "dim"));
                if (lvl != null) teleport(p, lvl, new Vec3(num(o, "x") + 0.5, num(o, "y") + 1, num(o, "z") + 0.5));
            }
            case "tp_top" -> {
                int x = (int) num(o, "x"), z = (int) num(o, "z");
                ServerLevel lvl = level(str(o, "dim"));
                if (lvl != null) {
                    lvl.getChunk(x >> 4, z >> 4);
                    int y = lvl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                    teleport(p, lvl, new Vec3(x + 0.5, y + 0.1, z + 0.5));
                }
            }
            case "freeze" -> {
                if (t == null) break;
                if (FROZEN.remove(t.getUUID()) == null) { FROZEN.put(t.getUUID(), t.position()); tell(t, "You have been frozen by staff.", ChatFormatting.RED); }
                else tell(t, "You are no longer frozen.", ChatFormatting.GREEN);
                log(p, (FROZEN.containsKey(t.getUUID()) ? "froze " : "unfroze ") + targetName);
            }
            case "mute" -> {
                if (t == null) break;
                String by = p.getGameProfile().getName(), why = str(o, "reason");
                long minutes = (long) num(o, "minutes");
                if (ChatGuard.mutedUntil(t) > System.currentTimeMillis() || MUTED.contains(t.getUUID())) {
                    ChatGuard.unmute(t); MUTED.remove(t.getUUID());
                    tell(t, "You can chat again.", ChatFormatting.GREEN);
                    log(p, "unmuted " + targetName);
                    history(t.getStringUUID(), targetName, "unmute", "", by);
                } else if (minutes > 0) {
                    ChatGuard.muteFor(t, minutes);
                    tell(t, "You have been muted by staff for " + duration(minutes) + (why.isEmpty() ? "." : ": " + why), ChatFormatting.RED);
                    log(p, "muted " + targetName + " for " + duration(minutes) + (why.isEmpty() ? "" : ": " + why));
                    history(t.getStringUUID(), targetName, "mute", duration(minutes) + (why.isEmpty() ? "" : ": " + why), by);
                } else {
                    MUTED.add(t.getUUID());
                    tell(t, "You have been muted by staff" + (why.isEmpty() ? "." : ": " + why), ChatFormatting.RED);
                    log(p, "muted " + targetName + (why.isEmpty() ? "" : ": " + why));
                    history(t.getStringUUID(), targetName, "mute", "until unmuted" + (why.isEmpty() ? "" : ": " + why), by);
                }
            }
            case "warn" -> warn(p, o);
            case "clear_warns" -> {
                PlayerRec r = recordFor(o);
                if (r != null) { r.warns.clear(); AdminStore.markDirty(); log(p, "cleared the warnings of " + r.name); }
            }
            case "kick" -> {
                if (t == null) break;
                String reason = orDefault(str(o, "reason"), "Kicked by staff");
                log(p, "kicked " + targetName + ": " + reason);
                history(t.getStringUUID(), targetName, "kick", reason, p.getGameProfile().getName());
                Areas.excuseLogout(t.getUUID());
                t.connection.disconnect(Component.literal("Kicked: " + reason));
            }
            case "ban" -> ban(p, o);
            case "unban" -> unban(p, str(o, "name"));
            case "heal" -> { if (t != null) { t.setHealth(t.getMaxHealth()); t.getFoodData().setFoodLevel(20); t.getFoodData().setSaturation(10); t.clearFire(); } }
            case "clear_effects" -> { if (t != null) t.removeAllEffects(); }
            case "kill" -> { if (t != null) { t.kill(); log(p, "killed " + targetName); } }
            case "invsee" -> { if (t != null) InvSee.openInventory(p, t); return; }
            case "endersee" -> { if (t != null) InvSee.openEnderChest(p, t); return; }
            case "exempt" -> {
                if (t == null) break;
                int min = (int) num(o, "minutes");
                PlayerData.of(t).exemptUntilMs = min <= 0 ? 0 : System.currentTimeMillis() + min * 60_000L;
                log(p, min <= 0 ? "stopped the anticheat exemption of " + targetName : "exempted " + targetName + " from the anticheat for " + min + " min");
            }
            case "reset_vl" -> { if (t != null) { PlayerData.of(t).vl.clear(); PlayerData.of(t).lastAlert.clear(); } }
            case "gamemode" -> {
                GameType g = GameType.byName(str(o, "mode"), null);
                ServerPlayer who = t != null ? t : p;
                if (g != null) who.setGameMode(g);
            }
            case "vanish" -> setVanished(p, !VANISHED.contains(p.getUUID()));
            case "god" -> {
                if (!GOD.remove(p.getUUID())) GOD.add(p.getUUID());
                tell(p, GOD.contains(p.getUUID()) ? "God mode on." : "God mode off.", ChatFormatting.AQUA);
            }
            case "fly" -> {
                var ab = p.getAbilities();
                ab.mayfly = !ab.mayfly;
                if (!ab.mayfly) ab.flying = false;
                p.onUpdateAbilities();
                tell(p, ab.mayfly ? "Flying allowed." : "Flying off.", ChatFormatting.AQUA);
            }
            case "night_vision" -> {
                if (p.hasEffect(MobEffects.NIGHT_VISION)) p.removeEffect(MobEffects.NIGHT_VISION);
                else p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, -1, 0, false, false));
            }
            case "clear_items" -> {
                int n = 0;
                for (ServerLevel l : server.getAllLevels())
                    for (Entity e : l.getAllEntities()) if (e instanceof ItemEntity) { e.discard(); n++; }
                tell(p, "Removed " + n + " dropped items.", ChatFormatting.AQUA);
                log(p, "cleared " + n + " dropped items");
            }
            case "broadcast" -> {
                String msg = str(o, "msg");
                if (!msg.isBlank()) server.getPlayerList().broadcastSystemMessage(
                        Component.literal("[Staff] ").withStyle(ChatFormatting.GOLD).append(Component.literal(msg).withStyle(ChatFormatting.YELLOW)), false);
            }
            case "esp" -> {
                Set<String> s = ESP.computeIfAbsent(p.getUUID(), u -> new HashSet<>());
                String key = str(o, "key");
                if (o.has("on") && o.get("on").getAsBoolean()) s.add(key); else s.remove(key);
                if (s.isEmpty()) sendEsp(p, s, true);   // clears the client's view
            }
            case "base_delete" -> { BaseTracker.delete(str(o, "id")); log(p, "deleted base " + str(o, "id")); }
            case "base_rename" -> {
                Base b = BaseTracker.byId(str(o, "id"));
                if (b != null) { b.label = str(o, "label"); AdminStore.markDirty(); }
            }
            // ---- Simple Voice Chat
            case "voice_join", "voice_leave" -> {
                String err = com.oppencraft.anticheat.compat.ModCompat.voiceJoin(p, a.equals("voice_leave") ? "" : str(o, "id"));
                if (err != null) tell(p, err, ChatFormatting.RED);
                else if (a.equals("voice_join")) log(p, "joined voice group " + str(o, "name"));
            }
            // ---- client mods
            case "mods_view" -> { if (t != null) GuardNet.send(p, ModCheck.view(t)); return; }
            case "mods_learn" -> {
                if (t == null || PlayerData.of(t).mods.isEmpty()) break;
                AdminStore.data.knownMods.clear();
                for (String[] m : PlayerData.of(t).mods) if (!ModCheck.isCheat(m)) AdminStore.data.knownMods.add(m[0].toLowerCase(java.util.Locale.ROOT));
                AdminStore.markDirty();
                log(p, "saved " + targetName + "'s " + AdminStore.data.knownMods.size() + " mods as the modpack list");
                GuardNet.send(p, ModCheck.view(t));
            }
            case "mod_allow", "mod_block", "mod_reset" -> {
                String id = str(o, "id").toLowerCase(java.util.Locale.ROOT);
                if (id.isEmpty()) break;
                AdminStore.data.allowedMods.remove(id);
                AdminStore.data.blockedMods.remove(id);
                if (a.equals("mod_allow")) AdminStore.data.allowedMods.add(id);
                if (a.equals("mod_block")) AdminStore.data.blockedMods.add(id);
                AdminStore.markDirty();
                log(p, a.substring(4) + " mod " + id);
                if (t != null) GuardNet.send(p, ModCheck.view(t));
            }
            // ---- protected areas
            case "find" -> { GuardNet.send(p, find(str(o, "q"))); return; }
            case "profile" -> { GuardNet.send(p, profile(p, str(o, "uuid"), str(o, "name"))); return; }
            case "note_add" -> {
                PlayerRec r = recordFor(o);
                String text = str(o, "text").trim();
                if (r == null || text.isEmpty()) break;
                AdminStore.Note n = new AdminStore.Note();
                n.text = text.length() > 300 ? text.substring(0, 300) : text; n.by = p.getGameProfile().getName(); n.time = System.currentTimeMillis();
                if (r.notes == null) r.notes = new ArrayList<>();
                r.notes.add(n);
                AdminStore.markDirty();
                staffNote(n.by + " added a note to " + r.name + ": " + n.text);
                GuardNet.send(p, profile(p, str(o, "uuid"), r.name)); return;
            }
            case "note_del" -> {
                PlayerRec r = recordFor(o);
                int i = (int) num(o, "index");
                if (r == null || r.notes == null || i < 0 || i >= r.notes.size()) break;
                r.notes.remove(i);
                AdminStore.markDirty();
                GuardNet.send(p, profile(p, str(o, "uuid"), r.name)); return;
            }
            case "inv_offline" -> {
                PlayerRec r = recordFor(o);
                if (r == null) break;
                InvSee.openOffline(p, uuidOf(r), r.name, o.has("ender") && o.get("ender").getAsBoolean());
                return;
            }
            case "death_restore" -> {
                DeathLog.restore(p, str(o, "uuid"), str(o, "id"));
                GuardNet.send(p, profile(p, str(o, "uuid"), "")); return;
            }
            case "report_close" -> Reports.close(p, str(o, "id"));
            case "lockdown" -> JoinGuard.setLockdown(p.getGameProfile().getName(), JoinGuard.lockdown() ? -1 : (long) num(o, "minutes"));
            case "lag_clear_items" -> {
                int n = LagFinder.clearItems(server, str(o, "dim"), (int) num(o, "x"), (int) num(o, "z"));
                log(p, "removed " + n + " dropped items at " + (int) num(o, "x") + " " + (int) num(o, "z"));
            }
            case "lag_refresh" -> LagFinder.snapshot(server, true);
            case "area_create" -> {
                AdminStore.Area ar = new AdminStore.Area();
                ar.id = Long.toString(System.currentTimeMillis(), 36);
                ar.name = orDefault(str(o, "name"), "Protected area " + (AdminStore.data.areas.size() + 1));
                ar.dim = p.level().dimension().location().toString();
                ar.x1 = (int) num(o, "x1"); ar.z1 = (int) num(o, "z1"); ar.x2 = (int) num(o, "x2"); ar.z2 = (int) num(o, "z2");
                ar.by = p.getGameProfile().getName();
                ar.created = System.currentTimeMillis();
                AdminStore.data.areas.add(ar);
                AdminStore.markDirty();
                Areas.reload();
                log(p, "protected area " + ar.name + " " + ar.x1 + "," + ar.z1 + " to " + ar.x2 + "," + ar.z2);
            }
            case "area_delete", "area_damage" -> {
                String id = str(o, "id");
                for (var it = AdminStore.data.areas.iterator(); it.hasNext(); ) {
                    AdminStore.Area ar = it.next();
                    if (!ar.id.equals(id)) continue;
                    if (a.equals("area_delete")) { it.remove(); log(p, "removed protected area " + ar.name); }
                    else ar.noDamage = !ar.noDamage;
                }
                AdminStore.markDirty();
                Areas.reload();
            }
            default -> { return; }
        }
        sendPanel(p);
    }

    private static void warn(ServerPlayer admin, JsonObject o) {
        PlayerRec r = recordFor(o);
        if (r == null) return;
        String reason = orDefault(str(o, "reason"), "Breaking the server rules");
        pruneWarns(r);
        Warn w = new Warn();
        w.reason = reason; w.by = admin.getGameProfile().getName(); w.time = System.currentTimeMillis();
        r.warns.add(w);
        AdminStore.markDirty();
        for (var en : AdminStore.data.players.entrySet()) if (en.getValue() == r) history(en.getKey(), r.name, "warn", reason, w.by);
        int limit = ACConfig.WARN_LIMIT.get();
        int count = r.warns.size();
        log(admin, "warned " + r.name + " (" + count + (limit > 0 ? "/" + limit : "") + "): " + reason);
        ServerPlayer t = target(o);
        if (t != null) {
            t.connection.send(new ClientboundSetTitlesAnimationPacket(10, 80, 20));
            t.connection.send(new ClientboundSetTitleTextPacket(Component.literal("WARNING " + count + (limit > 0 ? "/" + limit : ""))
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD)));
            t.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(reason).withStyle(ChatFormatting.YELLOW)));
            t.sendSystemMessage(Component.literal("[Staff] You have been warned (" + count + (limit > 0 ? "/" + limit : "") + "): " + reason)
                    .withStyle(ChatFormatting.RED));
            if (limit > 0 && count == limit - 1)
                t.sendSystemMessage(Component.literal("One more warning means a temporary ban.").withStyle(ChatFormatting.GOLD));
        }
        if (limit > 0 && count >= limit) {
            JsonObject b = new JsonObject();
            b.addProperty("uuid", o.has("uuid") ? str(o, "uuid") : "");
            b.addProperty("name", r.name);
            b.addProperty("reason", limit + " warnings (last: " + reason + ")");
            b.addProperty("minutes", ACConfig.WARN_BAN_MINUTES.get());
            b.addProperty("ip", true);
            b.addProperty("hwid", true);
            r.warns.clear();
            ban(admin, b);
        }
    }

    /** Adds a line to a player's punishment history (shown on their profile). */
    public static void history(String uuid, String name, String type, String reason, String by) {
        PlayerRec r = AdminStore.player(uuid, name);
        if (r.history == null) r.history = new ArrayList<>();
        AdminStore.Event e = new AdminStore.Event();
        e.type = type; e.reason = reason == null ? "" : reason; e.by = by; e.time = System.currentTimeMillis();
        r.history.add(e);
        while (r.history.size() > 60) r.history.remove(0);
        AdminStore.markDirty();
    }

    private static void pruneWarns(PlayerRec r) {
        long cutoff = System.currentTimeMillis() - ACConfig.WARN_EXPIRE_DAYS.get() * 86_400_000L;
        r.warns.removeIf(w -> w.time < cutoff);
    }

    private static void ban(ServerPlayer admin, JsonObject o) {
        String uuid = str(o, "uuid");
        String name = str(o, "name");
        if (uuid.isEmpty() && !name.isEmpty()) {
            for (var e : AdminStore.data.players.entrySet()) if (name.equalsIgnoreCase(e.getValue().name)) uuid = e.getKey();
        }
        if (uuid.isEmpty()) { tell(admin, "Unknown player " + name, ChatFormatting.RED); return; }
        PlayerRec r = AdminStore.player(uuid, null);
        if (r.name != null) name = r.name;
        String reason = orDefault(str(o, "reason"), "Banned by staff");
        long minutes = (long) num(o, "minutes");
        Date now = new Date();
        Date expires = minutes > 0 ? new Date(now.getTime() + minutes * 60_000L) : null;
        String by = admin.getGameProfile().getName();

        GameProfile profile = new GameProfile(UUID.fromString(uuid), name);
        server.getPlayerList().getBans().add(new UserBanListEntry(profile, now, by, expires, reason));
        int ips = 0, hwids = 0;
        if (!o.has("ip") || o.get("ip").getAsBoolean()) {
            for (String ip : r.ips) { server.getPlayerList().getIpBans().add(new IpBanListEntry(ip, now, by, expires, reason)); ips++; }
        }
        if (!o.has("hwid") || o.get("hwid").getAsBoolean()) {
            for (String h : r.hwids) {
                HwidBan hb = new HwidBan();
                hb.hwid = h; hb.name = name; hb.uuid = uuid; hb.reason = reason; hb.by = by;
                hb.created = now.getTime(); hb.expires = expires == null ? 0 : expires.getTime();
                AdminStore.data.hwidBans.add(hb);
                hwids++;
            }
        }
        history(uuid, name, "ban", (expires == null ? "permanent: " : duration(minutes) + ": ") + reason, by);
        AdminStore.markDirty();
        log(admin, "banned " + name + (expires == null ? " permanently" : " for " + duration(minutes)) + " (" + ips + " IP, " + hwids
                + " computer): " + reason);
        // kick everyone who is that player, on those IPs or on those computers
        for (ServerPlayer p : new ArrayList<>(server.getPlayerList().getPlayers())) {
            PlayerRec pr = AdminStore.player(p.getStringUUID(), null);
            boolean hit = p.getStringUUID().equals(uuid)
                    || (ips > 0 && r.ips.contains(p.getIpAddress()))
                    || (hwids > 0 && pr.hwids.stream().anyMatch(r.hwids::contains));
            if (hit) { Areas.excuseLogout(p.getUUID()); p.connection.disconnect(banMessage(reason, expires == null ? 0 : expires.getTime())); }
        }
    }

    private static void unban(ServerPlayer admin, String name) {
        if (name.isEmpty()) return;
        String uuid = null;
        PlayerRec r = null;
        for (var e : AdminStore.data.players.entrySet()) if (name.equalsIgnoreCase(e.getValue().name)) { uuid = e.getKey(); r = e.getValue(); }
        if (uuid != null) server.getPlayerList().getBans().remove(new GameProfile(UUID.fromString(uuid), r.name));
        if (r != null) {
            for (String ip : r.ips) server.getPlayerList().getIpBans().remove(ip);
            final PlayerRec rr = r;
            AdminStore.data.hwidBans.removeIf(h -> rr.hwids.contains(h.hwid) || name.equalsIgnoreCase(h.name));
        } else {
            AdminStore.data.hwidBans.removeIf(h -> name.equalsIgnoreCase(h.name));
        }
        if (uuid != null) history(uuid, r.name, "unban", "", admin.getGameProfile().getName());
        AdminStore.markDirty();
        log(admin, "unbanned " + name);
    }

    private static Component banMessage(String reason, long expires) {
        return Component.literal("You are banned from this server.\nReason: " + reason + "\n"
                + (expires == 0 ? "This ban is permanent." : "Ban ends: " + new Date(expires)));
    }

    // ------------------------------------------------------------------ panel data

    public static void sendPanel(ServerPlayer admin) {
        JsonObject o = new JsonObject();
        o.addProperty("t", "panel");
        o.addProperty("warnLimit", ACConfig.WARN_LIMIT.get());
        JsonObject me = new JsonObject();
        me.addProperty("vanish", VANISHED.contains(admin.getUUID()));
        me.addProperty("god", GOD.contains(admin.getUUID()));
        me.addProperty("fly", admin.getAbilities().mayfly);
        me.addProperty("nv", admin.hasEffect(MobEffects.NIGHT_VISION));
        JsonArray esp = new JsonArray();
        for (String s : ESP.getOrDefault(admin.getUUID(), Set.of())) esp.add(s);
        me.add("esp", esp);
        o.add("me", me);

        JsonArray players = new JsonArray();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            PlayerRec r = AdminStore.player(p.getStringUUID(), p.getGameProfile().getName());
            pruneWarns(r);
            JsonObject j = new JsonObject();
            j.addProperty("uuid", p.getStringUUID());
            j.addProperty("name", p.getGameProfile().getName());
            j.addProperty("health", Math.round(p.getHealth()));
            j.addProperty("maxHealth", Math.round(p.getMaxHealth()));
            j.addProperty("food", p.getFoodData().getFoodLevel());
            j.addProperty("dim", p.level().dimension().location().toString());
            j.addProperty("x", (int) p.getX()); j.addProperty("y", (int) p.getY()); j.addProperty("z", (int) p.getZ());
            j.addProperty("dist", admin.level() == p.level() ? (int) admin.distanceTo(p) : -1);
            j.addProperty("ping", p.connection.latency());
            j.addProperty("mode", p.gameMode.getGameModeForPlayer().getName());
            j.addProperty("warns", r.warns.size());
            j.addProperty("frozen", FROZEN.containsKey(p.getUUID()));
            j.addProperty("muted", MUTED.contains(p.getUUID()) || ChatGuard.mutedUntil(p) > System.currentTimeMillis());
            j.addProperty("op", server.getPlayerList().isOp(p.getGameProfile()));
            j.addProperty("ip", p.getIpAddress());
            j.addProperty("hwid", r.hwids.isEmpty() ? "-" : r.hwids.iterator().next().substring(0, Math.min(12, r.hwids.iterator().next().length())));
            j.addProperty("playMinutes", r.playMinutes);
            j.addProperty("firstSeen", r.firstSeen);
            j.addProperty("exempt", PlayerData.of(p).exempt());
            j.addProperty("mods", ModCheck.summary(p));
            j.addProperty("combat", Areas.combatSecondsLeft(p));
            JsonObject vl = new JsonObject();
            PlayerData.of(p).vl.forEach((k, v) -> { if (v >= 0.5) vl.addProperty(k, Math.round(v * 10) / 10.0); });
            j.add("vl", vl);
            JsonArray alts = new JsonArray();
            for (String s : alts(p.getStringUUID(), r)) alts.add(s);
            j.add("alts", alts);
            JsonArray warns = new JsonArray();
            for (Warn w : r.warns) warns.add(w.reason + " (by " + w.by + ")");
            j.add("warnList", warns);
            players.add(j);
        }
        o.add("players", players);

        JsonArray bases = new JsonArray();
        List<Base> sorted = new ArrayList<>(AdminStore.data.bases);
        sorted.sort(Comparator.comparingLong((Base b) -> b.lastActive).reversed());
        for (Base b : sorted) {
            JsonObject j = new JsonObject();
            j.addProperty("id", b.id); j.addProperty("owner", b.owner); j.addProperty("label", b.label);
            j.addProperty("dim", b.dim); j.addProperty("x", b.x); j.addProperty("y", b.y); j.addProperty("z", b.z);
            j.addProperty("reason", b.reason); j.addProperty("lastActive", b.lastActive);
            j.addProperty("dist", admin.level().dimension().location().toString().equals(b.dim)
                    ? (int) Math.sqrt(admin.distanceToSqr(b.x, b.y, b.z)) : -1);
            bases.add(j);
        }
        o.add("bases", bases);

        JsonArray ruins = new JsonArray();
        String here = admin.level().dimension().location().toString();
        for (JsonElement e : RuinList.get()) {
            JsonObject j = e.getAsJsonObject().deepCopy();
            j.addProperty("dist", here.equals(j.get("dim").getAsString())
                    ? (int) Math.sqrt(admin.distanceToSqr(j.get("x").getAsInt(), j.get("y").getAsInt(), j.get("z").getAsInt())) : -1);
            ruins.add(j);
        }
        o.add("ruins", ruins);

        JsonArray areas = new JsonArray();
        for (AdminStore.Area ar : AdminStore.data.areas) {
            JsonObject j = new JsonObject();
            j.addProperty("id", ar.id); j.addProperty("name", ar.name); j.addProperty("dim", ar.dim);
            j.addProperty("x1", Math.min(ar.x1, ar.x2)); j.addProperty("z1", Math.min(ar.z1, ar.z2));
            j.addProperty("x2", Math.max(ar.x1, ar.x2)); j.addProperty("z2", Math.max(ar.z1, ar.z2));
            j.addProperty("noDamage", ar.noDamage); j.addProperty("by", ar.by);
            areas.add(j);
        }
        o.add("areas", areas);
        o.add("voice", com.oppencraft.anticheat.compat.ModCompat.voiceGroups(server));
        o.addProperty("knownMods", AdminStore.data.knownMods.size());
        o.add("reports", Reports.json());
        o.add("chat", ChatLog.json(150));
        o.addProperty("openReports", Reports.openCount());
        o.add("lag", LagFinder.snapshot(server, false));
        o.addProperty("lockdown", JoinGuard.lockdown());
        o.addProperty("lockdownUntil", AdminStore.data.lockdownUntil);
        o.addProperty("adminX", admin.getBlockX()); o.addProperty("adminZ", admin.getBlockZ());

        JsonArray alerts = new JsonArray();
        synchronized (AdminService.class) { RECENT_ALERTS.forEach(alerts::add); }
        o.add("alerts", alerts);

        JsonArray bans = new JsonArray();
        long now = System.currentTimeMillis();
        for (UserBanListEntry e : server.getPlayerList().getBans().getEntries()) {
            JsonObject j = new JsonObject();
            j.addProperty("type", "player");
            j.addProperty("name", e.getDisplayName().getString());
            j.addProperty("reason", e.getReason());
            j.addProperty("by", e.getSource());
            j.addProperty("expires", e.getExpires() == null ? 0 : e.getExpires().getTime());
            bans.add(j);
        }
        for (HwidBan h : AdminStore.data.hwidBans) {
            if (h.expires != 0 && h.expires < now) continue;
            JsonObject j = new JsonObject();
            j.addProperty("type", "computer");
            j.addProperty("name", h.name);
            j.addProperty("reason", h.reason);
            j.addProperty("by", h.by);
            j.addProperty("expires", h.expires);
            bans.add(j);
        }
        o.add("bans", bans);
        GuardNet.send(admin, o);
    }

    private static void sendEsp(ServerPlayer admin, Set<String> esp, boolean slowScan) {
        JsonObject o = new JsonObject();
        o.addProperty("t", "esp");
        ServerLevel level = admin.serverLevel();
        JsonArray glow = new JsonArray();
        if (esp.contains("players")) {
            JsonArray arr = new JsonArray();
            for (ServerPlayer p : level.players()) {
                if (p == admin) continue;
                arr.add(entityBox(p, p.getGameProfile().getName()));
                glow.add(p.getId());
            }
            o.add("players", arr);
        }
        if (esp.contains("npcs") || esp.contains("mobs")) {
            JsonArray arr = new JsonArray();
            AABB area = admin.getBoundingBox().inflate(160, 96, 160);
            for (Entity e : level.getEntities((Entity) null, area, e -> e instanceof Mob)) {
                String ns = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getNamespace();
                boolean npc = !ns.equals("minecraft");
                if (npc && esp.contains("npcs") || !npc && esp.contains("mobs")) {
                    arr.add(entityBox(e, e.getName().getString()));
                    glow.add(e.getId());
                }
                if (arr.size() > 400) break;
            }
            o.add("npcs", arr);
        }
        o.add("glow", glow);
        if (slowScan && (esp.contains("chests") || esp.contains("loot"))) {
            JsonArray chests = new JsonArray(), loot = new JsonArray();
            int r = 4;
            int cx = admin.blockPosition().getX() >> 4, cz = admin.blockPosition().getZ() >> 4;
            for (int x = cx - r; x <= cx + r; x++) for (int z = cz - r; z <= cz + r; z++) {
                LevelChunk ch = level.getChunkSource().getChunkNow(x, z);
                if (ch == null) continue;
                for (BlockEntity be : ch.getBlockEntities().values()) {
                    if (!(be instanceof Container)) continue;
                    BlockPos bp = be.getBlockPos();
                    JsonArray a = new JsonArray(); a.add(bp.getX()); a.add(bp.getY()); a.add(bp.getZ());
                    if (ModCompat.isLootContainer(be)) { if (esp.contains("loot")) loot.add(a); }
                    else if (esp.contains("chests")) chests.add(a);
                }
            }
            o.add("chests", chests);
            o.add("loot", loot);
        }
        if (slowScan && esp.contains("ores")) {
            JsonArray ores = new JsonArray();
            BlockPos c = admin.blockPosition();
            BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
            for (int x = -16; x <= 16; x++) for (int y = -16; y <= 16; y++) for (int z = -16; z <= 16; z++) {
                BlockState s = level.getBlockState(m.set(c.getX() + x, c.getY() + y, c.getZ() + z));
                if (!s.is(Tags.Blocks.ORES)) continue;
                JsonArray a = new JsonArray(); a.add(m.getX()); a.add(m.getY()); a.add(m.getZ());
                a.add(BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath());
                ores.add(a);
                if (ores.size() > 600) break;
            }
            o.add("ores", ores);
        }
        GuardNet.send(admin, o);
    }

    private static JsonObject entityBox(Entity e, String name) {
        JsonObject j = new JsonObject();
        j.addProperty("id", e.getId());
        j.addProperty("name", name);
        AABB b = e.getBoundingBox();
        j.addProperty("x0", b.minX); j.addProperty("y0", b.minY); j.addProperty("z0", b.minZ);
        j.addProperty("x1", b.maxX); j.addProperty("y1", b.maxY); j.addProperty("z1", b.maxZ);
        return j;
    }

    // ------------------------------------------------------------------ helpers

    private static List<String> alts(String uuid, PlayerRec r) {
        List<String> out = new ArrayList<>();
        for (var e : AdminStore.data.players.entrySet()) {
            if (e.getKey().equals(uuid)) continue;
            PlayerRec o = e.getValue();
            boolean sameIp = o.ips.stream().anyMatch(r.ips::contains);
            boolean sameHw = o.hwids.stream().anyMatch(r.hwids::contains);
            if (sameIp || sameHw) out.add(o.name + (sameHw ? " (same computer)" : " (same IP)"));
        }
        return out;
    }

    private static void teleport(ServerPlayer who, ServerLevel level, Vec3 to) {
        who.teleportTo(level, to.x, to.y, to.z, who.getYRot(), who.getXRot());
    }

    private static ServerLevel level(String dim) {
        ResourceLocation rl = ResourceLocation.tryParse(dim);
        return rl == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, rl));
    }

    private static ServerPlayer target(JsonObject o) {
        String u = str(o, "uuid");
        if (!u.isEmpty()) {
            try { return server.getPlayerList().getPlayer(UUID.fromString(u)); } catch (IllegalArgumentException ignored) {}
        }
        String n = str(o, "name");
        return n.isEmpty() ? null : server.getPlayerList().getPlayerByName(n);
    }

    private static PlayerRec recordFor(JsonObject o) {
        String u = str(o, "uuid");
        if (!u.isEmpty() && AdminStore.data.players.containsKey(u)) return AdminStore.data.players.get(u);
        String n = str(o, "name");
        for (PlayerRec r : AdminStore.data.players.values()) if (n.equalsIgnoreCase(r.name)) return r;
        return null;
    }

    private static void tell(ServerPlayer p, String msg, ChatFormatting c) {
        p.sendSystemMessage(Component.literal(msg).withStyle(c));
    }

    public static void staffNote(String msg) {
        if (server == null) return;
        Component c = Component.literal("[Admin] ").withStyle(ChatFormatting.GOLD).append(Component.literal(msg).withStyle(ChatFormatting.GRAY));
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (isAdmin(p)) p.sendSystemMessage(c);
        AntiCheat.LOG.info("[Admin] {}", msg);
    }

    private static String uuidOf(PlayerRec r) {
        for (var e : AdminStore.data.players.entrySet()) if (e.getValue() == r) return e.getKey();
        return "";
    }

    /** Search every player who ever joined (names containing the text). One exact match opens the profile. */
    private static JsonObject find(String q) {
        q = q.trim().toLowerCase(java.util.Locale.ROOT);
        JsonObject o = new JsonObject();
        o.addProperty("t", "profile");
        JsonArray m = new JsonArray();
        if (q.length() >= 2) {
            List<Map.Entry<String, PlayerRec>> hits = new ArrayList<>();
            for (var e : AdminStore.data.players.entrySet()) if (e.getValue().name != null && e.getValue().name.toLowerCase(java.util.Locale.ROOT).contains(q)) hits.add(e);
            hits.sort(Comparator.comparingLong((Map.Entry<String, PlayerRec> e) -> e.getValue().lastSeen).reversed());
            for (var e : hits) {
                if (e.getValue().name.equalsIgnoreCase(q)) return profile(null, e.getKey(), "");
                if (m.size() < 24) { JsonObject j = new JsonObject(); j.addProperty("uuid", e.getKey()); j.addProperty("name", e.getValue().name);
                    j.addProperty("lastSeen", e.getValue().lastSeen); j.addProperty("online", server.getPlayerList().getPlayer(UUID.fromString(e.getKey())) != null); m.add(j); }
            }
        }
        o.add("matches", m);
        o.addProperty("query", q);
        return o;
    }

    /** Everything staff need about one player, online or not. */
    static JsonObject profile(ServerPlayer admin, String uuid, String name) {
        JsonObject o = new JsonObject();
        o.addProperty("t", "profile");
        if (uuid.isEmpty()) for (var e : AdminStore.data.players.entrySet()) if (name.equalsIgnoreCase(e.getValue().name)) uuid = e.getKey();
        PlayerRec r = AdminStore.data.players.get(uuid);
        if (r == null) { o.add("matches", new JsonArray()); o.addProperty("query", name); return o; }
        pruneWarns(r);
        ServerPlayer online = server.getPlayerList().getPlayer(UUID.fromString(uuid));
        o.addProperty("uuid", uuid); o.addProperty("name", r.name); o.addProperty("online", online != null);
        o.addProperty("firstSeen", r.firstSeen); o.addProperty("lastSeen", r.lastSeen); o.addProperty("playMinutes", r.playMinutes);
        o.addProperty("ips", r.ips.size()); o.addProperty("computers", r.hwids.size());
        GameProfile gp = new GameProfile(UUID.fromString(uuid), r.name);
        UserBanListEntry ban = server.getPlayerList().getBans().get(gp);
        o.addProperty("banned", ban != null ? ban.getReason() + (ban.getExpires() == null ? " (permanent)" : " (until " + ban.getExpires() + ")") : "");
        JsonArray alts = new JsonArray(); for (String a : alts(uuid, r)) alts.add(a); o.add("alts", alts);
        JsonArray warns = new JsonArray(); for (Warn w : r.warns) warns.add(w.reason + " (by " + w.by + ")"); o.add("warns", warns);
        JsonArray hist = new JsonArray();
        if (r.history != null) for (int i = r.history.size() - 1; i >= 0 && hist.size() < 20; i--) {
            AdminStore.Event e = r.history.get(i);
            JsonObject j = new JsonObject(); j.addProperty("type", e.type); j.addProperty("reason", e.reason); j.addProperty("by", e.by); j.addProperty("time", e.time); hist.add(j);
        }
        o.add("history", hist);
        JsonArray notes = new JsonArray();
        if (r.notes != null) for (AdminStore.Note n : r.notes) { JsonObject j = new JsonObject(); j.addProperty("text", n.text); j.addProperty("by", n.by); j.addProperty("time", n.time); notes.add(j); }
        o.add("notes", notes);
        int against = 0, made = 0;
        for (AdminStore.Report rep : AdminStore.data.reports) { if (uuid.equals(rep.targetUuid)) against++; if (uuid.equals(rep.byUuid)) made++; }
        o.addProperty("reportsAgainst", against); o.addProperty("reportsMade", made);
        o.add("deaths", DeathLog.json(server, uuid));
        return o;
    }

    public static void staffLog(ServerPlayer admin, String what) { log(admin, what); }

    private static void log(ServerPlayer admin, String what) {
        staffNote(admin.getGameProfile().getName() + " " + what);
        com.oppencraft.anticheat.Alerts.discord("🛡 Staff: " + admin.getGameProfile().getName(), what, 0x2E86C1);
    }

    static String duration(long minutes) {
        if (minutes % 1440 == 0) return (minutes / 1440) + " day(s)";
        if (minutes % 60 == 0) return (minutes / 60) + " hour(s)";
        return minutes + " min";
    }

    private static String str(JsonObject o, String k) {
        return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : "";
    }

    private static double num(JsonObject o, String k) {
        try { return o.has(k) ? o.get(k).getAsDouble() : 0; } catch (Exception e) { return 0; }
    }

    /** Oldest Oppencraft Guard version allowed to join (1.1.1: hitboxes / pie chart limited to creative). */
    private static final String MIN_GUARD = "1.1.1";

    static boolean olderThan(String v, String min) {
        String[] a = v.split("\\."), b = min.split("\\.");
        for (int i = 0; i < Math.max(a.length, b.length); i++) {
            int x = i < a.length ? parseInt(a[i]) : 0, y = i < b.length ? parseInt(b[i]) : 0;
            if (x != y) return x < y;
        }
        return false;
    }

    private static int parseInt(String s) {
        try { return Integer.parseInt(s.replaceAll("[^0-9]", "")); } catch (NumberFormatException e) { return 0; }
    }

    private static String orDefault(String s, String d) { return s == null || s.isBlank() ? d : s; }
}
