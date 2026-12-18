package com.oppencraft.anticheat.admin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import com.oppencraft.anticheat.AntiCheat;

/**
 * Opens another player's inventory or ender chest as a chest screen that staff can edit.
 * Online players: changes are live. Offline players: their saved file is edited and written back when the
 * screen closes (unless they joined meanwhile; then nothing is written and staff are told to reopen it).
 * Every edit is reported to staff and Discord ("took 3 Diamond, gave 1 Bread").
 */
final class InvSee {
    private InvSee() {}

    private static final class Session {
        String targetName, targetUuid, what;
        Container container;
        Map<String, Integer> before;
        boolean offline, ender;
        Path file; CompoundTag root;
    }
    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    static void register(IEventBus bus) {
        bus.addListener(PlayerContainerEvent.Close.class, e -> {
            if (e.getEntity() instanceof ServerPlayer admin) try { onClose(admin, e.getContainer()); } catch (Throwable t) { AntiCheat.oops(t); }
        });
        bus.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> {
            // someone whose saved inventory staff are editing just joined: stop the offline edit (it would undo their game)
            String u = e.getEntity().getStringUUID();
            for (var en : new HashMap<>(SESSIONS).entrySet()) {
                Session s = en.getValue();
                if (!s.offline || !s.targetUuid.equals(u)) continue;
                ServerPlayer admin = ((ServerPlayer) e.getEntity()).server.getPlayerList().getPlayer(en.getKey());
                if (admin != null) admin.closeContainer();
            }
        });
    }

    // ------------------------------------------------------------------ online

    static void openInventory(ServerPlayer admin, ServerPlayer target) {
        Container proxy = new Proxy(target.getInventory());
        open(admin, proxy, 5, target.getGameProfile().getName() + " - inventory", target.getGameProfile().getName(),
                target.getStringUUID(), "inventory", false, false, null, null);
    }

    static void openEnderChest(ServerPlayer admin, ServerPlayer target) {
        open(admin, target.getEnderChestInventory(), 3, target.getGameProfile().getName() + " - ender chest", target.getGameProfile().getName(),
                target.getStringUUID(), "ender chest", false, true, null, null);
    }

    // ------------------------------------------------------------------ offline

    static void openOffline(ServerPlayer admin, String uuid, String name, boolean ender) {
        MinecraftServer server = admin.server;
        ServerPlayer online = server.getPlayerList().getPlayer(UUID.fromString(uuid));
        if (online != null) { if (ender) openEnderChest(admin, online); else openInventory(admin, online); return; }
        Path file = server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(uuid + ".dat");
        if (!Files.exists(file)) { admin.sendSystemMessage(Component.literal(name + " has no saved game yet.").withStyle(ChatFormatting.RED)); return; }
        CompoundTag root;
        try { root = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()); }
        catch (IOException ex) { admin.sendSystemMessage(Component.literal("Could not read " + name + "'s saved game.").withStyle(ChatFormatting.RED)); return; }
        var reg = server.registryAccess();
        SimpleContainer c = new SimpleContainer(ender ? 27 : 45);
        ListTag list = root.getList(ender ? "EnderItems" : "Inventory", 10);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            int slot = t.getByte("Slot") & 255;
            int chest = ender ? slot : toChest(slot);
            if (chest >= 0 && chest < c.getContainerSize()) c.setItem(chest, ItemStack.parse(reg, t).orElse(ItemStack.EMPTY));
        }
        open(admin, c, ender ? 3 : 5, name + " (offline) - " + (ender ? "ender chest" : "inventory"), name, uuid,
                ender ? "ender chest" : "inventory", true, ender, file, root);
    }

    /** player inventory slot number -> chest slot: rows 1-3 main, row 4 hotbar, row 5 armor 100-103 + offhand 150 */
    private static int toChest(int slot) {
        if (slot >= 9 && slot <= 35) return slot - 9;
        if (slot >= 0 && slot <= 8) return slot + 27;
        if (slot >= 100 && slot <= 103) return slot - 100 + 36;
        if (slot == 150) return 40;
        return -1;
    }

    private static int toSlot(int chest) {
        if (chest < 27) return chest + 9;
        if (chest < 36) return chest - 27;
        if (chest < 40) return chest - 36 + 100;
        if (chest == 40) return 150;
        return -1;
    }

    // ------------------------------------------------------------------ shared

    private static void open(ServerPlayer admin, Container c, int rows, String title, String targetName, String targetUuid, String what,
                             boolean offline, boolean ender, Path file, CompoundTag root) {
        MenuType<?> type = rows == 5 ? MenuType.GENERIC_9x5 : MenuType.GENERIC_9x3;
        admin.openMenu(new SimpleMenuProvider((id, inv, pl) -> new ChestMenu(type, id, inv, c, rows), Component.literal(title)));
        Session s = new Session();
        s.targetName = targetName; s.targetUuid = targetUuid; s.what = what; s.container = c; s.before = counts(c);
        s.offline = offline; s.ender = ender; s.file = file; s.root = root;
        SESSIONS.put(admin.getUUID(), s);
    }

    private static void onClose(ServerPlayer admin, AbstractContainerMenu menu) {
        Session s = SESSIONS.get(admin.getUUID());
        if (s == null || !(menu instanceof ChestMenu cm) || cm.getContainer() != s.container) return;
        SESSIONS.remove(admin.getUUID());
        String diff = diff(s.before, counts(s.container));
        if (s.offline) {
            if (admin.server.getPlayerList().getPlayer(UUID.fromString(s.targetUuid)) != null) {
                admin.sendSystemMessage(Component.literal(s.targetName + " joined while you were editing, so nothing was changed. Open it again to edit it live.")
                        .withStyle(ChatFormatting.GOLD));
                return;
            }
            if (diff.isEmpty()) return;
            var reg = admin.server.registryAccess();
            ListTag list = new ListTag();
            for (int i = 0; i < s.container.getContainerSize(); i++) {
                ItemStack st = s.container.getItem(i);
                if (st.isEmpty()) continue;
                int slot = s.ender ? i : toSlot(i);
                if (slot < 0) continue;
                CompoundTag t = new CompoundTag();
                t.putByte("Slot", (byte) slot);
                list.add(st.save(reg, t));
            }
            s.root.put(s.ender ? "EnderItems" : "Inventory", list);
            try {
                Files.copy(s.file, s.file.resolveSibling(s.targetUuid + ".dat_staffbackup"), StandardCopyOption.REPLACE_EXISTING);
                Path tmp = s.file.resolveSibling(s.targetUuid + ".dat_tmp");
                NbtIo.writeCompressed(s.root, tmp);
                Files.move(tmp, s.file, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ex) {
                admin.sendSystemMessage(Component.literal("Could not save " + s.targetName + "'s inventory: " + ex.getMessage()).withStyle(ChatFormatting.RED));
                return;
            }
        }
        if (!diff.isEmpty()) AdminService.staffLog(admin, "edited " + s.targetName + "'s " + s.what + (s.offline ? " (offline)" : "") + ": " + diff);
    }

    private static Map<String, Integer> counts(Container c) {
        Map<String, Integer> m = new HashMap<>();
        for (int i = 0; i < c.getContainerSize(); i++) {
            ItemStack st = c.getItem(i);
            if (!st.isEmpty()) m.merge(st.getHoverName().getString(), st.getCount(), Integer::sum);
        }
        return m;
    }

    private static String diff(Map<String, Integer> before, Map<String, Integer> after) {
        Set<String> all = new HashSet<>(before.keySet());
        all.addAll(after.keySet());
        StringBuilder took = new StringBuilder(), gave = new StringBuilder();
        for (String k : all) {
            int d = after.getOrDefault(k, 0) - before.getOrDefault(k, 0);
            if (d < 0) took.append(took.isEmpty() ? "" : ", ").append(-d).append(' ').append(k);
            if (d > 0) gave.append(gave.isEmpty() ? "" : ", ").append(d).append(' ').append(k);
        }
        String r = (took.isEmpty() ? "" : "took " + took) + (gave.isEmpty() ? "" : (took.isEmpty() ? "" : "; ") + "gave " + gave);
        return r.length() > 900 ? r.substring(0, 900) + "..." : r;
    }

    /** 45 slots: rows 1-3 main inventory, row 4 hotbar, row 5 armor (36-39) + offhand (40). */
    private record Proxy(Inventory inv) implements Container {
        private int real(int slot) {
            if (slot < 27) return slot + 9;
            if (slot < 36) return slot - 27;
            if (slot < 41) return slot;
            return -1;
        }
        @Override public int getContainerSize() { return 45; }
        @Override public boolean isEmpty() { return inv.isEmpty(); }
        @Override public ItemStack getItem(int s) { int r = real(s); return r < 0 ? ItemStack.EMPTY : inv.getItem(r); }
        @Override public ItemStack removeItem(int s, int n) { int r = real(s); return r < 0 ? ItemStack.EMPTY : inv.removeItem(r, n); }
        @Override public ItemStack removeItemNoUpdate(int s) { int r = real(s); return r < 0 ? ItemStack.EMPTY : inv.removeItemNoUpdate(r); }
        @Override public void setItem(int s, ItemStack st) { int r = real(s); if (r >= 0) inv.setItem(r, st); }
        @Override public boolean canPlaceItem(int s, ItemStack st) { return real(s) >= 0; }
        @Override public void setChanged() { inv.setChanged(); }
        @Override public boolean stillValid(Player p) { return !inv.player.isRemoved(); }
        @Override public void clearContent() {}
    }
}
