package com.deriys.divinerelics.entities.entity;

import net.minecraft.world.damagesource.IndirectEntityDamageSource;
import net.minecraft.world.entity.Entity;

import javax.annotation.Nullable;

/** Damage by an attack that Thor announces with a red ring: no shield blocks or parries it, one has to get out of its way. Armor still helps. */
public final class RedAttackDamage extends IndirectEntityDamageSource {
    public RedAttackDamage(Entity attack, @Nullable Entity attacker) {
        super("mob", attack, attacker == null ? attack : attacker);
    }
}
