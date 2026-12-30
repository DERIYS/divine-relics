package com.deriys.divinerelics.items;

import com.deriys.divinerelics.miniboss.MiniBoss;
import com.deriys.divinerelics.thor.RedAttackDamage;
import com.deriys.divinerelics.init.DRSounds;
import com.deriys.divinerelics.util.AreaDamage;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.eventbus.api.Event;

import javax.annotation.Nullable;

import static com.deriys.divinerelics.items.DraupnirSpear.RAND;

/** What the raised Guardian Shield does with an attack: it parries what comes just in time, and stops magic. */
public final class ShieldParry {
    private static final MobEffect[] NO_EFFECTS = {};

    /** Re-entrancy guard for the Guardian Shield parry (only touched on the server thread). */
    private static boolean isParrying = false;

    /** The splash potion that is breaking right now, because effects do not say where they come from. Only touched on the server thread. */
    @Nullable
    private static ThrownPotion breakingPotion;

    private ShieldParry() {
    }

    /** Whether what hurts somebody right now is not a blow, but strikes back at them because their own was parried. */
    public static boolean isStrikingBack() {
        return isParrying;
    }

    /** Returns whether the shield stops this attack here. Everything else is blocked by Minecraft itself, like with any shield. */
    public static boolean defend(Player player, DamageSource attack, float amount) {
        if (attack instanceof RedAttackDamage) {
            return false;
        }
        boolean parried = GuardianShield.isParrying(player, attack);
        boolean magicStopped = GuardianShield.stopsMagic(player, attack);
        if (parried && !isParrying && attack.getEntity() instanceof LivingEntity attacker) {
            parry(player, attacker, attack, amount);
        }
        if (magicStopped) {
            player.getLevel().broadcastEntityEvent(player, (byte) 29); // the sound of a hit shield
            if (parried) {
                ShieldReactions.queueParryRelease(player);
            }
        }
        return magicStopped;
    }

    private static void parry(Player player, LivingEntity attacker, DamageSource damageSource, float amount) {
        float damage = (amount < 3)? 2: amount * 0.8f;
        player.getLevel().playSound(null, player.getOnPos(), DRSounds.GUARDIAN_SHIELD_PARRY.get(), SoundSource.PLAYERS, 1.0f, RAND.nextFloat() * 0.1F + 0.95F);
        MiniBoss boss = attacker instanceof MiniBoss one ? one : null;
        if (!GuardianShield.parryReachesAttacker(player, attacker, damageSource) || boss != null && boss.isStrikingFromAfar() && player.distanceTo(boss) > GuardianShield.PARRY_REACH) {
            return;
        }
        // The parry damages the attacker, which fires this event again. If the attacker is parrying as
        // well, both players would parry each other forever (StackOverflowError on the server thread).
        isParrying = true;
        try {
            boolean holds = boss != null && boss.goesOnAfterParry(); // hurt, but neither pushed nor stunned: its next blow is on the way already, or a parry has brought it down not long ago
            Vec3 moved = attacker.getDeltaMovement();
            AreaDamage.hurtAndKnockback(attacker, player, player.position(), player.getMainHandItem(), holds ? NO_EFFECTS : Motosignir.STUN_EFFECTS, damage, holds ? 0.0D : Math.min(Math.log10(damage) / 2.5, 1.5f), 1, 100);
            if (holds) {
                attacker.setDeltaMovement(moved); // Minecraft itself pushes whoever is hurt
            } else if (boss != null) {
                boss.whenParried();
            }
        } finally {
            isParrying = false;
        }
    }

    /** A splash potion hits something and breaks. */
    public static void onPotionBreaks(ProjectileImpactEvent event) {
        if (event.getProjectile() instanceof ThrownPotion potion && !potion.level.isClientSide) {
            breakingPotion = potion;
        }
    }

    /** The world is left: the last potion would keep all of it in the memory. */
    public static void forget() {
        breakingPotion = null;
    }

    /** The Guardian Shield also stops the bad effects of a potion, such as poison, not only its damage. */
    public static void onEffectApplied(MobEffectEvent.Applicable event) {
        ThrownPotion potion = breakingPotion;
        if (potion == null) {
            return;
        }
        if (potion.isRemoved()) { // it has done its work
            breakingPotion = null;
        } else if (event.getEntity() instanceof Player player && event.getEffectInstance().getEffect().getCategory() == MobEffectCategory.HARMFUL
                && GuardianShield.stopsSplash(player, potion)) {
            event.setResult(Event.Result.DENY);
        }
    }
}
