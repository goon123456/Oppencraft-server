package com.oppencraft.anticheat.mixin;

import java.util.function.Supplier;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.tacz.guns.api.entity.ShootResult;
import com.tacz.guns.entity.shooter.LivingEntityShoot;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import com.oppencraft.anticheat.AntiCheat;
import com.oppencraft.anticheat.check.GunCheck;

/** Sees every shot TaCZ refuses (too fast, no ammo, faked timing). */
@Mixin(value = LivingEntityShoot.class, remap = false)
public abstract class TaczShootMixin {
    @Shadow @Final private LivingEntity shooter;

    @Inject(method = "shoot(Ljava/util/function/Supplier;Ljava/util/function/Supplier;JFZ)Lcom/tacz/guns/api/entity/ShootResult;",
            at = @At("RETURN"))
    private void oac$shot(Supplier<Float> pitch, Supplier<Float> yaw, long timestamp, float charge, boolean b,
                          CallbackInfoReturnable<ShootResult> cir) {
        if (this.shooter instanceof ServerPlayer p && !p.level().isClientSide && cir.getReturnValue() != ShootResult.SUCCESS) {
            try { GunCheck.onShootResult(p, cir.getReturnValue().name()); } catch (Throwable t) { AntiCheat.oops(t); }
        }
    }
}
