package com.deriys.divinerelics.entities.entity;

import com.deriys.divinerelics.util.GroundSurface;
import com.deriys.divinerelics.thor.RedAttackDamage;
import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.effects.Zapped;
import com.deriys.divinerelics.entities.ai.thor.ThorAttackState;
import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback;
import com.deriys.divinerelics.init.DREffects;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.init.DRParticles;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

import static com.deriys.divinerelics.capabilities.teammates.TeammatesProvider.hasTeammate;

/**
 * A red circle on the ground. When its time is over, lightning strikes it and hurts whoever still stands inside; for a moment they cannot
 * move. Players see it as soon as it is there, so they can stay out of it.
 */
public class ThorLightningTrap extends Entity {
    /** How long it stays after the strike: until then the message that it is gone must not reach the players. */
    private static final int LEFTOVER_TICKS = 5;
    /** How high above the ground it still strikes. */
    private static final double HEIGHT = 4.0D;
    /** For the circle that is drawn: its height is measured at this many places around, on this many rings. */
    public static final int CORNERS = 24;
    public static final int RINGS = 3;
    /** Half the distance between those places. */
    private static final double BESIDE = 0.32D;
    /** Two layers of snow, and a little more. */
    private static final double SMALL_STEP = 0.3D;
    /** The network carries the radius in steps of a sixteenth of a block. */
    private static final float RADIUS_STEPS = 16.0F;

    @Nullable
    private ThorEntity thor;
    private float radius = 1.9F;
    private int delay = 16;
    /** Client: how high the ground is, for the middle and then for every corner of every ring. */
    @Nullable
    private float[] heights;

    public ThorLightningTrap(EntityType<? extends ThorLightningTrap> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    /**
     * Puts a red circle in the way of somebody who is about to walk from one place to another. It follows the ground on that way: at a wall it
     * stays in front of it, where they would have to stop as well.
     *
     * @param delay ticks until lightning strikes it
     * @return the circle, or {@code null} if there is no ground
     */
    @Nullable
    public static ThorLightningTrap place(ThorEntity thor, Vec3 from, Vec3 way, int delay) {
        Level level = thor.level;
        double height = GroundSurface.nearest(level, from.x, from.z, from.y, 2, 8);
        if (Double.isInfinite(height)) {
            return null;
        }
        Vec3 place = new Vec3(from.x, height, from.z);
        int steps = Mth.ceil(way.horizontalDistance() / 0.5D);
        for (int i = 1; i <= steps; i++) {
            double x = from.x + way.x * i / steps;
            double z = from.z + way.z * i / steps;
            double ground = GroundSurface.at(level, x, z, place.y, 1.0D, 4);
            if (Double.isInfinite(ground)) {
                break;
            }
            place = new Vec3(x, ground, z);
        }
        ThorLightningTrap trap = new ThorLightningTrap(DREntityTypes.THOR_LIGHTNING_TRAP.get(), level);
        trap.thor = thor;
        trap.radius = DivineRelicsCommonConfig.THOR_LIGHTNING_RADIUS.get().floatValue();
        trap.delay = delay;
        trap.setPos(place);
        level.addFreshEntity(trap);
        return trap;
    }

    /**
     * Moves the circle to somebody who cannot get away any more, because the last one has struck them. It is struck at the same moment as before.
     *
     * @return the circle that is there now
     */
    @Nullable
    public ThorLightningTrap follow(LivingEntity victim) {
        int left = this.delay - this.tickCount - 1; // this tick is already over for a new one
        if (this.isRemoved() || this.thor == null || left < 1 || this.position().subtract(victim.position()).horizontalDistanceSqr() < 0.25D) {
            return this;
        }
        this.discard();
        return place(this.thor, victim.position(), Vec3.ZERO, left);
    }

    /**
     * Lightning that is only there to be seen.
     *
     * @param silent whether its strike is in the sound of the attack already; then its thunder is quieter, see {@link com.deriys.divinerelics.entities.client.QuietLightning}
     */
    static void showBolt(Level level, Vec3 place, boolean silent) {
        LightningBolt bolt = DREntityTypes.RELIC_LIGHTNING.get().create(level);
        if (bolt != null) {
            bolt.moveTo(place);
            bolt.setVisualOnly(true);
            bolt.setSilent(silent);
            bolt.addTag(RelicLightning.TAG);
            level.addFreshEntity(bolt);
        }
    }

    @Override
    public void tick() {
        if (!this.level.isClientSide && this.tickCount <= this.delay && this.thor != null && !this.thor.isAlive()) {
            this.discard(); // nobody is left to call the lightning
            return;
        }
        if (this.tickCount == this.delay) {
            if (this.level.isClientSide) {
                this.level.addParticle(DRParticles.THOR_STRUCK_ZONE.get(), true, this.getX(), this.getY(), this.getZ(), this.radius, 0.0D, 0.0D);
            } else {
                this.strike();
            }
        } else if (this.tickCount > this.delay + LEFTOVER_TICKS) {
            this.discard();
        }
    }

    private void strike() {
        showBolt(this.level, this.position(), true); // the strikes are part of the sound of the attack
        AABB area = new AABB(this.position(), this.position()).inflate(this.radius, 0.5D, this.radius).expandTowards(0.0D, HEIGHT, 0.0D);
        for (LivingEntity target : this.level.getEntitiesOfClass(LivingEntity.class, area, this::isInside)) {
            double damage = DivineRelicsCommonConfig.THOR_LIGHTNING_DAMAGE.get();
            if (Zapped.holds(target)) { // the last circle struck them already, and they had no chance to get out of this one
                damage *= DivineRelicsCommonConfig.THOR_LIGHTNING_REPEAT_DAMAGE.get();
            }
            float strike = (float) damage;
            ThorShieldKnockback.hurtWithKnockback(target, this, this.position(), ThorAttackState.LIGHTNING_ATTACK, 0.0D, () -> {
                boolean hurt = target.hurt(new RedAttackDamage(this, this.thor), strike);
                if (hurt) {
                    int zapped = (int) (DivineRelicsCommonConfig.THOR_LIGHTNING_STUN.get() * 20.0D);
                    if (zapped > 0) {
                        target.addEffect(new MobEffectInstance(DREffects.ZAPPED.get(), zapped, 0, false, false, true), this.thor);
                    }
                }
                return hurt;
            });
        }
    }

    /** With both feet outside one is safe: what counts is the middle of the body, as it looks to the player. */
    private boolean isInside(LivingEntity target) {
        if (target == this.thor || !target.isAlive() || target.isSpectator() || this.thor != null && hasTeammate(this.thor, target)) {
            return false;
        }
        double x = target.getX() - this.getX();
        double z = target.getZ() - this.getZ();
        double reach = this.radius + target.getBbWidth() / 4.0D;
        return x * x + z * z <= reach * reach;
    }

    // ---------------------------------------------------------------- what the players see

    public float radius() {
        return this.radius;
    }

    /** From 0 when it appears to 1 when lightning strikes; more after that. */
    public float progress(float partialTick) {
        return (this.tickCount + partialTick) / this.delay;
    }

    /**
     * The heights of the ground below the circle, measured once: first the middle, then every corner of every ring from the inside out. Between
     * them the circle is drawn straight, so each is the height of the highest snow around it: otherwise the edges of snow would hide parts of it.
     */
    public float[] heights() {
        if (this.heights == null) {
            this.heights = new float[1 + CORNERS * RINGS];
            this.heights[0] = this.heightAround(this.getX(), this.getZ());
            for (int ring = 1; ring <= RINGS; ring++) {
                for (int corner = 0; corner < CORNERS; corner++) {
                    double angle = Mth.TWO_PI * corner / CORNERS;
                    double distance = this.radius * ring / RINGS;
                    this.heights[1 + (ring - 1) * CORNERS + corner] = this.heightAround(this.getX() + Math.cos(angle) * distance, this.getZ() + Math.sin(angle) * distance);
                }
            }
        }
        return this.heights;
    }

    private float heightAround(double x, double z) {
        double height = GroundSurface.nearest(this.level, x, z, this.getY(), 3, 3);
        if (Double.isInfinite(height)) {
            return 0.0F;
        }
        double highest = height;
        for (int i = 0; i < 4; i++) {
            double beside = GroundSurface.nearest(this.level, x + (i % 2 == 0 ? BESIDE : -BESIDE), z + (i < 2 ? BESIDE : -BESIDE), this.getY(), 3, 3);
            if (beside > highest && beside <= height + SMALL_STEP) { // over the edge of a whole block it would hang in the air
                highest = beside;
            }
        }
        return (float) (highest - this.getY());
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return this.getBoundingBox().inflate(this.radius, 1.0D, this.radius);
    }

    /** The game would stop drawing something so small after 30 blocks. */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96.0D * 96.0D;
    }

    // ---------------------------------------------------------------- what every entity needs

    @Override
    public Packet<?> getAddEntityPacket() {
        int left = Math.max(0, this.delay - this.tickCount);
        return new ClientboundAddEntityPacket(this, Math.round(this.radius * RADIUS_STEPS) << 8 | Math.min(255, left));
    }

    @Override
    public void recreateFromPacket(ClientboundAddEntityPacket packet) {
        super.recreateFromPacket(packet);
        this.radius = (packet.getData() >> 8) / RADIUS_STEPS;
        this.delay = Math.max(1, packet.getData() & 255);
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
