package com.oppencraft.mutants;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;

@Mod(MutantsMod.MODID)
public final class MutantsMod {
    public static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    public static final String MODID = "oppencraft_mutants";

    public MutantsMod(IEventBus modBus, ModContainer container) {
        ModRegistry.register(modBus);
        container.registerConfig(ModConfig.Type.SERVER, MutantConfig.SPEC, "oppencraft-mutants-server.toml");
        NeoForge.EVENT_BUS.register(MutantSpawner.class);
        NeoForge.EVENT_BUS.addListener(MutantCommand::register);
    }
}
