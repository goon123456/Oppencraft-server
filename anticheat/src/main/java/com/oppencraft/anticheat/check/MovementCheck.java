package com.oppencraft.anticheat.check;

import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BubbleColumnBlock;
import net.minecraft.world.level.block.HoneyBlock;
import net.minecraft.world.level.block.PowderSnowBlock;
import net.minecraft.world.level.block.SlimeBlock;
import net.minecraft.world.level.block.WebBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.oppencraft.anticheat.ACConfig;
import com.oppencraft.anticheat.PlayerData;
import com.oppencraft.anticheat.Violations;
import com.oppencraft.anticheat.compat.ModCompat;
import com.oppencraft.anticheat.compat.Support;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Speed, fly, no-fall and timer. Runs once per movement packet, i.e. once per client tick,
 * which is much steadier than checking once per server tick.
 * Expensive "is there a mod moving this player?" checks only run right before a flag.
 */
public final class MovementCheck {
    private MovementCheck() {}

    /** Called on the network thread when a movement packet arrives (before the server handles it). */
    public static void onPacketArrive(ServerPlayer p) {
        if (!ACConfig.CHECK_TIMER.get()) return;
        PlayerData d = PlayerData.of(p);
        long now = System.nanoTime();
        if (d.timerLastNanos == 0) { d.timerLastNanos = now; return; }
        double gapMs = (now - d.timerLastNanos) / 1_000_000.0;
        d.timerLastNanos = now;
        // Each client tick is 50 ms. Gaps (lag, standing still) bank at most one second of credit,
        // so a short network hiccup followed by a burst does not count, but a sped-up game does.
        d.timerBalanceMs = Math.min(1000.0, d.timerBalanceMs + gapMs - 50.0);
    }

    /** Called on the server thread after the server has handled a movement packet. */
    public static void onMove(ServerPlayer p, ServerboundMovePlayerPacket pkt, Vec3 from) {
        PlayerData d = PlayerData.of(p);
        Vec3 to = p.position();
        if (!Violations.shouldCheck(p)) { reset(d, to); return; }

        // ---- timer
        if (ACConfig.CHECK_TIMER.get() && d.timerBalanceMs < -1500) {
            double tps = 1000.0 / Math.max(50.0, p.server.getAverageTickTimeNanos() / 1_000_000.0);
            if (tps > 18.5 && p.connection.latency() < 1000)
                Violations.flag(p, "Timer", 1.0, "game running faster than normal (" + (int) -d.timerBalanceMs + " ms ahead)");
            d.timerBalanceMs = 0;
        }

        if (pkt.hasRotation()) {
            BotCheck.onRotation(p, d);
            AfkCheck.onRotation(p, d, pkt.getYRot(p.getYRot()), pkt.getXRot(p.getXRot()));
            float pitch = pkt.getXRot(p.getXRot());
            if (ACConfig.CHECK_BADPACKETS.get() && Math.abs(pitch) > 90.01f) {
                Violations.flag(p, "BadPackets", 5.0, String.format("looked %.0f degrees up/down (max 90)", pitch));
            }
        }

        if (!pkt.hasPosition()) {
            // A falling player always sends positions. Repeated "I did not move" while in the air = hovering.
            if (from != null && !groundBelow(p, 0.1) && !generalExempt(p, d) && d.moverGraceTicks == 0) {
                d.hoverTicks++;
                if (ACConfig.CHECK_FLY.get() && d.hoverTicks > 6 && !lazyExempt(p)) {
                    double v = Violations.flag(p, "Fly", 1.0, "hovering without moving");
                    setback(p, d, v, "Fly");
                }
            }
            return;
        }
        // ---- phase: vanilla refuses moves into solid blocks silently; we want to know who tries
        if (ACConfig.CHECK_PHASE.get() && from != null && d.graceBeforeMove == 0 && d.moverGraceTicks == 0
                && !p.isSpectator() && !p.isCreative() && !p.isPassenger() && !p.isSleeping()) {
            double rx = pkt.getX(to.x), ry = pkt.getY(to.y), rz = pkt.getZ(to.z);
            if (Math.abs(rx - to.x) + Math.abs(ry - to.y) + Math.abs(rz - to.z) > 0.01) {   // the server did not accept the move
                AABB want = p.getBoundingBox().move(rx - to.x, ry - to.y, rz - to.z).deflate(0.12);
                boolean blockedNow = false;
                for (var shape : p.level().getBlockCollisions(p, want)) if (!shape.isEmpty()) { blockedNow = true; break; }
                if (blockedNow && !StrictChecks.nearMovingPiston(p)) {
                    Violations.flag(p, "Phase", 1.0, "tried to walk into solid blocks");
                }
            }
        }

        if (from == null || d.lastPos == null) { reset(d, to); return; }

        tickGraces(p, d);
        double dx = to.x - from.x, dy = to.y - from.y, dz = to.z - from.z;
        double horiz = Math.sqrt(dx * dx + dz * dz);
        boolean serverGround = groundBelow(p, 0.08);
        boolean clientGround = pkt.isOnGround();

        // ---- Create contraptions and Sable ships: only excused while really standing on / touching one
        if (ACConfig.CHECK_CONTRAPTION_FLY.get()) {
            if (--d.moverScanCooldown <= 0) {
                d.moversNearby = ModCompat.anyMoverNear(p, 6);
                d.moverScanCooldown = d.moversNearby ? 0 : 10;
            }
            if (d.moversNearby) {
                Support s = ModCompat.support(p);
                if (s != null) {
                    d.moverGraceTicks = s.under() ? 12 : 8;
                    double mh = Math.sqrt(s.move().x * s.move().x + s.move().z * s.move().z);
                    d.momentum = Math.max(d.momentum, mh + 0.1);
                    d.moverRise = Math.max(d.moverRise, Math.max(0, s.move().y));
                    d.moverName = s.name();
                }
            }
        }
        d.momentum *= serverGround ? 0.6 : 0.93;
        d.moverRise *= 0.9;
        if (d.momentum < 0.01) d.momentum = 0;

        // ---- knockback the server sent: did the client actually get pushed?
        VelocityCheck.onMove(p, d, dx, dz);

        // ---- afk-bot input tracking
        AfkCheck.onMove(p, d, horiz, dy, serverGround);

        boolean exempt = generalExempt(p, d) || d.moverGraceTicks > 0;

        // elytra has its own rules
        if (p.isFallFlying()) ElytraCheck.onMove(p, d, from, to, horiz, dy);
        else d.elytraStartY = Double.NaN;

        if (exempt) {
            d.airTicks = 0; d.hoverTicks = 0; d.risingTicks = 0; d.groundSpoofTicks = 0;
            d.horizontal.clear(); d.allowed.clear();
            d.jesusTicks = 0; d.phaseTicks = 0; d.noSlowTicks = 0; d.omniTicks = 0; d.invMoveTicks = 0;
            d.slowSamples.clear();
            d.lastDy = dy; d.lastPos = to; d.lastClientGround = clientGround;
            if (serverGround) d.lastGoodPos = to;
            return;
        }

        StrictChecks.run(p, d, from, to, dx, dy, dz, horiz, serverGround, clientGround);

        // ---- speed (averaged over the last 20 moves so jumps and bursts don't count)
        if (ACConfig.CHECK_SPEED.get()) {
            double attr = p.getAttributeValue(Attributes.MOVEMENT_SPEED);
            double ground = attr * 2.16;                  // 0.1 -> 0.216 blocks/tick walking, sprint ~0.28
            double allowed = ground * 1.35 + 0.02;        // sprint-jumping is ~35% faster than sprinting
            if (d.iceGraceTicks > 0) allowed *= 3.2;
            if (p.isSwimming()) allowed = Math.max(allowed, 0.25);
            allowed += d.momentum;
            d.horizontal.addLast(horiz);
            d.allowed.addLast(allowed);
            while (d.horizontal.size() > 20) { d.horizontal.removeFirst(); d.allowed.removeFirst(); }
            double sum = 0, lim = 0;
            for (double h : d.horizontal) sum += h;
            for (double a : d.allowed) lim += a;
            lim *= ACConfig.SPEED_LENIENCY.get();
            if (horiz > 4.0 && !lazyExempt(p)) {
                double v = Violations.flag(p, "Speed", 2.0, String.format("moved %.1f blocks in one tick", horiz));
                setback(p, d, Math.max(v, ACConfig.SETBACK_MIN_VL.get()), "Speed");
            } else if (d.horizontal.size() >= 10 && sum > lim + 0.5 && !lazyExempt(p)) {
                double v = Violations.flag(p, "Speed", 1.0, String.format("%.1f blocks/s, limit %.1f",
                        sum * 20 / d.horizontal.size(), lim * 20 / d.horizontal.size()));
                d.horizontal.clear(); d.allowed.clear();
                setback(p, d, v, "Speed");
            }
        }

        // ---- fly
        if (!serverGround) {
            d.airTicks++;
            if (dy > 0.0001) d.risingTicks++; else d.risingTicks = 0;
            if (Math.abs(dy) < 0.03) d.hoverTicks++; else d.hoverTicks = 0;
        } else {
            d.airTicks = 0; d.risingTicks = 0; d.hoverTicks = 0;
            d.lastGoodPos = to;
        }
        if (ACConfig.CHECK_FLY.get() && d.airTicks > 2 && d.bounceGraceTicks == 0) {
            int jump = p.hasEffect(MobEffects.JUMP) ? p.getEffect(MobEffects.JUMP).getAmplifier() + 1 : 0;
            String why = null;
            if (d.hoverTicks > 5) why = "hovering in the air";
            else if (d.risingTicks > 8 + jump * 3 && d.moverRise < 0.02) why = "rising for " + d.risingTicks + " ticks";
            else if (d.airTicks > 8 && dy < 0 && d.lastDy < 0) {
                double expected = (d.lastDy - 0.08) * 0.98;
                if (dy > expected + 0.06 && dy > -3.5) why = String.format("falling too slowly (%.2f, expected %.2f)", dy, expected);
            }
            if (why != null && !lazyExempt(p)) {
                double v = Violations.flag(p, "Fly", 1.0, why);
                setback(p, d, v, "Fly");
                d.hoverTicks = 0; d.risingTicks = 0;
            }
        }

        // ---- no-fall: the client says "on ground" while it is clearly falling through air
        if (ACConfig.CHECK_NOFALL.get()) {
            if (pkt.isOnGround() && !groundBelow(p, 0.6) && dy < -0.15) {
                d.groundSpoofTicks++;
                if (d.groundSpoofTicks >= 2 && !lazyExempt(p)) {
                    Violations.flag(p, "NoFall", 1.0, "claims to stand on the ground while falling");
                    d.groundSpoofTicks = 0;
                    d.spoofedFall = true;
                }
            } else if (serverGround) {
                d.groundSpoofTicks = 0;
            }
            // Keep our own fall distance; if they spoofed during this fall, apply the damage they skipped.
            if (dy < 0 && !serverGround) d.realFall += -dy;
            if (serverGround) {
                if (d.spoofedFall && d.realFall > 3.5 && !p.isCreative()) {
                    p.causeFallDamage((float) d.realFall, 1.0F, p.damageSources().fall());
                }
                d.realFall = 0; d.spoofedFall = false;
            }
        }

        d.lastDy = dy;
        d.lastPos = to;
        d.lastClientGround = clientGround;
    }

    private static void reset(PlayerData d, Vec3 to) {
        d.lastPos = to; d.lastGoodPos = to;
        d.airTicks = 0; d.hoverTicks = 0; d.risingTicks = 0; d.groundSpoofTicks = 0;
        d.horizontal.clear(); d.allowed.clear();
        d.realFall = 0; d.spoofedFall = false;
    }

    /** Server tick: grace periods count real time, not packets. */
    public static void tickTimers(PlayerData d) {
        if (d.graceTicks > 0) d.graceTicks--;
        if (d.velocityGraceTicks > 0) d.velocityGraceTicks--;
        if (d.vehicleGraceTicks > 0) d.vehicleGraceTicks--;
        if (d.glideGraceTicks > 0) d.glideGraceTicks--;
        if (d.bounceGraceTicks > 0) d.bounceGraceTicks--;
        if (d.iceGraceTicks > 0) d.iceGraceTicks--;
        if (d.moverGraceTicks > 0) d.moverGraceTicks--;
    }

    private static void tickGraces(ServerPlayer p, PlayerData d) {

        if (p.isPassenger()) d.vehicleGraceTicks = 40;
        if (p.isFallFlying() || p.isAutoSpinAttack()) d.glideGraceTicks = 60;
        // look at the blocks under and around the feet
        Level level = p.level();
        AABB box = p.getBoundingBox();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        int minX = (int) Math.floor(box.minX - 0.3), maxX = (int) Math.floor(box.maxX + 0.3);
        int minZ = (int) Math.floor(box.minZ - 0.3), maxZ = (int) Math.floor(box.maxZ + 0.3);
        int minY = (int) Math.floor(box.minY - 1.0), maxY = (int) Math.floor(box.maxY);
        for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++) for (int y = minY; y <= maxY; y++) {
            BlockState s = level.getBlockState(m.set(x, y, z));
            if (s.isAir()) continue;
            if (s.is(BlockTags.ICE) || s.is(Blocks.BLUE_ICE) || s.is(Blocks.PACKED_ICE)) d.iceGraceTicks = 40;
            var b = s.getBlock();
            if (b instanceof SlimeBlock || b instanceof BedBlock || b instanceof HoneyBlock || b instanceof BubbleColumnBlock
                    || b instanceof WebBlock || b instanceof PowderSnowBlock || s.is(Blocks.SWEET_BERRY_BUSH)
                    || s.is(Blocks.SCAFFOLDING) || s.is(BlockTags.CLIMBABLE)) d.bounceGraceTicks = 30;
        }
    }

    /** Cheap reasons to skip movement checks this tick. */
    private static boolean generalExempt(ServerPlayer p, PlayerData d) {
        return d.graceTicks > 0 || d.velocityGraceTicks > 0 || d.vehicleGraceTicks > 0 || d.glideGraceTicks > 0
                || p.isPassenger() || p.getAbilities().mayfly || p.getAbilities().flying || p.isFallFlying()
                || p.isCreative() || p.isSpectator() || p.isSleeping() || p.isDeadOrDying()
                || p.isInWater() || p.isInLava() || p.isInPowderSnow || p.onClimbable() || p.isAutoSpinAttack()
                || p.hasEffect(MobEffects.LEVITATION) || p.hasEffect(MobEffects.SLOW_FALLING)
                || p.hasEffect(MobEffects.DOLPHINS_GRACE);
    }

    /** Expensive reasons, only checked right before flagging. */
    static boolean lazyExempt(ServerPlayer p) {
        if (!ACConfig.CHECK_CONTRAPTION_FLY.get() && (ModCompat.nearContraption(p) || ModCompat.nearShip(p))) {
            PlayerData.of(p).vehicleGraceTicks = 40;
            return true;
        }
        if (nearAirCurrent(p)) {
            PlayerData.of(p).velocityGraceTicks = 20;
            return true;
        }
        // standing on or pressed against an entity you can stand on (boats, minecarts, shulkers, modded vehicles)
        AABB b = p.getBoundingBox();
        AABB around = ACConfig.CHECK_CONTRAPTION_FLY.get()
                ? new AABB(b.minX - 0.4, b.minY - 0.8, b.minZ - 0.4, b.maxX + 0.4, b.maxY + 0.3, b.maxZ + 0.4)
                : b.inflate(1.5, 2.0, 1.5);
        return !p.level().getEntities(p, around, e -> e.canBeCollidedWith() || e.isVehicle() || !e.getPassengers().isEmpty()).isEmpty();
    }

    /** Create encased fans and similar blow players around; only the client knows exactly how much. */
    private static boolean nearAirCurrent(ServerPlayer p) {
        Level level = p.level();
        BlockPos c = p.blockPosition();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) for (int y = -20; y <= 6; y++) {
            BlockState s = level.getBlockState(m.set(c.getX() + x, c.getY() + y, c.getZ() + z));
            if (s.isAir()) continue;
            var key = s.getBlockHolder().getKey();
            if (key == null) continue;
            String path = key.location().getPath();
            if (!(path.contains("fan") || path.contains("nozzle") || path.contains("propeller") || path.contains("thruster"))) continue;
            if (!ACConfig.CHECK_CONTRAPTION_FLY.get()) return true;
            // a fan only pushes along the way it faces: is the player in that air column?
            if (s.hasProperty(BlockStateProperties.FACING)) {
                var axis = s.getValue(BlockStateProperties.FACING).getAxis();
                double ox = Math.abs(p.getX() - (m.getX() + 0.5)), oy = Math.abs(p.getY() + 0.9 - (m.getY() + 0.5)), oz = Math.abs(p.getZ() - (m.getZ() + 0.5));
                boolean inLine = switch (axis) {
                    case X -> oy < 2.2 && oz < 1.6;
                    case Y -> ox < 1.6 && oz < 1.6;
                    case Z -> ox < 1.6 && oy < 2.2;
                };
                if (inLine) return true;
            } else if (Math.abs(x) <= 3 && Math.abs(z) <= 3) {
                return true;
            }
        }
        return false;
    }

    /** Is there something solid just below the player's feet (blocks or solid entities)? */
    static boolean groundBelow(ServerPlayer p, double depth) {
        AABB box = p.getBoundingBox();
        AABB below = new AABB(box.minX, box.minY - depth, box.minZ, box.maxX, box.minY + 0.01, box.maxZ);
        return !p.level().noCollision(p, below);
    }

    static void setback(ServerPlayer p, PlayerData d, double vl, String check) {
        if (!ACConfig.MOVEMENT_SETBACK.get() || vl < ACConfig.SETBACK_MIN_VL.get() || d.lastGoodPos == null) return;
        Vec3 g = d.lastGoodPos;
        p.connection.teleport(g.x, g.y, g.z, p.getYRot(), p.getXRot());
        d.graceTicks = 2;
        d.lastPos = g;
        d.horizontal.clear(); d.allowed.clear();
        d.airTicks = 0; d.hoverTicks = 0; d.risingTicks = 0;
    }
}
