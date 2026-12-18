package com.oppencraft.radiation;

import java.util.EnumMap;
import java.util.List;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModRegistry {
    private ModRegistry() {}

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(RadiationMod.MODID, path);
    }

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(RadiationMod.MODID);
    public static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS =
            DeferredRegister.create(Registries.ARMOR_MATERIAL, RadiationMod.MODID);
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, RadiationMod.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, RadiationMod.MODID);

    public static final TagKey<Item> HAZMAT_TAG = TagKey.create(Registries.ITEM, id("hazmat_armor"));

    public static final DeferredHolder<SoundEvent, SoundEvent> GEIGER_CLICK =
            SOUNDS.register("geiger_click", () -> SoundEvent.createVariableRangeEvent(id("geiger_click")));

    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> HAZMAT = ARMOR_MATERIALS.register("hazmat", () -> {
        EnumMap<ArmorItem.Type, Integer> defense = new EnumMap<>(ArmorItem.Type.class);
        defense.put(ArmorItem.Type.BOOTS, 1);
        defense.put(ArmorItem.Type.LEGGINGS, 2);
        defense.put(ArmorItem.Type.CHESTPLATE, 3);
        defense.put(ArmorItem.Type.HELMET, 1);
        defense.put(ArmorItem.Type.BODY, 3);
        return new ArmorMaterial(defense, 10, SoundEvents.ARMOR_EQUIP_LEATHER,
                () -> Ingredient.of(Items.YELLOW_WOOL),
                List.of(new ArmorMaterial.Layer(id("hazmat"))), 0.0F, 0.0F);
    });

    private static DeferredItem<ArmorItem> hazmat(String name, ArmorItem.Type type) {
        return ITEMS.register(name, () -> new ArmorItem(HAZMAT, type,
                new Item.Properties().durability(type.getDurability(12))));
    }

    public static final DeferredItem<ArmorItem> HAZMAT_HELMET = hazmat("hazmat_helmet", ArmorItem.Type.HELMET);
    public static final DeferredItem<ArmorItem> HAZMAT_SUIT = hazmat("hazmat_suit", ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<ArmorItem> HAZMAT_PANTS = hazmat("hazmat_pants", ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<ArmorItem> HAZMAT_BOOTS = hazmat("hazmat_boots", ArmorItem.Type.BOOTS);

    public static final DeferredItem<GeigerCounterItem> GEIGER_COUNTER = ITEMS.register("geiger_counter",
            () -> new GeigerCounterItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<RadAwayItem> RADAWAY = ITEMS.register("radaway",
            () -> new RadAwayItem(new Item.Properties().stacksTo(16)));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.oppencraft_radiation"))
                    .icon(() -> new ItemStack(GEIGER_COUNTER.get()))
                    .displayItems((params, out) -> {
                        out.accept(GEIGER_COUNTER.get());
                        out.accept(RADAWAY.get());
                        out.accept(HAZMAT_HELMET.get());
                        out.accept(HAZMAT_SUIT.get());
                        out.accept(HAZMAT_PANTS.get());
                        out.accept(HAZMAT_BOOTS.get());
                    })
                    .build());

    public static void register(IEventBus bus) {
        SOUNDS.register(bus);
        ARMOR_MATERIALS.register(bus);
        ITEMS.register(bus);
        TABS.register(bus);
    }
}
