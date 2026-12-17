package com.oppencraft.airdrops.item;

import com.oppencraft.airdrops.AirdropConfig;
import com.oppencraft.airdrops.AirdropManager;
import com.oppencraft.airdrops.entity.SignalFlareEntity;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** One-use signal flare gun. Only fires when pointed (nearly) straight up; calls a supply drop. */
public class FlareGunItem extends Item {
    public FlareGunItem(Properties p) { super(p); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        // pitch: -90 = looking straight up
        if (-player.getXRot() < AirdropConfig.FLARE_MIN_PITCH.get()) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("oppencraft_airdrops.flare.point_up").withStyle(ChatFormatting.GOLD), true);
                level.playSound(null, player.blockPosition(), SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.6F, 1.4F);
            }
            return InteractionResultHolder.fail(stack);
        }
        if (level.isClientSide) return InteractionResultHolder.consume(stack);
        ServerLevel sl = (ServerLevel) level;
        ServerPlayer sp = (ServerPlayer) player;
        String problem = AirdropManager.get(sl).checkFlareSpot(sl, sp);
        if (problem != null) {
            player.displayClientMessage(Component.translatable(problem).withStyle(ChatFormatting.RED), true);
            level.playSound(null, player.blockPosition(), SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.6F, 1.4F);
            return InteractionResultHolder.fail(stack);
        }
        SignalFlareEntity flare = new SignalFlareEntity(level, player.getX(), player.getEyeY() + 0.4, player.getZ());
        level.addFreshEntity(flare);
        level.playSound(null, player.blockPosition(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 3.0F, 0.6F);
        level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.35F, 2.0F);
        AirdropManager.get(sl).scheduleFlareDrop(sl, sp, BlockPos.containing(player.position()));
        player.awardStat(net.minecraft.stats.Stats.ITEM_USED.get(this));
        player.getCooldowns().addCooldown(this, 20);
        if (!player.getAbilities().instabuild) stack.shrink(1);
        return InteractionResultHolder.success(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("oppencraft_airdrops.flare.tip1").withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("oppencraft_airdrops.flare.tip2").withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("oppencraft_airdrops.flare.tip3").withStyle(ChatFormatting.DARK_RED));
    }
}
