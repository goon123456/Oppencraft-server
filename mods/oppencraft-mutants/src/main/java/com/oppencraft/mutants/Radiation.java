package com.oppencraft.mutants;

import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

/** Gives players radiation the Oppencraft Radiation mod understands (it keeps the dose in the player's saved data). */
public final class Radiation {
    private Radiation() {}

    private static final String DOSE_KEY = "oppencraft_rad_dose";
    private static final TagKey<Item> HAZMAT = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("oppencraft_radiation", "hazmat_armor"));
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    /** adds rads; every hazmat piece blocks a quarter, like ambient radiation */
    public static void add(Player p, double rads) {
        if (rads <= 0 || p.isCreative() || p.isSpectator()) return;
        int pieces = 0;
        for (EquipmentSlot s : ARMOR) if (p.getItemBySlot(s).is(HAZMAT)) pieces++;
        double got = rads * MutantConfig.RAD_MULT.get() * (1.0 - 0.25 * pieces);
        if (got <= 0) return;
        CompoundTag tag = p.getPersistentData();
        tag.putDouble(DOSE_KEY, Math.max(0.0, tag.getDouble(DOSE_KEY) + got));
    }
}
