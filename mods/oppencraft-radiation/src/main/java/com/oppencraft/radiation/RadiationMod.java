package com.oppencraft.radiation;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;

@Mod(RadiationMod.MODID)
public class RadiationMod {
    public static final String MODID = "oppencraft_radiation";

    public RadiationMod(IEventBus modBus, ModContainer container) {
        ModRegistry.register(modBus);
        container.registerConfig(ModConfig.Type.COMMON, RadConfig.SPEC);
        NeoForge.EVENT_BUS.addListener(RadiationHandler::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(RadiationHandler::onDeath);
        NeoForge.EVENT_BUS.addListener(RadiationCommand::register);
    }
}
