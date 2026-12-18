package com.oppencraft.anticheat.check;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.oppencraft.anticheat.ACConfig;
import com.oppencraft.anticheat.PlayerData;
import com.oppencraft.anticheat.Violations;

/**
 * The "strict" movement extras. Only called when nothing excuses the player this tick
 * (no knockback, no vehicle, no contraption/ship contact, not creative, not in water ...).
 */
final class StrictChecks {
    private StrictChecks() {}

    static void run(ServerPlayer p, PlayerData d, Vec3 from, Vec3 to, double dx, double dy, double dz, double horiz,
                    boolean serverGround, boolean clientGround) {
        double walk = p.getAttributeValue(Attributes.MOVEMENT_SPEED) * 2.16;   // ~0.216 blocks/tick
        if (ACConfig.DEBUG.get()) com.oppencraft.anticheat.AntiCheat.LOG.info("[debug] strict {} h={} using={} crouch={} sprint={} ground={} ice={} mom={}",
                p.getGameProfile().getName(), String.format("%.3f", horiz), p.isUsingItem(), p.isCrouching(), p.isSprinting(), serverGround, d.iceGraceTicks, d.momentum);

        // ---- step: walking straight up more than a stair, ground to ground in one tick
        if (ACConfig.CHECK_STEP.get() && d.lastClientGround && clientGround && serverGround && d.bounceGraceTicks == 0) {
            double maxStep = p.getAttributeValue(Attributes.STEP_HEIGHT) + 0.05;
            if (dy > maxStep && dy < 3 && !MovementCheck.lazyExempt(p)) {
                double v = Violations.flag(p, "Step", 1.5, String.format("stepped up %.2f blocks at once (max %.1f)", dy, maxStep - 0.05));
                MovementCheck.setback(p, d, Math.max(v, ACConfig.SETBACK_MIN_VL.get()), "Step");
                return;
            }
        }

        // ---- phase / noclip: moved and is now inside solid blocks it was not inside before
        if (ACConfig.CHECK_PHASE.get() && horiz + Math.abs(dy) > 0.05) {
            AABB now = p.getBoundingBox().deflate(0.12);
            AABB before = now.move(-dx, -dy, -dz);
            if (insideBlocks(p, now) && !insideBlocks(p, before) && !nearMovingPiston(p)) {
                d.phaseTicks++;
                if (d.phaseTicks >= 2) {
                    double v = Violations.flag(p, "Phase", 2.0, "walked into solid blocks");
                    MovementCheck.setback(p, d, Math.max(v, ACConfig.SETBACK_MIN_VL.get()), "Phase");
                    d.phaseTicks = 0;
                    return;
                }
            } else d.phaseTicks = 0;
        }

        // ---- jesus: standing on top of water or lava
        if (ACConfig.CHECK_JESUS.get()) {
            AABB b = p.getBoundingBox();
            BlockPos under = BlockPos.containing((b.minX + b.maxX) / 2, b.minY - 0.1, (b.minZ + b.maxZ) / 2);
            boolean liquidUnder = !p.level().getFluidState(under).isEmpty() && p.level().getBlockState(under).getCollisionShape(p.level(), under).isEmpty();
            if (liquidUnder && !serverGround && Math.abs(dy) < 0.11 && !MovementCheck.groundBelow(p, 0.6)) {
                if (++d.jesusTicks > 12 && !MovementCheck.lazyExempt(p)) {
                    double v = Violations.flag(p, "Jesus", 1.5, "walking on " + (p.level().getFluidState(under).is(net.minecraft.tags.FluidTags.LAVA) ? "lava" : "water"));
                    MovementCheck.setback(p, d, Math.max(v, ACConfig.SETBACK_MIN_VL.get()), "Jesus");
                    d.jesusTicks = 0;
                }
            } else d.jesusTicks = 0;
        }

        // ---- no-slow: full speed while eating / blocking / drawing a bow, or while sneaking
        if (ACConfig.CHECK_NOSLOW.get() && serverGround && d.iceGraceTicks == 0 && d.momentum == 0) {
            boolean using = p.isUsingItem() && !isGun(p);
            if (using) d.useTicks++; else d.useTicks = 0;
            double limit = -1;
            String what = null;
            if (d.useTicks > 6) { limit = walk * 0.2 * 1.6 + 0.04; what = "using " + p.getUseItem().getHoverName().getString(); }
            else if (p.isCrouching() && !p.getAbilities().flying) {
                limit = walk * p.getAttributeValue(Attributes.SNEAKING_SPEED) * 1.6 + 0.04;
                what = "sneaking";
            }
            if (limit > 0) {
                d.slowSamples.addLast(horiz);
                while (d.slowSamples.size() > 12) d.slowSamples.removeFirst();
                double avg = d.slowSamples.stream().mapToDouble(x -> x).average().orElse(0);
                if (ACConfig.DEBUG.get()) com.oppencraft.anticheat.AntiCheat.LOG.info("[debug] noslow n={} avg={} limit={} lazy={}",
                        d.slowSamples.size(), avg, limit, d.slowSamples.size() >= 12 ? MovementCheck.lazyExempt(p) : null);
                if (d.slowSamples.size() >= 12 && avg > limit && !MovementCheck.lazyExempt(p)) {
                    Violations.flag(p, "NoSlow", 1.0, String.format("moving %.1f blocks/s while %s (max %.1f)", avg * 20, what, limit * 20));
                    d.slowSamples.clear();
                }
            } else d.slowSamples.clear();
        } else d.slowSamples.clear();

        if (ACConfig.CHECK_BADPACKETS.get()) {
            // ---- sprinting backwards / sideways (omni-sprint)
            if (p.isSprinting() && serverGround && horiz > 0.2 && d.momentum == 0) {
                double yaw = Math.toRadians(p.getYRot());
                double fx = -Math.sin(yaw), fz = Math.cos(yaw);
                double cos = (dx * fx + dz * fz) / horiz;
                if (cos < -0.2) {
                    if (++d.omniTicks > 10 && !MovementCheck.lazyExempt(p)) {
                        Violations.flag(p, "BadPackets", 1.0, "sprinting backwards");
                        d.omniTicks = 0;
                    }
                } else d.omniTicks = 0;
            } else d.omniTicks = 0;
            // ---- sprinting while starving (the game stops sprinting at 3 hunger bars)
            if (p.isSprinting() && p.getFoodData().getFoodLevel() <= 6 && horiz > walk && !p.getAbilities().mayfly) {
                if (++d.starveSprintTicks > 40) {
                    Violations.flag(p, "BadPackets", 1.0, "sprinting with " + p.getFoodData().getFoodLevel() / 2 + " hunger bars");
                    d.starveSprintTicks = 0;
                }
            } else d.starveSprintTicks = 0;
        }

        // ---- walking around with a chest (or any container) open
        if (ACConfig.CHECK_INVMOVE.get()) {
            boolean open = !(p.containerMenu instanceof InventoryMenu);
            if (open && serverGround && horiz > walk * 0.9 && d.momentum == 0) {
                if (++d.invMoveTicks > 20 && !MovementCheck.lazyExempt(p)) {
                    Violations.flag(p, "InventoryMove", 1.0, "walking with " + p.containerMenu.getClass().getSimpleName() + " open");
                    d.invMoveTicks = 0;
                }
            } else if (!open) d.invMoveTicks = 0;
        }
    }

    private static boolean isGun(ServerPlayer p) {
        var key = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(p.getUseItem().getItem());
        return key != null && !key.getNamespace().equals("minecraft");   // modded use actions (guns, tools) differ
    }

    private static boolean insideBlocks(ServerPlayer p, AABB box) {
        for (var shape : p.level().getBlockCollisions(p, box)) if (!shape.isEmpty()) return true;
        return false;
    }

    static boolean nearMovingPiston(ServerPlayer p) {
        Level level = p.level();
        BlockPos c = p.blockPosition();
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-2, -2, -2), c.offset(2, 3, 2))) {
            var s = level.getBlockState(q);
            if (s.is(Blocks.MOVING_PISTON) || s.is(Blocks.PISTON_HEAD)) return true;
        }
        return false;
    }
}
