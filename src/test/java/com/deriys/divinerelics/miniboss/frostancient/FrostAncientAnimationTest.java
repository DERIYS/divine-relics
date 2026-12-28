package com.deriys.divinerelics.miniboss.frostancient;

import com.deriys.divinerelics.miniboss.BossMove;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** What the server knows about his body by heart has to fit what one sees: his open core, and which way his chest points. */
class FrostAncientAnimationTest {
    /** The stone below his core has come so far off its place when one can see into him, in units of the model. */
    private static final double OPEN = 6.0D;

    private final FrostPose pose = new FrostPose();

    FrostAncientAnimationTest() throws Exception {
    }

    /** FA-3: the core is open for the fight exactly as long as it is open in the animation. */
    @Test
    void hisCoreIsOpenWhenOneCanSeeIt() {
        for (BossMove move : FrostAncientMoves.ALL) {
            if (move.getName().equals(BossMove.INTRO) || move.getName().equals(BossMove.DEATH)) {
                continue; // he cannot be hurt then
            }
            for (int tick = 0; tick < move.getDuration(); tick++) {
                double moved = this.pose.moved(move.getName(), "plate_low", tick / 20.0D);
                if (Math.abs(moved - OPEN) > 1.0D) { // half open may be either
                    assertEquals(moved > OPEN, FrostCore.isOpen(move, tick), "his core at tick " + tick + " of " + move + ", the stone has moved by " + moved);
                }
            }
        }
    }

    /** FA-6: the beam that hurts begins at his core and goes where his chest points. */
    @Test
    void theBeamGoesWhereHisChestPoints() {
        for (int tick = FrostBeam.BEGINS; tick <= FrostBeam.ENDS; tick++) {
            double[] core = this.pose.at("beam", "core", 0.0D, 50.0D, -8.0D, tick / 20.0D);
            double[] chest = this.pose.at("beam", "chest", 0.0D, 50.0D, -8.0D, tick / 20.0D);
            double[] ahead = this.pose.at("beam", "chest", 0.0D, 50.0D, -40.0D, tick / 20.0D);
            double right = ahead[0] - chest[0];
            double up = ahead[1] - chest[1];
            double behind = ahead[2] - chest[2];
            assertEquals(-core[2], FrostBeam.number(1, tick), 0.05D, "core ahead at tick " + tick);
            assertEquals(core[0], FrostBeam.number(2, tick), 0.05D, "core to his right at tick " + tick);
            assertEquals(core[1], FrostBeam.number(3, tick), 0.05D, "core up at tick " + tick);
            assertEquals(Math.toDegrees(Math.atan2(-right, -behind)), FrostBeam.number(4, tick), 1.5D, "degrees to his left at tick " + tick);
            assertEquals(Math.toDegrees(Math.asin(up / 2.0D)), FrostBeam.number(5, tick), 1.0D, "degrees up at tick " + tick);
        }
    }
}
