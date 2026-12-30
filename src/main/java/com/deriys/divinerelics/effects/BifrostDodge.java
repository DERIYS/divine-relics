package com.deriys.divinerelics.effects;

import com.deriys.divinerelics.core.networking.DRMessages;
import com.deriys.divinerelics.core.networking.packets.BifrostDodgeS2CPacket;
import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.entities.entity.ThrownDraupnirSpear;
import com.deriys.divinerelics.gauntlet.DodgeWay;
import com.deriys.divinerelics.init.DREffects;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.items.WeaponOwner;
import com.deriys.divinerelics.miniboss.dreki.DrekiGrip;
import com.deriys.divinerelics.sound.RelicSound;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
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
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

import java.lang.reflect.Field;
import javax.annotation.Nullable;

/** Whoever has {@link BifrostProtection} slips out of the way of attacks. Where to is up to {@link DodgeWay}. */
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
        if (!(attacker instanceof LivingEntity livingEntity) || attacker instanceof ThorEntity) {
            return false;
        }
        // Nobody gets out of the way of the Draupnir Spear, neither thrown nor in the hand.
        boolean stabs = livingEntity.getMainHandItem().getItem() == DRItems.DRAUPNIR_SPEAR.get() && directAttacker == attacker;
        return !stabs && !(directAttacker instanceof ThrownDraupnirSpear);
    }

    /** Moves {@code target} out of the way of an attack coming along {@code attackDirection}. They go on looking where they want. */
    public static void dodge(LivingEntity target, Entity attacker, Vec3 attackDirection) {
        dodge(target, attacker, attackDirection, false);
    }

    private static void dodge(LivingEntity target, Entity attacker, Vec3 attackDirection, boolean isProjectile) {
        Level level = target.getLevel();
        Vec3 from = target.position();
        boolean isHeld = DrekiGrip.holds(target); // the blow misses them, but that does not get them out of its jaws
        if (target.isPassenger() && !isHeld) {
            target.stopRiding();
        }
        Vec3 to = isHeld ? from : DodgeWay.find(target, attacker, attackDirection);
        DRMessages.sendToTrackingEntityAndSelf(new BifrostDodgeS2CPacket(target.getId(), to, attackDirection), target); // first of all, so that the way there can be seen
        if (!isHeld) {
            DodgeWay.putAt(target, to);
        }
        sound(level, from, attacker, (isProjectile ? RelicSound.HEIMDALL_GAUNTLET_DODGE_ARROW : RelicSound.HEIMDALL_GAUNTLET_DODGE).get());
        if (!(attacker instanceof Player)) {
            level.playSound(null, new BlockPos(from), SoundEvents.PLAYER_ATTACK_WEAK, SoundSource.PLAYERS, 1f, 1f);
        }
    }

    /** Everybody near it hears it. A player whose attack it was hears it clearly from wherever they shot: at least three quarters of its loudness are left. */
    private static void sound(Level level, Vec3 place, Entity attacker, SoundEvent sound) {
        ServerPlayer shooter = attacker instanceof ServerPlayer player && player.level == level ? player : null;
        level.playSound(shooter, new BlockPos(place), sound, SoundSource.PLAYERS, 1.0F, 1.0F);
        if (shooter != null) {
            float volume = (float) Math.max(4.0D, shooter.getEyePosition().distanceTo(place) / 4.0D); // Minecraft lets it fade evenly over 16 blocks times this
            shooter.connection.send(new ClientboundSoundPacket(sound, SoundSource.PLAYERS, place.x, place.y + 1.0D, place.z, volume, 1.0F, level.random.nextLong()));
        }
    }

    /**
     * Projectiles fly on past an entity that dodges them with Bifrost Protection, the way they fly past an enderman,
     * instead of bouncing off it.
     * <p>
     * Runs on both sides: every client knows who is protected, so everybody sees the projectile fly on at once.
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
            dodge(target, attacker, direction, true);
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
