package com.oppencraft.anticheat.admin;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;

import com.oppencraft.anticheat.ACConfig;
import com.oppencraft.anticheat.Alerts;
import com.oppencraft.anticheat.AntiCheat;
import com.oppencraft.anticheat.PlayerData;
import com.oppencraft.anticheat.Violations;

/**
 * Client mod checks, from the list the Guard mod sends when a player joins.
 * Known cheat / x-ray / freecam / world-downloader / fullbright mods are refused. Anything that is neither on the
 * server nor on the modpack list is shown to staff (minimaps with cave mode and radar are fine).
 */
public final class ModCheck {
    private ModCheck() {}

    /** Mod ids that are cheat clients or cheat tools. */
    private static final Set<String> CHEAT_IDS = Set.of(
            "meteor-client", "meteor_client", "wurst", "rusherhack", "futureclient", "aristois",
            "bleachhack", "liquidbounce", "kamiblue", "konas", "phobos", "salhack", "forgehax", "wolfram",
            "thunderhack", "nekoclient", "baritone", "baritone-meteor", "tweakeroo", "freecam",
            "wdl", "worlddownloader", "worldtools", "seedcracker", "seedcrackerx", "seedmapper", "xray", "advancedxray",
            "xraymod", "xray_mod", "fullbright", "gammautils", "gamma_utils", "autofish", "inventorywalk", "invmove",
            "elytrafly", "chestesp", "killaura", "autoclicker", "freelook_cheat", "cheatutils", "cheat-utils", "trouser-streak",
            "trouserstreak", "meteor-rejects", "meteorrejects", "orefinder", "cave_finder", "nofall");
    /** Name / file name parts that give a cheat away. */
    private static final String[] CHEAT_WORDS = {"xray", "x-ray", "freecam", "baritone", "wurst", "liquidbounce", "meteor client",
            "meteor-client", "aristois", "killaura", "autoclicker", "seedcracker", "world downloader", "worlddownloader",
            "fullbright", "gamma utils", "cheat client", "hack client", "hacked client", "ore finder", "orefinder", "trouser"};

    public static void onHello(ServerPlayer p, JsonObject o) {
        if (!ACConfig.MOD_CHECK.get()) return;
        PlayerData d = PlayerData.of(p);
        List<String[]> mods = new ArrayList<>();
        if (o.has("mods")) for (JsonElement e : o.getAsJsonArray("mods")) {
            JsonArray a = e.getAsJsonArray();
            mods.add(new String[]{s(a, 0), s(a, 1), s(a, 2), s(a, 3)});
        }
        d.mods = mods;
        List<String> packs = new ArrayList<>();
        if (o.has("packs")) for (JsonElement e : o.getAsJsonArray("packs")) packs.add(e.getAsString());
        d.resourcePacks = packs;
        if (mods.isEmpty()) return;   // very old Guard version: nothing to judge

        List<String> cheats = new ArrayList<>();
        for (String[] m : mods) if (isCheat(m)) cheats.add(m[2] + " (" + m[0] + ")");
        for (String pk : packs) if (pk.toLowerCase(Locale.ROOT).contains("xray") || pk.toLowerCase(Locale.ROOT).contains("x-ray")) cheats.add("resource pack " + pk);
        if (o.has("gamma") && o.get("gamma").getAsDouble() > 1.01) cheats.add(String.format("brightness set to %.0f%% (fullbright)", o.get("gamma").getAsDouble() * 100));

        if (!cheats.isEmpty()) {
            String list = String.join(", ", cheats);
            Violations.flag(p, "CheatMod", 1.0, "");
            Alerts.notice(p, "CHEAT MOD", list);
            if (ACConfig.REFUSE_CHEAT_MODS.get()) {
                AntiCheat.LOG.warn("[Anticheat] refused {}: {}", p.getGameProfile().getName(), list);
                p.connection.disconnect(Component.literal("Remove these to play on this server:\n" + list));
            }
            return;
        }
        List<String> unusual = unusual(mods);
        if (unusual.isEmpty()) return;
        if (ACConfig.ONLY_KNOWN_MODS.get() && !AdminStore.data.knownMods.isEmpty()) {
            p.connection.disconnect(Component.literal("Only the Oppencraft modpack is allowed. Remove:\n" + String.join(", ", unusual)));
            Alerts.notice(p, "Refused: extra mods", String.join(", ", unusual));
            return;
        }
        Alerts.notice(p, "Mods not in the modpack", String.join(", ", unusual));
    }

    public static boolean isCheat(String[] m) {
        String id = m[0].toLowerCase(Locale.ROOT);
        if (AdminStore.data.allowedMods.contains(id)) return false;
        if (AdminStore.data.blockedMods.contains(id) || CHEAT_IDS.contains(id)) return true;
        for (String extra : ACConfig.EXTRA_BLOCKED_MODS.get()) {
            String x = extra.toLowerCase(Locale.ROOT);
            if (!x.isBlank() && (id.equals(x) || m[2].toLowerCase(Locale.ROOT).contains(x) || m[3].toLowerCase(Locale.ROOT).contains(x))) return true;
        }
        String hay = (m[2] + " " + m[3]).toLowerCase(Locale.ROOT);
        for (String w : CHEAT_WORDS) if (hay.contains(w)) return true;
        return false;
    }

    /** Mods that are not on the server, not on the modpack list and not allowed by staff. */
    public static List<String> unusual(List<String[]> mods) {
        List<String> out = new ArrayList<>();
        ModList server = ModList.get();
        for (String[] m : mods) {
            String id = m[0].toLowerCase(Locale.ROOT);
            if (server.isLoaded(id) || AdminStore.data.knownMods.contains(id) || AdminStore.data.allowedMods.contains(id)) continue;
            if (AdminStore.data.knownMods.isEmpty() && isClientOnlyBasic(id)) continue;
            out.add(m[0]);
        }
        return out;
    }

    /** Before staff saved a modpack list, the basics every NeoForge client has are not "unusual". */
    private static boolean isClientOnlyBasic(String id) {
        return id.equals("minecraft") || id.equals("neoforge") || id.equals("oppencraft_guard");
    }

    /** The panel's mod view for one player. */
    public static JsonObject view(ServerPlayer t) {
        PlayerData d = PlayerData.of(t);
        JsonObject o = new JsonObject();
        o.addProperty("t", "mods");
        o.addProperty("uuid", t.getStringUUID());
        o.addProperty("name", t.getGameProfile().getName());
        o.addProperty("known", AdminStore.data.knownMods.size());
        List<String> unusual = unusual(d.mods);
        JsonArray arr = new JsonArray();
        for (String[] m : d.mods) {
            JsonObject j = new JsonObject();
            j.addProperty("id", m[0]); j.addProperty("version", m[1]); j.addProperty("name", m[2]); j.addProperty("file", m[3]);
            j.addProperty("status", isCheat(m) ? "cheat" : unusual.contains(m[0]) ? "unusual" : "ok");
            arr.add(j);
        }
        o.add("mods", arr);
        JsonArray packs = new JsonArray();
        d.resourcePacks.forEach(packs::add);
        o.add("packs", packs);
        return o;
    }

    static String summary(ServerPlayer t) {
        PlayerData d = PlayerData.of(t);
        if (d.mods.isEmpty()) return "";
        int cheat = 0;
        for (String[] m : d.mods) if (isCheat(m)) cheat++;
        int unusual = unusual(d.mods).size();
        return d.mods.size() + " mods" + (unusual > 0 ? ", " + unusual + " not in pack" : "") + (cheat > 0 ? ", " + cheat + " CHEAT" : "");
    }

    private static String s(JsonArray a, int i) { return a.size() > i && !a.get(i).isJsonNull() ? a.get(i).getAsString() : ""; }
}
