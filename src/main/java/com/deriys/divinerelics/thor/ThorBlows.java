package com.deriys.divinerelics.thor;

import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.entities.ai.thor.ThorAttackState;
import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.init.DRParticles;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;

import static com.deriys.divinerelics.entities.entity.ThrownMjolnir.*;

/**
 * What a client shows of Thor's blows, at the moment at which they land in the animation. The client knows which attack is on and since
 * when, so the server does not have to send anything for them.
 */
public final class ThorBlows {
    /** How long lightning runs over him after his landing. */
    private static final int CRACKLE_TICKS = 34;
    /** When more ticks than this were missed at once, the blows in them are not made up for. */
    private static final int LONGEST_GAP = 5;
    /** So far to his left each of the four blows lands with which he calls the lightning. */
    private static final double[] LIGHTNING_BLOWS = {0.4D, -0.3D, 0.53D, 0.0D};

    private final ThorEntity thor;
    /** The attack whose effects are being shown, and up to which of its ticks they have been. */
    private int shownAttack = Integer.MIN_VALUE;
    private int shownTick;
    /** The fall for which the flash up in the sky has been shown. */
    private int skyOpenedFor = Integer.MIN_VALUE;

    public ThorBlows(ThorEntity thor) {
        this.thor = thor;
    }

    /** Every tick, on the client. */
    public void tick() {
        ThorAttackState state = thor.getAttackState();
        if (!thor.isAttacking() || state == ThorAttackState.NONE || !thor.isAlive()) {
            return; // when he dies, his animation still goes on for a moment, but his blows do nothing any more
        }
        int tick = (int) thor.level.getGameTime() - thor.getAttackStartTime();
        if (this.shownAttack != thor.getAttackStartTime() || tick - this.shownTick > LONGEST_GAP) {
            this.shownAttack = thor.getAttackStartTime();
            this.shownTick = tick - 1; // what happened before he could be seen is not made up for, or all of it would burst out at once
        }
        // The clock of a client sometimes jumps by a tick; no blow may be left out or shown twice because of that.
        while (this.shownTick < Math.min(tick, state.getDurationTicks())) {
            this.showBlow(state, ++this.shownTick);
        }
    }

    private void showBlow(ThorAttackState state, int tick) {
        Vec3 forward = Vec3.directionFromRotation(0.0F, thor.yBodyRot);
        if (state == ThorAttackState.ARRIVAL) {
            int ticksLeft = state.getImpactTick() - tick;
            if (ticksLeft > 0) {
                this.showFall(ticksLeft);
            } else if (ticksLeft > -CRACKLE_TICKS) {
                thor.level.addParticle(DRParticles.THOR_CRACKLE.get(), true, thor.getX(), thor.getY(), thor.getZ(), 1.0D + (double) ticksLeft / CRACKLE_TICKS, 0.0D, 0.0D);
            }
        }
        if ((state == ThorAttackState.SHOCKWAVE || state == ThorAttackState.LIGHTNING_ATTACK) && tick == state.getImpactTick() - 14) {
            thor.level.addParticle(DRParticles.THOR_WARNING.get(), true, thor.getX(), thor.getY() + 1.7D, thor.getZ(), 0.0D, 0.0D, 0.0D);
        }
        if (!state.hitsAt(tick)) {
            return;
        }
        switch (state) {
            case MELEE_ATTACK, MELEE_ATTACK_LEFT, MELEE_ATTACK_RIGHT -> this.burst(DRParticles.THOR_STRIKE.get(), forward, 1.9D, 1.4D, 1.0D);
            case LEG_ATTACK -> {
                for (int i = 0; i < 8; i++) {
                    thor.level.addParticle(ParticleTypes.CLOUD, thor.getX() + forward.x * 1.8D, thor.getY() + 1.4D, thor.getZ() + forward.z * 1.8D,
                            forward.x * 0.2D + 0.12D * thor.getRandom().nextGaussian(), 0.08D * thor.getRandom().nextGaussian(), forward.z * 0.2D + 0.12D * thor.getRandom().nextGaussian());
                }
            }
            case CLAP_ATTACK -> this.burst(DRParticles.THOR_CLAP.get(), forward, 1.35D, 1.65D, DivineRelicsCommonConfig.THOR_CLAP_RADIUS.get());
            case GROUND_ATTACK -> this.burst(DRParticles.THOR_QUAKE.get(), forward, 1.5D, 0.05D, DivineRelicsCommonConfig.THOR_GROUND_RADIUS.get());
            case LIGHTNING_ATTACK -> {
                int blow = state.hitNumber(tick);
                double reach = blow == LIGHTNING_BLOWS.length - 1 ? 3.5D : 2.6D; // the last one is the hardest
                double left = LIGHTNING_BLOWS[blow];
                thor.level.addParticle(DRParticles.THOR_SLAM.get(), true, thor.getX() + forward.x * 1.4D + forward.z * left, thor.getY() + 0.05D,
                        thor.getZ() + forward.z * 1.4D - forward.x * left, forward.x * reach, 0.0D, forward.z * reach);
            }
            case SHOCKWAVE -> this.burst(DRParticles.THOR_SLAM.get(), forward, 1.0D, 0.05D, 1.6D);
            case ARRIVAL -> this.burst(DRParticles.THOR_LANDING.get(), forward, 1.2D, 0.05D, ThorEntity.LANDING_REACH);
            default -> {
            }
        }
    }

    private void showFall(int ticksLeft) {
        Vec3 middle = thor.position().add(0.0D, 1.6D, 0.0D);
        Vec3 place = middle.add(ThorFall.offset(ticksLeft, thor.getYRot()));
        if (this.skyOpenedFor != thor.getAttackStartTime()) {
            this.skyOpenedFor = thor.getAttackStartTime();
            if (ticksLeft > ThorFall.TICKS - LONGEST_GAP) { // not for somebody who only comes when he is almost down
                thor.level.addParticle(DRParticles.THOR_FALL.get(), true, place.x, place.y, place.z, 0.0D, 0.0D, 0.0D);
            }
        }
        Vec3 way = middle.add(ThorFall.offset(ticksLeft - 1, thor.getYRot())).subtract(place);
        thor.level.addParticle(DRParticles.THOR_FALL.get(), true, place.x, place.y, place.z, way.x, way.y, way.z);
    }

    private void burst(ParticleOptions effect, Vec3 forward, double ahead, double height, double reach) {
        thor.level.addParticle(effect, true, thor.getX() + forward.x * ahead, thor.getY() + height, thor.getZ() + forward.z * ahead, forward.x * reach, 0.0D, forward.z * reach);
    }
}
