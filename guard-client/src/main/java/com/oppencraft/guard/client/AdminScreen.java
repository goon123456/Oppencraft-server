package com.oppencraft.guard.client;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.function.Supplier;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import com.oppencraft.guard.GuardMod;

/**
 * The staff panel. Pages on the left like a hacked-client menu, but everything it does is asked of the
 * server, which checks the staff member's rank before doing anything.
 */
public final class AdminScreen extends Screen {
    private static final int BG = 0xE0101418, PANEL = 0xF01A2027, ROW = 0xFF2A3542, ROWBG = 0xFF1F262E, ROW_SEL = 0xFF2E5A3A, ACCENT = 0xFF3DDC84;
    private static final int TEXT = 0xFFE6E6E6, DIM = 0xFF9AA4AE, RED = 0xFFFF5555, YELLOW = 0xFFFFD25A;
    private static final String[] TABS = {"Players", "Reports", "Chat", "Bases", "Ruins", "Areas", "Voice", "Alerts", "Bans", "Lag", "Tools", "ESP"};

    // remembered between refreshes and between openings
    private static String tab = "Players";
    private static String ruinFilter = "all";
    private static JsonObject modsData = new JsonObject();
    private static JsonObject profileData = new JsonObject();
    private static String search = "", noteText = "", chatFilter = "";
    private static String areaName = "", ax1 = "", az1 = "", ax2 = "", az2 = "";
    private static String selected = "";
    private static String reason = "", duration = "1d", broadcast = "", baseLabel = "";
    private static boolean banIp = true, banHwid = true;
    private static int scroll;

    private JsonObject data = new JsonObject();
    private int wx, wy, ww, wh, cx, cy, cw, ch;
    private int ticks;
    private float ui = 1f;          // the panel is drawn smaller on small screens so everything fits
    private int vw, vh;             // screen size in panel units

    public AdminScreen() {
        super(Component.literal("Oppencraft Admin"));
    }

    private boolean pendingRebuild;

    public void update(JsonObject o) {
        this.data = o;
        // don't rebuild while someone is typing (it would drop the text box focus); do it when they finish
        if (getFocused() instanceof EditBox) pendingRebuild = true;
        else rebuildWidgets();
    }

    /** Called every client tick while open: ask the server for fresh data every 2 seconds. */
    public void tick2() {
        boolean typing = getFocused() instanceof EditBox;
        if (pendingRebuild && !typing) { pendingRebuild = false; rebuildWidgets(); }
        if (++ticks % 40 == 0 && !typing) {
            GuardMod.action("refresh");
            if (tab.equals("Profile") && profileData.has("uuid")) GuardMod.action("profile", "uuid", profileData.get("uuid").getAsString());
        }
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        texts.clear();
        rects.clear();
        ui = Math.min(1f, Math.min(width / 576f, height / 336f));
        vw = (int) (width / ui);
        vh = (int) (height / ui);
        ww = Math.min(vw - 16, 560);
        wh = Math.min(vh - 16, 320);
        wx = (vw - ww) / 2;
        wy = (vh - wh) / 2;
        int side = 74;
        cx = wx + side + 6; cy = wy + 22; cw = ww - side - 12; ch = wh - 28;

        int ty = wy + 24;
        for (String t : TABS) {
            final String tt = t;
            int open = t.equals("Reports") && data.has("openReports") ? data.get("openReports").getAsInt() : 0;
            String label = open > 0 ? t + " (" + open + ")" : t;
            addRenderableWidget(new Flat(wx + 4, ty, side - 4, 18, () -> label, () -> tab.equals(tt) ? 1 : (open > 0 ? 4 : 0), b -> {
                tab = tt; scroll = 0; rebuildWidgets();
            }));
            ty += 21;
        }
        addRenderableWidget(new Flat(wx + 4, wy + wh - 22, side - 4, 18, () -> "Close", () -> 0, b -> onClose()));

        switch (tab) {
            case "Players" -> players();
            case "Reports" -> reports();
            case "Chat" -> chat();
            case "Profile" -> profile();
            case "Lag" -> lag();
            case "Bases" -> bases();
            case "Ruins" -> ruins();
            case "Areas" -> areas();
            case "Voice" -> voice();
            case "Mods" -> mods();
            case "Alerts" -> alerts();
            case "Bans" -> bans();
            case "Tools" -> tools();
            case "ESP" -> esp();
            default -> { }
        }
    }

    // ------------------------------------------------------------------ pages

    private void players() {
        JsonArray ps = arr("players");
        int listW = 110;
        int rowH = 14;
        int visible = (ch - 44) / rowH;
        scroll = Math.max(0, Math.min(scroll, Math.max(0, ps.size() - visible)));
        addRenderableWidget(box(cx, cy + ch - 38, listW, search, "find any player", v -> search = v));
        addRenderableWidget(new Flat(cx, cy + ch - 19, listW, 16, () -> "Find player", () -> 2, b -> {
            if (search.trim().length() < 2) return;
            profileData = new JsonObject(); tab = "Profile"; scroll = 0;
            GuardMod.action("find", "q", search.trim());
            rebuildWidgets();
        }));
        JsonObject sel = null;
        for (JsonElement e : ps) if (e.getAsJsonObject().get("uuid").getAsString().equals(selected)) sel = e.getAsJsonObject();
        if (sel == null && !ps.isEmpty()) { sel = ps.get(0).getAsJsonObject(); selected = sel.get("uuid").getAsString(); }
        for (int i = scroll; i < ps.size() && i - scroll < visible; i++) {
            JsonObject p = ps.get(i).getAsJsonObject();
            String uuid = p.get("uuid").getAsString();
            int warns = p.get("warns").getAsInt();
            boolean flagged = p.getAsJsonObject("vl").size() > 0;
            String label = (flagged ? "⚠ " : "") + p.get("name").getAsString() + (warns > 0 ? " [" + warns + "]" : "");
            addRenderableWidget(new Flat(cx, cy + (i - scroll) * rowH, listW, rowH - 1, () -> label,
                    () -> uuid.equals(selected) ? 1 : 0, b -> { selected = uuid; rebuildWidgets(); }));
        }
        if (sel == null) { text(cx + listW + 8, cy + 4, "No players online.", DIM); return; }
        final JsonObject s = sel;
        String uuid = s.get("uuid").getAsString();
        int x = cx + listW + 8, y = cy;
        int dw = cw - listW - 8;
        text(x, y, s.get("name").getAsString() + (s.get("op").getAsBoolean() ? "  (operator)" : ""), ACCENT);
        y += 11;
        text(x, y, "Health " + s.get("health").getAsInt() + "/" + s.get("maxHealth").getAsInt() + "   Food " + s.get("food").getAsInt()
                + "   Ping " + s.get("ping").getAsInt() + " ms   " + s.get("mode").getAsString(), TEXT);
        y += 10;
        text(x, y, s.get("x").getAsInt() + " " + s.get("y").getAsInt() + " " + s.get("z").getAsInt() + "  " + shortDim(s.get("dim").getAsString())
                + (s.get("dist").getAsInt() >= 0 ? "   " + s.get("dist").getAsInt() + " m away" : ""), TEXT);
        y += 10;
        text(x, y, "Played " + hours(s.get("playMinutes").getAsLong()) + "   IP " + s.get("ip").getAsString() + "   PC " + s.get("hwid").getAsString(), DIM);
        y += 10;
        int limit = data.has("warnLimit") ? data.get("warnLimit").getAsInt() : 3;
        text(x, y, "Warnings: " + s.get("warns").getAsInt() + (limit > 0 ? "/" + limit : ""), s.get("warns").getAsInt() > 0 ? YELLOW : TEXT);
        JsonObject vl = s.getAsJsonObject("vl");
        StringBuilder sb = new StringBuilder();
        for (var e : vl.entrySet()) sb.append(e.getKey()).append(' ').append(e.getValue().getAsDouble()).append("  ");
        text(x + 80, y, vl.size() == 0 ? "Anticheat: clean" + (s.get("exempt").getAsBoolean() ? " (exempt)" : "") : "Anticheat: " + sb, vl.size() == 0 ? DIM : RED);
        y += 10;
        JsonArray alts = s.getAsJsonArray("alts");
        if (!alts.isEmpty()) { text(x, y, "Other accounts: " + join(alts), YELLOW); y += 10; }
        String modSum = s.has("mods") ? s.get("mods").getAsString() : "";
        long combat = s.has("combat") ? s.get("combat").getAsLong() : 0;
        text(x, y + 3, (modSum.isEmpty() ? "Mods: not reported" : "Mods: " + modSum)
                + (combat > 0 ? "   IN COMBAT " + (combat >= 60 ? combat / 60 + "m " : "") + combat % 60 + "s" : ""),
                modSum.contains("CHEAT") ? RED : modSum.contains("not in pack") || combat > 0 ? YELLOW : DIM);
        addRenderableWidget(new Flat(x + dw - 70, y, 70, 14, () -> "See mods", () -> 0, b -> {
            modsData = new JsonObject();
            tab = "Mods"; scroll = 0;
            GuardMod.action("mods_view", "uuid", uuid);
            rebuildWidgets();
        }));
        y += 16;
        y += 3;

        // action buttons, 4 per row
        int bw = (dw - 9) / 4, bh = 16;
        String[][] acts = {
                {"Teleport to", "tp_to"}, {"Bring here", "tp_here"}, {"Spectate", "spectate"},
                {s.get("frozen").getAsBoolean() ? "Unfreeze" : "Freeze", "freeze"},
                {s.get("muted").getAsBoolean() ? "Unmute" : "Mute", "mute"}, {"Heal + feed", "heal"}, {"Clear effects", "clear_effects"},
                {"Inventory", "invsee"}, {"Ender chest", "endersee"}, {"Reset anticheat", "reset_vl"},
                {s.get("exempt").getAsBoolean() ? "Stop exempt" : "Exempt 30 min", "exempt"}, {"Clear warnings", "clear_warns"},
                {"Profile + notes", "profile"}, {"Deaths / items", "profile"}};
        for (int i = 0; i < acts.length; i++) {
            String[] a = acts[i];
            int bx = x + (i % 4) * (bw + 3), by = y + (i / 4) * (bh + 3);
            addRenderableWidget(new Flat(bx, by, bw, bh, () -> a[0], () -> 0, b -> {
                if (a[1].equals("exempt")) GuardMod.action("exempt", "uuid", uuid, "minutes", s.get("exempt").getAsBoolean() ? 0 : 30);
                else if (a[1].equals("profile")) { profileData = new JsonObject(); tab = "Profile"; scroll = 0; GuardMod.action("profile", "uuid", uuid); rebuildWidgets(); }
                else if (a[1].equals("mute")) { long m = parseMinutes(duration); GuardMod.action("mute", "uuid", uuid, "minutes", m > 0 ? m : 0, "reason", reason); }
                else GuardMod.action(a[1], "uuid", uuid);
                if (a[1].equals("invsee") || a[1].equals("endersee")) onClose();
            }));
        }
        y += 4 * (bh + 3) + 4;

        text(x, y + 4, "Reason", DIM);
        EditBox rb = new EditBox(font, x + 42, y, dw - 42, 16, Component.literal("Reason"));
        rb.setMaxLength(200);
        rb.setValue(reason);
        rb.setResponder(v -> reason = v);
        rb.setHint(Component.literal("why (shown to the player)"));
        addRenderableWidget(rb);
        y += 19;
        String[][] quick = {{"Hacking", "7d"}, {"X-ray", "3d"}, {"Griefing", "3d"}, {"Toxic", "1h"}, {"Spam/ads", "1d"}, {"Exploiting", "3d"}};
        int qw = (dw - 5 * 2) / 6;
        for (int i = 0; i < quick.length; i++) {
            String[] q = quick[i];
            addRenderableWidget(new Flat(x + i * (qw + 2), y, qw, 13, () -> q[0], () -> reason.equals(q[0]) ? 1 : 0, b -> {
                reason = q[0]; duration = q[1]; rebuildWidgets(); }));
        }
        y += 16;
        addRenderableWidget(new Flat(x, y, bw, bh, () -> "Warn", () -> 3, b -> { GuardMod.action("warn", "uuid", uuid, "reason", reason); }));
        addRenderableWidget(new Flat(x + bw + 3, y, bw, bh, () -> "Kick", () -> 3, b -> { GuardMod.action("kick", "uuid", uuid, "reason", reason); }));
        y += bh + 4;
        text(x, y + 4, "Length", DIM);
        EditBox db = new EditBox(font, x + 42, y, 50, 16, Component.literal("Duration"));
        db.setValue(duration);
        db.setResponder(v -> duration = v);
        addRenderableWidget(db);
        addRenderableWidget(new Flat(x + 96, y, 60, bh, () -> "IP ban", () -> banIp ? 2 : 0, b -> { banIp = !banIp; }));
        addRenderableWidget(new Flat(x + 159, y, 76, bh, () -> "Computer ban", () -> banHwid ? 2 : 0, b -> { banHwid = !banHwid; }));
        addRenderableWidget(new Flat(x + 238, y, Math.max(50, dw - 238), bh, () -> "BAN", () -> 3, b -> {
            long min = parseMinutes(duration);
            if (min < 0) return;
            GuardMod.action("ban", "uuid", uuid, "name", s.get("name").getAsString(), "reason", reason, "minutes", min, "ip", banIp, "hwid", banHwid);
        }));
        y += bh + 2;
        text(x, y + 2, "Length (for Mute and BAN): 30m, 12h, 7d, 2w or perm" + (parseMinutes(duration) < 0 ? "  <- not understood" : ""),
                parseMinutes(duration) < 0 ? RED : DIM);
        JsonArray wl = s.getAsJsonArray("warnList");
        if (!wl.isEmpty()) text(x, y + 12, "Last warning: " + wl.get(wl.size() - 1).getAsString(), DIM);
    }

    private void bases() {
        JsonArray bs = arr("bases");
        text(cx, cy, "Found automatically from spawn points and building. " + bs.size() + " bases.", DIM);
        int rowH = 30, top = cy + 14;
        int visible = Math.max(1, (ch - 16) / rowH);
        scroll = Math.max(0, Math.min(scroll, Math.max(0, bs.size() - visible)));
        for (int i = scroll; i < bs.size() && i - scroll < visible; i++) {
            JsonObject b = bs.get(i).getAsJsonObject();
            int y = top + (i - scroll) * rowH;
            String id = b.get("id").getAsString();
            rect(cx, y, cx + cw, y + rowH - 3, ROWBG);
            String label = b.get("label").getAsString();
            text(cx + 4, y + 3, b.get("owner").getAsString() + "'s base" + (label.isEmpty() ? "" : " \"" + label + "\"")
                    + "   " + b.get("x").getAsInt() + " " + b.get("y").getAsInt() + " " + b.get("z").getAsInt() + " " + shortDim(b.get("dim").getAsString())
                    + (b.get("dist").getAsInt() >= 0 ? "   " + b.get("dist").getAsInt() + " m" : ""), TEXT);
            text(cx + 4, y + 14, b.get("reason").getAsString() + "  -  active " + ago(b.get("lastActive").getAsLong()), DIM);
            addRenderableWidget(new Flat(cx + cw - 118, y + 4, 40, 18, () -> "TP", () -> 2, bt ->
                    GuardMod.action("tp_pos", "dim", b.get("dim").getAsString(), "x", b.get("x").getAsInt(), "y", b.get("y").getAsInt(), "z", b.get("z").getAsInt())));
            addRenderableWidget(new Flat(cx + cw - 76, y + 4, 34, 18, () -> "Name", () -> 0, bt -> {
                if (!baseLabel.isBlank()) GuardMod.action("base_rename", "id", id, "label", baseLabel);
            }));
            addRenderableWidget(new Flat(cx + cw - 40, y + 4, 36, 18, () -> "Del", () -> 3, bt -> GuardMod.action("base_delete", "id", id)));
        }
        EditBox lb = new EditBox(font, cx, cy + ch - 16, 160, 16, Component.literal("Name"));
        lb.setHint(Component.literal("name, then press Name on a base"));
        lb.setValue(baseLabel);
        lb.setResponder(v -> baseLabel = v);
        addRenderableWidget(lb);
    }

    private static final String[][] RUIN_TYPES = {
            {"all", "All"}, {"city", "City"}, {"town", "Towns"}, {"base", "Bases"}, {"bunker", "Bunkers"},
            {"gas_station", "Gas"}, {"radio_tower", "Radio"}, {"crashed_plane", "Planes"}, {"farm", "Farms"},
            {"substation", "Power"}, {"bridge", "Bridges"}, {"ski_resort", "Ski"}};

    private static String ruinTypeName(String type) {
        return switch (type) {
            case "city" -> "City"; case "town" -> "Town"; case "base" -> "Military base"; case "bunker" -> "Bunker";
            case "gas_station" -> "Gas station"; case "radio_tower" -> "Radio tower"; case "crashed_plane" -> "Crashed plane";
            case "farm" -> "Farm"; case "substation" -> "Substation"; case "bridge" -> "Bridge"; case "ski_resort" -> "Ski resort"; default -> pretty(type);
        };
    }

    /** "water_tower" -> "Water tower", so new ruin types work without a code change. */
    private static String pretty(String type) {
        String t = type.replace('_', ' ').trim();
        return t.isEmpty() ? "Other" : Character.toUpperCase(t.charAt(0)) + t.substring(1);
    }

    private static int ruinTypeOrder(String type) {
        for (int i = 0; i < RUIN_TYPES.length; i++) if (RUIN_TYPES[i][0].equals(type)) return i;
        return RUIN_TYPES.length;
    }

    private void ruins() {
        JsonArray all = arr("ruins");
        // type filter buttons: the known types first, then any new type found in the list; wraps to more rows
        java.util.List<String[]> types = new java.util.ArrayList<>(java.util.Arrays.asList(RUIN_TYPES));
        for (var e : all) {
            String ty = e.getAsJsonObject().get("type").getAsString();
            if (types.stream().noneMatch(t -> t[0].equals(ty))) types.add(new String[]{ty, pretty(ty)});
        }
        int bx = cx, by = cy;
        for (String[] t : types) {
            int n = 0;
            for (var e : all) if (t[0].equals("all") || t[0].equals(e.getAsJsonObject().get("type").getAsString())) n++;
            if (n == 0) continue;
            String lbl = t[1];
            int w = font.width(lbl) + 10;
            if (bx + w > cx + cw) { bx = cx; by += 19; }
            final String key = t[0];
            addRenderableWidget(new Flat(bx, by, w, 16, () -> lbl, () -> ruinFilter.equals(key) ? 1 : 0, b -> {
                ruinFilter = key; scroll = 0; rebuildWidgets();
            }));
            bx += w + 3;
        }
        int filterH = by - cy;
        java.util.List<JsonObject> rs = new java.util.ArrayList<>();
        for (var e : all) {
            JsonObject r = e.getAsJsonObject();
            if (ruinFilter.equals("all") || ruinFilter.equals(r.get("type").getAsString())) rs.add(r);
        }
        rs.sort(java.util.Comparator.comparingInt((JsonObject r) -> ruinTypeOrder(r.get("type").getAsString()))
                .thenComparing(r -> r.get("name").getAsString()));
        if (all.isEmpty()) { text(cx, cy + 22, "No ruin list on the server (config/oppencraft-ruins.json).", DIM); return; }
        int rowH = 26, top = cy + 20 + filterH;
        int visible = Math.max(1, (ch - 22 - filterH) / rowH);
        scroll = Math.max(0, Math.min(scroll, Math.max(0, rs.size() - visible)));
        for (int i = scroll; i < rs.size() && i - scroll < visible; i++) {
            JsonObject r = rs.get(i);
            int y = top + (i - scroll) * rowH;
            rect(cx, y, cx + cw, y + rowH - 3, ROWBG);
            boolean rad = r.get("radiated").getAsBoolean();
            int dist = r.get("dist").getAsInt();
            text(cx + 4, y + 2, r.get("name").getAsString() + (rad ? "  [radiation]" : ""), rad ? YELLOW : TEXT);
            text(cx + 4, y + 12, ruinTypeName(r.get("type").getAsString()) + "  -  " + r.get("x").getAsInt() + " " + r.get("y").getAsInt() + " " + r.get("z").getAsInt()
                    + "  -  " + r.get("buildings").getAsInt() + (r.get("buildings").getAsInt() == 1 ? " building, " : " buildings, ")
                    + r.get("loot").getAsInt() + " loot"
                    + (dist >= 0 ? "  -  " + dist + " m" : ""), DIM);
            addRenderableWidget(new Flat(cx + cw - 44, y + 3, 40, 17, () -> "TP", () -> 2, bt ->
                    GuardMod.action("tp_pos", "dim", r.get("dim").getAsString(), "x", r.get("x").getAsInt(), "y", r.get("y").getAsInt(), "z", r.get("z").getAsInt())));
        }
    }

    public void setMods(JsonObject o) {
        modsData = o;
        if (tab.equals("Mods")) rebuildWidgets();
    }

    private void mods() {
        addRenderableWidget(new Flat(cx, cy, 50, 16, () -> "< Back", () -> 0, b -> { tab = "Players"; scroll = 0; rebuildWidgets(); }));
        if (!modsData.has("mods")) { text(cx + 58, cy + 4, "Asking the server...", DIM); return; }
        String uuid = modsData.get("uuid").getAsString();
        JsonArray ms = modsData.getAsJsonArray("mods");
        int unusual = 0, cheat = 0;
        for (var e : ms) {
            String st = e.getAsJsonObject().get("status").getAsString();
            if (st.equals("cheat")) cheat++; else if (st.equals("unusual")) unusual++;
        }
        text(cx + 58, cy + 4, modsData.get("name").getAsString() + ": " + ms.size() + " mods, " + unusual + " not in the modpack, " + cheat + " cheat",
                cheat > 0 ? RED : unusual > 0 ? YELLOW : TEXT);
        addRenderableWidget(new Flat(cx + cw - 150, cy, 150, 16, () -> "Use as the modpack list", () -> 2,
                b -> GuardMod.action("mods_learn", "uuid", uuid)));
        int known = modsData.has("known") ? modsData.get("known").getAsInt() : 0;
        text(cx, cy + 20, known == 0 ? "No modpack list saved yet: open a staff member with the clean modpack and press \"Use as the modpack list\"."
                : "Modpack list: " + known + " mods. Yellow = not in the modpack, red = cheat (refused at join).", DIM);
        // cheats and unusual first
        java.util.List<JsonObject> rows = new java.util.ArrayList<>();
        for (var e : ms) rows.add(e.getAsJsonObject());
        rows.sort(java.util.Comparator.comparingInt((JsonObject r) -> switch (r.get("status").getAsString()) {
            case "cheat" -> 0; case "unusual" -> 1; default -> 2; }).thenComparing(r -> r.get("name").getAsString().toLowerCase()));
        int rowH = 16, top = cy + 34;
        int visible = Math.max(1, (ch - 36) / rowH);
        scroll = Math.max(0, Math.min(scroll, Math.max(0, rows.size() - visible)));
        for (int i = scroll; i < rows.size() && i - scroll < visible; i++) {
            JsonObject m = rows.get(i);
            int y = top + (i - scroll) * rowH;
            String st = m.get("status").getAsString();
            rect(cx, y, cx + cw, y + rowH - 2, ROWBG);
            text(cx + 4, y + 3, m.get("name").getAsString() + "  (" + m.get("id").getAsString() + " " + m.get("version").getAsString() + ")",
                    st.equals("cheat") ? RED : st.equals("unusual") ? YELLOW : TEXT);
            String id = m.get("id").getAsString();
            if (!st.equals("ok")) {
                addRenderableWidget(new Flat(cx + cw - 96, y + 1, 46, 12, () -> "Allow", () -> 2, b -> GuardMod.action("mod_allow", "id", id, "uuid", uuid)));
            }
            addRenderableWidget(new Flat(cx + cw - 48, y + 1, 46, 12, () -> st.equals("cheat") ? "Reset" : "Block", () -> 3,
                    b -> GuardMod.action(st.equals("cheat") ? "mod_reset" : "mod_block", "id", id, "uuid", uuid)));
        }
    }

    private void areas() {
        JsonArray as = arr("areas");
        int ax = data.has("adminX") ? data.get("adminX").getAsInt() : 0, az = data.has("adminZ") ? data.get("adminZ").getAsInt() : 0;
        text(cx, cy + 4, "Nobody but operators can change blocks inside (TNT, fire, pistons, machines and mobs included).", DIM);
        int y = cy + 16;
        EditBox nb = box(cx, y, 120, areaName, "area name", v -> areaName = v);
        addRenderableWidget(nb);
        int bx = cx + 124;
        addRenderableWidget(box(bx, y, 46, ax1, "x1", v -> ax1 = v));
        addRenderableWidget(box(bx + 48, y, 46, az1, "z1", v -> az1 = v));
        addRenderableWidget(new Flat(bx + 96, y, 70, 16, () -> "Corner 1 = me", () -> 0, b -> {
            ax1 = String.valueOf(ax); az1 = String.valueOf(az); rebuildWidgets(); }));
        addRenderableWidget(box(bx + 170, y, 46, ax2, "x2", v -> ax2 = v));
        addRenderableWidget(box(bx + 218, y, 46, az2, "z2", v -> az2 = v));
        addRenderableWidget(new Flat(bx + 266, y, 70, 16, () -> "Corner 2 = me", () -> 0, b -> {
            ax2 = String.valueOf(ax); az2 = String.valueOf(az); rebuildWidgets(); }));
        addRenderableWidget(new Flat(cx + cw - 60, y, 60, 16, () -> "Protect", () -> 2, b -> {
            try {
                GuardMod.action("area_create", "name", areaName, "x1", Integer.parseInt(ax1.trim()), "z1", Integer.parseInt(az1.trim()),
                        "x2", Integer.parseInt(ax2.trim()), "z2", Integer.parseInt(az2.trim()));
                areaName = ""; ax1 = az1 = ax2 = az2 = "";
            } catch (NumberFormatException ignored) { }
        }));
        y += 22;
        if (as.isEmpty()) { text(cx, y + 4, "No protected areas yet. Stand at one corner, press Corner 1, walk to the other, press Corner 2, then Protect.", DIM); return; }
        int rowH = 26;
        int visible = Math.max(1, (cy + ch - y) / rowH);
        scroll = Math.max(0, Math.min(scroll, Math.max(0, as.size() - visible)));
        for (int i = scroll; i < as.size() && i - scroll < visible; i++) {
            JsonObject a = as.get(i).getAsJsonObject();
            int ry = y + (i - scroll) * rowH;
            rect(cx, ry, cx + cw, ry + rowH - 3, ROWBG);
            int w = a.get("x2").getAsInt() - a.get("x1").getAsInt() + 1, h = a.get("z2").getAsInt() - a.get("z1").getAsInt() + 1;
            text(cx + 4, ry + 2, a.get("name").getAsString(), TEXT);
            text(cx + 4, ry + 12, a.get("x1").getAsInt() + " " + a.get("z1").getAsInt() + " to " + a.get("x2").getAsInt() + " " + a.get("z2").getAsInt()
                    + "  (" + w + " x " + h + ")  " + shortDim(a.get("dim").getAsString()) + "  by " + a.get("by").getAsString(), DIM);
            String id = a.get("id").getAsString();
            boolean nd = a.get("noDamage").getAsBoolean();
            addRenderableWidget(new Flat(cx + cw - 214, ry + 3, 110, 17, () -> nd ? "No damage: ON" : "No damage: OFF", () -> nd ? 2 : 0,
                    b -> GuardMod.action("area_damage", "id", id)));
            addRenderableWidget(new Flat(cx + cw - 100, ry + 3, 40, 17, () -> "TP", () -> 2, b -> GuardMod.action("tp_top", "dim", a.get("dim").getAsString(),
                    "x", (a.get("x1").getAsInt() + a.get("x2").getAsInt()) / 2, "z", (a.get("z1").getAsInt() + a.get("z2").getAsInt()) / 2)));
            addRenderableWidget(new Flat(cx + cw - 56, ry + 3, 52, 17, () -> "Delete", () -> 3, b -> GuardMod.action("area_delete", "id", id)));
        }
    }

    public void setProfile(JsonObject o) {
        profileData = o;
        if (tab.equals("Profile")) {
            if (getFocused() instanceof EditBox) pendingRebuild = true; else rebuildWidgets();
        }
    }

    private void profile() {
        addRenderableWidget(new Flat(cx, cy, 50, 16, () -> "< Back", () -> 0, b -> { tab = "Players"; scroll = 0; rebuildWidgets(); }));
        JsonObject p = profileData;
        if (!p.has("uuid")) {
            if (!p.has("matches")) { text(cx + 58, cy + 4, "Loading...", DIM); return; }
            JsonArray m = p.getAsJsonArray("matches");
            text(cx + 58, cy + 4, m.isEmpty() ? "Nobody called \"" + p.get("query").getAsString() + "\" has ever joined." : "Players matching \"" + p.get("query").getAsString() + "\":", DIM);
            for (int i = 0; i < m.size(); i++) {
                JsonObject j = m.get(i).getAsJsonObject();
                String u = j.get("uuid").getAsString();
                String label = j.get("name").getAsString() + (j.get("online").getAsBoolean() ? "  (online)" : "  (seen " + ago(j.get("lastSeen").getAsLong()) + ")");
                int bx = cx + (i % 3) * ((cw + 3) / 3), by = cy + 20 + (i / 3) * 19;
                addRenderableWidget(new Flat(bx, by, (cw - 6) / 3, 17, () -> label, () -> 0, b -> {
                    profileData = new JsonObject(); GuardMod.action("profile", "uuid", u); rebuildWidgets(); }));
            }
            return;
        }
        String uuid = p.get("uuid").getAsString(), name = p.get("name").getAsString();
        boolean online = p.get("online").getAsBoolean();
        int x = cx, y = cy + 20;
        text(cx + 58, cy + 4, name + (online ? "   ONLINE" : "   offline, last seen " + ago(p.get("lastSeen").getAsLong())), online ? ACCENT : TEXT);
        String banned = p.get("banned").getAsString();
        if (!banned.isEmpty()) { text(x, y, "BANNED: " + banned, RED); y += 11; }
        text(x, y, "First joined " + ago(p.get("firstSeen").getAsLong()) + "   played " + hours(p.get("playMinutes").getAsLong())
                + "   " + p.get("ips").getAsInt() + " IPs, " + p.get("computers").getAsInt() + " computers   reported "
                + p.get("reportsAgainst").getAsInt() + "x, made " + p.get("reportsMade").getAsInt() + " reports", DIM);
        y += 11;
        JsonArray alts = p.getAsJsonArray("alts");
        if (!alts.isEmpty()) { text(x, y, "Other accounts: " + join(alts), YELLOW); y += 11; }
        int bw = 96;
        addRenderableWidget(new Flat(x, y, bw, 16, () -> online ? "Inventory" : "Inventory (offline)", () -> 0, b -> {
            GuardMod.action("inv_offline", "uuid", uuid, "ender", false); onClose(); }));
        addRenderableWidget(new Flat(x + bw + 3, y, bw, 16, () -> online ? "Ender chest" : "Ender chest (offline)", () -> 0, b -> {
            GuardMod.action("inv_offline", "uuid", uuid, "ender", true); onClose(); }));
        if (!banned.isEmpty()) addRenderableWidget(new Flat(x + 2 * (bw + 3), y, 60, 16, () -> "Unban", () -> 2, b -> {
            GuardMod.action("unban", "name", name); GuardMod.action("profile", "uuid", uuid); }));
        y += 21;

        int half = (cw - 8) / 2, colTop = y;
        text(x, y, "History (warns, kicks, bans, mutes)", ACCENT);
        JsonArray h = p.getAsJsonArray("history");
        int hy = y + 11;
        if (h.isEmpty()) { text(x, hy, "Nothing yet.", DIM); hy += 10; }
        for (int i = 0; i < h.size() && i < 9; i++) {
            JsonObject e = h.get(i).getAsJsonObject();
            String type = e.get("type").getAsString();
            int col = switch (type) { case "ban", "kick" -> RED; case "warn", "mute" -> YELLOW; default -> DIM; };
            text(x, hy, ago(e.get("time").getAsLong()) + "  " + type.toUpperCase() + "  " + e.get("reason").getAsString() + "  (" + e.get("by").getAsString() + ")", col);
            hy += 10;
        }
        JsonArray w = p.getAsJsonArray("warns");
        if (!w.isEmpty()) text(x, hy + 2, "Active warnings: " + w.size(), YELLOW);

        int nx = x + half + 8;
        text(nx, y, "Staff notes", ACCENT);
        JsonArray notes = p.getAsJsonArray("notes");
        int ny = y + 11;
        int first = Math.max(0, notes.size() - 6);
        if (notes.isEmpty()) { text(nx, ny, "No notes. Notes are only seen by staff.", DIM); ny += 11; }
        for (int i = first; i < notes.size(); i++) {
            JsonObject n = notes.get(i).getAsJsonObject();
            final int idx = i;
            text(nx, ny + 2, cut(n.get("by").getAsString() + ", " + ago(n.get("time").getAsLong()) + ": " + n.get("text").getAsString(), half - 18), TEXT);
            addRenderableWidget(new Flat(nx + half - 14, ny, 14, 11, () -> "x", () -> 3, b -> GuardMod.action("note_del", "uuid", uuid, "index", idx)));
            ny += 12;
        }
        addRenderableWidget(box(nx, ny + 2, half - 44, noteText, "write a note", v -> noteText = v));
        addRenderableWidget(new Flat(nx + half - 40, ny + 2, 40, 16, () -> "Add", () -> 2, b -> {
            if (noteText.isBlank()) return;
            GuardMod.action("note_add", "uuid", uuid, "text", noteText); noteText = ""; }));

        y = Math.max(colTop + 11 + 10 * Math.min(9, Math.max(1, h.size())) + 14, ny + 24);
        text(x, y, "Deaths (items can be given back once each" + (online ? ")" : "; player must be online)"), ACCENT);
        y += 11;
        JsonArray ds = p.getAsJsonArray("deaths");
        if (ds.isEmpty()) text(x, y, "No deaths recorded yet.", DIM);
        int rowH = 22;
        for (int i = 0; i < ds.size() && y + rowH <= cy + ch; i++, y += rowH) {
            JsonObject d = ds.get(i).getAsJsonObject();
            rect(x, y, x + cw, y + rowH - 2, ROWBG);
            text(x + 3, y + 2, ago(d.get("time").getAsLong()) + "  " + d.get("cause").getAsString() + "   " + d.get("x").getAsInt() + " " + d.get("y").getAsInt()
                    + " " + d.get("z").getAsInt() + " " + shortDim(d.get("dim").getAsString()), TEXT);
            String restored = d.get("restoredBy").getAsString();
            text(x + 3, y + 11, cut(d.get("stacks").getAsInt() + " stacks: " + d.get("items").getAsString(), cw - 145), DIM);
            String id = d.get("id").getAsString();
            addRenderableWidget(new Flat(x + cw - 136, y + 2, 30, 16, () -> "TP", () -> 2, b -> GuardMod.action("tp_pos",
                    "dim", d.get("dim").getAsString(), "x", d.get("x").getAsInt(), "y", d.get("y").getAsInt(), "z", d.get("z").getAsInt())));
            addRenderableWidget(new Flat(x + cw - 102, y + 2, 100, 16, () -> restored.isEmpty() ? "Give items back" : "Given by " + restored,
                    () -> restored.isEmpty() && online && d.get("stacks").getAsInt() > 0 ? 2 : 0, b -> {
                        if (restored.isEmpty() && online) GuardMod.action("death_restore", "uuid", uuid, "id", id); }));
        }
    }

    private void chat() {
        JsonArray all = arr("chat");
        addRenderableWidget(box(cx, cy, 140, chatFilter, "only this player", v -> { chatFilter = v; }));
        addRenderableWidget(new Flat(cx + 144, cy, 50, 16, () -> "Filter", () -> 0, b -> { scroll = 0; rebuildWidgets(); }));
        text(cx + 200, cy + 4, "Newest first. Red = blocked by the filter, blue = /msg, aqua = staff.", DIM);
        List<JsonObject> lines = new ArrayList<>();
        String f = chatFilter.trim().toLowerCase();
        for (JsonElement e : all) { JsonObject j = e.getAsJsonObject(); if (f.isEmpty() || j.get("name").getAsString().toLowerCase().contains(f)) lines.add(j); }
        int rowH = 11, top = cy + 20;
        int visible = Math.max(1, (ch - 22) / rowH);
        scroll = Math.max(0, Math.min(scroll, Math.max(0, lines.size() - visible)));
        if (lines.isEmpty()) text(cx, top, "No chat yet.", DIM);
        for (int i = scroll; i < lines.size() && i - scroll < visible; i++) {
            JsonObject j = lines.get(i);
            String k = j.get("kind").getAsString();
            int col = switch (k) { case "blocked" -> RED; case "private" -> 0xFF7FA7FF; case "staff" -> 0xFF55FFFF; default -> TEXT; };
            text(cx, top + (i - scroll) * rowH, new SimpleDateFormat("HH:mm").format(new Date(j.get("time").getAsLong())) + " <" + j.get("name").getAsString() + "> "
                    + j.get("text").getAsString(), col);
        }
    }

    private void reports() {
        JsonArray rs = arr("reports");
        text(cx, cy + 4, "Players report with /report <player> <reason>. Reports also go to Discord.", DIM);
        if (rs.isEmpty()) { text(cx, cy + 20, "No reports.", DIM); return; }
        int rowH = 26, top = cy + 18;
        int visible = Math.max(1, (ch - 20) / rowH);
        scroll = Math.max(0, Math.min(scroll, Math.max(0, rs.size() - visible)));
        for (int i = scroll; i < rs.size() && i - scroll < visible; i++) {
            JsonObject r = rs.get(i).getAsJsonObject();
            int y = top + (i - scroll) * rowH;
            boolean open = r.get("open").getAsBoolean();
            rect(cx, y, cx + cw, y + rowH - 3, open ? 0xFF2E2438 : ROWBG);
            text(cx + 4, y + 2, ago(r.get("time").getAsLong()) + "   " + r.get("by").getAsString() + " reported " + r.get("target").getAsString()
                    + (open ? "" : "   (closed by " + r.get("handledBy").getAsString() + ")"), open ? YELLOW : DIM);
            text(cx + 4, y + 12, cut(r.get("reason").getAsString(), cw - 190), open ? TEXT : DIM);
            String target = r.get("targetUuid").getAsString(), id = r.get("id").getAsString();
            addRenderableWidget(new Flat(cx + cw - 182, y + 3, 50, 17, () -> "Player", () -> 0, b -> {
                selected = target; tab = "Players"; scroll = 0; rebuildWidgets(); }));
            addRenderableWidget(new Flat(cx + cw - 128, y + 3, 64, 17, () -> "TP (then)", () -> 2, b -> GuardMod.action("tp_pos",
                    "dim", r.get("dim").getAsString(), "x", r.get("x").getAsInt(), "y", r.get("y").getAsInt(), "z", r.get("z").getAsInt())));
            addRenderableWidget(new Flat(cx + cw - 60, y + 3, 56, 17, () -> open ? "Done" : "Reopen", () -> open ? 2 : 0,
                    b -> GuardMod.action("report_close", "id", id)));
        }
    }

    private void lag() {
        JsonObject l = data.has("lag") ? data.getAsJsonObject("lag") : new JsonObject();
        if (!l.has("mspt")) { text(cx, cy, "No data yet.", DIM); return; }
        double ms = l.get("mspt").getAsDouble();
        text(cx, cy + 2, "Server: " + l.get("tps").getAsDouble() + " TPS, " + ms + " ms per tick" + (ms > 50 ? "  (LAGGING)" : ms > 35 ? "  (busy)" : "  (fine)"),
                ms > 50 ? RED : ms > 35 ? YELLOW : ACCENT);
        text(cx, cy + 13, l.get("players").getAsInt() + " players, " + l.get("chunks").getAsInt() + " chunks loaded, " + l.get("entityTotal").getAsInt()
                + " mobs/items (" + l.get("items").getAsInt() + " dropped items), " + l.get("machineTotal").getAsInt() + " machines", DIM);
        addRenderableWidget(new Flat(cx + cw - 60, cy, 60, 16, () -> "Update", () -> 0, b -> GuardMod.action("lag_refresh")));
        int half = (cw - 6) / 2;
        lagList(cx, cy + 30, half, "Most mobs and items", l.getAsJsonArray("entities"), true);
        lagList(cx + half + 6, cy + 30, half, "Most machines (Create, furnaces, hoppers...)", l.getAsJsonArray("machines"), false);
        int ty = cy + 30 + 12 + 8 * 19 + 4;
        text(cx, ty, "Mobs: " + join(l.getAsJsonArray("entityTypes")), DIM);
        text(cx, ty + 11, "Machines: " + join(l.getAsJsonArray("machineTypes")), DIM);
    }

    private void lagList(int x, int y, int w, String title, JsonArray list, boolean items) {
        text(x, y, title, ACCENT);
        for (int i = 0; i < list.size(); i++) {
            JsonObject c = list.get(i).getAsJsonObject();
            int ry = y + 12 + i * 19;
            rect(x, ry, x + w, ry + 17, ROWBG);
            String near = c.get("near").getAsString();
            text(x + 3, ry + 5, c.get("count").getAsInt() + (items && c.get("items").getAsInt() > 0 ? " (" + c.get("items").getAsInt() + " items)" : "")
                    + "  " + c.get("x").getAsInt() + " " + c.get("z").getAsInt() + (near.isEmpty() ? "" : "  " + near), TEXT);
            String dim = c.get("dim").getAsString();
            int bx = c.get("x").getAsInt(), bz = c.get("z").getAsInt();
            addRenderableWidget(new Flat(x + w - (items ? 70 : 30), ry + 1, 28, 15, () -> "TP", () -> 2, b -> GuardMod.action("tp_top", "dim", dim, "x", bx, "z", bz)));
            if (items && c.get("items").getAsInt() > 0)
                addRenderableWidget(new Flat(x + w - 40, ry + 1, 38, 15, () -> "Clear", () -> 3, b -> GuardMod.action("lag_clear_items", "dim", dim, "x", bx, "z", bz)));
        }
    }

    private void voice() {
        JsonObject v = data.has("voice") ? data.getAsJsonObject("voice") : new JsonObject();
        if (!v.has("installed") || !v.get("installed").getAsBoolean()) {
            text(cx, cy + 4, "Simple Voice Chat is not installed on this server.", DIM);
            return;
        }
        JsonArray gs = v.getAsJsonArray("groups");
        text(cx, cy + 4, "Voice chat groups: " + gs.size() + ". Join skips the passcode (staff only).", DIM);
        addRenderableWidget(new Flat(cx + cw - 90, cy, 90, 16, () -> "Leave my group", () -> 0, b -> GuardMod.action("voice_leave")));
        if (gs.isEmpty()) { text(cx, cy + 24, "Nobody has made a group.", DIM); return; }
        int rowH = 26, top = cy + 20;
        int visible = Math.max(1, (ch - 22) / rowH);
        scroll = Math.max(0, Math.min(scroll, Math.max(0, gs.size() - visible)));
        for (int i = scroll; i < gs.size() && i - scroll < visible; i++) {
            JsonObject g = gs.get(i).getAsJsonObject();
            int y = top + (i - scroll) * rowH;
            rect(cx, y, cx + cw, y + rowH - 3, ROWBG);
            boolean locked = g.get("locked").getAsBoolean();
            text(cx + 4, y + 2, g.get("name").getAsString() + (locked ? "  [passcode]" : "") + "   " + g.get("type").getAsString(), locked ? YELLOW : TEXT);
            JsonArray m = g.getAsJsonArray("members");
            text(cx + 4, y + 12, m.isEmpty() ? "empty" : m.size() + " in it: " + join(m), DIM);
            String id = g.get("id").getAsString(), name = g.get("name").getAsString();
            addRenderableWidget(new Flat(cx + cw - 54, y + 3, 50, 17, () -> "Join", () -> 2, b -> GuardMod.action("voice_join", "id", id, "name", name)));
        }
    }

    private EditBox box(int x, int y, int w, String value, String hint, java.util.function.Consumer<String> set) {
        EditBox e = new EditBox(font, x, y, w, 16, Component.literal(hint));
        e.setMaxLength(256);
        e.setValue(value);
        e.setHint(Component.literal(hint));
        e.setResponder(set);
        return e;
    }

    private void alerts() {
        JsonArray as = arr("alerts");
        if (as.isEmpty()) { text(cx, cy, "No anticheat warnings since the server started.", DIM); return; }
        int rowH = 22;
        int visible = Math.max(1, ch / rowH);
        scroll = Math.max(0, Math.min(scroll, Math.max(0, as.size() - visible)));
        for (int i = scroll; i < as.size() && i - scroll < visible; i++) {
            JsonObject a = as.get(i).getAsJsonObject();
            int y = cy + (i - scroll) * rowH;
            rect(cx, y, cx + cw, y + rowH - 2, ROWBG);
            boolean v = a.get("kind").getAsString().equals("violation");
            text(cx + 4, y + 2, time(a.get("time").getAsLong()) + "  " + a.get("player").getAsString() + "  " + a.get("check").getAsString()
                    + (v ? "  VL " + a.get("vl").getAsDouble() : ""), v ? RED : YELLOW);
            text(cx + 4, y + 11, cut(a.get("detail").getAsString(), cw - 60), DIM);
            addRenderableWidget(new Flat(cx + cw - 40, y + 2, 36, 16, () -> "TP", () -> 2, b ->
                    GuardMod.action("tp_pos", "dim", a.get("dim").getAsString(), "x", a.get("x").getAsInt(), "y", a.get("y").getAsInt(), "z", a.get("z").getAsInt())));
        }
    }

    private void bans() {
        JsonArray bs = arr("bans");
        if (bs.isEmpty()) { text(cx, cy, "Nobody is banned.", DIM); return; }
        int rowH = 22;
        int visible = Math.max(1, ch / rowH);
        scroll = Math.max(0, Math.min(scroll, Math.max(0, bs.size() - visible)));
        for (int i = scroll; i < bs.size() && i - scroll < visible; i++) {
            JsonObject b = bs.get(i).getAsJsonObject();
            int y = cy + (i - scroll) * rowH;
            rect(cx, y, cx + cw, y + rowH - 2, ROWBG);
            long exp = b.get("expires").getAsLong();
            text(cx + 4, y + 2, b.get("name").getAsString() + "  (" + b.get("type").getAsString() + " ban, by " + b.get("by").getAsString() + ")  "
                    + (exp == 0 ? "permanent" : "until " + time(exp)), TEXT);
            text(cx + 4, y + 11, cut(b.get("reason").getAsString(), cw - 70), DIM);
            String name = b.get("name").getAsString();
            addRenderableWidget(new Flat(cx + cw - 56, y + 2, 52, 16, () -> "Unban", () -> 2, bt -> GuardMod.action("unban", "name", name)));
        }
    }

    private void tools() {
        JsonObject me = data.has("me") ? data.getAsJsonObject("me") : new JsonObject();
        int bw = (cw - 9) / 4, bh = 18;
        String[][] toggles = {{"Vanish", "vanish"}, {"God mode", "god"}, {"Fly", "fly"}, {"Night vision", "nv"}};
        text(cx, cy, "Yourself", ACCENT);
        for (int i = 0; i < toggles.length; i++) {
            String[] t = toggles[i];
            boolean on = me.has(t[1]) && me.get(t[1]).getAsBoolean();
            addRenderableWidget(new Flat(cx + i * (bw + 3), cy + 12, bw, bh, () -> t[0] + (on ? ": ON" : ": off"), () -> on ? 2 : 0,
                    b -> GuardMod.action(t[1].equals("nv") ? "night_vision" : t[1])));
        }
        String[][] modes = {{"Survival", "survival"}, {"Creative", "creative"}, {"Spectator", "spectator"}, {"Adventure", "adventure"}};
        for (int i = 0; i < modes.length; i++) {
            String[] m = modes[i];
            addRenderableWidget(new Flat(cx + i * (bw + 3), cy + 34, bw, bh, () -> m[0], () -> 0, b -> GuardMod.action("gamemode", "mode", m[1])));
        }
        text(cx, cy + 62, "Server", ACCENT);
        addRenderableWidget(new Flat(cx, cy + 74, bw * 2, bh, () -> "Remove all dropped items (lag)", () -> 3, b -> GuardMod.action("clear_items")));
        boolean lock = data.has("lockdown") && data.get("lockdown").getAsBoolean();
        addRenderableWidget(new Flat(cx + bw * 2 + 6, cy + 74, bw * 2 - 3, bh, () -> lock ? "LOCKDOWN ON (click to end)" : "Lockdown: only old players join",
                () -> lock ? 3 : 0, b -> GuardMod.action("lockdown", "minutes", 0)));
        EditBox bb = new EditBox(font, cx, cy + 98, cw - 70, 18, Component.literal("Message"));
        bb.setMaxLength(256);
        bb.setHint(Component.literal("message to everyone"));
        bb.setValue(broadcast);
        bb.setResponder(v -> broadcast = v);
        addRenderableWidget(bb);
        addRenderableWidget(new Flat(cx + cw - 66, cy + 98, 66, bh, () -> "Announce", () -> 2, b -> {
            GuardMod.action("broadcast", "msg", broadcast); broadcast = ""; rebuildWidgets();
        }));
        text(cx, cy + 126, "Keys: Right Shift opens this panel (change it in Controls). /admin works too.", DIM);
        text(cx, cy + 140, "Commands: /inspect (click blocks to see who changed them), /lookup <player> [hours],", DIM);
        text(cx, cy + 151, "/sc <message> or /sc (staff chat), /vanish, /lockdown on [minutes] | off.", DIM);
    }

    private void esp() {
        JsonObject me = data.has("me") ? data.getAsJsonObject("me") : new JsonObject();
        List<String> on = new ArrayList<>();
        if (me.has("esp")) for (JsonElement e : me.getAsJsonArray("esp")) on.add(e.getAsString());
        String[][] opts = {
                {"players", "Players (glow + boxes, whole dimension)"}, {"npcs", "NPC soldiers and other modded mobs"},
                {"mobs", "Animals and monsters"}, {"chests", "Chests, barrels and machines nearby"},
                {"loot", "Ruin loot containers nearby"}, {"ores", "Ores within 16 blocks (admin x-ray)"}};
        text(cx, cy, "Seen through walls, only on your screen.", DIM);
        for (int i = 0; i < opts.length; i++) {
            String[] o = opts[i];
            boolean enabled = on.contains(o[0]);
            addRenderableWidget(new Flat(cx, cy + 14 + i * 22, Math.min(cw, 300), 19, () -> (enabled ? "[ON]  " : "[off]  ") + o[1],
                    () -> enabled ? 2 : 0, b -> GuardMod.action("esp", "key", o[0], "on", !enabled)));
        }
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, 0x88000000);
    }

    @Override
    public void render(GuiGraphics g, int rmx, int rmy, float pt) {
        renderBackground(g, rmx, rmy, pt);
        int mx = (int) (rmx / ui), my = (int) (rmy / ui);
        g.pose().pushPose();
        g.pose().scale(ui, ui, 1f);
        g.fill(wx, wy, wx + ww, wy + wh, BG);
        g.fill(wx, wy, wx + ww, wy + 18, PANEL);
        g.fill(wx, wy + 18, wx + ww, wy + 19, ACCENT);
        g.drawString(font, "OPPENCRAFT ADMIN", wx + 6, wy + 5, ACCENT, false);
        int online = arr("players").size();
        String right = online + " online  |  " + arr("bases").size() + " bases  |  " + arr("ruins").size() + " ruins  |  " + arr("alerts").size() + " alerts";
        g.drawString(font, right, wx + ww - font.width(right) - 6, wy + 5, DIM, false);
        g.fill(cx - 3, cy - 2, cx + cw + 2, cy + ch + 2, PANEL);
        for (int[] r : rects) g.fill(r[0], r[1], r[2], r[3], r[4]);          // row backgrounds under the buttons
        for (var w : this.renderables) w.render(g, mx, my, pt);             // (Screen.render would repaint the background)
        for (Object[] t : texts) g.drawString(font, (String) t[0], (int) t[1], (int) t[2], (int) t[3], false);
        g.pose().popPose();
    }

    @Override public boolean mouseClicked(double x, double y, int b) { return super.mouseClicked(x / ui, y / ui, b); }
    @Override public boolean mouseReleased(double x, double y, int b) { return super.mouseReleased(x / ui, y / ui, b); }
    @Override public boolean mouseDragged(double x, double y, int b, double dx, double dy) { return super.mouseDragged(x / ui, y / ui, b, dx / ui, dy / ui); }
    @Override public void mouseMoved(double x, double y) { super.mouseMoved(x / ui, y / ui); }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        scroll = Math.max(0, scroll - (int) Math.signum(sy));
        rebuildWidgets();
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (GuardMod.OPEN_KEY.matches(key, scan) && !(getFocused() instanceof EditBox)) { onClose(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    private final List<Object[]> texts = new ArrayList<>();
    private final List<int[]> rects = new ArrayList<>();

    private void text(int x, int y, String s, int color) {
        if (x >= cx && x < cx + cw) s = cut(s, cx + cw - x - 2);
        texts.add(new Object[]{s, x, y, color});
    }

    private void rect(int x0, int y0, int x1, int y1, int color) { rects.add(new int[]{x0, y0, x1, y1, color}); }

    // ------------------------------------------------------------------ helpers

    private JsonArray arr(String k) { return data.has(k) ? data.getAsJsonArray(k) : new JsonArray(); }

    private static String shortDim(String d) {
        return switch (d) { case "minecraft:overworld" -> "overworld"; case "minecraft:the_nether" -> "nether"; case "minecraft:the_end" -> "end"; default -> d; };
    }

    private static String join(JsonArray a) {
        List<String> l = new ArrayList<>();
        for (JsonElement e : a) l.add(e.getAsString());
        return String.join(", ", l);
    }

    private static String hours(long min) { return min < 60 ? min + " min" : (min / 60) + " h " + (min % 60) + " min"; }

    private static String time(long ms) { return new SimpleDateFormat("MMM d HH:mm").format(new Date(ms)); }

    private static String ago(long ms) {
        long m = (System.currentTimeMillis() - ms) / 60000;
        if (m < 1) return "now";
        if (m < 60) return m + " min ago";
        if (m < 1440) return (m / 60) + " h ago";
        return (m / 1440) + " days ago";
    }

    private String cut(String s, int w) {
        if (font.width(s) <= w) return s;
        while (s.length() > 3 && font.width(s + "...") > w) s = s.substring(0, s.length() - 1);
        return s + "...";
    }

    /** "30m", "12h", "7d", "2w", "perm" -> minutes (0 = permanent, -1 = not understood). */
    static long parseMinutes(String s) {
        s = s.trim().toLowerCase();
        if (s.isEmpty()) return -1;
        if (s.startsWith("perm") || s.equals("forever") || s.equals("0")) return 0;
        try {
            char u = s.charAt(s.length() - 1);
            long n = Long.parseLong(Character.isDigit(u) ? s : s.substring(0, s.length() - 1).trim());
            if (n <= 0) return -1;
            return switch (u) { case 'm' -> n; case 'h' -> n * 60; case 'd' -> n * 1440; case 'w' -> n * 10080; default -> Character.isDigit(u) ? n * 1440 : -1; };
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /**
     * Flat menu button. style: 0 normal, 1 selected tab, 2 green (on / go), 3 red (danger).
     */
    private final class Flat extends Button {
        private final Supplier<String> label;
        private final Supplier<Integer> style;

        Flat(int x, int y, int w, int h, Supplier<String> label, Supplier<Integer> style, OnPress press) {
            super(x, y, w, h, Component.literal(label.get()), press, DEFAULT_NARRATION);
            this.label = label;
            this.style = style;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            int st = style.get();
            int base = switch (st) { case 1 -> ROW_SEL; case 2 -> 0xFF245C3A; case 3 -> 0xFF6A2222; case 4 -> 0xFF5A3A6A; default -> ROW; };
            int col = isHoveredOrFocused() ? brighten(base) : base;
            g.fill(getX(), getY(), getX() + width, getY() + height, col);
            if (st == 1) g.fill(getX(), getY(), getX() + 2, getY() + height, ACCENT);
            String s = label.get();
            int tw = font.width(s);
            if (tw > width - 6) s = cut(s, width - 6);
            g.drawString(font, s, getX() + (width - font.width(s)) / 2, getY() + (height - 8) / 2, TEXT, false);
        }

        private int brighten(int c) {
            int r = Math.min(255, (c >> 16 & 255) + 24), gg = Math.min(255, (c >> 8 & 255) + 24), b = Math.min(255, (c & 255) + 24);
            return 0xFF000000 | r << 16 | gg << 8 | b;
        }
    }
}
