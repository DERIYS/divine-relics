package com.deriys.divinerelics.boss.sigrun;

import com.deriys.divinerelics.boss.sigrun.SigrunBody.Place;
import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback.OnShield;
import com.deriys.divinerelics.miniboss.BossBlow;
import com.deriys.divinerelics.miniboss.BossMove;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;
import java.util.function.Predicate;

/** The blows of her wings and her scythe: when which of them goes where, and what it does to whoever it goes through. */
final class SigrunBlades {
    /**
     * A weapon that goes through whoever is in its way: straight lines from one place of it to others.
     *
     * @param thick  how close to the line somebody is struck
     * @param sooner so many ticks before the moment of the blow it is there already, and until {@link #LATER} after it
     */
    private record Cut(BossMove move, int blow, int sooner, double thick, Place from, Place... to) {
        private boolean isOn(int tick) {
            int moment = this.move.getHit(this.blow);
            return tick >= moment - this.sooner && tick < moment + LATER;
        }
    }

    private static final int LATER = 2;
    /** Swung from the side a wing covers more than when it is thrust forward. Whoever jumps aside from her lunge must not be caught by its rim. */
    private static final double WIDE = 0.35D;
    private static final double NARROW = 0.2D;
    /** Between her body and theirs, in blocks. */
    private static final double BRUSHES = 0.5D;
    private static final List<Cut> CUTS = List.of(
            new Cut(SigrunMoves.WING_COMBO, 0, 2, WIDE, Place.RIGHT_WRIST, Place.RIGHT_LONG, Place.RIGHT_SHORT),
            new Cut(SigrunMoves.WING_COMBO, 1, 2, WIDE, Place.LEFT_WRIST, Place.LEFT_LONG, Place.LEFT_SHORT),
            new Cut(SigrunMoves.WING_COMBO, 2, 2, WIDE, Place.RIGHT_WRIST, Place.RIGHT_LONG, Place.RIGHT_SHORT),
            new Cut(SigrunMoves.WING_SPEAR, 0, 1, NARROW, Place.LEFT_WRIST, Place.LEFT_LONG, Place.LEFT_SHORT),
            // Both wings close in from the sides before that: whoever jumps aside late must not be caught by them.
            new Cut(SigrunMoves.LUNGE, 0, 0, NARROW, Place.RIGHT_WRIST, Place.RIGHT_LONG, Place.RIGHT_SHORT),
            new Cut(SigrunMoves.LUNGE, 0, 0, NARROW, Place.LEFT_WRIST, Place.LEFT_LONG, Place.LEFT_SHORT),
            new Cut(SigrunMoves.SWOOP, 0, 1, NARROW, Place.RIGHT_WRIST, Place.RIGHT_LONG, Place.RIGHT_SHORT),
            new Cut(SigrunMoves.SCYTHE, 0, 2, WIDE, Place.SCYTHE_HEEL, Place.SCYTHE_POINT),
            new Cut(SigrunMoves.SCYTHE, 1, 2, WIDE, Place.SCYTHE_HEEL, Place.SCYTHE_POINT),
            new Cut(SigrunMoves.SCYTHE, 2, 2, WIDE, Place.SCYTHE_HEEL, Place.SCYTHE_POINT));

    private SigrunBlades() {
    }

    /** Every tick of a move: whoever has been in the way of a weapon in this tick is struck. */
    static void strike(Sigrun sigrun, BossMove move, int tick) {
        for (Cut cut : CUTS) {
            if (cut.move == move && cut.isOn(tick)) {
                for (Place end : cut.to) {
                    blow(sigrun, move, cut.blow).through(SigrunBody.sweep(sigrun, move, tick, cut.thick, cut.from, end));
                }
            }
        }
    }

    /** In her swoop she takes along whoever is so close that her wing passes behind them. Whoever crouches is safe there as well. */
    static void brush(Sigrun sigrun) {
        blow(sigrun, SigrunMoves.SWOOP, 0).swing(BRUSHES, -180.0D, 180.0D);
    }

    /** What a blow of her wings or her scythe does to whoever it goes through. */
    private static BossBlow blow(Sigrun sigrun, BossMove move, int blow) {
        BossBlow made;
        if (move == SigrunMoves.WING_COMBO) {
            made = BossBlow.of(sigrun, (blow == 2 ? SigrunSettings.LAST_WING_BLOW_DAMAGE : SigrunSettings.WING_BLOW_DAMAGE).get()).onShield(OnShield.HOLDS, 0.5D);
            made = blow == 0 ? made.throwing(0.9D, -1.0D, 0.1D) : blow == 1 ? made.throwing(0.5D, 1.0D, 0.1D) : made.throwing(1.8D, -1.2D, 0.25D);
        } else if (move == SigrunMoves.WING_SPEAR) {
            made = BossBlow.of(sigrun, SigrunSettings.WING_SPEAR_DAMAGE.get()).onShield(OnShield.DISABLES, 0.5D).throwing(3.2D, 0.0D, 0.55D);
        } else if (move == SigrunMoves.LUNGE) {
            made = BossBlow.of(sigrun, SigrunSettings.LUNGE_DAMAGE.get()).onShield(OnShield.DISABLES, 0.5D).throwing(3.6D, 0.0D, 0.55D);
        } else if (move == SigrunMoves.SWOOP) {
            made = BossBlow.of(sigrun, SigrunSettings.SWOOP_DAMAGE.get()).onShield(OnShield.LOWERS, 0.5D).throwing(3.4D, -0.5D, 1.0D);
        } else {
            made = BossBlow.of(sigrun, (blow == 2 ? SigrunSettings.LAST_SCYTHE_DAMAGE : SigrunSettings.SCYTHE_DAMAGE).get()).onShield(OnShield.DISABLES, 0.5D);
            made = blow == 2 ? made.throwing(2.4D, -1.0D, 0.4D) : made.throwing(0.5D, 0.0D, 0.1D);
        }
        Predicate<LivingEntity> anew = sigrun.anew(blow);
        return made.whom(victim -> (move != SigrunMoves.SWOOP || !victim.isCrouching()) && anew.test(victim));
    }
}
