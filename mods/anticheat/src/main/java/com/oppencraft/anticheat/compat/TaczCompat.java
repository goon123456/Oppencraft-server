package com.oppencraft.anticheat.compat;

import com.tacz.guns.api.event.common.EntityHurtByGunEvent;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.LogicalSide;
import net.neoforged.neoforge.common.NeoForge;

import com.oppencraft.anticheat.check.GunCheck;

public final class TaczCompat {
    private TaczCompat() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener((EntityHurtByGunEvent.Post e) -> {
            if (e.getLogicalSide() != LogicalSide.SERVER) return;
            if (e.getAttacker() instanceof ServerPlayer p && e.getHurtEntity() != null) {
                GunCheck.onGunHit(p, e.getHurtEntity(), e.isHeadShot());
            }
        });
    }
}
