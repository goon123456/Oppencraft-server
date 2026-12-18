package com.oppencraft.cold;

import java.util.EnumMap;
import java.util.List;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModRegistry {
    private ModRegistry() {}

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ColdMod.MODID, path);
    }

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ColdMod.MODID);
    public static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS =
            DeferredRegister.create(Registries.ARMOR_MATERIAL, ColdMod.MODID);
    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, ColdMod.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ColdMod.MODID);

    public static final DeferredHolder<MobEffect, MobEffect> WARM = EFFECTS.register("warm",
            () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xF08A2C) {});

    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> WINTER = ARMOR_MATERIALS.register("winter", () -> {
        EnumMap<ArmorItem.Type, Integer> defense = new EnumMap<>(ArmorItem.Type.class);
        defense.put(ArmorItem.Type.BOOTS, 1);
        defense.put(ArmorItem.Type.LEGGINGS, 2);
        defense.put(ArmorItem.Type.CHESTPLATE, 3);
        defense.put(ArmorItem.Type.HELMET, 1);
        defense.put(ArmorItem.Type.BODY, 3);
        return new ArmorMaterial(defense, 15, SoundEvents.ARMOR_EQUIP_LEATHER,
                () -> Ingredient.of(ItemTags.WOOL),
                List.of(new ArmorMaterial.Layer(id("winter"))), 0.0F, 0.0F);
    });

    private static DeferredItem<ArmorItem> winter(String name, ArmorItem.Type type) {
        return ITEMS.register(name, () -> new ArmorItem(WINTER, type,
                new Item.Properties().durability(type.getDurability(10))));
    }

    public static final DeferredItem<ArmorItem> USHANKA = winter("ushanka", ArmorItem.Type.HELMET);
    public static final DeferredItem<ArmorItem> GREATCOAT = winter("greatcoat", ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<ArmorItem> WOOL_TROUSERS = winter("wool_trousers", ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<ArmorItem> JACKBOOTS = winter("jackboots", ArmorItem.Type.BOOTS);

    public static final DeferredItem<HandWarmerItem> HAND_WARMER = ITEMS.register("hand_warmer",
            () -> new HandWarmerItem(new Item.Properties().stacksTo(16)));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.oppencraft_cold"))
                    .icon(() -> new ItemStack(USHANKA.get()))
                    .displayItems((params, out) -> {
                        out.accept(USHANKA.get());
                        out.accept(GREATCOAT.get());
                        out.accept(WOOL_TROUSERS.get());
                        out.accept(JACKBOOTS.get());
                        out.accept(HAND_WARMER.get());
                    })
                    .build());

    public static void register(IEventBus bus) {
        ARMOR_MATERIALS.register(bus);
        EFFECTS.register(bus);
        ITEMS.register(bus);
        TABS.register(bus);
    }
}
