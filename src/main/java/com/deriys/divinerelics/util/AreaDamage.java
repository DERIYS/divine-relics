package com.deriys.divinerelics.util;

import com.deriys.divinerelics.entities.ai.thor.ThorAttackState;
import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback;
import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.entities.entity.ThrownDraupnirSpear;
import com.deriys.divinerelics.entities.entity.ThrownMjolnir;
import com.deriys.divinerelics.init.DREffects;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;

import static com.deriys.divinerelics.capabilities.teammates.TeammatesProvider.hasTeammate;

/** Blows that reach everybody around a place: of Thor, of lightning, of exploding spears, of the tuning fork and of a parry. The closer somebody is, the more they hurt. */
public final class AreaDamage {
    private AreaDamage() {
    }

    /** Every living creature whose body is at most {@code radius} blocks away from the given point, in all directions. */
    public static List<LivingEntity> getEntitiesInArea(Level level, double x, double y, double z, double radius) {
        AABB aabb = new AABB(x - radius, y - radius, z - radius,
                x + radius, y + radius, z + radius);
        // The game can only search in a box, whose corners are much further away than the radius: those are sorted out here.
        return level.getEntitiesOfClass(LivingEntity.class, aabb, entity -> !entity.isSpectator() && distanceToBodySqr(entity.getBoundingBox(), x, y, z) <= radius * radius);
    }

    private static double distanceToBodySqr(AABB body, double x, double y, double z) {
        double dx = Math.max(0.0D, Math.max(body.minX - x, x - body.maxX));
        double dy = Math.max(0.0D, Math.max(body.minY - y, y - body.maxY));
        double dz = Math.max(0.0D, Math.max(body.minZ - z, z - body.maxZ));
        return dx * dx + dy * dy + dz * dz;
    }

    public static void hurtAndKnockbackEntities(List<LivingEntity> entities, LivingEntity owner, Entity attacker, DamageSource damageSource, double baseDamage, double force) {
        hurtAndKnockbackEntities(entities, owner, attacker, damageSource, baseDamage, force, 0.0D, null);
    }

    /**
     * @param attacker   where the blow comes from
     * @param force      how hard it pushes, unless it is an attack of Thor: those have distances of their own
     * @param radius     how far an attack of Thor reaches, for how much of it is left at its edge
     * @param thorAttack which of his attacks this is, if it is one
     */
    public static void hurtAndKnockbackEntities(List<LivingEntity> entities, LivingEntity owner, Entity attacker,
                                             DamageSource damageSource, double baseDamage, double force, double radius,
                                             @Nullable ThorAttackState thorAttack) {
        for (LivingEntity victim : entities) {
            if (victim != owner && !hasTeammate(owner, victim)) {
                hurtOne(victim, owner, attacker, damageSource, baseDamage, force, radius, thorAttack);
            }
        }
    }

    private static void hurtOne(LivingEntity victim, LivingEntity owner, Entity attacker, DamageSource damageSource, double baseDamage, double force, double radius,
                                @Nullable ThorAttackState thorAttack) {
        Vec3 towardsBlow = towardsBlow(victim, attacker.position());
        double adjustedDamage = baseDamage + armorModifier(victim);
        adjustedDamage += EnchantmentHelper.getDamageBonus(owner.getMainHandItem(), victim.getMobType());
        boolean isThor = owner instanceof ThorEntity;

        if (isThor && thorAttack != null) {
            boolean falloff = thorAttack == ThorAttackState.CLAP_ATTACK || thorAttack == ThorAttackState.GROUND_ATTACK;
            float damage = (float) (adjustedDamage * (falloff ? ThorShieldKnockback.damageFactor(attacker, victim, radius) : 1.0D));
            ThorShieldKnockback.hurtWithKnockback(victim, attacker, thorAttack, radius,
                    () -> victim.hurt(damageSource, damage));
        } else {
            // Mjölnir's strike starts exactly where the hammer hits, often at the victims' feet. Measured to their eyes, nobody
            // would be close enough for the full damage.
            Vec3 middle = attacker instanceof ThrownMjolnir ? victim.getBoundingBox().getCenter() : victim.getEyePosition();
            float damage = (float) Math.min(adjustedDamage, adjustedDamage * distanceFactor(middle, attacker.position()));
            if (isThor || attacker instanceof ThrownMjolnir) {
                // Thor's strikes and a flying Mjölnir's throw shield-blocking targets back as well.
                ThorShieldKnockback.knockBackAndHurt(victim, attacker.position(), () -> {
                    if (isThor || !victim.hasEffect(DREffects.BIFROST_PROTECTION.get())) {
                        victim.knockback(force, towardsBlow.x, towardsBlow.z);
                    }
                }, () -> victim.hurt(damageSource, damage));
            } else {
                if (!victim.hasEffect(DREffects.BIFROST_PROTECTION.get())) {
                    victim.knockback(force, towardsBlow.x, towardsBlow.z);
                }
                victim.hurt(damageSource, damage);
            }
        }

        EnchantmentHelper.doPostHurtEffects(victim, owner);
        EnchantmentHelper.doPostDamageEffects(owner, victim);

        if (attacker instanceof ThrownDraupnirSpear) {
            victim.invulnerableTime = 1;
        }
    }

    /**
     * A blow of a player that also has effects. Unlike the others it pushes only after it has hurt, and measures from the feet.
     *
     * @param middle where the blow comes from: the closer somebody is, the more it hurts, and they are pushed away from there
     * @param weapon its enchantments count
     * @return whether the effects have got hold of them
     */
    public static boolean hurtAndKnockback(LivingEntity victim, Player player, Vec3 middle, ItemStack weapon, MobEffect[] mobEffects, double baseDamage, double force, int amplifier, int duration) {
        if (victim == player || victim instanceof Player other && other.isCreative() || hasTeammate(player, victim)) {
            return false;
        }
        Vec3 towardsBlow = towardsBlow(victim, middle);
        float adjustedDamage = (float) baseDamage + armorModifier(victim);
        adjustedDamage += EnchantmentHelper.getDamageBonus(weapon, victim.getMobType());

        victim.hurt(DamageSource.playerAttack(player), Math.min(adjustedDamage, adjustedDamage * distanceFactor(victim.position(), middle)));

        EnchantmentHelper.doPostHurtEffects(victim, player);
        EnchantmentHelper.doPostDamageEffects(player, victim);

        if (victim.hasEffect(DREffects.BIFROST_PROTECTION.get())) {
            return false;
        }
        victim.knockback(force, towardsBlow.x, towardsBlow.z);
        for (MobEffect mobEffect : mobEffects) {
            victim.addEffect(new MobEffectInstance(mobEffect, duration, amplifier));
        }
        return victim.isAlive() && Arrays.stream(mobEffects).allMatch(victim::hasEffect);
    }

    /** Minecraft's knockback wants to know where the blow comes from, not where it goes. */
    private static Vec3 towardsBlow(LivingEntity victim, Vec3 from) {
        double angle = Math.atan2(victim.getZ() - from.z, victim.getX() - from.x);
        return new Vec3(-Math.cos(angle), 0.0D, -Math.sin(angle));
    }

    /** These blows also do something to whoever is well armoured. */
    private static float armorModifier(LivingEntity victim) {
        return (float) (victim.getAttributeValue(Attributes.ARMOR)) / 12;
    }

    /** How much of the damage is left at this distance. Closer than 1.5 blocks this is more than 1, and all of it counts. */
    private static float distanceFactor(Vec3 victim, Vec3 from) {
        float distance = (float) victim.subtract(from).length();
        return 1f - (distance - 1.5f) / (distance + 6.5f);
    }
}
