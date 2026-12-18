package com.oppencraft.anticheat.admin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

import com.oppencraft.anticheat.AntiCheat;

/**
 * Remembers each player's last 10 deaths: where, what killed them and everything they carried.
 * Staff can give a death's items back from the player's profile ("I died to a bug" tickets).
 * Saved in world/oppencraft-deaths/<uuid>.dat.
 */
final class DeathLog {
    private static final int KEEP = 10;
    private DeathLog() {}

    static void register(IEventBus bus) {
        bus.addListener(EventPriority.LOWEST, LivingDeathEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) try { record(p, e.getSource().getLocalizedDeathMessage(p).getString()); } catch (Throwable t) { AntiCheat.oops(t); }
        });
    }

    private static Path file(MinecraftServer s, String uuid) {
        return s.getWorldPath(LevelResource.ROOT).resolve("oppencraft-deaths").resolve(uuid + ".dat");
    }

    private static ListTag load(MinecraftServer s, String uuid) {
        Path f = file(s, uuid);
        if (!Files.exists(f)) return new ListTag();
        try { return NbtIo.readCompressed(f, NbtAccounter.unlimitedHeap()).getList("deaths", 10); }
        catch (IOException e) { return new ListTag(); }
    }

    private static void save(MinecraftServer s, String uuid, ListTag deaths) {
        try {
            Path f = file(s, uuid);
            Files.createDirectories(f.getParent());
            CompoundTag root = new CompoundTag();
            root.put("deaths", deaths);
            NbtIo.writeCompressed(root, f);
        } catch (IOException e) { AntiCheat.LOG.warn("[Anticheat] could not save death log: {}", e.toString()); }
    }

    private static void record(ServerPlayer p, String cause) {
        ListTag inv = p.getInventory().save(new ListTag());
        CompoundTag d = new CompoundTag();
        d.putString("id", Long.toString(System.currentTimeMillis(), 36));
        d.putLong("time", System.currentTimeMillis());
        d.putString("dim", p.level().dimension().location().toString());
        d.putInt("x", p.getBlockX()); d.putInt("y", p.getBlockY()); d.putInt("z", p.getBlockZ());
        d.putString("cause", cause);
        d.putInt("xp", p.experienceLevel);
        d.put("inv", inv);
        d.putString("restoredBy", "");
        ListTag all = load(p.server, p.getStringUUID());
        all.add(d);
        while (all.size() > KEEP) all.remove(0);
        save(p.server, p.getStringUUID(), all);
    }

    /** Newest first, for the profile page. */
    static JsonArray json(MinecraftServer s, String uuid) {
        JsonArray a = new JsonArray();
        ListTag all = load(s, uuid);
        var reg = s.registryAccess();
        for (int i = all.size() - 1; i >= 0; i--) {
            CompoundTag d = all.getCompound(i);
            JsonObject j = new JsonObject();
            j.addProperty("id", d.getString("id")); j.addProperty("time", d.getLong("time"));
            j.addProperty("dim", d.getString("dim")); j.addProperty("x", d.getInt("x")); j.addProperty("y", d.getInt("y")); j.addProperty("z", d.getInt("z"));
            j.addProperty("cause", d.getString("cause")); j.addProperty("restoredBy", d.getString("restoredBy"));
            ListTag inv = d.getList("inv", 10);
            int stacks = 0; StringBuilder top = new StringBuilder();
            for (int k = 0; k < inv.size(); k++) {
                ItemStack st = ItemStack.parse(reg, inv.getCompound(k)).orElse(ItemStack.EMPTY);
                if (st.isEmpty()) continue;
                stacks++;
                if (top.length() < 90) top.append(top.isEmpty() ? "" : ", ").append(st.getCount()).append(' ').append(st.getHoverName().getString());
            }
            j.addProperty("stacks", stacks); j.addProperty("items", top.toString());
            a.add(j);
        }
        return a;
    }

    /** Gives that death's items back (player must be online). Each death can only be given back once. */
    static void restore(ServerPlayer admin, String uuid, String id) {
        MinecraftServer s = admin.server;
        ServerPlayer t = s.getPlayerList().getPlayer(UUID.fromString(uuid));
        if (t == null) { admin.sendSystemMessage(Component.literal("The player must be online to get items back.").withStyle(ChatFormatting.RED)); return; }
        ListTag all = load(s, uuid);
        for (int i = 0; i < all.size(); i++) {
            CompoundTag d = all.getCompound(i);
            if (!d.getString("id").equals(id)) continue;
            if (!d.getString("restoredBy").isEmpty()) {
                admin.sendSystemMessage(Component.literal("Already given back by " + d.getString("restoredBy") + ".").withStyle(ChatFormatting.RED));
                return;
            }
            ListTag inv = d.getList("inv", 10);
            int given = 0, dropped = 0;
            for (int k = 0; k < inv.size(); k++) {
                ItemStack st = ItemStack.parse(s.registryAccess(), inv.getCompound(k)).orElse(ItemStack.EMPTY);
                if (st.isEmpty()) continue;
                given++;
                if (!t.getInventory().add(st)) { t.drop(st, false); dropped++; }
            }
            d.putString("restoredBy", admin.getGameProfile().getName());
            save(s, uuid, all);
            t.sendSystemMessage(Component.literal("Staff gave you back the items from your death (" + d.getString("cause") + ")."
                    + (dropped > 0 ? " Your inventory was full, so " + dropped + " stacks were dropped at your feet." : "")).withStyle(ChatFormatting.GREEN));
            AdminService.staffLog(admin, "gave " + t.getGameProfile().getName() + " back " + given + " item stacks from their death (" + d.getString("cause") + ")");
            return;
        }
    }
}
