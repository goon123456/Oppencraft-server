package com.oppencraft.airdrops;

import com.oppencraft.airdrops.net.CrateMarkersPayload;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

@Mod(AirdropsMod.MODID)
public class AirdropsMod {
    public static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    public static final String MODID = "oppencraft_airdrops";

    public AirdropsMod(IEventBus modBus, ModContainer container) {
        ModRegistry.register(modBus);
        container.registerConfig(ModConfig.Type.SERVER, AirdropConfig.SPEC, "oppencraft-airdrops-server.toml");
        modBus.addListener(AirdropsMod::registerPayloads);
        NeoForge.EVENT_BUS.register(AirdropManager.Events.class);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar reg = event.registrar("1").optional();
        reg.playToClient(CrateMarkersPayload.TYPE, CrateMarkersPayload.CODEC, CrateMarkersPayload::handle);
    }
}
