package com.oppencraft.airdrops;

import com.oppencraft.airdrops.entity.CargoPlaneEntity;
import com.oppencraft.airdrops.entity.SignalFlareEntity;
import com.oppencraft.airdrops.entity.SupplyCrateEntity;
import com.oppencraft.airdrops.item.FlareGunItem;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModRegistry {
    private ModRegistry() {}

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(AirdropsMod.MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, AirdropsMod.MODID);
    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, AirdropsMod.MODID);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, AirdropsMod.MODID);

    public static final DeferredItem<FlareGunItem> FLARE_GUN = ITEMS.register("flare_gun",
            () -> new FlareGunItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));

    public static final DeferredHolder<EntityType<?>, EntityType<SupplyCrateEntity>> SUPPLY_CRATE = ENTITIES.register("supply_crate",
            () -> EntityType.Builder.<SupplyCrateEntity>of(SupplyCrateEntity::new, MobCategory.MISC)
                    .sized(1.75F, 1.4F).clientTrackingRange(16).updateInterval(2).fireImmune()
                    .build(AirdropsMod.MODID + ":supply_crate"));

    public static final DeferredHolder<EntityType<?>, EntityType<CargoPlaneEntity>> CARGO_PLANE = ENTITIES.register("cargo_plane",
            () -> EntityType.Builder.<CargoPlaneEntity>of(CargoPlaneEntity::new, MobCategory.MISC)
                    .sized(4.0F, 3.0F).clientTrackingRange(32).updateInterval(1).fireImmune().noSave()
                    .build(AirdropsMod.MODID + ":cargo_plane"));

    public static final DeferredHolder<EntityType<?>, EntityType<SignalFlareEntity>> SIGNAL_FLARE = ENTITIES.register("signal_flare",
            () -> EntityType.Builder.<SignalFlareEntity>of(SignalFlareEntity::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F).clientTrackingRange(16).updateInterval(1).fireImmune().noSave()
                    .build(AirdropsMod.MODID + ":signal_flare"));

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> RED_SMOKE = PARTICLES.register("red_smoke",
            () -> new SimpleParticleType(true));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> FLARE_SPARK = PARTICLES.register("flare_spark",
            () -> new SimpleParticleType(true));

    public static final DeferredHolder<SoundEvent, SoundEvent> PLANE_ENGINE = sound("plane_engine");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLARE_BURN = sound("flare_burn");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRATE_BEEP = sound("crate_beep");

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(AirdropsMod.MODID, name);
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(id));
    }

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
        ENTITIES.register(bus);
        PARTICLES.register(bus);
        SOUNDS.register(bus);
        bus.addListener(ModRegistry::tabs);
    }

    private static void tabs(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES || e.getTabKey() == CreativeModeTabs.COMBAT) {
            e.accept(new ItemStack(FLARE_GUN.get()));
        }
    }

}
