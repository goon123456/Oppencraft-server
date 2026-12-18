package com.oppencraft.anticheat.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.brigadier.ParseResults;
import net.minecraft.commands.Commands;
import net.minecraft.commands.CommandSourceStack;

import com.oppencraft.anticheat.admin.Areas;

/** Commands (/setblock, /fill, command blocks) may change protected blocks: only staff can run them. */
@Mixin(Commands.class)
public abstract class CommandsMixin {
    @Inject(method = "performCommand", at = @At("HEAD"))
    private void oac$cmdStart(ParseResults<CommandSourceStack> parse, String command, CallbackInfo ci) {
        Areas.COMMAND_DEPTH.get()[0]++;
    }

    @Inject(method = "performCommand", at = @At("RETURN"))
    private void oac$cmdEnd(ParseResults<CommandSourceStack> parse, String command, CallbackInfo ci) {
        Areas.COMMAND_DEPTH.get()[0] = Math.max(0, Areas.COMMAND_DEPTH.get()[0] - 1);
    }
}
