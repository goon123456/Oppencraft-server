package com.oppencraft.airdrops.client;

import com.oppencraft.airdrops.AirdropsMod;
import com.oppencraft.airdrops.ModRegistry;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

@EventBusSubscriber(modid = AirdropsMod.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {}

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(ModRegistry.SUPPLY_CRATE.get(), SupplyCrateRenderer::new);
        e.registerEntityRenderer(ModRegistry.CARGO_PLANE.get(), CargoPlaneRenderer::new);
        e.registerEntityRenderer(ModRegistry.SIGNAL_FLARE.get(), SignalFlareRenderer::new);
        NeoForge.EVENT_BUS.addListener(ClientSetup::joined);
        DevShowcase.init();
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions e) {
        e.registerLayerDefinition(SupplyCrateRenderer.LAYER, CrateModelData::create);
    }

    @SubscribeEvent
    public static void particles(RegisterParticleProvidersEvent e) {
        e.registerSpriteSet(ModRegistry.RED_SMOKE.get(), SmokeParticles.RedSmokeProvider::new);
        e.registerSpriteSet(ModRegistry.FLARE_SPARK.get(), SmokeParticles.SparkProvider::new);
    }

    @SubscribeEvent
    public static void itemRenderers(RegisterClientExtensionsEvent e) {
        e.registerItem(new IClientItemExtensions() {
            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() { return FlareGunRenderer.get(); }
        }, ModRegistry.FLARE_GUN.get());
    }

    @SubscribeEvent
    public static void reload(RegisterClientReloadListenersEvent e) {
        e.registerReloadListener(FlareGunRenderer.get());
    }

    private static void joined(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide()) LoopSounds.start(e.getEntity());
    }
}
