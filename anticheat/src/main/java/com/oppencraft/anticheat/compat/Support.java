package com.oppencraft.anticheat.compat;

import net.minecraft.world.phys.Vec3;

/**
 * A player touching a moving Create contraption or Sable ship.
 * @param under standing on it
 * @param side pressed against its side or ceiling
 * @param move how far that part of it moved this tick (blocks)
 */
public record Support(boolean under, boolean side, Vec3 move, String name) {}
