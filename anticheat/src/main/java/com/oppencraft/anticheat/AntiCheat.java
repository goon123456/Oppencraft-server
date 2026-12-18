package com.oppencraft.anticheat;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import com.oppencraft.anticheat.check.BlockCheck;
import com.oppencraft.anticheat.check.BotCheck;
import com.oppencraft.anticheat.check.CombatCheck;
import com.oppencraft.anticheat.check.MovementCheck;
import com.oppencraft.anticheat.compat.ModCompat;
import com.oppencraft.anticheat.compat.TaczCompat;
import com.oppencraft.anticheat.xray.AntiXray;

@Mod(AntiCheat.MODID)
public final class AntiCheat {
    public static final String MODID = "oppencraft_anticheat";
    public static final Logger LOG = LoggerFactory.getLogger("OppencraftAnticheat");
    private static long lastOops;

    public AntiCheat(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, ACConfig.SPEC, "oppencraft-anticheat.toml");
        modBus.addListener(FMLCommonSetupEvent.class, e -> e.enqueueWork(() -> {
            ModCompat.init();
            if (ModCompat.TACZ) {
                try { TaczCompat.register(); } catch (Throwable t) { LOG.warn("TaCZ hooks not registered: {}", t.toString()); }
            }
        }));
        modBus.addListener(ModConfigEvent.Reloading.class, e -> {
            if (e.getConfig().getSpec() == ACConfig.SPEC) AntiXray.rebuild();
        });

        modBus.addListener(net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent.class,
                com.oppencraft.anticheat.admin.GuardNet::register);

        IEventBus bus = NeoForge.EVENT_BUS;
        com.oppencraft.anticheat.admin.AdminEvents.register(bus);
        bus.addListener(ServerStartedEvent.class, e -> AntiXray.rebuild());
        bus.addListener(TagsUpdatedEvent.class, e -> AntiXray.rebuild());
        bus.addListener(RegisterCommandsEvent.class, e -> ACCommand.register(e.getDispatcher()));

        bus.addListener(PlayerTickEvent.Post.class, e -> {
            if (!(e.getEntity() instanceof ServerPlayer p)) return;
            try {
                PlayerData d = PlayerData.of(p);
                CombatCheck.tick(p, d);
                MovementCheck.tickTimers(d);
                BotCheck.tickFishing(p, d);
                if (p.tickCount % 20 == 0) { Violations.decay(d); com.oppencraft.anticheat.check.AfkCheck.tick(p, d); }
                if (p.tickCount % 10 == 0 && AntiXray.active()) AntiXray.revealNearby(p);
            } catch (Throwable t) { oops(t); }
        });
        bus.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                PlayerData d = PlayerData.of(p);
                d.graceTicks = 20 * ACConfig.JOIN_GRACE_SECONDS.get() + 20;
                d.lastPos = null;
            }
        });
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> {
            PlayerData.remove(e.getEntity().getUUID());
            AntiXray.forgetPlayer(e.getEntity().getUUID());
        });
        bus.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                AntiXray.forgetAll(p);
                PlayerData.of(p).graceTicks = 20 * ACConfig.JOIN_GRACE_SECONDS.get();
            }
        });
        bus.addListener(PlayerEvent.PlayerRespawnEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) PlayerData.of(p).graceTicks = 20 * ACConfig.JOIN_GRACE_SECONDS.get();
        });
        bus.addListener(ChunkWatchEvent.UnWatch.class, e -> AntiXray.forgetChunk(e.getPlayer(), e.getPos()));

        // receive cancelled events too: KubeJS cancels breaking loot containers and we still want to know who tried
        bus.addListener(EventPriority.LOWEST, true, BlockEvent.BreakEvent.class, e -> {
            try { BlockCheck.onBreak(e); } catch (Throwable t) { oops(t); }
        });
        bus.addListener(net.neoforged.neoforge.event.ServerChatEvent.class, e ->
                com.oppencraft.anticheat.check.AfkCheck.record(PlayerData.of(e.getPlayer()), "chat"));
        bus.addListener(ItemFishedEvent.class, e -> {
            try { BotCheck.onFished(e); } catch (Throwable t) { oops(t); }
        });
    }

    /** A check crashed: log it (at most once a minute) and carry on. A bug here must never break the server. */
    public static void oops(Throwable t) {
        long now = System.currentTimeMillis();
        if (now - lastOops > 60_000) {
            lastOops = now;
            LOG.error("Anticheat check error (the server is fine, the check was skipped)", t);
        }
    }
}
