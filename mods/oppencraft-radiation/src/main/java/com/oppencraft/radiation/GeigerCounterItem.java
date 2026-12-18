package com.oppencraft.radiation;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

public class GeigerCounterItem extends Item {
    public GeigerCounterItem(Properties props) {
        super(props);
    }

    private static final String NEEDLE = "oppencraft_needle";

    public static void setNeedle(ItemStack stack, float value) {
        if (Math.abs(getNeedle(stack) - value) < 0.02F) return;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putFloat(NEEDLE, value));
    }

    public static float getNeedle(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? 0.0F : data.copyTag().getFloat(NEEDLE);
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !ItemStack.isSameItem(oldStack, newStack);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            double ambient = RadiationHandler.ambient(level, player.blockPosition());
            player.sendSystemMessage(RadiationHandler.reading(player, ambient));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.oppencraft_radiation.geiger_counter.tip").withStyle(ChatFormatting.GRAY));
    }
}
