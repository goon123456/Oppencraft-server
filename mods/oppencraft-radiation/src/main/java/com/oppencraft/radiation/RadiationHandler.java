package com.oppencraft.radiation;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

public final class RadiationHandler {
    private RadiationHandler() {}

    public static final ResourceKey<DamageType> RADIATION_DAMAGE =
            ResourceKey.create(Registries.DAMAGE_TYPE, ModRegistry.id("radiation"));

    private static final String DOSE_KEY = "oppencraft_rad_dose";
    private static final String STAGE_KEY = "oppencraft_rad_stage";
    private static final EquipmentSlot[] ARMOR =
            {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    public static double getDose(Player p) {
        return p.getPersistentData().getDouble(DOSE_KEY);
    }

    public static void setDose(Player p, double dose) {
        CompoundTag tag = p.getPersistentData();
        tag.putDouble(DOSE_KEY, Math.max(0.0, dose));
        if (dose <= 0) tag.putInt(STAGE_KEY, 0);
    }

    public static boolean underground(Level level, BlockPos pos) {
        if (!RadConfig.SHELTER_UNDERGROUND.get() || level.canSeeSky(pos)) return false;
        int surface = level.getHeight(Heightmap.Types.WORLD_SURFACE, pos.getX(), pos.getZ());
        return pos.getY() < surface - 10;
    }

    private static java.lang.reflect.Field stormField;
    private static boolean stormLookedUp;

    public static float stormIntensity() {
        if (!stormLookedUp) {
            stormLookedUp = true;
            try {
                stormField = Class.forName("com.oppencraft.atmosphere.FalloutStorm").getField("serverIntensity");
            } catch (Throwable t) {
                stormField = null;
            }
        }
        if (stormField == null) return 0.0F;
        try {
            return stormField.getFloat(null);
        } catch (Throwable t) {
            return 0.0F;
        }
    }

    public static double storm(Level level, BlockPos pos) {
        if (level.dimension() != Level.OVERWORLD) return 0.0;
        float i = stormIntensity();
        if (i <= 0.0F || underground(level, pos)) return 0.0;
        double dx = pos.getX() + 0.5 - RadConfig.STORM_GZ_X.get(), dz = pos.getZ() + 0.5 - RadConfig.STORM_GZ_Z.get();
        double near = Math.max(0.0, 1.0 - Math.sqrt(dx * dx + dz * dz) / RadConfig.STORM_GZ_RADIUS.get());
        double times = 1.0 + (RadConfig.STORM_GZ_BOOST.get() - 1.0) * near * near;
        return RadConfig.STORM_RATE.get() * times * i;
    }

    public static double ambient(Level level, BlockPos pos) {
        if (level.dimension() != Level.OVERWORLD) return 0.0;
        if (underground(level, pos)) return 0.0;
        double rate = RadConfig.BACKGROUND.get();
        double x = pos.getX() + 0.5, z = pos.getZ() + 0.5;
        for (RadConfig.Zone zone : RadConfig.zones()) {
            double dx = x - zone.x(), dz = z - zone.z();
            double r = zone.radius();
            if (Math.abs(dx) > r || Math.abs(dz) > r) continue;
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d < r) rate += zone.strength() * (1.0 - d / r);
        }
        if (!RadConfig.biomes().isEmpty()) {
            var biome = level.getBiome(pos);
            for (RadConfig.BiomeRad b : RadConfig.biomes()) {
                if (biome.is(net.minecraft.resources.ResourceLocation.parse(b.biome()))) rate += b.rate();
            }
        }
        return rate;
    }

    public static int hazmatPieces(Player p) {
        int n = 0;
        for (EquipmentSlot s : ARMOR) if (p.getItemBySlot(s).is(ModRegistry.HAZMAT_TAG)) n++;
        return n;
    }

    public static boolean holdingGeiger(Player p) {
        return p.getMainHandItem().is(ModRegistry.GEIGER_COUNTER.get())
                || p.getOffhandItem().is(ModRegistry.GEIGER_COUNTER.get());
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!player.isAlive()) return;
        ServerLevel level = player.serverLevel();
        boolean geiger = holdingGeiger(player);
        boolean secondTick = player.tickCount % 20 == 0;
        if (!geiger && !secondTick) return;

        BlockPos pos = player.blockPosition();
        double ambient = ambient(level, pos);
        double storm = storm(level, pos);

        if (geiger) geigerTick(player, level, ambient + storm);
        if (secondTick) doseTick(player, level, ambient, storm);
    }

    private static void geigerTick(ServerPlayer player, ServerLevel level, double ambient) {
        double chance = Math.min(0.9, 0.015 + ambient * 0.12);
        if (level.random.nextDouble() < chance) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), ModRegistry.GEIGER_CLICK.get(),
                    SoundSource.PLAYERS, 0.7F, 0.9F + level.random.nextFloat() * 0.2F);
        }
        if (player.tickCount % 10 == 0) {
            player.displayClientMessage(reading(player, ambient), true);
        }
        if (player.tickCount % 4 == 0) {
            float needle = needleFor(ambient);
            for (net.minecraft.world.InteractionHand hand : net.minecraft.world.InteractionHand.values()) {
                ItemStack st = player.getItemInHand(hand);
                if (st.is(ModRegistry.GEIGER_COUNTER.get())) GeigerCounterItem.setNeedle(st, needle);
            }
        }
    }

    public static float needleFor(double ambient) {
        if (ambient <= 0.0001) return 0.0F;
        return (float) Math.min(1.0, 0.04 + Math.pow(ambient / 10.0, 0.55));
    }

    public static Component reading(Player player, double ambient) {
        double dose = getDose(player);
        double lethal = RadConfig.LETHAL_DOSE.get();
        int pieces = hazmatPieces(player);
        ChatFormatting rateColor = ambient <= 0.05 ? ChatFormatting.GREEN
                : ambient < 2 ? ChatFormatting.YELLOW : ambient < 6 ? ChatFormatting.GOLD : ChatFormatting.RED;
        double frac = dose / lethal;
        ChatFormatting doseColor = frac < 0.2 ? ChatFormatting.GREEN
                : frac < 0.4 ? ChatFormatting.YELLOW : frac < 0.6 ? ChatFormatting.GOLD : ChatFormatting.RED;
        return Component.literal("☢ ").withStyle(ChatFormatting.YELLOW)
                .append(Component.literal(String.format("%.1f RAD/s", ambient)).withStyle(rateColor))
                .append(Component.literal("  |  Dose ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(String.format("%.0f / %.0f", dose, lethal)).withStyle(doseColor))
                .append(Component.literal("  |  Suit " + (pieces * 25) + "%").withStyle(
                        pieces == 4 ? ChatFormatting.AQUA : ChatFormatting.GRAY));
    }

    private static void doseTick(ServerPlayer player, ServerLevel level, double ambient, double storm) {
        if (player.isCreative() || player.isSpectator()) return;
        int pieces = hazmatPieces(player);
        double absorbed = ambient * (1.0 - 0.25 * pieces) + (pieces == 4 ? 0.0 : storm);
        ambient += storm;
        double dose = getDose(player);

        if (absorbed > 0.0001) {
            dose += absorbed;
        } else {
            dose = Math.max(0.0, dose - RadConfig.RECOVERY_PER_SECOND.get());
        }

        int wear = RadConfig.SUIT_WEAR_SECONDS.get();
        if (ambient > 0.0001 && pieces > 0 && wear > 0 && player.tickCount % (20 * wear) == 0) {
            for (EquipmentSlot s : ARMOR) {
                ItemStack st = player.getItemBySlot(s);
                if (st.is(ModRegistry.HAZMAT_TAG) && st.isDamageableItem()) st.hurtAndBreak(1, player, s);
            }
        }

        setDose(player, dose);
        applySickness(player, level, dose);
    }

    private static void applySickness(ServerPlayer player, ServerLevel level, double dose) {
        double lethal = RadConfig.LETHAL_DOSE.get();
        double f = dose / lethal;
        int stage = f >= 1.0 ? 5 : f >= 0.8 ? 4 : f >= 0.6 ? 3 : f >= 0.4 ? 2 : f >= 0.2 ? 1 : 0;

        CompoundTag tag = player.getPersistentData();
        int oldStage = tag.getInt(STAGE_KEY);
        if (stage != oldStage) {
            tag.putInt(STAGE_KEY, stage);
            if (stage > oldStage && stage < 5) {
                String[] msgs = {"",
                        "You feel a little queasy... (radiation sickness)",
                        "Your skin is burning and you feel weak. (radiation sickness)",
                        "You are vomiting and dizzy. Get out of the radiation! (radiation sickness)",
                        "Your body is shutting down. Take RadAway NOW! (radiation sickness)"};
                player.sendSystemMessage(Component.literal(msgs[stage])
                        .withStyle(stage >= 3 ? ChatFormatting.RED : ChatFormatting.GOLD));
            }
        }

        switch (stage) {
            case 5 -> {
                DamageSource src = new DamageSource(level.registryAccess()
                        .registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(RADIATION_DAMAGE));
                player.hurt(src, Float.MAX_VALUE);
            }
            case 4 -> {
                effect(player, MobEffects.HUNGER, 1);
                effect(player, MobEffects.WEAKNESS, 1);
                effect(player, MobEffects.DIG_SLOWDOWN, 1);
                effect(player, MobEffects.WITHER, 0);
                if (level.random.nextInt(15) == 0) player.addEffect(
                        new MobEffectInstance(MobEffects.CONFUSION, 200, 0, false, false, true));
            }
            case 3 -> {
                effect(player, MobEffects.HUNGER, 1);
                effect(player, MobEffects.WEAKNESS, 0);
                effect(player, MobEffects.DIG_SLOWDOWN, 0);
                if (level.random.nextInt(30) == 0) player.addEffect(
                        new MobEffectInstance(MobEffects.CONFUSION, 160, 0, false, false, true));
            }
            case 2 -> {
                effect(player, MobEffects.HUNGER, 0);
                effect(player, MobEffects.WEAKNESS, 0);
            }
            case 1 -> effect(player, MobEffects.HUNGER, 0);
            default -> { }
        }
    }

    private static void effect(ServerPlayer p, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> e, int amp) {
        p.addEffect(new MobEffectInstance(e, 60, amp, false, false, true));
    }

    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof Player p && !p.level().isClientSide) setDose(p, 0.0);
    }
}
