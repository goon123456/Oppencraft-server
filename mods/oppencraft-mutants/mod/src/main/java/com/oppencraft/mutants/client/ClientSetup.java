package com.oppencraft.mutants.client;

import com.oppencraft.mutants.ModRegistry;
import com.oppencraft.mutants.MutantsMod;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = MutantsMod.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {}

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(ModRegistry.ASH_HOUND.get(), c -> new MutantRenderer<>(c, new HoundModel(), "ash_hound", 0.6F));
        e.registerEntityRenderer(ModRegistry.TUSKER.get(), c -> new MutantRenderer<>(c, new TuskerModel(), "tusker", 0.8F));
        e.registerEntityRenderer(ModRegistry.ROT_ELK.get(), c -> new MutantRenderer<>(c, new ElkModel(), "rot_elk", 0.8F));
        e.registerEntityRenderer(ModRegistry.CARRION_CROW.get(), c -> new MutantRenderer<>(c, new CrowModel(), "carrion_crow", 0.4F));
        e.registerEntityRenderer(ModRegistry.TWO_HEAD.get(), c -> new MutantRenderer<>(c, new BearModel(), "two_head", 1.6F));
        DevShowcase.init();
    }
}
