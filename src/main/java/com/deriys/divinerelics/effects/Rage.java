package com.deriys.divinerelics.effects;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** The rage of a berserker, see {@link com.deriys.divinerelics.progression.reward.BerserkersWrath}. */
public class Rage extends MobEffect {
    public Rage(MobEffectCategory category, int color) {
        super(category, color);
        this.addAttributeModifier(Attributes.KNOCKBACK_RESISTANCE, "6c0d2b1e-54a8-4a0e-8f0f-3e5d1f9b7c21", 1.0D, AttributeModifier.Operation.ADDITION);
    }
}
