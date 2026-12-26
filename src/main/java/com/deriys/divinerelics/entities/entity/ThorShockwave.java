package com.deriys.divinerelics.entities.entity;

import com.deriys.divinerelics.util.ImpactBurst;
import com.deriys.divinerelics.util.GroundSurface;
import com.deriys.divinerelics.thor.RedAttackDamage;
import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.entities.ai.thor.ThorAttackState;
import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.init.DRParticles;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;

import static com.deriys.divinerelics.capabilities.teammates.TeammatesProvider.hasTeammate;

/**
 * The wave of lightning that Thor rips out of the ground. It runs straight on, up and down over the terrain, one block up at a time, and
 * strikes everybody in its way once. At a wall it bursts like an explosion.
 * <p>
 * The server and every client move it by the same rules over the same blocks, so nothing has to be sent while it runs: one message says
 * where it starts and in which direction, one more that it burst.
 */
public class ThorShockwave extends Entity {
    /** Blocks per tick. */
    public static final double SPEED = 1.0D;
    /** It looks at the ground this often in every tick, so it never skips a block. */
    private static final int STEPS = 2;
    public static final double HALF_WIDTH = 1.35D;
    /** Too high to jump over. */
    private static final double HEIGHT = 1.9D;
    /** How deep it can drop at once. It goes out at the edge of a cliff that is higher. */
    private static final int DOWN = 4;
    /** Holes and ditches up to this width do not stop it, in blocks. */
    private static final double WIDEST_GAP = 2.5D;
    /** How long it can still be seen fading when it is over. */
    public static final int FADE_TICKS = 10;
    private static final byte BURST = 3;
    /** Its lightning is drawn at this many places next to each other. */
    public static final int COLUMNS = 9;
    private static final int TRAIL_TICKS = 12;

    @Nullable
    private ThorEntity thor;
    private Vec3 direction = new Vec3(0.0D, 0.0D, 1.0D);
    private double way;
    private double gap;
    /** Ticks since it is over, or -1 while it runs. */
    private int over = -1;
    private final IntSet struck = new IntOpenHashSet();

    /** Client: how high the ground is below each column, now and in the last tick. */
    private double[] ground = new double[COLUMNS];
    private double[] oldGround = new double[COLUMNS];
    /** Client: where it was in the last ticks, the latest place first. */
    private final Deque<Vec3> trail = new ArrayDeque<>();

    public ThorShockwave(EntityType<? extends ThorShockwave> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true; // it is much larger than its box, and it exists for a second only
    }

    /** Sends a wave from {@code start} on the ground in the direction of {@code yaw}. */
    public static ThorShockwave launch(ThorEntity thor, Vec3 start, float yaw) {
        ThorShockwave wave = new ThorShockwave(DREntityTypes.THOR_SHOCKWAVE.get(), thor.level);
        wave.thor = thor;
        double y = GroundSurface.nearest(thor.level, start.x, start.z, start.y, 2, DOWN);
        wave.moveTo(start.x, Double.isInfinite(y) ? start.y : y, start.z, yaw, 0.0F);
        wave.direction = Vec3.directionFromRotation(0.0F, yaw);
        thor.level.addFreshEntity(wave);
        return wave;
    }

    @Override
    public void tick() {
        // Nothing of what other entities do each tick (fire, water, portals) concerns it, so super.tick() is left out.
        if (this.over >= 0) {
            if (++this.over > FADE_TICKS) {
                this.discard();
            }
            return;
        }
        Vec3 before = this.position();
        boolean running = true;
        boolean wall = false;
        for (int i = 0; i < STEPS && running; i++) {
            double x = this.getX() + this.direction.x * SPEED / STEPS;
            double z = this.getZ() + this.direction.z * SPEED / STEPS;
            double y = GroundSurface.at(this.level, x, z, this.getY(), 1.0D, DOWN);
            wall = y == GroundSurface.WALL;
            // It is too fast to fall into a ditch: only if there is no other side it drops down, or goes out when that is too deep.
            this.gap = !wall && y < this.getY() - 1.01D ? this.gap + SPEED / STEPS : 0.0D;
            boolean flies = this.gap > 0.0D && this.gap <= WIDEST_GAP;
            this.way += SPEED / STEPS;
            running = !wall && (flies || y != GroundSurface.NONE) && this.way <= DivineRelicsCommonConfig.THOR_SHOCKWAVE_RANGE.get();
            if (running) {
                this.setPos(x, flies ? this.getY() : y, z);
            }
        }
        if (this.level.isClientSide) {
            this.tickEffects(before);
            if (!running && !wall) { // at a wall it waits for the server to say that it burst
                this.over = 0;
            }
            return;
        }
        this.strike(before);
        if (!running) {
            this.over = 0;
            if (wall) {
                this.burst();
            }
        }
    }

    /** Hits everybody between the place where it was a tick ago and the one where it is now. */
    private void strike(Vec3 before) {
        AABB passed = new AABB(before, this.position()).inflate(HALF_WIDTH, 0.4D, HALF_WIDTH).expandTowards(0.0D, HEIGHT, 0.0D);
        for (LivingEntity target : this.level.getEntitiesOfClass(LivingEntity.class, passed, this::canStrike)) {
            this.struck.add(target.getId());
            // Everybody is swept along, never thrown back at Thor, even if the middle of the wave has already passed them.
            Vec3 from = target.position().subtract(this.direction);
            ThorShieldKnockback.hurtWithKnockback(target, this, from, ThorAttackState.SHOCKWAVE, 0.0D,
                    () -> target.hurt(this.damageSource(), DivineRelicsCommonConfig.THOR_SHOCKWAVE_DAMAGE.get().floatValue()));
        }
    }

    /** Whoever was swept along by the wave is spared when it bursts at a wall behind them: it strikes everybody only once. */
    public boolean hasStruck(Entity entity) {
        return this.struck.contains(entity.getId());
    }

    private boolean canStrike(LivingEntity target) {
        if (target == this.thor || !target.isAlive() || target.isSpectator() || this.struck.contains(target.getId())
                || this.thor != null && hasTeammate(this.thor, target)) {
            return false;
        }
        // The box that was searched is wider than the wave when it runs diagonally.
        double x = target.getX() - this.getX();
        double z = target.getZ() - this.getZ();
        return Math.abs(x * this.direction.z - z * this.direction.x) <= HALF_WIDTH + target.getBbWidth() / 2.0D;
    }

    private DamageSource damageSource() {
        return new RedAttackDamage(this, this.thor);
    }

    /** Breaks a hole into the wall in front of it, with everything that belongs to it: rubble, lightning, thunder. */
    private void burst() {
        this.level.broadcastEntityEvent(this, BURST);
        Vec3 middle = this.position().add(0.0D, 1.0D, 0.0D);
        if (this.level instanceof ServerLevel serverLevel) {
            BlockState wall = this.wallAhead();
            if (wall.getRenderShape() != RenderShape.INVISIBLE) {
                serverLevel.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, wall), middle.x, middle.y, middle.z, 70, 0.7D, 0.8D, 0.7D, 0.35D);
            }
        }
        ImpactBurst.send(this.level, DRParticles.THUNDER_BURST.get(), middle, this.direction.reverse());
        ThorLightningTrap.showBolt(this.level, this.position(), false);
        float power = DivineRelicsCommonConfig.THOR_SHOCKWAVE_EXPLOSION.get().floatValue();
        if (power > 0.0F) {
            // Thor is its source, so it does not hurt himself when he stands right in front of the wall.
            boolean breaksBlocks = ForgeEventFactory.getMobGriefingEvent(this.level, this.thor);
            this.level.explode(this.thor, this.damageSource(), new IntoTheWall(this.blockPosition().getY()), middle.x, middle.y, middle.z, power, false,
                    breaksBlocks ? Explosion.BlockInteraction.DESTROY : Explosion.BlockInteraction.NONE);
        }
    }

    /** Tears a real hole into a wall of stone, but not a crater into the ground in front of it. Obsidian still holds. */
    private static final class IntoTheWall extends ExplosionDamageCalculator {
        private static final float RESISTANCE = 0.25F;
        private final int bottom;

        private IntoTheWall(int bottom) {
            this.bottom = bottom;
        }

        @Override
        public Optional<Float> getBlockExplosionResistance(Explosion explosion, BlockGetter level, BlockPos pos, BlockState state, FluidState fluid) {
            return super.getBlockExplosionResistance(explosion, level, pos, state, fluid).map(resistance -> resistance * RESISTANCE);
        }

        @Override
        public boolean shouldBlockExplode(Explosion explosion, BlockGetter level, BlockPos pos, BlockState state, float power) {
            return pos.getY() >= this.bottom;
        }
    }

    /** What the wall it ran against is made of. */
    private BlockState wallAhead() {
        Vec3 inside = this.position().add(this.direction.scale(SPEED / STEPS));
        BlockPos pos = new BlockPos(inside.x, inside.y + 1.01D, inside.z);
        BlockState state = this.level.getBlockState(pos);
        return state.isAir() ? this.level.getBlockState(pos.below()) : state;
    }

    // ---------------------------------------------------------------- what the players see

    private void tickEffects(Vec3 before) {
        double[] last = this.oldGround;
        this.oldGround = this.ground;
        this.ground = last;
        for (int i = 0; i < COLUMNS; i++) {
            double aside = this.aside(i);
            double height = GroundSurface.at(this.level, this.getX() - this.direction.z * aside, this.getZ() + this.direction.x * aside, this.getY(), 1.0D, DOWN);
            this.ground[i] = Double.isInfinite(height) ? this.getY() : height;
        }
        if (this.trail.isEmpty()) {
            System.arraycopy(this.ground, 0, this.oldGround, 0, COLUMNS);
            this.trail.addFirst(before);
        }
        this.trail.addFirst(this.position());
        if (this.trail.size() > TRAIL_TICKS) {
            this.trail.removeLast();
        }
        this.level.addParticle(DRParticles.THOR_WAVE.get(), true, this.getX(), this.getY(), this.getZ(), this.direction.x * HALF_WIDTH, 0.0D, this.direction.z * HALF_WIDTH);
    }

    /** How far from its middle one of its columns is, to the left (negative) or right. */
    public double aside(int column) {
        return HALF_WIDTH * (2.0D * column / (COLUMNS - 1) - 1.0D);
    }

    public double groundAt(int column, float partialTick) {
        return this.oldGround[column] + (this.ground[column] - this.oldGround[column]) * partialTick;
    }

    /** Where it was in the last ticks, the latest place first. */
    public Deque<Vec3> trail() {
        return this.trail;
    }

    public Vec3 direction() {
        return this.direction;
    }

    /** 1 while it runs, then down to 0. */
    public float strength(float partialTick) {
        return this.over < 0 ? 1.0F : Math.max(0.0F, 1.0F - (this.over + partialTick) / FADE_TICKS);
    }

    @Override
    public void handleEntityEvent(byte event) {
        if (event == BURST) {
            this.over = 0;
        } else {
            super.handleEntityEvent(event);
        }
    }

    /** The game would stop drawing something so small after 30 blocks. */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96.0D * 96.0D;
    }

    // ---------------------------------------------------------------- what every entity needs

    @Override
    public Packet<?> getAddEntityPacket() {
        // The usual direction in this message is rounded to more than a degree, far too coarse for a long way.
        return new ClientboundAddEntityPacket(this, Float.floatToRawIntBits(this.getYRot()));
    }

    @Override
    public void recreateFromPacket(ClientboundAddEntityPacket packet) {
        super.recreateFromPacket(packet);
        float yaw = Float.intBitsToFloat(packet.getData());
        this.setYRot(yaw);
        this.direction = Vec3.directionFromRotation(0.0F, yaw);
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
