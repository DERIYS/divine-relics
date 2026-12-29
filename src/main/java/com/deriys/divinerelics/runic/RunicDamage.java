package com.deriys.divinerelics.runic;

import net.minecraft.world.damagesource.EntityDamageSource;
import net.minecraft.world.entity.player.Player;

/** What a blow of a runic attack hurts with. Whoever is struck can tell it from an ordinary blow of the same player by this, also when it lands long after the attack. */
public final class RunicDamage extends EntityDamageSource {
    RunicDamage(String kind, Player player) {
        super(kind, player);
    }
}
