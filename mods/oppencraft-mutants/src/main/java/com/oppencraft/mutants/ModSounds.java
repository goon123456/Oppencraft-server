package com.oppencraft.mutants;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The mutants' own voices (recordings in assets/oppencraft_mutants/sounds). */
public final class ModSounds {
    private ModSounds() {}

    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, MutantsMod.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> HOUND_GROWL = reg("hound_growl", 0);
    public static final DeferredHolder<SoundEvent, SoundEvent> HOUND_ATTACK = reg("hound_attack", 0);
    public static final DeferredHolder<SoundEvent, SoundEvent> HOUND_BARK = reg("hound_bark", 0);
    public static final DeferredHolder<SoundEvent, SoundEvent> HOUND_HOWL = reg("hound_howl", 64);
    public static final DeferredHolder<SoundEvent, SoundEvent> HOUND_HURT = reg("hound_hurt", 0);
    public static final DeferredHolder<SoundEvent, SoundEvent> HOUND_DEATH = reg("hound_death", 0);
    public static final DeferredHolder<SoundEvent, SoundEvent> TUSKER_GRUNT = reg("tusker_grunt", 0);
    public static final DeferredHolder<SoundEvent, SoundEvent> TUSKER_SQUEAL = reg("tusker_squeal", 0);
    public static final DeferredHolder<SoundEvent, SoundEvent> TUSKER_HURT = reg("tusker_hurt", 0);
    public static final DeferredHolder<SoundEvent, SoundEvent> TUSKER_DEATH = reg("tusker_death", 0);
    public static final DeferredHolder<SoundEvent, SoundEvent> ELK_BELLOW = reg("elk_bellow", 0);
    public static final DeferredHolder<SoundEvent, SoundEvent> ELK_HURT = reg("elk_hurt", 0);
    public static final DeferredHolder<SoundEvent, SoundEvent> ELK_DEATH = reg("elk_death", 0);
    public static final DeferredHolder<SoundEvent, SoundEvent> CROW_CAW = reg("crow_caw", 0);
    public static final DeferredHolder<SoundEvent, SoundEvent> CROW_SCREECH = reg("crow_screech", 0);
    public static final DeferredHolder<SoundEvent, SoundEvent> CROW_HURT = reg("crow_hurt", 0);
    public static final DeferredHolder<SoundEvent, SoundEvent> CROW_DEATH = reg("crow_death", 0);
    public static final DeferredHolder<SoundEvent, SoundEvent> BEAR_GROWL = reg("bear_growl", 0);
    public static final DeferredHolder<SoundEvent, SoundEvent> BEAR_ROAR = reg("bear_roar", 64);
    public static final DeferredHolder<SoundEvent, SoundEvent> BEAR_HURT = reg("bear_hurt", 0);
    public static final DeferredHolder<SoundEvent, SoundEvent> BEAR_DEATH = reg("bear_death", 0);
    public static final DeferredHolder<SoundEvent, SoundEvent> GROUND_SLAM = reg("ground_slam", 40);

    /** range 0 = normal hearing distance; otherwise heard that many blocks away */
    private static DeferredHolder<SoundEvent, SoundEvent> reg(String name, float range) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(MutantsMod.MODID, name);
        return SOUNDS.register(name, () -> range > 0 ? SoundEvent.createFixedRangeEvent(id, range) : SoundEvent.createVariableRangeEvent(id));
    }

    public static void register(IEventBus bus) { SOUNDS.register(bus); }
}
