package com.oppencraft.cold;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class ColdHandler {
    private ColdHandler() {}

    public static final float NORMAL = 37.0F;
    public static final float COLD = 35.0F, HYPOTHERMIA = 33.0F, FREEZING = 31.0F, MIN = 24.0F;

    private static final String BODY = "oppencraft_cold_body";
    private static final String WET = "oppencraft_cold_wet";
    private static final String GRACE = "oppencraft_cold_grace";
    private static final String STAGE = "oppencraft_cold_stage";
    private static final EquipmentSlot[] ARMOR =
            {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    public static float body(Player p) {
        CompoundTag t = p.getPersistentData();
        return t.contains(BODY) ? t.getFloat(BODY) : NORMAL;
    }

    public static void setBody(Player p, float v) {
        p.getPersistentData().putFloat(BODY, Mth.clamp(v, MIN, NORMAL));
    }

    public static float wet(Player p) {
        return p.getPersistentData().getFloat(WET);
    }

    public static void setWet(Player p, float v) {
        p.getPersistentData().putFloat(WET, Mth.clamp(v, 0.0F, 1.0F));
    }

    public static int grace(Player p) {
        return p.getPersistentData().getInt(GRACE);
    }

    public static void setGrace(Player p, int seconds) {
        p.getPersistentData().putInt(GRACE, Math.max(0, seconds));
    }

    public static void reset(Player p, boolean giveGrace) {
        setBody(p, NORMAL);
        setWet(p, 0.0F);
        p.getPersistentData().putInt(STAGE, 0);
        setGrace(p, giveGrace ? ColdConfig.GRACE_SECONDS.get() : 0);
    }

    public enum Shelter {
        OPEN("out in the open"), ROOF("under a roof (open sides)"), ROOM("in a closed room"),
        UNDERGROUND("deep underground"), UNDERGROUND_ROOM("in a closed room underground");
        public final String text;
        Shelter(String text) { this.text = text; }
        public boolean closed() { return this == ROOM || this == UNDERGROUND_ROOM; }
    }

    private record ShelterCache(BlockPos pos, long time, Shelter shelter) {}
    private static final Map<UUID, ShelterCache> shelterCache = new HashMap<>();

    private static boolean passable(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return s.getCollisionShape(level, pos).isEmpty();
    }

    private static boolean closedRoom(Level level, BlockPos start) {
        if (!passable(level, start)) start = start.below();
        if (!passable(level, start)) return true;
        final int maxCells = 700, maxDist = 18;
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        seen.add(start);
        queue.add(start);
        while (!queue.isEmpty()) {
            BlockPos p = queue.poll();
            if (level.canSeeSky(p)) return false;
            for (Direction d : Direction.values()) {
                BlockPos n = p.relative(d);
                if (seen.contains(n)) continue;
                if (Math.abs(n.getX() - start.getX()) > maxDist || Math.abs(n.getY() - start.getY()) > maxDist
                        || Math.abs(n.getZ() - start.getZ()) > maxDist) return false;
                if (!level.isLoaded(n) || n.getY() < level.getMinBuildHeight() || n.getY() >= level.getMaxBuildHeight()) return false;
                if (!passable(level, n)) continue;
                seen.add(n);
                if (seen.size() > maxCells) return false;
                queue.add(n);
            }
        }
        return true;
    }

    public static Shelter shelter(ServerPlayer player) {
        Level level = player.level();
        BlockPos eye = BlockPos.containing(player.getEyePosition());
        ShelterCache c = shelterCache.get(player.getUUID());
        long now = level.getGameTime();
        if (c != null && c.pos.equals(eye) && now - c.time < 60) return c.shelter;
        Shelter s;
        if (level.canSeeSky(eye)) {
            s = Shelter.OPEN;
        } else {
            int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, eye.getX(), eye.getZ());
            boolean deep = eye.getY() < surface - 6;
            boolean room = closedRoom(level, eye);
            s = deep ? (room ? Shelter.UNDERGROUND_ROOM : Shelter.UNDERGROUND) : (room ? Shelter.ROOM : Shelter.ROOF);
        }
        shelterCache.put(player.getUUID(), new ShelterCache(eye, now, s));
        return s;
    }

    public static double blockHeat(Level level, BlockPos center) {
        int r = ColdConfig.heatScanRange();
        double best = 0.0, rest = 0.0;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    m.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    BlockState s = level.getBlockState(m);
                    if (s.isAir()) continue;
                    ColdConfig.Heat h = ColdConfig.heat(s.getBlock());
                    if (h == null) continue;
                    if (s.hasProperty(BlockStateProperties.LIT) && !s.getValue(BlockStateProperties.LIT)) continue;
                    double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    if (d >= h.range()) continue;
                    double v = h.degrees() * Math.min(1.0, (h.range() - d) / Math.max(1.0, h.range() - 1.5));
                    if (v > best) {
                        rest += best;
                        best = v;
                    } else {
                        rest += v;
                    }
                }
            }
        }
        return Math.min(60.0, best + 0.3 * rest);
    }

    private static java.lang.reflect.Field falloutField, ashActiveField;
    private static java.lang.reflect.Method ashGet;
    private static boolean lookedUp;

    private static void lookUp() {
        if (lookedUp) return;
        lookedUp = true;
        try {
            falloutField = Class.forName("com.oppencraft.atmosphere.FalloutStorm").getField("serverIntensity");
        } catch (Throwable ignored) {
        }
        try {
            Class<?> ash = Class.forName("com.oppencraft.atmosphere.AshStorm");
            ashGet = ash.getMethod("get", MinecraftServer.class);
            ashActiveField = ash.getField("active");
        } catch (Throwable ignored) {
        }
    }

    public static float falloutStorm() {
        lookUp();
        try {
            return falloutField == null ? 0.0F : falloutField.getFloat(null);
        } catch (Throwable t) {
            return 0.0F;
        }
    }

    public static boolean ashStorm(MinecraftServer server) {
        lookUp();
        try {
            return ashGet != null && ashActiveField.getBoolean(ashGet.invoke(null, server));
        } catch (Throwable t) {
            return false;
        }
    }

    public record Reading(double air, Shelter shelter, double heat, double clothes, double extra, double wetChill,
                          boolean inWater, double feels, String extraText) {}

    public static Reading read(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos feet = player.blockPosition();
        Shelter shelter = shelter(player);

        double air;
        if (level.dimension() == Level.NETHER) {
            air = 30.0;
        } else if (shelter == Shelter.UNDERGROUND || shelter == Shelter.UNDERGROUND_ROOM) {
            air = ColdConfig.UNDERGROUND_TEMP.get();
        } else {
            float t = level.getTimeOfDay(1.0F);
            double day = Mth.clamp(Mth.cos(t * Mth.TWO_PI) * 2.0F + 0.5F, 0.0F, 1.0F);
            air = Mth.lerp(day, ColdConfig.NIGHT_TEMP.get(), ColdConfig.DAY_TEMP.get());
            int alt = ColdConfig.ALTITUDE_START.get();
            if (feet.getY() > alt) air -= (feet.getY() - alt) / ColdConfig.ALTITUDE_BLOCKS_PER_DEGREE.get();
            if (level.dimension() == Level.OVERWORLD && shelter == Shelter.OPEN) {
                air -= ColdConfig.FALLOUT_STORM_CHILL.get() * falloutStorm();
                if (ashStorm(level.getServer())) air -= ColdConfig.ASH_STORM_CHILL.get();
            }
            if (shelter == Shelter.ROOM) air += ColdConfig.ROOM_BONUS.get();
            else if (shelter == Shelter.ROOF) air += ColdConfig.COVER_BONUS.get();
        }

        double heat = blockHeat(level, feet.above());
        if (shelter.closed()) heat *= 1.5;

        double clothes = 0.0;
        for (EquipmentSlot s : ARMOR) clothes += ColdConfig.insulation(player.getItemBySlot(s));
        float wet = wet(player);
        if (clothes > 0) clothes *= 1.0 - 0.75 * wet;
        double wetChill = ColdConfig.WET_CHILL.get() * wet;

        double extra = 0.0;
        StringBuilder why = new StringBuilder();
        MobEffectInstance warm = player.getEffect(ModRegistry.WARM);
        if (warm != null) {
            extra += ColdConfig.WARMTH_EFFECT.get() * (warm.getAmplifier() + 1);
            why.append("Hot food/hand warmer ");
        }
        if (ColdConfig.isHeldWarmer(player.getMainHandItem()) || ColdConfig.isHeldWarmer(player.getOffhandItem())) {
            extra += ColdConfig.HELD_WARMTH.get();
            why.append(why.length() == 0 ? "Holding a flame " : "+ flame ");
        }
        if (player.isSprinting()) {
            extra += ColdConfig.SPRINT_WARMTH.get();
            why.append(why.length() == 0 ? "Sprinting " : "+ sprinting ");
        }

        boolean inWater = player.isInWater();
        double feels = inWater ? -40.0 : air + heat + clothes + extra - wetChill;
        return new Reading(air, shelter, heat, clothes, extra, wetChill, inWater, feels, why.toString().trim());
    }

    public static double change(Reading r, float body) {
        double comfort = ColdConfig.COMFORT_TEMP.get();
        if (r.inWater()) return -ColdConfig.WATER_CHILL.get();
        if (r.feels() < comfort) return -(comfort - r.feels()) * ColdConfig.COOLING_RATE.get();
        if (body >= NORMAL) return 0.0;
        return Math.min(ColdConfig.MAX_WARMING.get(), (r.feels() - comfort) * ColdConfig.WARMING_RATE.get() + 0.02);
    }

    private static boolean immune(Player p) {
        return p.isCreative() || p.isSpectator() || !ColdConfig.ENABLED.get();
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive()) return;
        if (immune(player)) {
            if (player.tickCount % 20 == 0) {
                setBody(player, NORMAL);
                send(player, NORMAL, 20.0F, 0.0F, 0.0F, false);
            }
            return;
        }

        float body = body(player);
        if (body < 36.0F) {
            float f = Mth.clamp((36.0F - body) / 5.0F, 0.0F, 1.0F);
            player.setTicksFrozen(Math.min(player.getTicksRequiredToFreeze() - 1, (int) (f * player.getTicksRequiredToFreeze())));
        }

        if (player.isInWater() && wet(player) < 0.99F) {
            if (wet(player) < 0.3F && player.level().dimension() != Level.NETHER) {
                player.displayClientMessage(Component.literal("You're soaked! Wet clothes barely keep you warm. Get out and dry off by a fire.")
                        .withStyle(ChatFormatting.AQUA), true);
            }
            setWet(player, 1.0F);
        }

        if (player.tickCount % 20 != 0) return;
        secondTick(player);
    }

    private static void secondTick(ServerPlayer player) {
        Reading r = read(player);
        float body = body(player);
        double change = change(r, body);
        int grace = grace(player);
        if (grace > 0) {
            if (change < 0) change *= 0.25;
            setGrace(player, grace - 1);
        }
        body = (float) Mth.clamp(body + change, MIN, NORMAL);
        setBody(player, body);

        float wet = wet(player);
        if (wet > 0 && !r.inWater()) {
            double rate = (1.0 / ColdConfig.WET_DRY_TIME.get()) * (1.0 + r.heat() / 8.0 + (r.shelter().closed() ? 1.0 : 0.0));
            setWet(player, (float) (wet - rate));
        }

        applyStage(player, body);
        send(player, body, (float) r.feels(), (float) change, wet(player), true);
    }

    private static void send(ServerPlayer player, float body, float feels, float change, float wet, boolean active) {
        if (player.connection.hasChannel(ColdPayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, new ColdPayload(body, feels, change, wet, active));
        }
    }

    public static int stageFor(float body) {
        return body < FREEZING ? 3 : body < HYPOTHERMIA ? 2 : body < COLD ? 1 : 0;
    }

    private static void applyStage(ServerPlayer player, float body) {
        int stage = stageFor(body);
        CompoundTag tag = player.getPersistentData();
        int old = tag.getInt(STAGE);
        if (stage != old) {
            tag.putInt(STAGE, stage);
            if (stage > old) {
                String[] msgs = {"",
                        "You're getting cold. Find a fire, a shelter or warmer clothes.",
                        "Hypothermia! Your hands are numb and you're slowing down. Get warm NOW.",
                        "You are freezing to death!"};
                player.sendSystemMessage(Component.literal("❄ " + msgs[stage])
                        .withStyle(stage >= 2 ? ChatFormatting.RED : ChatFormatting.AQUA));
            } else if (stage == 0 && old >= 1) {
                player.sendSystemMessage(Component.literal("You feel warm again.").withStyle(ChatFormatting.GOLD));
            }
        }
        switch (stage) {
            case 3 -> {
                effect(player, MobEffects.MOVEMENT_SLOWDOWN, 1);
                effect(player, MobEffects.DIG_SLOWDOWN, 1);
                effect(player, MobEffects.WEAKNESS, 1);
                player.causeFoodExhaustion(0.15F);
                if (player.tickCount % 40 < 20) {
                    float dmg = (float) (ColdConfig.DAMAGE.get() * (1.0 + (FREEZING - body)));
                    player.hurt(player.damageSources().freeze(), dmg);
                }
            }
            case 2 -> {
                effect(player, MobEffects.MOVEMENT_SLOWDOWN, 1);
                effect(player, MobEffects.DIG_SLOWDOWN, 0);
                effect(player, MobEffects.WEAKNESS, 0);
                player.causeFoodExhaustion(0.1F);
            }
            case 1 -> {
                effect(player, MobEffects.MOVEMENT_SLOWDOWN, 0);
                player.causeFoodExhaustion(0.05F);
            }
            default -> { }
        }
    }

    private static void effect(ServerPlayer p, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> e, int amp) {
        p.addEffect(new MobEffectInstance(e, 50, amp, false, false, true));
    }

    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        Player p = event.getEntity();
        if (!p.getPersistentData().contains(BODY)) {
            reset(p, true);
            p.sendSystemMessage(Component.literal("❄ It is deadly cold out here. Watch the thermometer next to your hotbar. "
                    + "Fires, shelter, warm clothes and hot food keep you alive; water and nights in the open kill. "
                    + "Type /cold to see what is warming or chilling you.").withStyle(ChatFormatting.AQUA));
        }
    }

    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        shelterCache.remove(event.getEntity().getUUID());
    }

    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!event.isEndConquered()) reset(event.getEntity(), true);
    }

    public static void onFinishEating(LivingEntityUseItemEvent.Finish event) {
        if (event.getEntity() instanceof ServerPlayer p && ColdConfig.isHotFood(event.getItem())) {
            p.addEffect(new MobEffectInstance(ModRegistry.WARM, ColdConfig.HOT_FOOD_SECONDS.get() * 20, 0, false, false, true));
        }
    }
}
