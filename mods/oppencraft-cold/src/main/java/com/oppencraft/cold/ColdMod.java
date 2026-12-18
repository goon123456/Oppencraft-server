package com.oppencraft.cold;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@Mod(ColdMod.MODID)
public class ColdMod {
    public static final String MODID = "oppencraft_cold";

    public ColdMod(IEventBus modBus, ModContainer container) {
        ModRegistry.register(modBus);
        container.registerConfig(ModConfig.Type.COMMON, ColdConfig.SPEC);
        modBus.addListener(ColdMod::registerPayloads);
        NeoForge.EVENT_BUS.addListener(ColdHandler::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(ColdHandler::onRespawn);
        NeoForge.EVENT_BUS.addListener(ColdHandler::onLogin);
        NeoForge.EVENT_BUS.addListener(ColdHandler::onLogout);
        NeoForge.EVENT_BUS.addListener(ColdHandler::onFinishEating);
        NeoForge.EVENT_BUS.addListener(ColdCommand::register);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(ColdPayload.TYPE, ColdPayload.CODEC, ColdPayload::handle);
    }
}
