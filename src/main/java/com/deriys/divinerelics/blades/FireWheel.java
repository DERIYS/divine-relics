package com.deriys.divinerelics.blades;

import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.core.networking.DRMessages;
import com.deriys.divinerelics.core.networking.packets.FireWheelS2CPacket;
import com.deriys.divinerelics.entities.entity.GroundSurface;
import com.deriys.divinerelics.entities.entity.ReturnFlight;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.EntityDamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The strike of a fire wheel on the server: a big explosion two blocks ahead, or at somebody who stands closer, and small ones that run on from there over the ground.
 * They hurt, throw back and melt ice and snow, but break and burn nothing.
 */
public final class FireWheel {
    /** How far ahead the blade hits the ground. */
    public static final double AHEAD = 2.15D;
    /** An explosion reaches this far down, and this far up if somebody jumps. */
    private static final double BELOW = 1.5D;
    private static final double ABOVE = 2.6D;
    /** Ice and snow melt a little beyond the rim. */
    private static final double MELTS_BEYOND = 0.6D;
    private static final int BURNING_SECONDS = 2;
    private static final int STEAM_CLOUDS = 6;

    /**
     * @param wide   how far the big explosion reaches, in blocks
     * @param narrow how far each small one does
     * @param count  how many small ones there are, one block apart
     * @param pace   how many ticks lie between them
     */
    public record Size(double wide, double narrow, int count, double pace) {
        private static final Size NORMAL = new Size(2.0D, 1.0D, 5, 1.7D);
        private static final Size CHARGED = new Size(3.0D, 1.35D, 9, 1.3D);

        public static Size of(boolean charged) {
            return charged ? CHARGED : NORMAL;
        }

        /** When a small explosion goes off after the big one; they are counted from 1 on. */
        public int delay(int number) {
            return (int) Math.round(1.4D + number * this.pace);
        }
    }

    private final ServerPlayer owner;
    private final ServerLevel level;
    private final boolean charged;
    private final Size size;
    private final Vec3 direction;
    private final List<Vec3> places;
    private final Set<Integer> struck = new HashSet<>();
    private int age;

    private FireWheel(ServerPlayer owner, boolean charged, Vec3 direction, List<Vec3> places) {
        this.owner = owner;
        this.level = owner.getLevel();
        this.charged = charged;
        this.size = Size.of(charged);
        this.direction = direction;
        this.places = places;
    }

    /** The blade hits the ground, or whoever stands right in front of the player. */
    static FireWheel strike(ServerPlayer owner, BladesFight.Act act, @Nullable LivingEntity near, boolean charged) {
        Vec3 from = act.place() == null ? owner.position() : act.place();
        Vec3 ahead = Vec3.directionFromRotation(0.0F, act.yaw());
        Vec3 spot = near == null ? onGround(owner.getLevel(), from, ahead) : near.position();
        Vec3 way = spot.subtract(from).multiply(1.0D, 0.0D, 1.0D);
        Vec3 direction = way.lengthSqr() < 0.01D ? ahead : way.normalize();
        List<Vec3> places = new ArrayList<>();
        places.add(spot);
        double height = spot.y;
        for (int i = 1; i <= Size.of(charged).count; i++) {
            Vec3 next = spot.add(direction.scale(i));
            double ground = GroundSurface.nearest(owner.level, next.x, next.z, height, 1, 2);
            if (ground == GroundSurface.WALL) {
                break;
            }
            if (ground != GroundSurface.NONE) { // it jumps over holes
                height = ground;
                places.add(new Vec3(next.x, ground, next.z));
            }
        }
        FireWheel wheel = new FireWheel(owner, charged, direction, places);
        DRMessages.sendToTrackingEntityAndSelf(new FireWheelS2CPacket(owner.getId(), charged, direction, places), owner);
        return wheel;
    }

    private static Vec3 onGround(ServerLevel level, Vec3 from, Vec3 ahead) {
        Vec3 best = from;
        for (double far = 0.5D; far <= AHEAD; far += (AHEAD - 0.5D) / 3.0D) { // not through a wall right in front of the player
            Vec3 next = from.add(ahead.scale(far));
            double ground = GroundSurface.nearest(level, next.x, next.z, best.y, 1, 3);
            if (ground == GroundSurface.WALL) {
                break;
            }
            best = new Vec3(next.x, ground == GroundSurface.NONE ? best.y : ground, next.z);
        }
        return best;
    }

    /** @return whether there is more to come */
    boolean tick() {
        this.age++;
        if (this.age == Timing.FUSE) {
            double damage = (this.charged ? DivineRelicsCommonConfig.BLADES_OF_CHAOS_CHARGED_WHEEL_DAMAGE : DivineRelicsCommonConfig.BLADES_OF_CHAOS_WHEEL_DAMAGE).get();
            this.explode(this.places.get(0), this.size.wide, damage, this.direction.scale(0.34D).add(0.0D, 0.46D, 0.0D));
        }
        boolean more = this.age < Timing.FUSE;
        for (int i = 1; i < this.places.size(); i++) {
            int due = Timing.FUSE + this.size.delay(i);
            if (this.age == due) {
                double damage = (this.charged ? DivineRelicsCommonConfig.BLADES_OF_CHAOS_CHARGED_WHEEL_SMALL_DAMAGE : DivineRelicsCommonConfig.BLADES_OF_CHAOS_WHEEL_SMALL_DAMAGE).get();
                this.explode(this.places.get(i), this.size.narrow, damage, this.direction.scale(0.16D).add(0.0D, 0.40D, 0.0D));
            }
            more |= this.age < due;
        }
        return more;
    }

    /** Everybody is hit by one explosion of a wheel at most, by the first that reaches them. */
    private void explode(Vec3 place, double reach, double damage, Vec3 push) {
        AABB around = new AABB(place.x - reach, place.y - BELOW, place.z - reach, place.x + reach, place.y + ABOVE, place.z + reach);
        DamageSource source = new EntityDamageSource("explosion.player", this.owner).setExplosion();
        for (LivingEntity target : this.level.getEntitiesOfClass(LivingEntity.class, around, entity -> BladesTargets.canHit(this.owner, entity))) {
            if (target.position().subtract(place).horizontalDistance() < reach + target.getBbWidth() / 2.0D && !this.struck.contains(target.getId()) && this.reaches(place, target)) {
                this.struck.add(target.getId());
                if (BladesServer.hurt(this.owner, target, source, damage, push)) {
                    target.setSecondsOnFire(BURNING_SECONDS);
                }
            }
        }
        this.melt(place, reach + MELTS_BEYOND);
    }

    /** Not through walls. */
    private boolean reaches(Vec3 place, LivingEntity target) {
        Vec3 from = place.add(0.0D, 0.6D, 0.0D);
        return this.isFree(from, target.getBoundingBox().getCenter(), target) || this.isFree(from, target.getEyePosition(), target);
    }

    private boolean isFree(Vec3 from, Vec3 to, LivingEntity target) {
        return this.level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, target)).getType() == HitResult.Type.MISS;
    }

    // ---------------------------------------------------------------- ice and snow

    private void melt(Vec3 place, double reach) {
        if (!this.owner.mayBuild()) {
            return;
        }
        int steam = 0;
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(place.x - reach, place.y - reach, place.z - reach), new BlockPos(place.x + reach, place.y + reach, place.z + reach))) {
            BlockState state = this.level.getBlockState(pos);
            if (state.isAir() || !state.is(BlockTags.SNOW) && !state.is(BlockTags.ICE) || distance(place, pos) > reach || !ReturnFlight.canSmash(this.level, this.owner, pos, state)) {
                continue;
            }
            // Packed and blue ice give no water, as when somebody breaks them. In the Nether nothing does.
            boolean water = (state.is(Blocks.ICE) || state.is(Blocks.FROSTED_ICE)) && !this.level.dimensionType().ultraWarm();
            BlockPos melted = pos.immutable();
            this.level.setBlockAndUpdate(melted, water ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState());
            if (steam++ % 4 == 0 && steam < 4 * STEAM_CLOUDS) {
                this.level.levelEvent(LevelEvent.PARTICLES_WATER_EVAPORATING, melted, 0);
            }
        }
    }

    /** From a place to the nearest point of a block. */
    private static double distance(Vec3 place, BlockPos pos) {
        double x = place.x - Mth.clamp(place.x, pos.getX(), pos.getX() + 1.0D);
        double y = place.y - Mth.clamp(place.y, pos.getY(), pos.getY() + 1.0D);
        double z = place.z - Mth.clamp(place.z, pos.getZ(), pos.getZ() + 1.0D);
        return Math.sqrt(x * x + y * y + z * z);
    }
}
