package com.oppencraft.atmosphere;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

@Mod(AtmosphereMod.MODID)
public class AtmosphereMod {
    public static final String MODID = "oppencraft_atmosphere";
    public static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();

    public AtmosphereMod(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, AtmoConfig.SPEC);
        ModRegistry.register(modBus);
        NeoForge.EVENT_BUS.addListener(AtmosphereMod::onLevelTick);
        NeoForge.EVENT_BUS.addListener(AshCommand::register);
        NeoForge.EVENT_BUS.addListener(FalloutCommand::register);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof net.minecraft.server.level.ServerPlayer sp) {
                AshStorm.sendTo(sp, AshStorm.get(sp.server).active);
                FalloutStorm.sendTo(sp, FalloutStorm.get(sp.server).phase);
            }
        });
        modBus.addListener((net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent e) -> {
            var reg = e.registrar("1").optional();
            reg.playToClient(AshStorm.Payload.TYPE, AshStorm.Payload.CODEC,
                    (payload, ctx) -> ctx.enqueueWork(() -> AshClientState.setServerAsh(payload.active())));
            reg.playToClient(FalloutStorm.Payload.TYPE, FalloutStorm.Payload.CODEC,
                    (payload, ctx) -> ctx.enqueueWork(() -> FalloutClientState.setPhase(payload.phase())));
        });
    }

    private static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (level.dimension() != Level.OVERWORLD) return;
        if (level.getGameTime() % 20 == 0) AshStorm.tickSecond(level);
        FalloutStorm.tick(level);
        if (level.getGameTime() % 40 == 7) SirenTowers.tick(level);
        if (!AtmoConfig.FORCE_SNOW.get()) return;
        if (level.getGameTime() % 100 != 0) return;
        if (!level.isRaining() || level.isThundering()) {
            level.setWeatherParameters(0, 24000, true, false);
        } else if (level.getLevelData() instanceof net.minecraft.world.level.storage.ServerLevelData d && d.getRainTime() < 2000) {
            level.setWeatherParameters(0, 24000, true, false);
        }
    }
}
