package com.deriys.divinerelics.miniboss.hateful;

import com.deriys.divinerelics.blades.Turn;
import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback.OnShield;
import com.deriys.divinerelics.miniboss.BossBlow;
import com.deriys.divinerelics.miniboss.BossColor;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossSounds;
import com.deriys.divinerelics.miniboss.BossStats;
import com.deriys.divinerelics.miniboss.BossStreak;
import com.deriys.divinerelics.miniboss.MiniBoss;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeConfigSpec;
import org.jetbrains.annotations.NotNull;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** A furious draugr with two burning axes: fast, close, and never still for long. */
public class Hateful extends MiniBoss {
    /** So many blocks a second its feet walk in the animation. */
    private static final double WALK = 2.5D;
    /** She roars when so much of her health is left, once each. */
    private static final double[] ROARS_AT = {0.6D, 0.3D};
    /** She steps after her enemy with her blows, but no closer than this, or she would walk through them and strike the air behind. */
    private static final double STEPS_UP_TO = 0.5D;
    /** Whoever is so close is struck by her axes, except behind her back. */
    private static final double UP_CLOSE = 0.9D;
    private static final double UP_CLOSE_ASIDE = 110.0D;
    /** The slam less far: no shield stops it, and whoever sprints aside has to get away. */
    private static final double UP_CLOSE_SLAM = 0.6D;
    /** The fire of the slam and of the fan begins this far ahead of her middle. */
    private static final double FIRE_FROM = 0.6D;
    /** How far the two outer tongues of the fan are turned away from the middle one, in degrees. */
    private static final float FAN = 24.0F;
    /** Her dash ends so many blocks in front of her enemy. */
    private static final double DASH_STOPS = 1.3D;
    /** An enemy who is only far above or below her is not worth a dash: so many blocks they have to be away on the ground. */
    private static final double DASH_LEAST = 3.0D;
    /**
     * She only dashes at somebody she is facing, up to so many degrees, and when she has kept her direction for so many ticks: walking she can turn all at once, but a client only sees
     * it that much later, and there she would rush off to the side.
     */
    private static final float DASH_AIM = 10.0F;
    private static final int DASH_STEADY = 6;
    /** From tick to tick she is fast enough to run somebody over, if they are so close to her. */
    private static final int[] DASH_STRIKES = {3, 10};
    private static final double DASH_WIDE = 0.4D;

    /** How often she has roared. Afterwards she burns everywhere. */
    private static final EntityDataAccessor<Byte> ROARS = SynchedEntityData.defineId(Hateful.class, EntityDataSerializers.BYTE);
    /** How far the burst of the roar that is on will reach, so that everybody sees the same ring. */
    private static final EntityDataAccessor<Float> BURST = SynchedEntityData.defineId(Hateful.class, EntityDataSerializers.FLOAT);

    /** Server: how much of the longest way her dash goes this time, and whom it has struck already. */
    private double dash;
    private final Set<Integer> runOver = new HashSet<>();
    /** Server: whether her last attack was a roar. */
    private boolean hasJustRoared;
    /** Server: the direction she has kept until now, and since which age. */
    private float steadyYaw;
    private int steadySince;

    public Hateful(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.maxUpStep = 1.0F; // nothing in her movements looks like a jump, and a dash must not end at the first step
        // Fire does her no harm, but Minecraft lets every mob walk round burning ground, and her own crust burns
        this.setPathfindingMalus(BlockPathTypes.DANGER_FIRE, 0.0F);
        this.setPathfindingMalus(BlockPathTypes.DAMAGE_FIRE, 0.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return HatefulSettings.STATS.attributes(WALK);
    }

    @Override
    protected @NotNull PathNavigation createNavigation(@NotNull Level level) {
        return new HatefulWay(this, level);
    }

    @Override
    public String getBossName() {
        return "hateful";
    }

    @Override
    public List<BossMove> getMoves() {
        return HatefulMoves.ALL;
    }

    @Override
    protected BossStats getStats() {
        return HatefulSettings.STATS;
    }

    // ---------------------------------------------------------------- her fury

    /** How often she has roared: 0 while she is still calm. */
    public int getRoars() {
        return this.entityData.get(ROARS);
    }

    /** How often she should have, with the health she has left. */
    private int roarsDue() {
        int due = 0;
        for (double part : ROARS_AT) {
            due += this.getHealth() <= this.getMaxHealth() * part ? 1 : 0;
        }
        return due;
    }

    /** How far the burst of her roar reaches. */
    public float getBurst() {
        return this.entityData.get(BURST);
    }

    /** When it is time for her roar, that is what comes next, and it never comes otherwise. If two are due at once, she attacks once in between. */
    @Override
    protected boolean canBegin(BossMove move, LivingEntity target) {
        boolean roars = this.roarsDue() > this.getRoars() && !this.hasJustRoared;
        return (move == HatefulMoves.ROAR) == roars && (move != HatefulMoves.DASH || this.canDashAt(target));
    }

    @Override
    public List<BossStreak> getStreaks() {
        return HatefulMoves.STREAKS;
    }

    /** Her roar does not wait. */
    @Override
    protected boolean keepsStreak() {
        return this.roarsDue() <= this.getRoars();
    }

    private boolean canDashAt(LivingEntity target) {
        Vec3 way = target.position().subtract(this.position());
        float aside = Mth.degreesDifferenceAbs(this.getYRot(), Turn.minecraftYaw(way.x, way.z));
        return this.wayTo(target) >= DASH_LEAST && aside <= DASH_AIM && this.tickCount - this.steadySince >= DASH_STEADY;
    }

    @Override
    public void tick() {
        super.tick();
        if (Mth.degreesDifferenceAbs(this.getYRot(), this.steadyYaw) > DASH_AIM) {
            this.steadyYaw = this.getYRot();
            this.steadySince = this.tickCount;
        }
    }

    /** How far it is to somebody over the ground, from body to body. */
    private double wayTo(LivingEntity target) {
        return target.position().subtract(this.position()).horizontalDistance() - (this.getBbWidth() + target.getBbWidth()) / 2.0D;
    }

    /** The angrier she is, the shorter she waits, and out of her dash she strikes at once. The attacks themselves keep their length. */
    @Override
    protected int breathe() {
        if (this.getMove() == HatefulMoves.DASH) {
            return 0;
        }
        return (int) Math.round(super.breathe() * Math.pow(HatefulSettings.RAGE_PAUSE.get(), this.getRoars()));
    }

    // ---------------------------------------------------------------- her attacks

    @Override
    protected void during(BossMove move, int tick) {
        if (tick == 0) {
            this.hasJustRoared = move == HatefulMoves.ROAR;
        }
        if (move == HatefulMoves.ROAR && tick == 0) {
            this.entityData.set(ROARS, (byte) Math.min(this.getRoars() + 1, ROARS_AT.length));
            this.entityData.set(BURST, HatefulSettings.ROAR_RADIUS.get().floatValue());
        } else if (move == HatefulMoves.DASH) {
            if (tick == 0) {
                this.beginDash();
            }
            if (tick >= DASH_STRIKES[0] && tick <= DASH_STRIKES[1]) {
                this.runOver();
            }
        }
    }

    @Override
    protected double stride(BossMove move) {
        if (move == HatefulMoves.DASH) {
            return this.dash;
        }
        LivingEntity target = this.getMoveTarget();
        return target != null && target.isAlive() && this.distanceBetweenBodies(target) < STEPS_UP_TO ? 0.0D : 1.0D;
    }

    private void beginDash() {
        LivingEntity target = this.getMoveTarget();
        double longest = HatefulMoves.DASH.ahead(HatefulMoves.DASH.getDuration());
        this.dash = target == null ? 1.0D : Mth.clamp(this.wayTo(target) - DASH_STOPS, 0.0D, longest) / longest;
        this.runOver.clear();
    }

    /** Whoever stands in the way of her dash is pushed aside, to the side they stand on. */
    private void runOver() {
        for (LivingEntity victim : this.level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(DASH_WIDE, 0.0D, DASH_WIDE), victim -> victim != this)) {
            if (this.runOver.add(victim.getId())) {
                Vec3 forward = this.forward();
                Vec3 way = victim.position().subtract(this.position());
                double side = way.z * forward.x - way.x * forward.z < 0.0D ? -1.0D : 1.0D;
                BossBlow.of(this, HatefulSettings.DASH_DAMAGE.get()).onShield(OnShield.HOLDS, 0.5D).throwing(0.6D, 1.2D * side, 0.2D).one(victim);
            }
        }
    }

    @Override
    public BossColor getColor() {
        return BossColor.RED;
    }

    @Override
    protected void strike(BossMove move, int hit) {
        if (move == HatefulMoves.FLURRY) {
            this.flurry(hit);
        } else if (move == HatefulMoves.CLEAVE) { // the left axe comes round from behind her, the right one from above
            BossBlow blow = BossBlow.of(this, HatefulSettings.CLEAVE_DAMAGE.get()).upClose(UP_CLOSE, UP_CLOSE_ASIDE);
            if (hit == 0) { // not far, or the second axe would only find air
                blow.from(BossBlow.From.LEFT).throwing(0.6D, 0.7D, 0.15D).swing(2.4D, -110.0D, 70.0D);
            } else {
                blow.from(BossBlow.From.ABOVE).throwing(1.8D, -0.6D, 0.4D).swing(2.3D, -45.0D, 50.0D);
            }
        } else if (move == HatefulMoves.SLAM) {
            this.slam();
        } else if (move == HatefulMoves.SPIN) {
            BossBlow.of(this, HatefulSettings.SPIN_DAMAGE.get()).from(BossBlow.From.LEFT).red().round().throwing(2.1D, 2.1D, 0.5D).swing(2.9D, -180.0D, 180.0D);
        } else if (move == HatefulMoves.WAVE) {
            HatefulFire.Blow blow = new HatefulFire.Blow(HatefulSettings.WAVE_DAMAGE.get(), HatefulSettings.AXES_BURN.get(), 1.8D, 0.4D, false, this.isLastBlow(), new HashSet<>());
            BossSounds.play(this.level, this.place(FIRE_FROM, 0.0D, 0.0D), "hateful", "flames_start", 2.5F);
            for (float turned : new float[]{-FAN, 0.0F, FAN}) {
                HatefulFire.launch(this, this.place(FIRE_FROM, 0.0D, 0.0D), this.getYRot() + turned, HatefulSettings.WAVE_RANGE.get(), 0, blow);
            }
        } else if (move == HatefulMoves.ROAR) {
            BossBlow.of(this, HatefulSettings.ROAR_DAMAGE.get()).red().throwing(5.0D, 0.0D, 0.9D).burst(this.position(), this.getBurst());
        }
    }

    /** From right to left, again from right to left but wider, and both axes straight down. */
    private void flurry(int hit) {
        BossBlow blow = BossBlow.of(this, HatefulSettings.FLURRY_DAMAGE.get()).onShield(OnShield.HOLDS, 0.5D).also(victim -> burn(victim, HatefulSettings.AXES_BURN))
                .upClose(UP_CLOSE, UP_CLOSE_ASIDE);
        if (hit == 0) { // the first two do not throw far, or the next axe would only find air
            blow.throwing(0.4D, -0.4D, 0.1D).swing(2.2D, -45.0D, 60.0D);
        } else if (hit == 1) {
            blow.throwing(0.4D, -0.6D, 0.1D).swing(2.4D, -75.0D, 100.0D);
        } else {
            blow.throwing(2.0D, 0.0D, 0.4D).strip(0.0D, 2.8D, 0.8D);
        }
    }

    private void slam() {
        Set<Integer> struck = new HashSet<>();
        BossBlow.of(this, HatefulSettings.SLAM_DAMAGE.get()).red().also(victim -> burn(victim, HatefulSettings.SLAM_BURNS)).throwing(2.2D, 0.0D, 0.5D)
                .upClose(UP_CLOSE_SLAM, UP_CLOSE_ASIDE).strip(0.0D, 2.9D, 1.0D)
                .forEach(victim -> struck.add(victim.getId()));
        BossSounds.play(this.level, this.place(FIRE_FROM, 0.0D, 0.0D), "hateful", "flames_start", 2.5F);
        HatefulFire.launch(this, this.place(FIRE_FROM, 0.0D, 0.0D), this.getYRot(), HatefulSettings.FIRE_LINE_RANGE.get(), BossMove.ticks(HatefulSettings.GROUND_BURNS.get()),
                new HatefulFire.Blow(HatefulSettings.FIRE_LINE_DAMAGE.get(), HatefulSettings.SLAM_BURNS.get(), 2.2D, 0.4D, true, this.isLastBlow(), struck));
    }

    private static void burn(LivingEntity victim, ForgeConfigSpec.DoubleValue seconds) {
        victim.setSecondsOnFire((int) Math.round(seconds.get()));
    }

    // ---------------------------------------------------------------- saving

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(ROARS, (byte) 0);
        this.entityData.define(BURST, 0.0F);
    }

    @Override
    public void addAdditionalSaveData(@NotNull CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("Roars", (byte) this.getRoars());
    }

    @Override
    public void readAdditionalSaveData(@NotNull CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(ROARS, tag.getByte("Roars"));
        this.entityData.set(BURST, HatefulSettings.ROAR_RADIUS.get().floatValue()); // she may be in the middle of a roar
        this.hasJustRoared = this.getMove() == HatefulMoves.ROAR;
    }
}
