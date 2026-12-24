package com.github.alexthe666.iceandfire.util;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;

import java.util.Collections;
import java.util.List;

public class IAFMath {

    public static final List<Player> emptyPlayerEntityList = Collections.emptyList();
    public static final List<ItemEntity> emptyItemEntityList = Collections.emptyList();
    public static final List<AbstractHorse> emptyAbstractHorseEntityList = Collections.emptyList();
    public static final List<Entity> emptyEntityList = Collections.emptyList();
    public static final List<LivingEntity> emptyLivingEntityList = Collections.emptyList();
    private static final double coeff_1 = Math.PI / 4;
    private static final double coeff_2 = coeff_1 * 3;

    /** Clamping as Mth did it up to 26.3: a bound when min is above max (one block of water), where Math.clamp throws */
    public static int clamp(int value, int min, int max) {
        return Math.min(Math.max(value, min), max);
    }

    public static float clamp(float value, float min, float max) {
        return value < min ? min : Math.min(value, max);
    }

    public static double clamp(double value, double min, double max) {
        return value < min ? min : Math.min(value, max);
    }

    public static double atan2_accurate(double y, double x) {
        final double r;
        if (y < 0) {
            y = -y;
            if (x > 0) {
                r = (x - y) / (x + y);
                return -(0.1963 * r * r * r - 0.9817 * r + coeff_1);
            } else {
                r = (x + y) / (y - x);
                return -(0.1963 * r * r * r - 0.9817 * r + coeff_2);
            }
        } else {
            if (y == 0) {
                y = 1.0E-25;
            }
            if (x > 0) {
                r = (x - y) / (x + y);
                return 0.1963 * r * r * r - 0.9817 * r + coeff_1;
            } else {
                r = (x + y) / (y - x);
                return 0.1963 * r * r * r - 0.9817 * r + coeff_2;
            }
        }
    }
}
