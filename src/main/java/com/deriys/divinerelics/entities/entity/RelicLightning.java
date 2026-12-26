package com.deriys.divinerelics.entities.entity;

import com.deriys.divinerelics.init.DRParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;

/**
 * Lightning called down by a relic or by Thor. It strikes like Minecraft's: it hurts creatures and sets them on fire. But it does not set the
 * ground on fire, and one can see where it strikes.
 */
public class RelicLightning extends LightningBolt {
    /** A strike beside a wall or a creature can end in the air. Then it goes on to the ground, if that is not farther down than this. */
    private static final double DOWN = 12.0D;
    /** How long its victims burn, as with Minecraft's lightning. */
    public static final int SECONDS_ON_FIRE = 8;

    public RelicLightning(EntityType<? extends LightningBolt> type, Level level) {
        super(type, level);
    }

    @Override
    public void tick() {
        if (this.level.isClientSide) {
            long flash = this.seed;
            super.tick();
            // It flashes up again up to three times, each time with a new seed.
            if (this.tickCount == 1) {
                this.hitGround(1.0F);
            } else if (this.seed != flash) {
                this.hitGround(0.4F);
            }
        } else {
            // LightningBolt lights the ground itself, and there is no way to ask it not to that would spare the creatures as well.
            List<BlockPos> withoutFire = new ArrayList<>();
            for (BlockPos pos : BlockPos.betweenClosed(this.blockPosition().offset(-1, -1, -1), this.blockPosition().offset(1, 1, 1))) {
                if (!(this.level.getBlockState(pos).getBlock() instanceof BaseFireBlock)) {
                    withoutFire.add(pos.immutable());
                }
            }
            super.tick();
            for (BlockPos pos : withoutFire) {
                if (this.level.getBlockState(pos).getBlock() instanceof BaseFireBlock) {
                    this.level.removeBlock(pos, false);
                }
            }
        }
    }

    /** Small bolts run over the ground, chips of it jump up, and a little smoke rises. Only on the client. */
    private void hitGround(float strength) {
        OptionalDouble ground = this.ground();
        if (ground.isEmpty()) {
            return;
        }
        double y = ground.getAsDouble();
        BlockState block = this.level.getBlockState(new BlockPos(this.getX(), y - 0.05D, this.getZ()));
        for (int i = 0; i < 6 * strength; i++) {
            double direction = this.random.nextDouble() * Mth.TWO_PI;
            double start = 0.1D + 0.5D * this.random.nextDouble();
            double length = 0.35D + 0.55D * this.random.nextDouble();
            this.level.addParticle(DRParticles.LIGHTNING_ARC.get(), this.getX() + Math.cos(direction) * start, y + 0.05D, this.getZ() + Math.sin(direction) * start,
                    Math.cos(direction) * length, 0.12D * this.random.nextDouble(), Math.sin(direction) * length);
        }
        for (int i = 0; i < 10 * strength; i++) {
            double direction = this.random.nextDouble() * Mth.TWO_PI;
            double speed = 0.05D + 0.12D * this.random.nextDouble();
            this.level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, block).setPos(this.blockPosition()), this.getX() + Math.cos(direction) * 0.2D, y + 0.1D, this.getZ() + Math.sin(direction) * 0.2D,
                    Math.cos(direction) * speed, 0.15D + 0.2D * this.random.nextDouble(), Math.sin(direction) * speed);
        }
        for (int i = 0; i < 5 * strength; i++) {
            double direction = this.random.nextDouble() * Mth.TWO_PI;
            this.level.addParticle(DRParticles.THUNDER_SMOKE.get(), this.getX(), y + 0.1D, this.getZ(), Math.cos(direction) * 0.05D, 0.02D + 0.03D * this.random.nextDouble(), Math.sin(direction) * 0.05D);
        }
    }

    /** How high the ground is where it strikes. Empty inside of a wall, or if there is no ground below. */
    public OptionalDouble ground() {
        BlockPos pos = this.blockPosition();
        VoxelShape shape = this.level.getBlockState(pos).getCollisionShape(this.level, pos);
        if (!shape.isEmpty()) {
            // Often it is aimed at the block that was hit, not at the place above it.
            return this.level.getBlockState(pos.above()).getCollisionShape(this.level, pos.above()).isEmpty() ? OptionalDouble.of(pos.getY() + shape.max(Direction.Axis.Y)) : OptionalDouble.empty();
        }
        Vec3 place = this.position().add(0.0D, 0.05D, 0.0D);
        BlockHitResult below = this.level.clip(new ClipContext(place, place.add(0.0D, -DOWN, 0.0D), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this));
        return below.getType() == HitResult.Type.MISS ? OptionalDouble.empty() : OptionalDouble.of(below.getLocation().y);
    }
}
