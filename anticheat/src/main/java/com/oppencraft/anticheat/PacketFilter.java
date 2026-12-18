package com.oppencraft.anticheat;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundBlockEventPacket;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

import com.oppencraft.anticheat.xray.AntiXray;

/**
 * Looks at what the server sends to each player.
 * - Anything the server does to move a player (teleports, knockback, explosions, mods pushing players)
 *   gives that player a short break from movement checks, so mods never cause false alarms.
 * - Hides updates about underground base blocks the player is not allowed to see yet.
 */
public final class PacketFilter {
    private PacketFilter() {}

    /** @return true to drop the packet */
    public static boolean onSend(ServerPlayer p, Packet<?> packet) {
        if (p == null) return false;
        if (packet instanceof ClientboundPlayerPositionPacket || packet instanceof ClientboundRespawnPacket) {
            PlayerData d = PlayerData.of(p);
            d.graceTicks = Math.max(d.graceTicks, 10);
            d.lastPos = null;
            return false;
        }
        if (packet instanceof ClientboundSetEntityMotionPacket m) {
            if (m.getId() == p.getId()) {
                double v = Math.sqrt(m.getXa() * m.getXa() + m.getYa() * m.getYa() + m.getZa() * m.getZa());
                PlayerData d = PlayerData.of(p);
                d.velocityGraceTicks = Math.max(d.velocityGraceTicks, (int) Math.min(160, 20 + v * 40));
                com.oppencraft.anticheat.check.VelocityCheck.onKnockback(p, m.getXa(), m.getYa(), m.getZa());
            }
            return false;
        }
        if (packet instanceof ClientboundExplodePacket e) {
            double v = Math.sqrt(e.getKnockbackX() * e.getKnockbackX() + e.getKnockbackY() * e.getKnockbackY()
                    + e.getKnockbackZ() * e.getKnockbackZ());
            if (v > 0.001) {
                PlayerData d = PlayerData.of(p);
                d.velocityGraceTicks = Math.max(d.velocityGraceTicks, (int) Math.min(160, 30 + v * 40));
            }
            return false;
        }
        if (!AntiXray.active()) return false;
        if (packet instanceof ClientboundBlockUpdatePacket u) {
            BlockState fake = AntiXray.fakeIfBuriedOre(p.serverLevel(), u.getPos(), u.getBlockState());
            if (fake != null) {                                       // e.g. ore placed inside a wall
                p.connection.send(new ClientboundBlockUpdatePacket(u.getPos(), fake));
                return true;
            }
            if (AntiXray.hiddenFor(p, u.getPos())) {
                if (AntiXray.isBase(u.getBlockState())) return true;   // still a base block: keep it hidden
                AntiXray.unhide(p, u.getPos());                       // it was removed: let the change through
            }
            return false;
        }
        if (packet instanceof ClientboundBlockEntityDataPacket be) return AntiXray.hiddenFor(p, be.getPos());
        if (packet instanceof ClientboundBlockEventPacket ev) return AntiXray.hiddenFor(p, ev.getPos());
        if (packet instanceof ClientboundSectionBlocksUpdatePacket s) {
            List<BlockPos> hidden = new ArrayList<>();
            List<Object[]> shown = new ArrayList<>();
            s.runUpdates((pos, state) -> {
                if (AntiXray.hiddenFor(p, pos) && AntiXray.isBase(state)) hidden.add(pos.immutable());
                else shown.add(new Object[]{pos.immutable(), state});
            });
            if (hidden.isEmpty()) return false;
            for (Object[] o : shown) {
                BlockPos pos = (BlockPos) o[0];
                AntiXray.unhide(p, pos);
                p.connection.send(new ClientboundBlockUpdatePacket(pos, (BlockState) o[1]));
            }
            return true;
        }
        return false;
    }
}
