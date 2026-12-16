package com.oppencraft.anticheat.admin;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

/** Opens another player's inventory or ender chest as a normal chest screen. Changes are live. */
final class InvSee {
    private InvSee() {}

    static void openInventory(ServerPlayer admin, ServerPlayer target) {
        Container proxy = new Proxy(target.getInventory());
        admin.openMenu(new SimpleMenuProvider((id, inv, pl) -> new ChestMenu(MenuType.GENERIC_9x5, id, inv, proxy, 5),
                Component.literal(target.getGameProfile().getName() + " - inventory (row 5: armor + offhand)")));
    }

    static void openEnderChest(ServerPlayer admin, ServerPlayer target) {
        admin.openMenu(new SimpleMenuProvider((id, inv, pl) -> ChestMenu.threeRows(id, inv, target.getEnderChestInventory()),
                Component.literal(target.getGameProfile().getName() + " - ender chest")));
    }

    /** 45 slots: 0-8 hotbar, 9-35 main, 36-39 armor, 40 offhand, 41-44 unused. */
    private record Proxy(Inventory inv) implements Container {
        private int real(int slot) {
            // row 1-3 = main inventory (9-35), row 4 = hotbar (0-8), row 5 = armor 36-39 + offhand 40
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
