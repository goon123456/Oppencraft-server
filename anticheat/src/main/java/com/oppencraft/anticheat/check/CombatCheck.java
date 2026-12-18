package com.oppencraft.anticheat.check;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import com.oppencraft.anticheat.ACConfig;
import com.oppencraft.anticheat.PlayerData;
import com.oppencraft.anticheat.Violations;
import com.oppencraft.anticheat.compat.ModCompat;

/** Melee checks: reach, hitting through walls, hitting behind you, many targets at once, inhuman click speed, no swing. */
public final class CombatCheck {
    private CombatCheck() {}

    /**
     * Raw attack request, before vanilla handles it (vanilla silently drops far hits, so we must look here).
     * @return true to drop the hit
     */
    public static boolean onAttack(ServerPlayer p, Entity target) {
        if (target == null || !Violations.shouldCheck(p)) return false;
        if (!(target instanceof LivingEntity) || target.isPassenger() && ModCompat.nearContraption(p)) return false;
        if (ModCompat.nearShip(p)) return false;   // ship physics moves both sides between ticks
        PlayerData d = PlayerData.of(p);
        long tick = p.server.getTickCount();
        boolean cancel = false;

        Vec3 eye = p.getEyePosition();
        // target hitbox, grown by how far it can move during the player's ping
        Vec3 tv = target.getDeltaMovement();
        double pingTicks = Math.min(p.connection.latency(), 400) / 50.0 + 1;
        double grow = 0.1 + Math.min(1.5, Math.sqrt(tv.x * tv.x + tv.z * tv.z) * pingTicks);
        AABB box = target.getBoundingBox().inflate(grow, 0.1, grow);
        Vec3 closest = new Vec3(clamp(eye.x, box.minX, box.maxX), clamp(eye.y, box.minY, box.maxY), clamp(eye.z, box.minZ, box.maxZ));
        double dist = eye.distanceTo(closest);

        // ---- reach
        if (ACConfig.CHECK_REACH.get() && !p.isCreative()) {
            double limit = p.entityInteractionRange() + ACConfig.REACH_LENIENCY.get();
            if (dist > limit) {
                Violations.flag(p, "Reach", dist > limit + 1 ? 2.0 : 1.0, String.format("hit from %.2f blocks (limit %.2f)", dist, limit));
                cancel = true;
            }
        }

        if (ACConfig.CHECK_KILLAURA.get()) {
            // ---- through walls: every line to the target is blocked
            if (dist > 0.8 && blocked(p, eye, closest) && blocked(p, eye, target.getBoundingBox().getCenter())
                    && blocked(p, eye, target.getEyePosition())) {
                Violations.flag(p, "Killaura", 1.5, "hit " + name(target) + " through a wall");
                cancel = true;
            }
            // ---- angle: hitting something behind you
            Vec3 look = p.getViewVector(1.0F);
            Vec3 to = target.getBoundingBox().getCenter().subtract(eye).normalize();
            double angle = Math.toDegrees(Math.acos(clamp(look.dot(to), -1, 1)));
            if (dist > 1.2 && angle > 75) {
                // the client sends its newest rotation just after the hit, so allow fast flicks
                Violations.flag(p, "Killaura", angle > 110 ? 1.5 : 0.75,
                        String.format("hit %s at %.0f degrees off where they look", name(target), angle));
                if (angle > 110) cancel = true;
            }
            // ---- several different targets within half a second
            d.recentTargets.addLast(new long[]{tick, target.getId()});
            while (!d.recentTargets.isEmpty() && tick - d.recentTargets.peekFirst()[0] > 10) d.recentTargets.removeFirst();
            Set<Long> ids = new HashSet<>();
            for (long[] t : d.recentTargets) ids.add(t[1]);
            if (ids.size() >= 3) {
                Violations.flag(p, "Killaura", 1.5, ids.size() + " different targets in half a second");
                d.recentTargets.clear();
            }
            // ---- click speed (cooldown makes spam useless, so 20+ hits/s is a macro)
            d.attackTicks.addLast(tick);
            while (!d.attackTicks.isEmpty() && tick - d.attackTicks.peekFirst() >= 20) d.attackTicks.removeFirst();
            if (d.attackTicks.size() > 20) {
                Violations.flag(p, "AutoClicker", 1.0, d.attackTicks.size() + " hits per second");
                d.attackTicks.clear();
            }
            // ---- every real client swings its arm when it hits; checked a few ticks later
            if (d.pendingAttackTick < 0) d.pendingAttackTick = tick;
        }

        return cancel && ACConfig.CANCEL_BAD_HITS.get();
    }

    public static void onSwing(ServerPlayer p) {
        PlayerData d = PlayerData.of(p);
        long tick = p.server.getTickCount();
        d.lastSwingTick = tick;
        // swings while digging are mining (cobblestone generators!), not an AFK input
        if (d.digPos == null || tick - d.digStartTick > 200) AfkCheck.record(d, "swing");
    }

    /** Server tick. */
    public static void tick(ServerPlayer p, PlayerData d) {
        if (d.pendingAttackTick >= 0) {
            long tick = p.server.getTickCount();
            if (d.lastSwingTick >= d.pendingAttackTick - 1) d.pendingAttackTick = -1;
            else if (tick - d.pendingAttackTick > 4) {
                d.pendingAttackTick = -1;
                if (Violations.shouldCheck(p)) Violations.flag(p, "Killaura", 1.0, "hit without swinging");
            }
        }
    }

    private static boolean blocked(ServerPlayer p, Vec3 from, Vec3 to) {
        var hit = p.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (hit.getType() != HitResult.Type.BLOCK) return false;
        // ignore blocks the target is standing inside of (slabs, carpets, snow layers)
        return hit.getLocation().distanceToSqr(to) > 0.09;
    }

    private static String name(Entity e) { return e.getName().getString(); }

    private static double clamp(double v, double lo, double hi) { return v < lo ? lo : Math.min(v, hi); }
}
