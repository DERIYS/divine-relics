package com.deriys.divinerelics.entities.client.motosignir;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.blades.Turn;
import com.deriys.divinerelics.entities.client.PlayerPose;
import com.deriys.divinerelics.entities.client.WeaponGrip;
import com.deriys.divinerelics.motosignir.SoundWave;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * The strike of Motosignir through one's own eyes. Both arms are drawn back and swing towards each other, and up to the hit they only get faster. There the fork stops dead and the other
 * arm is knocked away, and then the fork bounces off. Everything is meant for a fork in the right hand; places and directions are to the right, up and ahead of the eyes. The numbers come from the demo that the user approved
 * (blockbench/remodel/motosignir/blows.js).
 */
@OnlyIn(Dist.CLIENT)
final class OwnStrike {
    private static final double HITS = SoundWave.STRIKES;
    /** So long the fork stands still after the hit, and so long it needs from there to come to rest. */
    private static final double STOPS = 0.8D;
    private static final double RESTS = 9.5D;
    /** Over after so many ticks. */
    static final double LENGTH = HITS + STOPS + RESTS;

    /** The fork is drawn back until then. The fist sets off for the hit a little before the wrist follows. */
    private static final double RAISED_AFTER = 2.6D;
    private static final double SWINGS = 2.7D;
    private static final double WRIST_FOLLOWS = 3.0D;
    private static final Vec3 RAISED = new Vec3(0.88D, -0.26D, 0.98D);
    private static final Turn RAISED_TURN = turn(new Vec3(0.44D, 0.84D, -0.22D), new Vec3(0.88D, -0.46D, 0.0D));
    /** So that the prongs lie on the other forearm. */
    private static final Vec3 HIT = new Vec3(0.5485D, -0.2426D, 0.6364D);
    private static final Turn HIT_TURN = turn(new Vec3(-0.96D, 0.2D, 0.14D), new Vec3(0.1363D, 0.9168D, -0.3754D));
    /** The fist does not swing in a straight line. */
    private static final Vec3 ARC = new Vec3(0.08D, 0.08D, 0.0D);
    /** How far the fork still gives way after the hit, and where it bounces to on its way home. */
    private static final Vec3 PRESSED = new Vec3(0.02D, -0.02D, 0.0D);
    private static final Vec3 BOUNCES = new Vec3(0.24D, 0.06D, -0.06D);
    /** In degrees. */
    private static final double SHIVERS = 5.0D;

    /** The other fist: out of the picture, at the hit, how far it swings to get there, and how far it is knocked away. */
    private static final Vec3 OUT = new Vec3(-0.62D, -1.35D, 0.6D);
    private static final Vec3 STRUCK_FIST = new Vec3(0.06D, -0.1D, 1.02D);
    private static final Vec3 MEETS = new Vec3(0.46D, 0.22D, 0.06D);
    private static final Vec3 KNOCKED = new Vec3(-0.38D, -0.12D, -0.04D);
    private static final double FIST_IS_UP = 2.4D;
    private static final double FIST_LEAVES = 6.7D;
    private static final double FIST_IS_GONE = 10.0D;
    /** Lower than that it is out of the picture. */
    private static final double OUT_OF_SIGHT = -1.1D;

    /** Where the prongs meet the forearm: to the right, up and towards the eyes, as the game counts in the own view. */
    static final Vec3 SPARKS = towardsEyes(HIT).add(HIT_TURN.apply(0.0D, 0.62D, 0.0D));

    private OwnStrike() {
    }

    /**
     * Where the fork is.
     *
     * @param rest  where the game holds it when nothing happens; there the strike begins and ends
     * @param ticks since the click
     */
    static WeaponGrip fork(WeaponGrip rest, double ticks, boolean leftHanded) {
        if (leftHanded) {
            return mirrored(fork(mirrored(rest), ticks, false));
        }
        return ticks < HITS ? swinging(rest, ticks) : bouncing(rest, ticks - HITS);
    }

    private static WeaponGrip mirrored(WeaponGrip grip) {
        return WeaponGrip.of(PlayerPose.mirrored(grip.place(), true), grip.turn().mirrored(), grip.size());
    }

    private static WeaponGrip swinging(WeaponGrip rest, double ticks) {
        double swing = rush(ticks, SWINGS, HITS, 2.2D);
        Vec3 raised = rest.place().lerp(towardsEyes(RAISED), Curves.smooth(rush(ticks, 0.0D, RAISED_AFTER, 0.85D)));
        Turn raisedTurn = rest.turn().evenly(RAISED_TURN, Curves.smooth(rush(ticks, 0.3D, RAISED_AFTER + 0.5D, 0.9D)));
        return WeaponGrip.of(raised.lerp(towardsEyes(HIT), swing).add(towardsEyes(ARC).scale(Math.sin(Math.PI * swing))), raisedTurn.evenly(HIT_TURN, rush(ticks, WRIST_FOLLOWS, HITS, 2.1D)), rest.size());
    }

    private static WeaponGrip bouncing(WeaponGrip rest, double sinceHit) {
        double free = Math.max(0.0D, sinceHit - STOPS);
        double thrown = free / 1.3D;
        Vec3 place = towardsEyes(HIT).lerp(rest.place(), rebound(free, 1.9D, 0.52D, RESTS))
                .add(towardsEyes(BOUNCES).scale(thrown * Math.exp(1.0D - thrown) * (1.0D - Curves.smooth((free - 6.0D) / 4.0D))))
                .add(towardsEyes(PRESSED).scale(Math.exp(-free / 0.8D) * (1.0D - Math.exp(-6.0D * sinceHit))));
        double shivers = SHIVERS * Math.exp(-sinceHit / 1.7D) * Math.sin(5.2D * sinceHit) * (1.0D - Curves.smooth((sinceHit - 6.0D) / 3.0D));
        return WeaponGrip.of(place, Turn.z(-shivers).times(HIT_TURN.evenly(rest.turn(), rebound(free, 1.65D, 0.6D, 9.0D))), rest.size());
    }

    /** The other fist: to the right, up and ahead of the eyes. */
    static Vec3 otherFist(double ticks) {
        Vec3 up = OUT.lerp(STRUCK_FIST.subtract(MEETS), Curves.smooth(rush(ticks, 0.0D, FIST_IS_UP, 0.8D)));
        Vec3 fist = up.add(MEETS.scale(rush(ticks, SWINGS, HITS, 2.0D))).add(KNOCKED.scale(knock(ticks - HITS)));
        return fist.lerp(OUT, Curves.smooth((ticks - FIST_LEAVES) / (FIST_IS_GONE - FIST_LEAVES)));
    }

    static boolean isInSight(Vec3 otherFist) {
        return otherFist.y >= OUT_OF_SIGHT;
    }

    /** How far what is in the other hand has made way for the fist, from 0 to 1. */
    static double otherHandIsAway(double ticks) {
        return Curves.smooth(ticks / 1.6D) * (1.0D - Curves.smooth((ticks - 8.0D) / 3.5D));
    }

    // ---------------------------------------------------------------- when

    /** On the way from 0 to 1, faster and faster, and still in full speed when it arrives. */
    private static double rush(double ticks, double begins, double arrives, double power) {
        return Math.pow(Mth.clamp((ticks - begins) / (arrives - begins), 0.0D, 1.0D), power);
    }

    /** Knocked away and springing back: from 0 to 1 at the farthest, and then a little to the other side. */
    private static double knock(double sinceHit) {
        double quick = 0.8D;
        double fades = 1.7D;
        double farthest = Math.atan(quick * fades) / quick;
        return sinceHit <= 0.0D ? 0.0D : Math.exp((farthest - sinceHit) / fades) * Math.sin(quick * sinceHit) / Math.sin(quick * farthest);
    }

    /** On the way home, from 0 to 1: fastest at once, then a little too far, and at rest after so many ticks. */
    private static double rebound(double ticks, double fades, double swings, double rests) {
        return 1.0D - Math.exp(-ticks / fades) * Math.cos(swings * ticks) * (1.0D - Curves.smooth((ticks / rests - 0.45D) / 0.55D));
    }

    // ---------------------------------------------------------------- where

    private static Vec3 towardsEyes(Vec3 ahead) {
        return ahead.multiply(1.0D, 1.0D, -1.0D);
    }

    /**
     * @param way  where the prongs point
     * @param edge from one of them to the other
     */
    private static Turn turn(Vec3 way, Vec3 edge) {
        return ForkMove.frame(towardsEyes(way), towardsEyes(edge));
    }
}
