package com.deriys.divinerelics.effects;

import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.entities.entity.ThrownDraupnirSpear;
import com.deriys.divinerelics.init.DREffects;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.items.WeaponOwner;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.entity.projectile.ThrownExperienceBottle;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

import java.lang.reflect.Field;
import javax.annotation.Nullable;

import static com.deriys.divinerelics.effects.BifrostProtection.findNormVec;
import static com.deriys.divinerelics.effects.BifrostProtection.getTPVector;

/** Whoever has {@link BifrostProtection} jumps out of the way of attacks. */
public final class BifrostDodge {
    @Nullable
    private static Field piercingIgnoreEntityIds;
    private static boolean piercingFieldLookedUp;

    private BifrostDodge() {
    }

    /** Whether the Heimdall Gauntlet's Bifrost Protection lets {@code target} dodge this attack. */
    public static boolean canDodge(LivingEntity target, @Nullable Entity attacker, @Nullable Entity directAttacker) {
        return target.hasEffect(DREffects.BIFROST_PROTECTION.get())
                && !(target instanceof Player player && player.getAbilities().instabuild)
                && attacker != null && isValidAttacker(attacker, directAttacker);
    }

    private static boolean isValidAttacker(Entity attacker, Entity directAttacker) {
        return !(directAttacker instanceof ThrownDraupnirSpear) && (attacker instanceof LivingEntity livingEntity && !(livingEntity.getMainHandItem().getItem() == DRItems.DRAUPNIR_SPEAR.get() && directAttacker == attacker) && !(livingEntity instanceof ThorEntity));
    }

    /** Teleports {@code target} out of the way of an attack coming along {@code attackDirection}. */
    public static void dodge(LivingEntity target, Entity attacker, Vec3 attackDirection) {
        Level level = target.getLevel();
        Vec3 targetPos = target.position();
        jumpAside(target, new Vec2((float) attackDirection.x, (float) attackDirection.z));
        if (!(attacker instanceof Player)) {
            level.playSound(null, new BlockPos(targetPos), SoundEvents.PLAYER_ATTACK_WEAK, SoundSource.PLAYERS, 1f, 1f);
        }
        target.lookAt(EntityAnchorArgument.Anchor.EYES, attacker.getEyePosition());
    }

    private static void jumpAside(LivingEntity hurtEntity, Vec2 attackVector) {
        if (hurtEntity.isPassenger()) {
            hurtEntity.stopRiding();
        }

        Vec2 attackVNorm = findNormVec(attackVector);

        double scale = hurtEntity.getRandom().nextFloat() * 1.5 + 0.5;

        Vec3 tpVector = getTPVector(hurtEntity, attackVNorm, scale);

        hurtEntity.teleportTo(tpVector.x, tpVector.y, tpVector.z);
    }

    /**
     * Projectiles fly on past an entity that dodges them with Bifrost Protection, the way they fly past an enderman,
     * instead of bouncing off it.
     * <p>
     * Runs on both sides: the client knows its own player's effects, so that player sees the projectile fly on at
     * once. For everyone else, the server re-sends the projectile's motion.
     */
    public static void letFlyPast(ProjectileImpactEvent event) {
        if (!(event.getRayTraceResult() instanceof EntityHitResult hit) || !(hit.getEntity() instanceof LivingEntity target)) {
            return;
        }
        Projectile projectile = event.getProjectile();
        Entity attacker = projectile.getOwner();
        if (!isDodgeableProjectile(projectile) || !canDodge(target, attacker, projectile)
                // Attacks that are ignored anyway keep their usual outcome.
                || WeaponOwner.spares(target, attacker, projectile)) {
            return;
        }
        if (projectile instanceof AbstractArrow arrow && arrow.getPierceLevel() > 0) {
            markPierced(arrow, target);
        }
        if (!target.getLevel().isClientSide) {
            Vec3 motion = projectile.getDeltaMovement();
            // Out of the projectile's path; falling straight down, away from where it was shot from.
            Vec3 direction = motion.horizontalDistanceSqr() > 1.0E-6D ? motion : target.position().subtract(attacker.position());
            dodge(target, attacker, direction);
            projectile.hasImpulse = true;
        }
        event.setCanceled(true);
    }

    /**
     * Fishing hooks and experience bottles are no attacks. Shulker bullets home in: one flying on would keep chasing
     * and forcing dodges, so it hits, and the attack itself is dodged as before.
     */
    private static boolean isDodgeableProjectile(Projectile projectile) {
        return !(projectile instanceof FishingHook || projectile instanceof ThrownExperienceBottle || projectile instanceof ShulkerBullet);
    }

    /**
     * A piercing arrow retries every entity along its path within the same tick until one is marked as pierced, which
     * vanilla only does on an actual hit: a dodged one would be retried forever. It counts as pierced now.
     */
    private static void markPierced(AbstractArrow arrow, Entity target) {
        try {
            if (!piercingFieldLookedUp) {
                piercingFieldLookedUp = true;
                piercingIgnoreEntityIds = ObfuscationReflectionHelper.findField(AbstractArrow.class, "f_36701_");
            }
            if (piercingIgnoreEntityIds != null) {
                IntOpenHashSet pierced = (IntOpenHashSet) piercingIgnoreEntityIds.get(arrow);
                if (pierced == null) {
                    pierced = new IntOpenHashSet(5);
                    piercingIgnoreEntityIds.set(arrow, pierced);
                }
                pierced.add(target.getId());
                return;
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            piercingIgnoreEntityIds = null;
        }
        arrow.setPierceLevel((byte) 0); // no access to the set: it simply stops piercing
    }
}
