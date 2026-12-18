package com.oppencraft.atmosphere;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModRegistry {
    private ModRegistry() {}

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(AtmosphereMod.MODID, path);
    }

    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(AtmosphereMod.MODID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(AtmosphereMod.MODID);
    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, AtmosphereMod.MODID);
    static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, AtmosphereMod.MODID);

    public static final DeferredBlock<SirenBlock> SIREN = BLOCKS.register("air_raid_siren", () -> new SirenBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(-1.0F, 3_600_000.0F)
                    .sound(SoundType.METAL).noOcclusion().pushReaction(PushReaction.BLOCK)));
    public static final DeferredItem<BlockItem> SIREN_ITEM = ITEMS.registerSimpleBlockItem("air_raid_siren", SIREN, new Item.Properties());

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SirenBlockEntity>> SIREN_BE =
            BLOCK_ENTITIES.register("air_raid_siren", () -> BlockEntityType.Builder.of(SirenBlockEntity::new, SIREN.get()).build(null));

    public static final DeferredHolder<SoundEvent, SoundEvent> SIREN_SOUND =
            SOUNDS.register("air_raid_siren", () -> SoundEvent.createVariableRangeEvent(id("air_raid_siren")));
    public static final DeferredHolder<SoundEvent, SoundEvent> FALLOUT_RUMBLE =
            SOUNDS.register("fallout_rumble", () -> SoundEvent.createVariableRangeEvent(id("fallout_rumble")));

    static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        SOUNDS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) e.accept(SIREN_ITEM.get());
        });
    }
}
