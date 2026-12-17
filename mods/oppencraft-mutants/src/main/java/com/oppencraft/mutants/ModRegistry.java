package com.oppencraft.mutants;

import com.oppencraft.mutants.entity.AshHound;
import com.oppencraft.mutants.entity.CarrionCrow;
import com.oppencraft.mutants.entity.RotElk;
import com.oppencraft.mutants.entity.Tusker;
import com.oppencraft.mutants.entity.TwoHead;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModRegistry {
    private ModRegistry() {}

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MutantsMod.MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, MutantsMod.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<AshHound>> ASH_HOUND = ENTITIES.register("ash_hound",
            () -> EntityType.Builder.of(AshHound::new, MobCategory.MONSTER).sized(0.9F, 1.25F).eyeHeight(1.05F).clientTrackingRange(10)
                    .build(MutantsMod.MODID + ":ash_hound"));
    public static final DeferredHolder<EntityType<?>, EntityType<Tusker>> TUSKER = ENTITIES.register("tusker",
            () -> EntityType.Builder.of(Tusker::new, MobCategory.MONSTER).sized(1.3F, 1.45F).eyeHeight(1.0F).clientTrackingRange(10)
                    .build(MutantsMod.MODID + ":tusker"));
    public static final DeferredHolder<EntityType<?>, EntityType<RotElk>> ROT_ELK = ENTITIES.register("rot_elk",
            () -> EntityType.Builder.of(RotElk::new, MobCategory.MONSTER).sized(1.1F, 2.5F).eyeHeight(2.4F).clientTrackingRange(10)
                    .build(MutantsMod.MODID + ":rot_elk"));
    public static final DeferredHolder<EntityType<?>, EntityType<CarrionCrow>> CARRION_CROW = ENTITIES.register("carrion_crow",
            () -> EntityType.Builder.of(CarrionCrow::new, MobCategory.MONSTER).sized(0.9F, 0.7F).eyeHeight(0.4F).clientTrackingRange(10)
                    .build(MutantsMod.MODID + ":carrion_crow"));
    public static final DeferredHolder<EntityType<?>, EntityType<TwoHead>> TWO_HEAD = ENTITIES.register("two_head",
            () -> EntityType.Builder.of(TwoHead::new, MobCategory.MONSTER).sized(2.3F, 2.7F).eyeHeight(2.1F).clientTrackingRange(12)
                    .build(MutantsMod.MODID + ":two_head"));

    public static final DeferredItem<Item> ASH_HOUND_EGG = egg("ash_hound", ASH_HOUND, 0xC9B49E, 0x8A2E2A);
    public static final DeferredItem<Item> TUSKER_EGG = egg("tusker", TUSKER, 0x7E6C64, 0xE2D8BA);
    public static final DeferredItem<Item> ROT_ELK_EGG = egg("rot_elk", ROT_ELK, 0x96826C, 0xC4B28E);
    public static final DeferredItem<Item> CARRION_CROW_EGG = egg("carrion_crow", CARRION_CROW, 0x1E1E26, 0xFF4632);
    public static final DeferredItem<Item> TWO_HEAD_EGG = egg("two_head", TWO_HEAD, 0x5C4636, 0x96FF60);

    private static <T extends Mob> DeferredItem<Item> egg(String name, DeferredHolder<EntityType<?>, EntityType<T>> type, int a, int b) {
        return ITEMS.register(name + "_spawn_egg", () -> new DeferredSpawnEggItem(type, a, b, new Item.Properties()));
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MutantsMod.MODID, path);
    }

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
        ENTITIES.register(bus);
        ModSounds.register(bus);
        bus.addListener(ModRegistry::attributes);
        bus.addListener(ModRegistry::tabs);
    }

    private static void attributes(EntityAttributeCreationEvent e) {
        e.put(ASH_HOUND.get(), AshHound.attributes().build());
        e.put(TUSKER.get(), Tusker.attributes().build());
        e.put(ROT_ELK.get(), RotElk.attributes().build());
        e.put(CARRION_CROW.get(), CarrionCrow.attributes().build());
        e.put(TWO_HEAD.get(), TwoHead.attributes().build());
    }

    private static void tabs(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            e.accept(ASH_HOUND_EGG.get()); e.accept(TUSKER_EGG.get()); e.accept(ROT_ELK_EGG.get());
            e.accept(CARRION_CROW_EGG.get()); e.accept(TWO_HEAD_EGG.get());
        }
    }
}
