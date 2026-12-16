package com.oppencraft.anticheat.check;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import com.oppencraft.anticheat.ACConfig;
import com.oppencraft.anticheat.Alerts;
import com.oppencraft.anticheat.PlayerData;
import com.oppencraft.anticheat.Violations;

/**
 * TaCZ guns. TaCZ already refuses shots that come too fast, with no ammo or with a faked timestamp,
 * but it does so silently. A normal client never asks for those shots (it knows the gun's fire rate),
 * so a stream of refused shots means a modified client. Recoil and spread are only on the
 * player's screen, so they are never looked at here.
 */
public final class GunCheck {
    private GunCheck() {}

    /** Result of every TaCZ shot request by a player (from the mixin). */
    public static void onShootResult(ServerPlayer p, String result) {
        if (!ACConfig.CHECK_GUNS.get() || !Violations.shouldCheck(p)) return;
        String check = switch (result) {
            case "COOL_DOWN" -> "GunFireRate";
            case "NO_AMMO", "NEED_BOLT", "IS_RELOADING" -> "GunNoReload";
            case "NETWORK_FAIL" -> "GunTiming";
            default -> null;
        };
        if (check == null) return;
        PlayerData d = PlayerData.of(p);
        long tick = p.server.getTickCount();
        d.rejectedShots.addLast(tick);
        while (!d.rejectedShots.isEmpty() && tick - d.rejectedShots.peekFirst() > 40) d.rejectedShots.removeFirst();
        // lag can make one or two shots arrive early; dozens in two seconds cannot
        if (d.rejectedShots.size() >= 12) {
            String why = switch (check) {
                case "GunFireRate" -> "tried to fire faster than the gun allows";
                case "GunNoReload" -> "tried to fire with an empty or reloading gun";
                default -> "sent shots with faked timing";
            };
            Violations.flag(p, check, 2.5, why + " (" + d.rejectedShots.size() + " refused shots in 2 s)");
            d.rejectedShots.clear();
        }
    }

    /** A TaCZ bullet hit something (from the TaCZ event). */
    public static void onGunHit(ServerPlayer p, Entity target, boolean headshot) {
        if (!ACConfig.CHECK_GUNS.get() || !Violations.shouldCheck(p)) return;
        PlayerData d = PlayerData.of(p);
        double dist = p.distanceTo(target);
        d.gunHits++;
        if (headshot) d.gunHeadshots++;
        if (dist > 35) {
            d.gunLongHits++;
            if (headshot) d.gunLongHeadshots++;
        }
        if (d.gunHits >= 60) {
            if (d.gunLongHits >= 20 && d.gunLongHeadshots >= d.gunLongHits * 0.8) {
                Violations.flag(p, "Aimbot", 2.0, "");
                Alerts.notice(p, "Possible aimbot", String.format(
                        "%d of %d long-range gun hits (over 35 blocks) were headshots", d.gunLongHeadshots, d.gunLongHits));
            }
            d.gunHits = 0; d.gunHeadshots = 0; d.gunLongHits = 0; d.gunLongHeadshots = 0;
        }
    }
}
