package com.deriys.divinerelics.entities.ai;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** How fast a mob walks: slowly for itself, fast after its victim, and for a moment not at all. */
public final class Pace {
    private static final AttributeModifier STAND_STILL = new AttributeModifier("AttackCry", -1.0, AttributeModifier.Operation.MULTIPLY_TOTAL);

    private Pace() {
    }

    /** It hurries as long as it is after somebody, and takes its time otherwise. */
    public static void setChasing(LivingEntity mob, AttributeModifier fast, AttributeModifier slow, boolean chasing) {
        change(mob, chasing ? fast : slow, true);
        change(mob, chasing ? slow : fast, false);
    }

    /**
     * Draugr and Hel Walkers plant their feet for a moment when they shout, then they run after their victim again while they swing. Without
     * that moment, nobody could get away from a blow any more.
     */
    public static void standStill(LivingEntity mob, boolean shouting) {
        change(mob, STAND_STILL, shouting);
    }

    private static void change(LivingEntity mob, AttributeModifier modifier, boolean on) {
        AttributeInstance speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null && speed.hasModifier(modifier) != on) {
            if (on) {
                speed.addTransientModifier(modifier);
            } else {
                speed.removeModifier(modifier);
            }
        }
    }
}
