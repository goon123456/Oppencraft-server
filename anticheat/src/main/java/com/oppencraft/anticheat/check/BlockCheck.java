package com.oppencraft.anticheat.check;

import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.level.BlockEvent;

import com.oppencraft.anticheat.ACConfig;
import com.oppencraft.anticheat.Alerts;
import com.oppencraft.anticheat.PlayerData;
import com.oppencraft.anticheat.Violations;
import com.oppencraft.anticheat.compat.ModCompat;

/**
 * Mining and block use. Vanilla already refuses most of these, but silently;
 * we look at the raw requests so staff get told who is trying.
 */
public final class BlockCheck {
    private BlockCheck() {}

    /** Raw dig packet (start / finish / cancel), before vanilla handles it. */
    public static void onPlayerAction(ServerPlayer p, ServerboundPlayerActionPacket pkt) {
        var action = pkt.getAction();
        if (action != ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK
                && action != ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK) return;
        if (!Violations.shouldCheck(p)) return;
        PlayerData d = PlayerData.of(p);
        BlockPos pos = pkt.getPos();
        long tick = p.server.getTickCount();

        if (ACConfig.CHECK_BLOCK_REACH.get() && !ModCompat.onShip(p.level(), pos)) {
            double max = p.blockInteractionRange() + 1.5;
            double distSq = ModCompat.distSqToBlock(p.level(), p.getEyePosition(), pos);
            if (distSq > max * max) {
                Violations.flag(p, "Reach", 1.0, String.format("mining a block %.1f blocks away", Math.sqrt(distSq)));
                return;
            }
        }

        BlockState state = p.level().getBlockState(pos);
        if (action == ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK) {
            BotCheck.onDigStart(p, d, pos, tick);
            d.digPos = pos.immutable();
            d.digStartTick = tick;
            // nuker: starting on many blocks within the same tick
            d.breakTicks.addLast(tick);
            while (!d.breakTicks.isEmpty() && tick - d.breakTicks.peekFirst() >= 20) d.breakTicks.removeFirst();
            int sameTick = 0;
            for (long t : d.breakTicks) if (t == tick) sameTick++;
            if (ACConfig.CHECK_FASTBREAK.get() && !p.isCreative() && (sameTick >= 4 || d.breakTicks.size() > 26)) {
                Violations.flag(p, "Nuker", 1.0, sameTick >= 4 ? sameTick + " blocks at once" : d.breakTicks.size() + " blocks per second");
                d.breakTicks.clear();
            }
        } else if (ACConfig.CHECK_FASTBREAK.get() && !p.isCreative()) {
            float perTick = state.getDestroyProgress(p, p.level(), pos);
            if (ACConfig.DEBUG.get()) com.oppencraft.anticheat.AntiCheat.LOG.info("[debug] stop dig {} state={} perTick={} digPos={} ticks={}",
                    pos, state, perTick, d.digPos, tick - d.digStartTick + 1);
            if (perTick > 0 && perTick < 1 && pos.equals(d.digPos)) {
                long ticks = tick - d.digStartTick + 1;
                double done = perTick * ticks;
                // vanilla needs 0.7 and refuses less; we only flag clearly impossible times so lag never counts
                if (done < 0.5 && p.connection.latency() < 500) {
                    Violations.flag(p, "FastBreak", 1.0, String.format("broke %s in %d ticks, needs %d",
                            state.getBlock().getName().getString(), ticks, (int) Math.ceil(1 / perTick)));
                }
            }
        }
    }

    /** Raw "use item on block" request (open chest, place block, press button). Vanilla refuses far ones itself. */
    public static void onUseOn(ServerPlayer p, net.minecraft.world.phys.BlockHitResult hit, net.minecraft.world.InteractionHand hand) {
        BlockPos pos = hit.getBlockPos();
        if (!Violations.shouldCheck(p) || ModCompat.onShip(p.level(), pos)) return;
        PlayerData d = PlayerData.of(p);
        AfkCheck.record(d, "use");
        if (ACConfig.CHECK_SCAFFOLD.get() && !p.isCreative()
                && p.getItemInHand(hand).getItem() instanceof net.minecraft.world.item.BlockItem) {
            long tick = p.server.getTickCount();
            d.placeTicks.addLast(tick);
            while (!d.placeTicks.isEmpty() && tick - d.placeTicks.peekFirst() >= 20) d.placeTicks.removeFirst();
            // holding right click places every 4 ticks (5 per second); fast clicking reaches ~10
            if (d.placeTicks.size() > 14) {
                Violations.flag(p, "Scaffold", 1.0, d.placeTicks.size() + " blocks placed in one second");
                d.placeTicks.clear();
            }
            // the clicked face must face the player: you cannot click the far side of a block
            var face = hit.getDirection();
            net.minecraft.world.phys.Vec3 eye = p.getEyePosition();
            net.minecraft.world.phys.Vec3 faceCentre = net.minecraft.world.phys.Vec3.atCenterOf(pos)
                    .add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
            double facing = (eye.x - faceCentre.x) * face.getStepX() + (eye.y - faceCentre.y) * face.getStepY()
                    + (eye.z - faceCentre.z) * face.getStepZ();
            var state = p.level().getBlockState(pos);
            if (facing < -0.6 && state.isCollisionShapeFullBlock(p.level(), pos)) {
                Violations.flag(p, "Scaffold", 1.5, "placed against the hidden " + face.getName() + " side of a block");
            }
        }
        if (!ACConfig.CHECK_BLOCK_REACH.get()) return;
        double max = p.blockInteractionRange() + 1.5;
        double distSq = ModCompat.distSqToBlock(p.level(), p.getEyePosition(), pos);
        if (distSq > max * max) {
            boolean loot = ModCompat.isLootContainer(p.level().getBlockEntity(pos));
            Violations.flag(p, "Reach", loot ? 2.0 : 1.0, String.format("used %s %.1f blocks away",
                    loot ? "a loot container" : "a block", Math.sqrt(distSq)));
        }
    }

    /** A block was really broken (vanilla accepted it). Mining statistics for x-ray and bots. */
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || !Violations.shouldCheck(p)) return;
        PlayerData d = PlayerData.of(p);
        BlockState s = e.getState();

        if (ACConfig.PROTECT_LOOT.get() && ModCompat.isLootContainer(e.getLevel().getBlockEntity(e.getPos()))
                && !(p.isCreative() && p.hasPermissions(2))) {
            Violations.flag(p, "LootTamper", 1.0, "tried to break a ruin loot container");
        }

        if (e.isCanceled()) return;
        BotCheck.onBreak(p, d, e.getPos(), p.server.getTickCount());

        if (!ACConfig.XRAY_MINING_ALERTS.get()) return;
        long now = System.currentTimeMillis();
        if (now - d.miningWindowStart > 30 * 60_000L) {
            d.miningWindowStart = now; d.minedStone = 0; d.minedRare = 0; d.hiddenRareMined = 0;
        }
        if (s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.BASE_STONE_NETHER) || s.is(Tags.Blocks.STONES)) d.minedStone++;
        if (isRare(s)) {
            d.minedRare++;
            // was this ore buried (could not be seen) before the player dug next to it?
            if (wasBuried(p, e.getPos())) d.hiddenRareMined++;
            if (d.minedRare >= 12 && now - d.lastMiningNotice > 10 * 60_000L) {
                double ratio = d.minedRare / (double) Math.max(1, d.minedStone);
                if (ratio > 0.08 || d.hiddenRareMined >= 10) {
                    d.lastMiningNotice = now;
                    Alerts.notice(p, "Suspicious mining", String.format(
                            "%d rare ores (%d were fully buried) vs %d stone in the last 30 min", d.minedRare, d.hiddenRareMined, d.minedStone));
                }
            }
        }
    }

    /** Only the face the player dug through is open: they tunnelled straight into a hidden ore. */
    private static boolean wasBuried(ServerPlayer p, BlockPos pos) {
        int open = 0;
        for (var dir : net.minecraft.core.Direction.values()) {
            if (!p.level().getBlockState(pos.relative(dir)).canOcclude()) open++;
        }
        return open <= 1;
    }

    static boolean isRare(BlockState s) {
        return s.is(Tags.Blocks.ORES_DIAMOND) || s.is(Tags.Blocks.ORES_EMERALD) || s.is(Tags.Blocks.ORES_NETHERITE_SCRAP)
                || s.is(Blocks.ANCIENT_DEBRIS) || s.is(Tags.Blocks.ORES_GOLD) && !s.is(Blocks.NETHER_GOLD_ORE);
    }

    /** Container clicks: chest stealers take everything faster than any hand. */
    public static void onContainerClick(ServerPlayer p) {
        if (!ACConfig.CHECK_INVENTORY.get() || !Violations.shouldCheck(p)) return;
        PlayerData d = PlayerData.of(p);
        long now = System.currentTimeMillis();
        d.clickTicksMs.addLast(now);
        while (!d.clickTicksMs.isEmpty() && now - d.clickTicksMs.peekFirst() > 1000) d.clickTicksMs.removeFirst();
        // inventory mods (Mouse Tweaks, sorting) send bursts, so the limit is high
        if (d.clickTicksMs.size() > 60) {
            Violations.flag(p, "Inventory", 1.0, d.clickTicksMs.size() + " inventory clicks in one second");
            d.clickTicksMs.clear();
        }
    }
}
