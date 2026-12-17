package com.oppencraft.airdrops.entity;

import com.oppencraft.airdrops.AirdropConfig;
import com.oppencraft.airdrops.AirdropManager;
import com.oppencraft.airdrops.ModRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The supply crate. States: FALLING (under its parachute) -> LOCKED (on the ground, red smoke) ->
 * UNLOCKING (a player started the timer) -> OPEN (lootable). It can't be broken or pushed.
 */
public class SupplyCrateEntity extends Entity {
    public static final int FALLING = 0, LOCKED = 1, UNLOCKING = 2, OPEN = 3;
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(SupplyCrateEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SECONDS_LEFT = SynchedEntityData.defineId(SupplyCrateEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LANDED_AGE = SynchedEntityData.defineId(SupplyCrateEntity.class, EntityDataSerializers.INT);

    public static final int SLOTS = 27;
    private final SimpleContainer items = new SimpleContainer(SLOTS) {
        @Override
        public boolean stillValid(Player p) {
            return isAlive() && getState() == OPEN && p.distanceToSqr(SupplyCrateEntity.this) < 64;
        }
    };

    private double groundY = Double.NaN;
    private double fallSpeed = 0.1;
    private long landedAt, unlockEndsAt, openedAt;
    private UUID activator;
    private String activatorName = "";
    private boolean lootRolled;
    private boolean fromFlare;
    private final List<UUID> soldiers = new ArrayList<>();
    private int wavesSpawned;
    private String faction = "";
    private ServerBossEvent bossBar;

    public SupplyCrateEntity(EntityType<? extends SupplyCrateEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static SupplyCrateEntity drop(ServerLevel level, double x, double y, double z, double groundY, int fallTicks, boolean fromFlare) {
        SupplyCrateEntity c = new SupplyCrateEntity(ModRegistry.SUPPLY_CRATE.get(), level);
        c.setPos(x, y, z);
        c.groundY = groundY;
        c.fallSpeed = Math.max(0.02, (y - groundY) / Math.max(1, fallTicks));
        c.fromFlare = fromFlare;
        c.setYRot(level.random.nextFloat() * 360F);
        level.addFreshEntity(c);
        return c;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        b.define(STATE, FALLING);
        b.define(SECONDS_LEFT, 0);
        b.define(LANDED_AGE, -1);
    }

    public int getState() { return entityData.get(STATE); }
    public int getSecondsLeft() { return entityData.get(SECONDS_LEFT); }
    /** ticks since landing as seen by the client; -1 while falling */
    public int getLandedAge() { return entityData.get(LANDED_AGE); }
    private void setState(int s) { entityData.set(STATE, s); }

    // ------------------------------------------------------------------ ticking
    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            clientTick();
            return;
        }
        ServerLevel sl = (ServerLevel) level();
        long now = sl.getGameTime();
        int state = getState();
        if (state == FALLING) {
            if (Double.isNaN(groundY)) {
                groundY = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(getX()), Mth.floor(getZ()));
            }
            double ny = getY() - fallSpeed;
            // gentle swing under the canopy
            setYRot(getYRot() + 0.15F);
            if (ny <= groundY) {
                setPos(getX(), groundY, getZ());
                land(sl);
            } else {
                setPos(getX(), ny, getZ());
            }
            return;
        }
        entityData.set(LANDED_AGE, (int) Math.min(100000, now - landedAt));
        if (state == LOCKED && now - landedAt > AirdropConfig.DESPAWN_LOCKED_MINUTES.get() * 1200L) {
            remove(RemovalReason.DISCARDED);
            return;
        }
        if (state == UNLOCKING) {
            long left = unlockEndsAt - now;
            entityData.set(SECONDS_LEFT, (int) Math.max(0, (left + 19) / 20));
            if (left % 20 == 0 && left > 0) {
                float pitch = left < 200 ? 1.6F : 1.2F;
                if (left <= 200 || left % 100 == 0) sl.playSound(null, blockPosition(), ModRegistry.CRATE_BEEP.get(), SoundSource.BLOCKS, 0.9F, pitch);
            }
            updateBossBar(sl, left);
            // keep the fight area (about 80 blocks) loaded while the timer runs
            if (tickCount % 20 == 0) sl.getChunkSource().addRegionTicket(AirdropManager.TICKET, chunkPosition(), 7, chunkPosition());
            AirdropManager.get(sl).tickWaves(sl, this, now);
            if (left <= 0) open(sl);
        }
        if (state == OPEN && tickCount % 20 == 0 && !soldiers().isEmpty()) AirdropManager.get(sl).steerSoldiers(sl, this);
        if (state == OPEN) {
            boolean empty = items.isEmpty();
            long life = AirdropConfig.DESPAWN_OPENED_MINUTES.get() * 1200L;
            if (now - openedAt > life || (empty && now - openedAt > 600)) {
                remove(RemovalReason.DISCARDED);
            }
        }
    }

    private void clientTick() {
        int s = getState();
        if ((s == LOCKED || s == UNLOCKING) && random.nextFloat() < 0.9F) {
            for (int i = 0; i < 3; i++) {
                double a = random.nextDouble() * Math.PI * 2, r = random.nextDouble() * 0.5;
                level().addAlwaysVisibleParticle(ModRegistry.RED_SMOKE.get(), true,
                        getX() + Math.cos(a) * r, getY() + 1.5, getZ() + Math.sin(a) * r,
                        (random.nextDouble() - 0.5) * 0.03, 0.16 + random.nextDouble() * 0.08, (random.nextDouble() - 0.5) * 0.03);
            }
        }
    }

    private void land(ServerLevel sl) {
        setState(LOCKED);
        landedAt = sl.getGameTime();
        sl.playSound(null, blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.6F, 0.55F);
        sl.playSound(null, blockPosition(), SoundEvents.WOOL_BREAK, SoundSource.BLOCKS, 1.0F, 0.6F);
        rollLoot(sl);
        AirdropManager.get(sl).onCrateLanded(sl, this);
    }

    private void rollLoot(ServerLevel sl) {
        if (lootRolled) return;
        lootRolled = true;
        ResourceLocation id = ResourceLocation.tryParse(AirdropConfig.LOOT_TABLE.get());
        LootTable table = id == null ? LootTable.EMPTY : sl.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id));
        LootParams params = new LootParams.Builder(sl).withParameter(LootContextParams.ORIGIN, position()).create(LootContextParamSets.CHEST);
        if (table != LootTable.EMPTY) table.fill(items, params, sl.random.nextLong());
        if (items.isEmpty()) {
            LootTable fallback = sl.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE,
                    ResourceLocation.fromNamespaceAndPath("oppencraft_airdrops", "crate")));
            fallback.fill(items, params, sl.random.nextLong());
        }
    }

    private void open(ServerLevel sl) {
        setState(OPEN);
        openedAt = sl.getGameTime();
        entityData.set(SECONDS_LEFT, 0);
        sl.playSound(null, blockPosition(), SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.0F, 0.7F);
        sl.playSound(null, blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.8F, 0.8F);
        if (bossBar != null) { bossBar.removeAllPlayers(); bossBar = null; }
        AirdropManager.get(sl).onCrateOpened(sl, this);
    }

    private void updateBossBar(ServerLevel sl, long left) {
        if (bossBar == null) {
            bossBar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
        }
        int total = AirdropConfig.UNLOCK_SECONDS.get() * 20;
        bossBar.setProgress(Mth.clamp(1F - (float) left / total, 0F, 1F));
        int secs = (int) Math.max(0, (left + 19) / 20);
        bossBar.setName(Component.translatable("oppencraft_airdrops.bossbar", String.format("%d:%02d", secs / 60, secs % 60)));
        if (left % 20 == 0) {
            for (ServerPlayer p : sl.players()) {
                boolean near = p.distanceToSqr(this) < 128 * 128;
                if (near) bossBar.addPlayer(p); else bossBar.removePlayer(p);
            }
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (bossBar != null) { bossBar.removeAllPlayers(); bossBar = null; }
        if (!level().isClientSide && reason.shouldDestroy()) {
            AirdropManager.get((ServerLevel) level()).onCrateGone((ServerLevel) level(), this);
        }
        super.remove(reason);
    }

    // ------------------------------------------------------------------ interaction
    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level().isClientSide) return InteractionResult.SUCCESS;
        ServerLevel sl = (ServerLevel) level();
        switch (getState()) {
            case LOCKED -> startTimer(sl, (ServerPlayer) player);
            case UNLOCKING -> {
                int s = getSecondsLeft();
                player.displayClientMessage(Component.translatable("oppencraft_airdrops.still_locked", String.format("%d:%02d", s / 60, s % 60)), true);
            }
            case OPEN -> player.openMenu(new SimpleMenuProvider((id, inv, p) -> ChestMenu.threeRows(id, inv, items),
                    Component.translatable("entity.oppencraft_airdrops.supply_crate")));
            default -> { return InteractionResult.PASS; }
        }
        return InteractionResult.CONSUME;
    }

    private void startTimer(ServerLevel sl, ServerPlayer player) {
        setState(UNLOCKING);
        activator = player == null ? null : player.getUUID();
        activatorName = player == null ? "An admin" : player.getGameProfile().getName();
        unlockEndsAt = sl.getGameTime() + AirdropConfig.UNLOCK_SECONDS.get() * 20L;
        entityData.set(SECONDS_LEFT, AirdropConfig.UNLOCK_SECONDS.get());
        sl.playSound(null, blockPosition(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 1F, 1.8F);
        AirdropManager.get(sl).onUnlockStarted(sl, this, player);
    }

    /** admin command: start the timer as if a player had (works from the console too) */
    public boolean adminStartTimer(ServerPlayer p) {
        if (getState() != LOCKED || level().isClientSide) return false;
        startTimer((ServerLevel) level(), p);
        return true;
    }

    /** admin command: open it right now */
    public boolean adminOpen() {
        if (level().isClientSide || getState() == FALLING || getState() == OPEN) return false;
        if (getState() == LOCKED) rollLoot((ServerLevel) level());
        open((ServerLevel) level());
        return true;
    }

    public String stateName() { return new String[]{"falling", "locked", "unlocking", "open"}[getState()]; }

    @Override public boolean isPickable() { return isAlive(); }
    @Override public boolean canBeCollidedWith() { return getState() != FALLING; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean hurt(DamageSource src, float amount) { return false; }
    @Override public boolean isInvulnerable() { return true; }
    @Override public boolean ignoreExplosion(net.minecraft.world.level.Explosion e) { return true; }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return d < 256 * 256; }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getState() == FALLING || getLandedAge() < 80 ? getBoundingBox().inflate(6, 14, 6) : getBoundingBox().inflate(0.5);
    }

    public List<UUID> soldiers() { return soldiers; }
    private long waveRetryAt;
    public long waveRetryAt() { return waveRetryAt; }
    public void setWaveRetryAt(long t) { waveRetryAt = t; }
    public int wavesSpawned() { return wavesSpawned; }
    public void setWavesSpawned(int w) { wavesSpawned = w; }
    public long unlockEndsAt() { return unlockEndsAt; }
    public String faction() { return faction; }
    public void setFaction(String f) { faction = f; }
    public UUID activator() { return activator; }
    public String activatorName() { return activatorName; }
    public boolean fromFlare() { return fromFlare; }
    public Vec3 groundPos() { return new Vec3(getX(), Double.isNaN(groundY) ? getY() : groundY, getZ()); }

    // ------------------------------------------------------------------ save
    @Override
    protected void readAdditionalSaveData(CompoundTag t) {
        setState(t.getInt("State"));
        groundY = t.contains("GroundY") ? t.getDouble("GroundY") : Double.NaN;
        fallSpeed = t.getDouble("FallSpeed");
        landedAt = t.getLong("LandedAt");
        unlockEndsAt = t.getLong("UnlockEnds");
        openedAt = t.getLong("OpenedAt");
        lootRolled = t.getBoolean("LootRolled");
        fromFlare = t.getBoolean("FromFlare");
        wavesSpawned = t.getInt("Waves");
        faction = t.getString("Faction");
        activatorName = t.getString("ActivatorName");
        if (t.hasUUID("Activator")) activator = t.getUUID("Activator");
        soldiers.clear();
        for (var e : t.getList("Soldiers", 11)) soldiers.add(net.minecraft.nbt.NbtUtils.loadUUID(e));
        NonNullList<ItemStack> list = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(t, list, registryAccess());
        for (int i = 0; i < SLOTS; i++) items.setItem(i, list.get(i));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag t) {
        t.putInt("State", getState());
        if (!Double.isNaN(groundY)) t.putDouble("GroundY", groundY);
        t.putDouble("FallSpeed", fallSpeed);
        t.putLong("LandedAt", landedAt);
        t.putLong("UnlockEnds", unlockEndsAt);
        t.putLong("OpenedAt", openedAt);
        t.putBoolean("LootRolled", lootRolled);
        t.putBoolean("FromFlare", fromFlare);
        t.putInt("Waves", wavesSpawned);
        t.putString("Faction", faction);
        t.putString("ActivatorName", activatorName);
        if (activator != null) t.putUUID("Activator", activator);
        var l = new net.minecraft.nbt.ListTag();
        for (UUID u : soldiers) l.add(net.minecraft.nbt.NbtUtils.createUUID(u));
        t.put("Soldiers", l);
        NonNullList<ItemStack> list = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
        for (int i = 0; i < SLOTS; i++) list.set(i, items.getItem(i));
        ContainerHelper.saveAllItems(t, list, registryAccess());
    }
}
