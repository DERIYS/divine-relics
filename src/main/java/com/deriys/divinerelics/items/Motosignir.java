package com.deriys.divinerelics.items;

import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.core.networking.DRMessages;
import com.deriys.divinerelics.core.networking.packets.MotosignirParticleS2CPacket;
import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback;
import com.deriys.divinerelics.entities.ai.thor.ThorAttackState;
import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.init.DREffects;
import com.deriys.divinerelics.entities.entity.ThrownDraupnirSpear;
import com.deriys.divinerelics.entities.entity.ThrownMjolnir;
import com.deriys.divinerelics.init.DRSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static com.deriys.divinerelics.capabilities.teammates.TeammatesProvider.hasTeammate;


public class Motosignir extends Item {
    public static final MobEffect[] STUN_EFFECTS = {
            MobEffects.CONFUSION,
            MobEffects.MOVEMENT_SLOWDOWN,
            MobEffects.WEAKNESS
    };

    public static final int EFFECTS_DURATION = DivineRelicsCommonConfig.MOTOSIGNIR_EFFECTS_DURATION.get();
    public static final int AMPLIFIER = 2;

    public Motosignir(Properties p_41383_) {
        super(p_41383_);
    }


    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> components, TooltipFlag flag) {
        if(Screen.hasShiftDown()) {
            components.add(Component.literal("Sindri's tuning fork. Somehow it survived Ragnarok..."));
        } else {
            components.add(Component.literal("Press SHIFT for more info").withStyle(ChatFormatting.YELLOW));
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        double playerX = player.getX();
        double playerY = player.getY();
        double playerZ = player.getZ();

        Vec3 viewVector = player.getLookAngle().normalize();

        if (!level.isClientSide() && !player.isShiftKeyDown()) {

            releaseSoundWave(level, player, playerX, playerY, playerZ);
            int cooldown = DivineRelicsCommonConfig.MOTOSIGNIR_COOLDOWN.get();
            if (hand == InteractionHand.MAIN_HAND) {
                player.getCooldowns().addCooldown(this, cooldown);
            }
            else {
                player.getCooldowns().addCooldown(this, cooldown * 2);
            }

            MotosignirParticleS2CPacket particlePacket = new MotosignirParticleS2CPacket(playerX, playerY, playerZ, viewVector.x, viewVector.z);
            DRMessages.sendToChunk(particlePacket, level.getChunkAt(player.blockPosition()));
        }
        return InteractionResultHolder.success(player.getItemInHand(hand));
    }

    public static void addSoundWaveParticles(Level level, double playerX, double playerY, double playerZ, double viewVectorX, double viewVectorZ) {
        int particles = 50;

        for (int i = 0; i < particles; i++) {
            level.addParticle(ParticleTypes.LAVA, playerX + viewVectorX, playerY + 1D, playerZ + viewVectorZ,
                    0D, 0D, 0D);
            for (int j = 0; j < particles; j++) {
                double horizontalAngle = 2 * Math.PI * i / particles;
                double verticalAngle = Math.PI * j / particles;

                double xSpeed = Math.cos(horizontalAngle) * Math.sin(verticalAngle);
                double ySpeed = Math.cos(verticalAngle);
                double zSpeed = Math.sin(verticalAngle) * Math.sin(horizontalAngle);

                level.addParticle(ParticleTypes.FLAME, playerX, playerY + 1D, playerZ, xSpeed, ySpeed, zSpeed);
            }
        }
    }


    private void releaseSoundWave(Level level, Player player, double playerX, double playerY, double playerZ) {
        level.playSound(null, player.getOnPos(), DRSounds.MOTOSIGNIR_SOUND_WAVE.get(), SoundSource.PLAYERS,
                3.0f, 1);

        double radius = DivineRelicsCommonConfig.MOTOSIGNIR_RANGE.get();
        double damage = DivineRelicsCommonConfig.MOTOSIGNIR_DAMAGE.get();
        double force = DivineRelicsCommonConfig.MOTOSIGNIR_FORCE.get();

        List<LivingEntity> entitiesInRadius = getEntitiesInArea(level, playerX, playerY, playerZ, radius);

        hurtAndKnockbackEntites(entitiesInRadius, player, STUN_EFFECTS, damage, force, AMPLIFIER, EFFECTS_DURATION);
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

    public static <T extends Entity> List<T> getEntitiesInAreaOfClass(Class<T> entityClass, Level level, double x, double y, double z, double radius) {
        AABB aabb = new AABB(x - radius, y - radius, z - radius,
                x + radius, y + radius, z + radius);
        return level.getEntitiesOfClass(entityClass, aabb);
    }

    public static <T extends Entity> List<T> getEntitiesInAreaOfClass(Class<T> entityClass, Level level, Entity entity, double radius) {
        return getEntitiesInAreaOfClass(entityClass, level, entity.getX(), entity.getY(), entity.getZ(), radius);
    }

    public static void hurtAndKnockbackEntites (List<LivingEntity> entities, LivingEntity owner, Entity attacker, DamageSource damageSource, double baseDamage, double force) {
        hurtAndKnockbackEntites(entities, owner, attacker, damageSource, baseDamage, force, 0.0D, null);
    }

    public static void hurtAndKnockbackEntites(List<LivingEntity> entities, LivingEntity owner, Entity attacker,
                                             DamageSource damageSource, double baseDamage, double force, double radius,
                                             @Nullable ThorAttackState thorAttack) {
        for(LivingEntity livingEntity: entities) {
            if (livingEntity != owner && !hasTeammate(owner, livingEntity)) {
                double entityX = livingEntity.getX();
                double entityZ = livingEntity.getZ();

                double angle = Math.atan2(entityZ - attacker.getZ(), entityX - attacker.getX());
                double ratioX = -Math.cos(angle);
                double ratioZ = -Math.sin(angle);

                float armorModifier = (float) (livingEntity.getAttributeValue(Attributes.ARMOR)) / 12;
                double adjustedDamage = baseDamage + armorModifier;

                ItemStack weapon = owner.getMainHandItem();
                adjustedDamage += EnchantmentHelper.getDamageBonus(weapon, livingEntity.getMobType());

                // Mjölnir's strike starts exactly where the hammer hits, often at the victims' feet. Measured to their eyes, nobody
                // would be close enough for the full damage.
                Vec3 middle = attacker instanceof ThrownMjolnir ? livingEntity.getBoundingBox().getCenter() : livingEntity.getEyePosition();
                float distanceToEnemy = (float) middle.subtract(attacker.position()).length();

                float distanceFactor = (1f - (distanceToEnemy -1.5f) / (distanceToEnemy + 6.5f));

//                owner.sendSystemMessage(Component.literal("Dealt " + Math.floor(Math.min(adjustedDamage, adjustedDamage * distanceFactor)*100)/100 + " damage to " + livingEntity.getDisplayName().getString() + " at " + Math.floor(distanceToEnemy*100)/100 + " distance"));

                boolean calibratedThorAttack = owner instanceof ThorEntity && thorAttack != null;
                boolean falloff = thorAttack == ThorAttackState.CLAP_ATTACK || thorAttack == ThorAttackState.GROUND_ATTACK;
                float damage = calibratedThorAttack
                        ? (float) (adjustedDamage * (falloff ? ThorShieldKnockback.damageFactor(attacker, livingEntity, radius) : 1.0D))
                        : (float) Math.min(adjustedDamage, adjustedDamage * distanceFactor);
                boolean thorsBlow = owner instanceof ThorEntity;
                if (calibratedThorAttack) {
                    ThorShieldKnockback.hurtWithKnockback(livingEntity, attacker, thorAttack, radius,
                            () -> livingEntity.hurt(damageSource, damage));
                } else if (thorsBlow || attacker instanceof ThrownMjolnir) {
                    // Thor's strikes and a flying Mjölnir's throw shield-blocking targets back as well.
                    ThorShieldKnockback.knockBackAndHurt(livingEntity, attacker.position(), force, strength -> {
                        if (thorsBlow || !livingEntity.hasEffect(DREffects.BIFROST_PROTECTION.get())) {
                            livingEntity.knockback(strength, ratioX, ratioZ);
                        }
                    }, () -> livingEntity.hurt(damageSource, damage));
                } else {
                    if (!livingEntity.hasEffect(DREffects.BIFROST_PROTECTION.get()) || damageSource.getEntity() instanceof ThorEntity) {
                        livingEntity.knockback(force, ratioX, ratioZ);
                    }
                    livingEntity.hurt(damageSource, damage);
                }

                EnchantmentHelper.doPostHurtEffects(livingEntity, owner);
                EnchantmentHelper.doPostDamageEffects(owner, livingEntity);

                if (attacker instanceof ThrownDraupnirSpear) {
                    livingEntity.invulnerableTime = 1;
                }
            }
        }
    }


    public static void hurtAndKnockbackEntites (List<LivingEntity> entities, Player player, MobEffect[] mobEffects, double baseDamage, double force, int amplifier, int duration) {
        for(LivingEntity livingEntity: entities) {
            if (livingEntity != player && (!(livingEntity instanceof Player && ((Player) livingEntity).isCreative())) && !hasTeammate(player, livingEntity)) {
                double entityX = livingEntity.getX();
                double entityZ = livingEntity.getZ();

                double angle = Math.atan2(entityZ - player.getZ(), entityX - player.getX());
                double ratioX = -Math.cos(angle);
                double ratioZ = -Math.sin(angle);

                float armorModifier = (float) (livingEntity.getAttributeValue(Attributes.ARMOR)) / 12;
                float adjustedDamage = (float) baseDamage + armorModifier;

                ItemStack weapon = player.getMainHandItem();
                adjustedDamage += EnchantmentHelper.getDamageBonus(weapon, livingEntity.getMobType());

                DamageSource damageSource = DamageSource.playerAttack(player);
                float distanceToEnemy = (float) livingEntity.position().subtract(player.position()).length();

                float distanceFactor = (1f - (distanceToEnemy -1.5f) / (distanceToEnemy + 6.5f));

//                player.sendSystemMessage(Component.literal("Dealt " + Math.floor(Math.min(adjustedDamage, adjustedDamage * distanceFactor)*100)/100 + " damage to " + livingEntity.getDisplayName().getString() + " at " + Math.floor(distanceToEnemy*100)/100 + " distance"));

                livingEntity.hurt(damageSource, Math.min(adjustedDamage, adjustedDamage * distanceFactor));

                EnchantmentHelper.doPostHurtEffects(livingEntity, player);
                EnchantmentHelper.doPostDamageEffects(player, livingEntity);

                if (!livingEntity.hasEffect(DREffects.BIFROST_PROTECTION.get())) {
                    livingEntity.knockback(force, ratioX, ratioZ);
                    gainMobEffects(livingEntity, mobEffects, duration, amplifier);
                }
            }
        }
    }

    public static void applyKnockBack(LivingEntity livingEntity, Entity attacker, double force) {
        double entityX = livingEntity.getX();
        double entityZ = livingEntity.getZ();

        double angle = Math.atan2(entityZ - attacker.getZ(), entityX - attacker.getX());
        double ratioX = -Math.cos(angle);
        double ratioZ = -Math.sin(angle);
        applyKnockBack(livingEntity, force, ratioX, ratioZ);
    }

    public static void applyKnockBack(LivingEntity livingEntity, double force, double ratioX, double ratioZ) {
        force *= 1.0D - livingEntity.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        if (!(force <= 0.0D)) {
            livingEntity.hasImpulse = true;
            Vec3 vec3 = livingEntity.getDeltaMovement();
            Vec3 vec31 = (new Vec3(ratioX, 0.0D, ratioZ)).normalize().scale(force);
            livingEntity.setDeltaMovement(vec3.x / 2.0D - vec31.x, livingEntity.isOnGround() ? Math.min(0.4D, vec3.y / 2.0D + force) : vec3.y, vec3.z / 2.0D - vec31.z);
        }
    }

    public static void gainMobEffects(LivingEntity livingEntity, MobEffect[] mobEffects, int effectsDuration, int amplifier) {
        for(MobEffect mobEffect: mobEffects) {
            livingEntity.addEffect(new MobEffectInstance(mobEffect, effectsDuration, amplifier));
        }
    }
}
