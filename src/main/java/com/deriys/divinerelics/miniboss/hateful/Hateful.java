package com.deriys.divinerelics.miniboss.hateful;

import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback.OnShield;
import com.deriys.divinerelics.miniboss.BossBlow;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossStats;
import com.deriys.divinerelics.miniboss.MiniBoss;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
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
    /** Between two blows she steps after her enemy: from tick to tick, and how many degrees she turns in each. */
    private static final int[][] FLURRY_STEPS = {{17, 21}, {30, 38}};
    private static final int[][] CLEAVE_STEPS = {{16, 19}};
    private static final float STEP_TURN = 7.0F;
    /** The fire of the slam and of the fan begins this far ahead of her middle. */
    private static final double FIRE_FROM = 0.6D;
    /** How far the two outer tongues of the fan are turned away from the middle one, in degrees, and for how many ticks they burn on the ground. */
    private static final float FAN = 24.0F;
    private static final int FAN_LASTS = 12;
    /** Her dash ends so many blocks in front of her enemy. */
    private static final double DASH_STOPS = 1.3D;
    /** From tick to tick she is fast enough to run somebody over, if they are so close to her. */
    private static final int[] DASH_STRIKES = {3, 10};
    private static final double DASH_WIDE = 0.4D;

    /** How often she has roared. Afterwards she burns everywhere. */
    private static final EntityDataAccessor<Byte> ROARS = SynchedEntityData.defineId(Hateful.class, EntityDataSerializers.BYTE);

    /** Server: how much of the longest way her dash goes this time, and whom it has struck already. */
    private double dash = 1.0D;
    private final Set<Integer> runOver = new HashSet<>();

    public Hateful(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return HatefulSettings.STATS.attributes(WALK);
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

    /** When it is time for her roar, that is what comes next, and it never comes otherwise. */
    @Override
    protected boolean canBegin(BossMove move, LivingEntity target) {
        return (move == HatefulMoves.ROAR) == (this.roarsDue() > this.getRoars());
    }

    /** The angrier she is, the shorter she waits. The attacks themselves keep their length. */
    @Override
    protected int breathe() {
        return (int) Math.round(super.breathe() * Math.pow(HatefulSettings.RAGE_PAUSE.get(), this.getRoars()));
    }

    // ---------------------------------------------------------------- her attacks

    @Override
    protected void during(BossMove move, int tick) {
        if (move == HatefulMoves.FLURRY) {
            this.stepAfter(FLURRY_STEPS, tick);
        } else if (move == HatefulMoves.CLEAVE) {
            this.stepAfter(CLEAVE_STEPS, tick);
        } else if (move == HatefulMoves.ROAR && tick == 0) {
            this.entityData.set(ROARS, (byte) Mth.clamp(this.roarsDue(), this.getRoars() + 1, ROARS_AT.length));
        } else if (move == HatefulMoves.DASH) {
            if (tick == 0) {
                LivingEntity target = this.getMoveTarget();
                double longest = move.ahead(move.getDuration());
                this.dash = target == null ? 1.0D : Mth.clamp(this.distanceBetweenBodies(target) - DASH_STOPS, 0.0D, longest) / longest;
                this.runOver.clear();
            }
            if (tick >= DASH_STRIKES[0] && tick <= DASH_STRIKES[1]) {
                this.runOver();
            }
        }
    }

    private void stepAfter(int[][] steps, int tick) {
        LivingEntity target = this.getMoveTarget();
        for (int[] step : steps) {
            if (target != null && tick >= step[0] && tick < step[1]) {
                this.turnTo(target.position(), STEP_TURN);
            }
        }
    }

    @Override
    protected double stride(BossMove move) {
        return move == HatefulMoves.DASH ? this.dash : 1.0D;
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
    protected void strike(BossMove move, int hit) {
        if (move == HatefulMoves.FLURRY) {
            this.flurry(hit);
        } else if (move == HatefulMoves.CLEAVE) { // the left axe comes round from behind her, the right one from above
            BossBlow blow = BossBlow.of(this, HatefulSettings.CLEAVE_DAMAGE.get());
            if (hit == 0) {
                blow.throwing(1.3D, 1.2D, 0.3D).swing(2.4D, -110.0D, 70.0D);
            } else {
                blow.throwing(1.8D, -0.6D, 0.4D).swing(2.3D, -45.0D, 50.0D);
            }
        } else if (move == HatefulMoves.SLAM) {
            this.slam();
        } else if (move == HatefulMoves.SPIN) {
            BossBlow.of(this, HatefulSettings.SPIN_DAMAGE.get()).red().throwing(2.1D, 2.1D, 0.5D).swing(2.9D, -180.0D, 180.0D);
        } else if (move == HatefulMoves.WAVE) {
            HatefulFire.Blow blow = new HatefulFire.Blow(HatefulSettings.WAVE_DAMAGE.get(), HatefulSettings.AXES_BURN.get(), 1.8D, 0.4D, false, new HashSet<>());
            for (float turned : new float[]{-FAN, 0.0F, FAN}) {
                HatefulFire.launch(this, this.place(FIRE_FROM, 0.0D, 0.0D), this.getYRot() + turned, HatefulSettings.WAVE_RANGE.get(), FAN_LASTS, blow);
            }
        } else if (move == HatefulMoves.ROAR) {
            BossBlow.of(this, HatefulSettings.ROAR_DAMAGE.get()).red().throwing(5.0D, 0.0D, 0.9D).burst(this.position(), HatefulSettings.ROAR_RADIUS.get());
        }
    }

    /** From right to left, again from right to left but wider, and both axes straight down. */
    private void flurry(int hit) {
        boolean[] parried = {false};
        BossBlow blow = BossBlow.of(this, HatefulSettings.FLURRY_DAMAGE.get()).onShield(OnShield.HOLDS, 0.5D).also(victim -> burn(victim, HatefulSettings.AXES_BURN))
                .whenParried(victim -> parried[0] = true);
        if (hit == 0) {
            blow.throwing(0.9D, -0.6D, 0.2D).swing(2.2D, -45.0D, 60.0D);
        } else if (hit == 1) {
            blow.throwing(0.7D, -1.0D, 0.2D).swing(2.4D, -75.0D, 100.0D);
        } else {
            blow.throwing(2.0D, 0.0D, 0.4D).strip(0.0D, 2.8D, 0.8D);
        }
        // A parry hurts her as well: she may be dying by now.
        if (parried[0] && this.isAlive() && this.getMove() == HatefulMoves.FLURRY) {
            this.stagger();
        }
    }

    private void slam() {
        Set<Integer> struck = new HashSet<>();
        BossBlow.of(this, HatefulSettings.SLAM_DAMAGE.get()).red().also(victim -> burn(victim, HatefulSettings.SLAM_BURNS)).throwing(2.2D, 0.0D, 0.5D).strip(0.0D, 2.9D, 0.9D)
                .forEach(victim -> struck.add(victim.getId()));
        HatefulFire.launch(this, this.place(FIRE_FROM, 0.0D, 0.0D), this.getYRot(), HatefulSettings.FIRE_LINE_RANGE.get(), BossMove.ticks(HatefulSettings.GROUND_BURNS.get()),
                new HatefulFire.Blow(HatefulSettings.FIRE_LINE_DAMAGE.get(), HatefulSettings.SLAM_BURNS.get(), 2.2D, 0.4D, true, struck));
    }

    private static void burn(LivingEntity victim, ForgeConfigSpec.DoubleValue seconds) {
        victim.setSecondsOnFire((int) Math.round(seconds.get()));
    }

    // ---------------------------------------------------------------- saving

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(ROARS, (byte) 0);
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
    }
}
