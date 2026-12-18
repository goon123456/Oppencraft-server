package com.oppencraft.anticheat.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.network.protocol.game.ServerboundMoveVehiclePacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.network.protocol.game.ServerboundMoveVehiclePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

import com.oppencraft.anticheat.AntiCheat;
import com.oppencraft.anticheat.PlayerData;
import com.oppencraft.anticheat.check.AfkCheck;
import com.oppencraft.anticheat.check.AfkCheck;
import com.oppencraft.anticheat.check.BlockCheck;
import com.oppencraft.anticheat.check.VehicleCheck;
import com.oppencraft.anticheat.check.VehicleCheck;
import com.oppencraft.anticheat.check.CombatCheck;
import com.oppencraft.anticheat.check.MovementCheck;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerMixin {
    private static final String ENSURE = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V";

    @Shadow public ServerPlayer player;

    // Runs first on the network thread (the moment the packet arrived), then again on the server thread.
    @Inject(method = "handleMovePlayer", at = @At("HEAD"))
    private void oac$moveArrive(ServerboundMovePlayerPacket pkt, CallbackInfo ci) {
        if (!this.player.server.isSameThread()) {
            try { MovementCheck.onPacketArrive(this.player); } catch (Throwable t) { AntiCheat.oops(t); }
        }
    }

    @Inject(method = "handleMovePlayer", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER))
    private void oac$moveBefore(ServerboundMovePlayerPacket pkt, CallbackInfo ci) {
        PlayerData pd = PlayerData.of(this.player);
        pd.preMovePos = this.player.position();
        pd.graceBeforeMove = pd.graceTicks;
    }

    @Inject(method = "handleMovePlayer", at = @At("RETURN"))
    private void oac$moveAfter(ServerboundMovePlayerPacket pkt, CallbackInfo ci) {
        if (!this.player.server.isSameThread()) return;
        PlayerData d = PlayerData.of(this.player);
        var from = d.preMovePos;
        d.preMovePos = null;
        try { MovementCheck.onMove(this.player, pkt, from); } catch (Throwable t) { AntiCheat.oops(t); }
    }

    @Inject(method = "handleInteract", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER), cancellable = true)
    private void oac$interact(ServerboundInteractPacket pkt, CallbackInfo ci) {
        boolean[] attack = {false};
        pkt.dispatch(new ServerboundInteractPacket.Handler() {
            @Override public void onInteraction(InteractionHand hand) {}
            @Override public void onInteraction(InteractionHand hand, Vec3 at) {}
            @Override public void onAttack() { attack[0] = true; }
        });
        if (!attack[0]) return;
        try {
            if (CombatCheck.onAttack(this.player, pkt.getTarget(this.player.serverLevel()))) ci.cancel();
        } catch (Throwable t) { AntiCheat.oops(t); }
    }

    @Inject(method = "handleAnimate", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER))
    private void oac$swing(ServerboundSwingPacket pkt, CallbackInfo ci) {
        CombatCheck.onSwing(this.player);
    }

    @Inject(method = "handleContainerClick", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER))
    private void oac$click(ServerboundContainerClickPacket pkt, CallbackInfo ci) {
        try { BlockCheck.onContainerClick(this.player); } catch (Throwable t) { AntiCheat.oops(t); }
    }

    @Inject(method = "handlePlayerAction", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER))
    private void oac$action(ServerboundPlayerActionPacket pkt, CallbackInfo ci) {
        try { BlockCheck.onPlayerAction(this.player, pkt); } catch (Throwable t) { AntiCheat.oops(t); }
    }

    @Inject(method = "handleUseItemOn", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER))
    private void oac$useOn(ServerboundUseItemOnPacket pkt, CallbackInfo ci) {
        try { BlockCheck.onUseOn(this.player, pkt.getHitResult(), pkt.getHand()); } catch (Throwable t) { AntiCheat.oops(t); }
    }

    @Inject(method = "handleUseItem", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER))
    private void oac$use(ServerboundUseItemPacket pkt, CallbackInfo ci) {
        AfkCheck.record(PlayerData.of(this.player), "use");
    }

    // attack timing is measured when the packet arrives, before the server thread's tick rhythm blurs it
    @Inject(method = "handleInteract", at = @At("HEAD"))
    private void oac$interactArrive(ServerboundInteractPacket pkt, CallbackInfo ci) {
        if (this.player.server.isSameThread()) return;
        boolean[] attack = {false};
        pkt.dispatch(new ServerboundInteractPacket.Handler() {
            @Override public void onInteraction(InteractionHand hand) {}
            @Override public void onInteraction(InteractionHand hand, Vec3 at) {}
            @Override public void onAttack() { attack[0] = true; }
        });
        if (attack[0]) AfkCheck.onAttackArrive(PlayerData.of(this.player));
    }

    @Inject(method = "handleMoveVehicle", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER))
    private void oac$vehicleBefore(ServerboundMoveVehiclePacket pkt, CallbackInfo ci) {
        var v = this.player.getRootVehicle();
        PlayerData.of(this.player).vehicleLastY = v == this.player ? Double.NaN : v.getY();
    }

    @Inject(method = "handleMoveVehicle", at = @At("RETURN"))
    private void oac$vehicleAfter(ServerboundMoveVehiclePacket pkt, CallbackInfo ci) {
        if (!this.player.server.isSameThread()) return;
        PlayerData d = PlayerData.of(this.player);
        double fromY = d.vehicleLastY;
        d.vehicleLastY = Double.NaN;
        var v = this.player.getRootVehicle();
        if (Double.isNaN(fromY) || v == this.player) return;
        try { VehicleCheck.onVehicleMove(this.player, v, fromY); } catch (Throwable t) { AntiCheat.oops(t); }
    }

    // ---- operators may edit protected areas: mark their own actions
    private void oac$opStart() {
        com.oppencraft.anticheat.admin.Areas.ALLOW.set(this.player.server.getPlayerList().isOp(this.player.getGameProfile()));
    }

    private void oac$opEnd() { com.oppencraft.anticheat.admin.Areas.ALLOW.set(false); }

    @Inject(method = "handleUseItemOn", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER))
    private void oac$opUseOn(ServerboundUseItemOnPacket pkt, CallbackInfo ci) { oac$opStart(); }
    @Inject(method = "handleUseItemOn", at = @At("RETURN"))
    private void oac$opUseOnEnd(ServerboundUseItemOnPacket pkt, CallbackInfo ci) { oac$opEnd(); }

    @Inject(method = "handlePlayerAction", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER))
    private void oac$opAction(ServerboundPlayerActionPacket pkt, CallbackInfo ci) { oac$opStart(); }
    @Inject(method = "handlePlayerAction", at = @At("RETURN"))
    private void oac$opActionEnd(ServerboundPlayerActionPacket pkt, CallbackInfo ci) { oac$opEnd(); }

    @Inject(method = "handleUseItem", at = @At(value = "INVOKE", target = ENSURE, shift = At.Shift.AFTER))
    private void oac$opUse(ServerboundUseItemPacket pkt, CallbackInfo ci) { oac$opStart(); }
    @Inject(method = "handleUseItem", at = @At("RETURN"))
    private void oac$opUseEnd(ServerboundUseItemPacket pkt, CallbackInfo ci) { oac$opEnd(); }
}
