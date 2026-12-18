package com.oppencraft.anticheat.compat;

import java.util.UUID;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import de.maxhenkel.voicechat.api.ForgeVoicechatPlugin;
import de.maxhenkel.voicechat.api.Group;
import de.maxhenkel.voicechat.api.VoicechatApi;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.VoicechatServerStartedEvent;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Simple Voice Chat: lets staff see every group (passcode-locked ones too) and join any of them
 * without the passcode. Simple Voice Chat finds this class itself; it is never loaded without it.
 */
@ForgeVoicechatPlugin
public final class VoiceCompat implements VoicechatPlugin {
    private static volatile VoicechatServerApi api;

    @Override public String getPluginId() { return "oppencraft_anticheat"; }

    @Override public void initialize(VoicechatApi a) { }

    @Override
    public void registerEvents(EventRegistration r) {
        r.registerEvent(VoicechatServerStartedEvent.class, e -> api = e.getVoicechat());
    }

    static boolean ready() { return api != null; }

    static JsonObject groups(MinecraftServer server) {
        JsonObject o = new JsonObject();
        o.addProperty("installed", true);
        JsonArray arr = new JsonArray();
        VoicechatServerApi a = api;
        if (a == null) { o.add("groups", arr); return o; }
        for (Group g : a.getGroups()) {
            JsonObject j = new JsonObject();
            j.addProperty("id", g.getId().toString());
            j.addProperty("name", g.getName());
            j.addProperty("locked", g.hasPassword());
            j.addProperty("type", g.getType() == null ? "" : String.valueOf(g.getType()).toLowerCase());
            JsonArray members = new JsonArray();
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                VoicechatConnection c = a.getConnectionOf(p.getUUID());
                if (c != null && c.getGroup() != null && c.getGroup().getId().equals(g.getId())) members.add(p.getGameProfile().getName());
            }
            j.add("members", members);
            arr.add(j);
        }
        o.add("groups", arr);
        return o;
    }

    /** @return null when it worked, otherwise why not */
    static String join(ServerPlayer p, String groupId) {
        VoicechatServerApi a = api;
        if (a == null) return "Simple Voice Chat is not running.";
        VoicechatConnection c = a.getConnectionOf(p.getUUID());
        if (c == null || !c.isInstalled()) return "Your game is not connected to voice chat.";
        if (groupId == null || groupId.isEmpty()) { c.setGroup(null); return null; }
        Group g = a.getGroup(UUID.fromString(groupId));
        if (g == null) return "That group no longer exists.";
        c.setGroup(g);   // the API skips the passcode
        return null;
    }
}
