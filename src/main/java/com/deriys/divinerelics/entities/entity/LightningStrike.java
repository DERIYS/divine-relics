package com.deriys.divinerelics.entities.entity;

import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.entities.ai.thor.ThorAttackState;
import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.items.Motosignir;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;

import static com.deriys.divinerelics.capabilities.teammates.TeammatesProvider.hasTeammate;
import static com.deriys.divinerelics.items.HeimdallGauntlet.RAND;

/** The lightning that Mjölnir and Thor call down: single bolts, and the strike on everybody around an impact. */
public final class LightningStrike {
    /** How far around the impact of a thrown hammer the random bolts come down, in blocks. */
    public static final double THROWN_BOLT_RADIUS = 12.5D;
    /** The same for every other strike, for example when somebody dives down with the hammer. */
    private static final double BOLT_RADIUS = 5.0D;
    /** How much higher or lower than the impact the ground may be for a random bolt to find it, in blocks. */
    private static final int SURFACE_SEARCH = 12;

    private LightningStrike() {
    }

    public static void strike(Level level, Entity hammer, BlockPos blockPos, LivingEntity owner, DamageSource damageSource,
                              double damage, double force, double strikeRadius) {
        strike(level, hammer, blockPos, owner, damageSource, damage, force, strikeRadius, null, null, false);
    }

    public static void strike(Level level, Entity hammer, BlockPos blockPos, LivingEntity owner, DamageSource damageSource,
                              double damage, double force, double strikeRadius, @Nullable IntSet alreadyStruck,
                              @Nullable ThorAttackState thorAttack, boolean groundLightning) {
        strike(level, hammer, blockPos, owner, damageSource, damage, force, strikeRadius, alreadyStruck, thorAttack, groundLightning, 0);
    }

    /**
     * Damages, knocks back and strikes with lightning every target around the hammer.
     *
     * @param hammer          where the strike comes from: Mjölnir, or whoever comes down with it
     * @param alreadyStruck   ids of entities that must not be struck again; the ones struck now are added to it. {@code null} strikes
     *                        every target in range.
     * @param groundLightning whether the bolts go down onto the highest block of the ground at their place
     * @param boltsSoFar      lightning bolts this hit has already summoned; they count towards the number from the settings
     */
    static void strike(Level level, Entity hammer, BlockPos blockPos, LivingEntity owner, DamageSource damageSource,
                       double damage, double force, double strikeRadius, @Nullable IntSet alreadyStruck,
                       @Nullable ThorAttackState thorAttack, boolean groundLightning, int boltsSoFar) {
        boolean calibratedThorAttack = owner instanceof ThorEntity && thorAttack != null;
        List<LivingEntity> entitiesInArea =
                calibratedThorAttack ? level.getEntitiesOfClass(LivingEntity.class, hammer.getBoundingBox().inflate(strikeRadius))
                        : Motosignir.getEntitiesInArea(level, hammer.getX(), hammer.getY(), hammer.getZ(), strikeRadius);

        int targetsInArea = 0;
        List<LivingEntity> struckNow = new ArrayList<>();
        for (LivingEntity entity : entitiesInArea) {
            if (calibratedThorAttack && ThorShieldKnockback.surfaceDistance(hammer, entity) > strikeRadius) {
                continue;
            }
            if (entity != owner && !hasTeammate(owner, entity)) {
                targetsInArea++;
                if (alreadyStruck == null || alreadyStruck.add(entity.getId())) {
                    struckNow.add(entity);
                }
            }
        }

        Motosignir.hurtAndKnockbackEntities(struckNow, owner, hammer, damageSource, damage, force, strikeRadius, thorAttack);
        for (LivingEntity entity : struckNow) {
            bolt(level, entity.getOnPos(), owner, calibratedThorAttack, groundLightning);
        }

        // Tops up sparse strikes (e.g. into the ground) with random bolts around the impact. Targets that were struck
        // earlier count as well, so a crowd that already got its lightning gets no random bolts instead.
        int maxLightnings = DivineRelicsCommonConfig.THROWN_MJOLNIR_LIGHTNING_COUNT.get();
        for (int i = targetsInArea + boltsSoFar; i < maxLightnings; i++) {
            BlockPos place = hammer instanceof ThrownMjolnir ? surfaceAt(level, placeAround(blockPos, THROWN_BOLT_RADIUS))
                    : placeAround(blockPos, BOLT_RADIUS);
            bolt(level, place, owner, calibratedThorAttack, groundLightning);
        }
    }

    public static void bolt(Level level, BlockPos blockPos, @Nullable Entity owner) {
        bolt(level, blockPos, owner, false);
    }

    static void bolt(Level level, BlockPos blockPos, @Nullable Entity owner, boolean visualOnly) {
        bolt(level, blockPos, owner, visualOnly, false);
    }

    private static void bolt(Level level, BlockPos blockPos, @Nullable Entity owner, boolean visualOnly, boolean groundLightning) {
        LightningBolt lightningBolt = DREntityTypes.RELIC_LIGHTNING.get().create(level);
        BlockPos strikePos = groundLightning ? level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, blockPos) : blockPos;
        lightningBolt.moveTo(Vec3.atBottomCenterOf(strikePos));
        lightningBolt.setCause(owner instanceof ServerPlayer ? (ServerPlayer)owner : null);
        lightningBolt.setVisualOnly(visualOnly);
        lightningBolt.addTag(RelicLightning.TAG);
        level.addFreshEntity(lightningBolt);
    }

    private static BlockPos placeAround(BlockPos blockPos, double radius) {
        return new BlockPos(blockPos.getX() + (RAND.nextFloat() * 2 - 1) * radius, blockPos.getY(), blockPos.getZ() + (RAND.nextFloat() * 2 - 1) * radius);
    }

    /** Somewhere at the same height that is so far away along x and also along z. */
    public static BlockPos placeAround(BlockPos blockPos, int nearest, int farthest) {
        return new BlockPos(blockPos.getX() + farAway(nearest, farthest), blockPos.getY(), blockPos.getZ() + farAway(nearest, farthest));
    }

    private static int farAway(int nearest, int farthest) {
        return RAND.nextBoolean() ? RAND.nextInt(nearest, farthest) : -RAND.nextInt(nearest, farthest);
    }

    /**
     * The surface above this place if it lies in the ground, or below it if it lies in the air. Without it, bolts far from the impact
     * would strike inside of a hill or in the air beside a cliff.
     */
    private static BlockPos surfaceAt(Level level, BlockPos blockPos) {
        // Only in this one direction: downwards from inside of a hill there may be a cave.
        boolean inTheAir = level.getBlockState(blockPos).getCollisionShape(level, blockPos).isEmpty() && level.getFluidState(blockPos).isEmpty();
        Direction way = inTheAir ? Direction.DOWN : Direction.UP;
        for (int distance = 0; distance <= SURFACE_SEARCH; distance++) {
            BlockPos place = blockPos.relative(way, distance);
            if (isGround(level, place)) {
                return place;
            }
        }
        return blockPos;
    }

    /** Whether this is the uppermost block of the ground, or of water. */
    private static boolean isGround(Level level, BlockPos pos) {
        BlockPos above = pos.above();
        if (!level.getBlockState(above).getCollisionShape(level, above).isEmpty()) {
            return false;
        }
        return !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                || !level.getFluidState(pos).isEmpty() && level.getFluidState(above).isEmpty();
    }
}
