package com.deriys.divinerelics.effects;

import com.deriys.divinerelics.util.custom.TPData;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.util.Random;

public class BifrostProtection extends MobEffect {
    public static final Random RAND = new Random();
    public static final double VECTOR_ANGLE_CONSTANT = 3 * Math.PI / 2 - Math.PI / 4;
    /** How many random spots a dodge tries before it gives up. */
    private static final int DODGE_ATTEMPTS = 16;

    public BifrostProtection(MobEffectCategory mobEffectCategory, int color) {
        super(mobEffectCategory, color);
    }

    @Override
    public void applyEffectTick(@NotNull LivingEntity livingEntity, int pAmplifier) {
        super.applyEffectTick(livingEntity, pAmplifier);
    }

    /**
     * Unit vector perpendicular to the horizontal vector {@code (x, z)} (stored as {@code Vec2(x, y=z)}).
     * <p>
     * Same result as before for {@code x != 0}; the old form divided by {@code x}, so an attack vector without an X
     * component (attacker exactly north or south of the target) produced NaN, which propagated into the dodge target.
     */
    public static Vec2 findNormVec(Vec2 vector) {
        float x = vector.x;
        float z = vector.y;

        float length = Mth.sqrt(x * x + z * z);
        if (length < 1.0E-6F) {
            return new Vec2(1.0F, 0.0F); // no horizontal direction (attacker straight above/below): any is fine
        }
        return new Vec2(-z / length, x / length);
    }

    public static Vec2 findNormVec(Vec3 vector) {
        // Horizontal components: this passed the vertical y component as z, so the result depended on the pitch.
        return findNormVec(new Vec2((float) vector.x, (float) vector.z));
    }

    public static Vec3 rotateVector(Vec2 normVector, double vectorAngle, double length) {
        double baseAngle = Math.atan2(normVector.y, normVector.x);
        double angle = baseAngle + vectorAngle;

        return new Vec3(-Math.cos(angle), 0, -Math.sin(angle)).scale(length);
    }

    /** Looks for a safe spot {@code scale} blocks away to which {@code entity} can dodge; if there is none, it stays about where it is. */
    public static Vec3 getTPVector(LivingEntity entity, Vec2 normVector, double scale) {
        Level level = entity.getLevel();
        Vec3 entityPos = entity.position();
        for (int i = 0; i < DODGE_ATTEMPTS; i++) {
            double vectorAngle = RAND.nextFloat() * VECTOR_ANGLE_CONSTANT;
            // setting the teleportation vector
            Vec3 tpVector = entityPos.add(rotateVector(normVector, vectorAngle, scale));

            TPData isSafe = isSafeTP(level, tpVector);
            if (isSafe.getStatus()) {
                Vec3 spot = tpVector.add(0, isSafe.getOffset(), 0);
                if (hasRoomFor(entity, spot)) {
                    return spot;
                }
            }
        }
        // No safe spot around: a small step within the own block, or none at all. The attack misses either way.
        BlockPos pos = new BlockPos(entityPos);
        Vec3 step = new Vec3(pos.getX() + RAND.nextFloat() * 0.4 + 0.3, entityPos.y, pos.getZ() + RAND.nextFloat() * 0.4 + 0.3);
        TPData isSafe = isSafeTP(level, step);
        return isSafe.getStatus() && isSafe.getOffset() == 0 && hasRoomFor(entity, step) ? step : entityPos;
    }

    /** Whether the whole body fits there, not just its middle, without touching a wall, lava or fire. */
    private static boolean hasRoomFor(LivingEntity entity, Vec3 spot) {
        Level level = entity.getLevel();
        AABB body = entity.getBoundingBox().move(spot.subtract(entity.position()));
        if (!level.noCollision(entity, body)) {
            return false;
        }
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(body.minX, body.minY, body.minZ), new BlockPos(body.maxX, body.maxY, body.maxZ))) {
            if (level.getFluidState(pos).is(FluidTags.LAVA) || level.getBlockState(pos).is(BlockTags.FIRE)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Determines if a given teleportation vector is safe for the entity and calculates the necessary offset if needed.
     *
     * @param level The level or world in which the safety of the teleportation point is being evaluated.
     * @param tpVector The vector representing the potential teleportation coordinates.
     * @return TPData object containing status indicating whether the teleportation point is safe,
     *         and an offset value for adjustment if the position is safe.
     */
    public static TPData isSafeTP(Level level, Vec3 tpVector) {
        BlockPos middle = new BlockPos(tpVector);
        BlockPos ground = middle.below();
        BlockPos below = ground.below();
        BlockPos above = middle.above();
        BlockPos above1 = above.above();

        boolean isMiddleEmpty = isCollEmpty(level, level.getBlockState(middle), middle);
        boolean isAboveEmpty = isCollEmpty(level, level.getBlockState(above), above);
        boolean isAbove1Empty = isCollEmpty(level, level.getBlockState(above1), above1);
        boolean isGroundEmpty = isCollEmpty(level, level.getBlockState(ground), ground);
        boolean isBelowEmpty = isCollEmpty(level, level.getBlockState(below), below);

        if (isMiddleEmpty && isAboveEmpty) {
            if (!isGroundEmpty) {
                return new TPData(0, true);
            } else if (!isBelowEmpty){
                return new TPData(-1, true);
            }
        } else if (isAboveEmpty && isAbove1Empty && level.getBlockState(middle).getBlock() != Blocks.FIRE) {
            return new TPData(1, true);
        }

        return new TPData(0, false);
    }

    public static boolean isCollEmpty(Level level, BlockState blockState, BlockPos blockPos) {
        return blockState.getCollisionShape(level, blockPos).isEmpty() && blockState.getBlock() != Blocks.FIRE;
    }

    @Override
    public boolean isDurationEffectTick(int p_19455_, int p_19456_) {
        return true;
    }
}
