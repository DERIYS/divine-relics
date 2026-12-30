package com.deriys.divinerelics.blades;

import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleUnaryOperator;

import static com.deriys.divinerelics.blades.Attack.before;
import static com.deriys.divinerelics.blades.Attack.broken;
import static com.deriys.divinerelics.blades.Attack.mapped;
import static com.deriys.divinerelics.blades.Attack.with;
import static com.deriys.divinerelics.blades.BladeKeys.*;

/** All attacks with the Blades of Chaos as poses, for every distance and every moment at which the player can stop. */
final class Moves {
    /** The ready position: the blades low, pointing ahead, the sharp side down. */
    static final double[] RIGHT_ARM = {-13.0D, -60.0D};
    static final double[] RIGHT_BLADE = {-3.0D, -6.0D};
    static final double[] LEFT_ARM = {13.0D, -60.0D};
    static final double[] LEFT_BLADE = {3.0D, -6.0D};
    static final double[] RIGHT_OWN_HAND = {0.68D, -0.49D, 0.86D};
    static final double[] RIGHT_OWN_BLADE = {3.0D, 44.0D};
    static final double[] LEFT_OWN_HAND = {-0.68D, -0.49D, 0.86D};
    static final double[] LEFT_OWN_BLADE = {-3.0D, 44.0D};
    /** When the blades cut in the five cuts: the first and the fourth are the right one, the second and third the left one, the last one both. */
    static final double[][] CUT_TIMES = {{3.8D, 8.0D}, {10.4D, 14.6D}, {16.8D, 20.6D}, {23.4D, 27.0D}, {32.4D, 36.6D}};
    private static final boolean[] CUT_BY_RIGHT = {true, false, false, true, true};
    private static final boolean[] CUT_BY_LEFT = {false, true, true, false, true};
    /** How far the feet are ahead when the chain begins to drag the player. */
    static final double FLY_LIFTS_OFF = 0.44D;

    private Moves() {
    }

    private static double[] key(double tick, double... pose) {
        double[] key = new double[pose.length + 1];
        key[0] = tick;
        System.arraycopy(pose, 0, key, 1, pose.length);
        return key;
    }

    // ---------------------------------------------------------------- standing, and the five cuts

    static Attack calm() {
        Attack attack = new Attack();
        attack.duration = 150.0D;
        attack.turn = CALM_TURN;
        attack.lean = CALM_LEAN;
        attack.tilt = CALM_TILT;
        attack.nod = CALM_NOD;
        attack.right.arm = CALM_RIGHT_ARM;
        attack.right.blade = CALM_RIGHT_BLADE;
        attack.left.arm = CALM_LEFT_ARM;
        attack.left.blade = CALM_LEFT_BLADE;
        return attack;
    }

    /** Broken off after a number of cuts, the blades go back into the ready position. */
    static Attack cuts(int number) {
        Attack attack = new Attack();
        attack.duration = Timing.ALL_CUTS;
        attack.ahead = CUTS_AHEAD;
        attack.stance = CUTS_STANCE;
        attack.turn = CUTS_TURN;
        attack.lean = CUTS_LEAN;
        attack.tilt = CUTS_TILT;
        attack.nod = CUTS_NOD;
        attack.rightLeg = CUTS_RIGHT_LEG;
        attack.leftLeg = CUTS_LEFT_LEG;
        side(attack.right, CUTS_RIGHT_ARM, CUTS_RIGHT_BLADE, CUTS_RIGHT_OWN_HAND, CUTS_RIGHT_OWN_BLADE);
        side(attack.left, CUTS_LEFT_ARM, CUTS_LEFT_BLADE, CUTS_LEFT_OWN_HAND, CUTS_LEFT_OWN_BLADE);
        attack.right.cuts = cutTimes(number, CUT_BY_RIGHT);
        attack.left.cuts = cutTimes(number, CUT_BY_LEFT);
        if (number < Timing.CUTS) {
            double end = Timing.cutEnd(number);
            double back = end + 8.0D;
            attack.duration = end + Timing.BLADES_BACK;
            attack.stance = broken(attack.stance, end, back, 0.0D);
            standUpright(attack, end, back);
            attack.rightLeg = broken(attack.rightLeg, end, back, 0.0D);
            attack.leftLeg = broken(attack.leftLeg, end, back, 0.0D);
            double place = Curves.at(Curves.flow(CUTS_AHEAD, 300, 1, 0.8D, 0), end);
            attack.ahead = with(before(CUTS_AHEAD, end - 0.2D), key(end, place), key(back, place));
            takeBack(attack.right, true, end + 0.1D, back);
            takeBack(attack.left, false, end + 0.1D, back);
        }
        return attack;
    }

    static boolean isCutBy(int cut, boolean right) {
        return (right ? CUT_BY_RIGHT : CUT_BY_LEFT)[cut - 1];
    }

    private static double[][] cutTimes(int number, boolean[] involved) {
        List<double[]> times = new ArrayList<>();
        for (int cut = 0; cut < number; cut++) {
            if (involved[cut]) {
                times.add(CUT_TIMES[cut]);
            }
        }
        return times.toArray(double[][]::new);
    }

    private static void side(Attack.Side side, double[][] arm, double[][] blade, double[][] ownHand, double[][] ownBlade) {
        side.arm = arm;
        side.blade = blade;
        side.ownHand = ownHand;
        side.ownBlade = ownBlade;
    }

    private static void standUpright(Attack attack, double tick, double until) {
        attack.turn = broken(attack.turn, tick, until, 0.0D);
        attack.lean = broken(attack.lean, tick, until, 0.0D);
        attack.tilt = broken(attack.tilt, tick, until, 0.0D);
        attack.nod = broken(attack.nod, tick, until, 0.0D);
    }

    /** Both views of one side go back into the ready position. */
    private static void takeBack(Attack.Side side, boolean right, double tick, double until) {
        side.arm = broken(side.arm, tick, until, right ? RIGHT_ARM : LEFT_ARM);
        side.blade = broken(side.blade, tick, until, right ? RIGHT_BLADE : LEFT_BLADE);
        side.ownHand = broken(side.ownHand, tick, until, right ? RIGHT_OWN_HAND : LEFT_OWN_HAND);
        side.ownBlade = broken(side.ownBlade, tick, until, right ? RIGHT_OWN_BLADE : LEFT_OWN_BLADE);
    }

    // ---------------------------------------------------------------- hook and pull

    private static void chain(Attack.Side side) {
        side.lag = 0.3D;
        side.wave = new double[][]{{0, 0}, {5.6, 0}, {7, 0.32}, {9, 0.15}, {11, 0}};
        side.sag = new double[][]{{0, 0}, {7, 0.1}, {10, 0.42}, {12.6, 0.30}, {14, 0}};
    }

    /** @param letGo when the button was let go, 0 if it was not */
    static Attack pull(double far, double letGo) {
        Attack attack = new Attack();
        attack.duration = Timing.PULL_LASTS;
        attack.heat = new double[][]{{0, 0.1}, {9, 0.2}, {21.6, 0.4}, {46, 0.12}};
        attack.ahead = PULL_AHEAD;
        attack.stance = PULL_STANCE;
        attack.turn = PULL_TURN;
        attack.lean = PULL_LEAN;
        attack.tilt = PULL_TILT;
        attack.nod = PULL_NOD;
        Attack.Side right = attack.right;
        Attack.Side left = attack.left;
        chain(right);
        side(right, PULL_RIGHT_ARM, PULL_RIGHT_BLADE, PULL_RIGHT_OWN_HAND, PULL_RIGHT_OWN_BLADE);
        side(left, PULL_LEFT_ARM, PULL_LEFT_BLADE, PULL_LEFT_OWN_HAND, PULL_LEFT_OWN_BLADE);
        right.chain = PULL_CHAIN;
        right.cuts = new double[][]{{7.4, 9.6}};
        double length = Math.max(0.9D, far - 2.2D);
        double end = 21.6D;
        if (letGo <= 0.0D) {
            left.cuts = new double[][]{{20.2, 24.2}};
            right.length = new double[][]{{0, 0}, {5.2, 0}, {7, length * 0.5}, {9, length}, {14, length}, {18, Math.max(length * 0.84, 0.8)}, {end - 0.6, Math.min(2.1, length * 0.7)}, {end + 2.4, 0.5}, {end + 3.4, 0}};
            right.stick = new Attack.Stick(5.8D, 8.6D, end - 0.2D, 2.8D, 0.75D);
        } else {
            double tick = Timing.letGoInTable(false, far, letGo);
            double until = tick + 12.6D;
            right.length = new double[][]{{0, 0}, {5.2, 0}, {7, length * 0.5}, {9, length}, {tick, length * 0.88}, {tick + 3, length * 0.38}, {tick + 5.6, Math.min(0.5, length * 0.2)}, {tick + 6.8, 0}};
            right.stick = new Attack.Stick(5.8D, 8.6D, tick + 0.3D, 2.8D, 0.75D);
            takeBack(right, true, tick + 0.4D, until);
            right.blade = with(before(PULL_RIGHT_BLADE, 5.41D), key(tick + 6.4D, -22, 8), key(tick + 13.6D, RIGHT_BLADE));
            right.ownBlade = with(before(PULL_RIGHT_OWN_BLADE, 6.41D), key(tick + 6.4D, -6, 22), key(tick + 13.0D, RIGHT_OWN_BLADE));
            right.chain = new double[][]{{0, -4, 8}, {5.2, -4, 8}, {6.4, 0, 1}, {tick, 0, 0}, {tick + 6.8, -22, 8}};
            takeBack(left, false, tick + 0.3D, until);
            left.blade = broken(PULL_LEFT_BLADE, tick + 0.2D, until, LEFT_BLADE);
            standUpright(attack, tick + 0.4D, until);
            attack.stance = broken(attack.stance, tick + 0.4D, until, 0.0D);
            double place = Curves.at(Curves.flow(PULL_AHEAD, 300, 1, 0.8D, 0), tick);
            attack.ahead = with(before(PULL_AHEAD, tick - 0.3D), key(tick, place), key(tick + 30.0D, place));
            attack.duration = tick + Timing.PULL_AFTER_LETTING_GO;
        }
        return attack.warp(Timing.clock(false, far));
    }

    /** The hook finds nobody: out, and back into the hand. */
    static Attack miss() {
        Attack attack = pull(8.6D, 11.0D);
        attack.duration = Timing.MISS;
        Attack.Side right = attack.right;
        right.stick = null;
        right.cuts = null;
        right.length = new double[][]{{0, 0}, {5.2, 0}, {7, 3.4}, {9.4, 7.6}, {11, 7.4}, {14.6, 2.6}, {17, 0.4}, {18, 0}};
        right.arm = with(before(THROW_ARM, 9.0D), key(13.6D, -34, 5), key(17.0D, -44, -14), key(25.0D, RIGHT_ARM));
        right.blade = with(THROW_BLADE, key(17.6D, -8, -4), key(25.0D, RIGHT_BLADE));
        right.chain = new double[][]{{0, -4, 8}, {5.2, -4, 8}, {6.4, 0, 2}, {12, 0, 0}, {18, -8, -4}};
        right.sag = new double[][]{{0, 0}};
        right.ownHand = with(before(right.ownHand, 10.0D), key(14.0D, 0.70, -0.34, 0.70), key(25.0D, RIGHT_OWN_HAND));
        right.ownBlade = with(before(right.ownBlade, 6.5D), key(17.6D, 6, 16), key(25.0D, RIGHT_OWN_BLADE));
        Attack.Side left = attack.left;
        left.cuts = null;
        left.arm = new double[][]{key(0, LEFT_ARM), {5, 24, -38}, {14, 34, -36}, key(25, LEFT_ARM)};
        left.blade = new double[][]{key(0, LEFT_BLADE), key(25, LEFT_BLADE)};
        left.ownHand = new double[][]{key(0, LEFT_OWN_HAND), {8, -0.72, -0.46, 0.78}, key(25, LEFT_OWN_HAND)};
        left.ownBlade = new double[][]{key(0, LEFT_OWN_BLADE), key(25, LEFT_OWN_BLADE)};
        return attack;
    }

    // ---------------------------------------------------------------- flying to a heavy target

    /** The way of the player to the target, from the first step on. */
    static double[][] flyAhead(double far) {
        double scale = (far - 2.0D) / 7.6D;
        return mapped(FLY_AHEAD, place -> place > FLY_LIFTS_OFF ? FLY_LIFTS_OFF + (place - FLY_LIFTS_OFF) * scale : place);
    }

    static double[][] flyUp(double far) {
        double scale = Mth.clamp((far - 2.0D) / 7.6D, 0.4D, 1.15D);
        return mapped(FLY_UP, height -> height * scale);
    }

    static Attack fly(double far, double letGo) {
        Attack attack = new Attack();
        attack.duration = Timing.FLY_LASTS;
        attack.heat = new double[][]{{0, 0.1}, {9, 0.2}, {22, 0.55}, {54, 0.15}};
        attack.ahead = flyAhead(far);
        attack.up = flyUp(far);
        attack.stance = FLY_STANCE;
        attack.turn = FLY_TURN;
        attack.lean = FLY_LEAN;
        attack.tilt = FLY_TILT;
        attack.nod = FLY_NOD;
        attack.rightLeg = FLY_RIGHT_LEG;
        attack.leftLeg = FLY_LEFT_LEG;
        Attack.Side right = attack.right;
        Attack.Side left = attack.left;
        chain(right);
        side(right, FLY_RIGHT_ARM, FLY_RIGHT_BLADE, FLY_RIGHT_OWN_HAND, FLY_RIGHT_OWN_BLADE);
        side(left, FLY_LEFT_ARM, FLY_LEFT_BLADE, FLY_LEFT_OWN_HAND, FLY_LEFT_OWN_BLADE);
        right.chain = FLY_CHAIN;
        right.cuts = new double[][]{{7.4, 9.8}};
        double length = Math.max(0.8D, far - 2.2D);
        if (letGo <= 0.0D) {
            left.cuts = new double[][]{{20.6, 24.4}};
            right.length = mapped(FLY_LENGTH, value -> value * length / 7.4D);
            right.stick = new Attack.Stick(5.8D, 9.0D, 19.8D, 2.6D, 0.75D);
        } else {
            double tick = Timing.letGoInTable(true, far, letGo);
            Coast coast = Coast.of(attack.ahead, attack.up, tick, far - 1.7D);
            double land = coast.land;
            double until = coast.until(tick);
            right.length = new double[][]{{0, 0}, {5.2, 0}, {7, length * 0.46}, {9, length}, {tick, length * 0.82}, {tick + 3, length * 0.32}, {tick + 5.4, Math.min(0.5, length * 0.2)}, {tick + 6.6, 0}};
            right.stick = new Attack.Stick(5.8D, 9.0D, tick + 0.2D, 2.6D, 0.75D);
            for (Attack.Side side : List.of(right, left)) {
                boolean isRight = side == right;
                double sign = isRight ? -1.0D : 1.0D;
                takeBack(side, isRight, Math.min(tick - 0.2D, land - 2.5D), until);
                side.arm = beforeLast(side.arm, key(land - 1.6D, 44 * sign, -12), key(land + 2.4D, 37 * sign, -36));
                side.ownHand = beforeLast(side.ownHand, key(land + 1.0D, -0.74 * sign, -0.52, 0.72));
            }
            right.blade = with(before(FLY_RIGHT_BLADE, 5.41D), key(tick + 6.2D, -30, 0), key(until, RIGHT_BLADE));
            right.ownBlade = with(before(FLY_RIGHT_OWN_BLADE, 6.41D), key(tick + 6.2D, 0, 14), key(until, RIGHT_OWN_BLADE));
            right.chain = new double[][]{{0, -4, 8}, {5.2, -4, 8}, {6.4, 0, 4}, {tick, 0, 4}, {tick + 6.6, -30, 0}};
            left.blade = broken(FLY_LEFT_BLADE, tick - 1.0D, until, LEFT_BLADE);
            attack.ahead = coast.ahead;
            attack.up = coast.up;
            attack.duration = coast.duration(tick);
            double free = Math.min(tick, land - 2.0D);
            attack.turn = broken(attack.turn, free, land + 8.0D, 0.0D);
            attack.tilt = broken(attack.tilt, free, land + 8.0D, 0.0D);
            attack.nod = broken(attack.nod, free, land + 8.0D, 0.0D);
            double cut = Math.min(tick, land - 2.5D);
            attack.lean = with(before(attack.lean, cut), key(land - 2.0D, 3), key(land + 1.6D, 9), key(land + 11.0D, 0));
            attack.stance = with(before(attack.stance, cut), key(land + 1.0D, 0.18), key(land + 11.0D, 0));
            attack.rightLeg = with(before(attack.rightLeg, cut), key(land - 2.0D, 10), key(land, 12), key(land + 10.0D, 0));
            attack.leftLeg = with(before(attack.leftLeg, cut), key(land - 2.0D, -10), key(land, -10), key(land + 10.0D, 0));
        }
        return attack.warp(Timing.clock(true, far));
    }

    private static double[][] beforeLast(double[][] keys, double[]... more) {
        double[][] all = with(before(keys, keys[keys.length - 1][0]), more);
        return with(all, keys[keys.length - 1]);
    }

    static double coastDuration(double far, double letGo) {
        double tick = Timing.letGoInTable(true, far, letGo);
        return Timing.clock(true, far).applyAsDouble(Coast.of(flyAhead(far), flyUp(far), tick, far - 1.7D).duration(tick));
    }

    /** How somebody flies on without the chain, by the game's gravity and drag, until they land. In the game the player's own movement decides; this is for the pose. */
    private record Coast(double[][] ahead, double[][] up, double land) {
        /** When the blades are back in the hands. @param tick when the button was let go */
        private double until(double tick) {
            return Math.max(this.land + 11.0D, tick + 13.0D);
        }

        private double duration(double tick) {
            return this.until(tick) + 1.5D;
        }

        private static Coast of(double[][] ahead, double[][] up, double tick, double wall) {
            float[] far = Curves.flow(ahead, 400, 1, 0.8D, 0);
            float[] high = Curves.track(up, 400, 1, 0.4D);
            double z = Curves.at(far, tick);
            double y = Curves.at(high, tick);
            double speed = Math.min(0.75D, z - Curves.at(far, tick - 1.0D));
            double rise = y - Curves.at(high, tick - 1.0D);
            List<double[]> way = new ArrayList<>(List.of(before(ahead, tick - 0.5D)));
            List<double[]> height = new ArrayList<>(List.of(before(up, tick - 0.5D)));
            double now = tick;
            for (; now < 60.0D; now++) {
                way.add(key(now, z));
                height.add(key(now, y));
                if (y <= 0.0D && now > tick + 2.0D) {
                    break;
                }
                z = Math.min(wall, z + speed);
                y = Math.max(0.0D, y + rise);
                speed *= 0.91D;
                rise = (rise - 0.08D) * 0.98D;
            }
            way.add(key(now + 3.0D, Math.min(wall, z + 0.25D)));
            way.add(key(70.0D, Math.min(wall, z + 0.25D)));
            height.add(key(70.0D, 0.0D));
            return new Coast(way.toArray(double[][]::new), height.toArray(double[][]::new), now);
        }
    }

    // ---------------------------------------------------------------- the fire wheel

    /** Spinning until the button is let go, then the strike: a big step, and down onto the ground with the whole back. Both feet stay on the ground. */
    static Attack wheel(double letGo, boolean near) {
        Timing.Strike strike = Timing.Strike.after(letGo);
        DoubleUnaryOperator late = tick -> strike.late(tick, letGo);
        Attack attack = new Attack();
        attack.duration = Timing.strikeDuration(letGo);
        attack.heat = new double[][]{{0, 0}, {letGo + 3, 0.5}, {late.applyAsDouble(33), 0.5}, {late.applyAsDouble(44), 0}};
        attack.onlyCuts = true;
        attack.cuts = new double[][]{{3, late.applyAsDouble(near ? 26 : 32)}};
        attack.ahead = joined(WHEEL_AHEAD, letGo, late);
        attack.stance = joined(WHEEL_STANCE, letGo, late);
        attack.turn = joined(WHEEL_TURN, letGo, late);
        attack.lean = joined(WHEEL_LEAN, letGo, late);
        attack.tilt = joined(WHEEL_TILT, letGo, late);
        attack.nod = joined(WHEEL_NOD, letGo, late);
        attack.rightLeg = joined(WHEEL_RIGHT_LEG, letGo, late);
        attack.leftLeg = joined(WHEEL_LEFT_LEG, letGo, late);
        Attack.Side right = attack.right;
        Attack.Side left = attack.left;
        side(right, joined(WHEEL_RIGHT_ARM, letGo, late), joined(WHEEL_RIGHT_BLADE, letGo, late), joined(WHEEL_RIGHT_OWN_HAND, letGo, late), joined(WHEEL_RIGHT_OWN_BLADE, letGo, late));
        side(left, joined(WHEEL_LEFT_ARM, letGo, late), joined(WHEEL_LEFT_BLADE, letGo, late), joined(WHEEL_LEFT_OWN_HAND, letGo, late), joined(WHEEL_LEFT_OWN_BLADE, letGo, late));
        right.lag = 0.9D;
        right.length = joined(WHEEL_LENGTH, letGo, late);
        List<double[]> chain = spinning(letGo);
        chain.add(key(letGo, -9, Timing.spun(letGo)));
        for (double[] key : WHEEL_CHAIN) {
            if (key[0] > 27.0D) {
                chain.add(key(late.applyAsDouble(key[0]), key[1], key[0] < 31.7D ? strike.end() + (key[2] - WHEEL_HITS_AT) * strike.turn() / 360.0D : strike.end() + key[2] - WHEEL_HITS_AT));
            }
        }
        right.chain = chain.toArray(double[][]::new);
        if (near) { // no chain at the end: the blade comes down from the hand on whoever stands there
            attack.cuts = with(attack.cuts, new double[]{late.applyAsDouble(29.4), late.applyAsDouble(32.4)});
            right.length = with(before(right.length, letGo), key(late.applyAsDouble(28.4), 0.5), key(late.applyAsDouble(30.4), 0));
            right.blade = with(before(WHEEL_RIGHT_BLADE, 4.0D), key(late.applyAsDouble(29.8), -6, 64), key(late.applyAsDouble(30.4), -5, 40), key(late.applyAsDouble(31.3), -4, 2),
                    key(late.applyAsDouble(33.2), -3, -38), key(late.applyAsDouble(35.2), -8, 20), key(late.applyAsDouble(40), -4, -28), key(late.applyAsDouble(50), RIGHT_BLADE));
            right.ownBlade = with(before(WHEEL_RIGHT_OWN_BLADE, 4.0D), key(late.applyAsDouble(29.6), 4, 82), key(late.applyAsDouble(31.2), 0, 10), key(late.applyAsDouble(33.2), 2, -42),
                    key(late.applyAsDouble(35.6), -4, 46), key(late.applyAsDouble(41), 4, 10, 0.5), key(late.applyAsDouble(50), RIGHT_OWN_BLADE));
        } else {
            right.stick = new Attack.Stick(late.applyAsDouble(29.9), late.applyAsDouble(31.5), late.applyAsDouble(33.3), 2.0D, 0.9D);
        }
        return attack;
    }

    private static List<double[]> spinning(double letGo) {
        List<double[]> chain = new ArrayList<>();
        chain.add(key(0, -8, -24));
        chain.add(key(2.6, -8, -26));
        for (int tick = 4; tick < letGo - 0.4D; tick++) {
            chain.add(key(tick, -10, Timing.spun(tick)));
        }
        return chain;
    }

    /** The tables of the wheel begin until the first of these ticks, sway until the second one, and strike from the third one on. */
    private static final double WHEEL_BEGUN = 6.0D;
    private static final double WHEEL_SWAYS = 22.0D;
    private static final double WHEEL_STRIKES = 25.0D;
    /** The angle of the chain in the table when the blade hits the ground: it has turned five times by then. */
    private static final double WHEEL_HITS_AT = -1838.0D;

    /** The beginning of the table, then swaying for as long as the wheel turns, one of its keys every four ticks, then the strike. */
    private static double[][] joined(double[][] keys, double letGo, DoubleUnaryOperator late) {
        List<double[]> strike = new ArrayList<>();
        List<double[]> sway = new ArrayList<>();
        List<double[]> all = new ArrayList<>();
        for (double[] key : keys) {
            if (key[0] >= WHEEL_STRIKES) {
                double[] moved = key.clone();
                moved[0] = late.applyAsDouble(key[0]);
                strike.add(moved);
            } else if (key[0] > WHEEL_BEGUN && key[0] <= WHEEL_SWAYS) {
                sway.add(key);
            } else if (key[0] <= WHEEL_BEGUN && key[0] < letGo - 1.0D) {
                all.add(key);
            }
        }
        for (int i = 0; !sway.isEmpty() && 10 + 4 * i < letGo - 2.0D; i++) {
            double[] moved = sway.get(i % sway.size()).clone();
            moved[0] = 10 + 4 * i;
            all.add(moved);
        }
        if (!strike.isEmpty()) {
            all.removeIf(key -> key[0] >= strike.get(0)[0] - 0.8D);
        }
        all.addAll(strike);
        return all.toArray(double[][]::new);
    }

    /** Let go too early: the wheel stops, the blade comes back into the hand, nothing happens. */
    static Attack wheelStopped(double letGo) {
        double ticks = Timing.stopTicks(letGo);
        double from = Math.min(letGo, 8.0D);
        double until = letGo + 10.0D;
        double stands = letGo + ticks;
        Attack attack = new Attack();
        attack.duration = Timing.stopDuration(letGo);
        attack.onlyCuts = true;
        attack.cuts = new double[][]{{3, letGo}};
        attack.stance = broken(WHEEL_STANCE, from, until, 0.0D);
        attack.turn = WHEEL_TURN;
        attack.lean = WHEEL_LEAN;
        attack.tilt = WHEEL_TILT;
        attack.nod = WHEEL_NOD;
        standUpright(attack, from, until);
        attack.rightLeg = broken(WHEEL_RIGHT_LEG, from, until, 0.0D);
        attack.leftLeg = broken(WHEEL_LEFT_LEG, from, until, 0.0D);
        Attack.Side right = attack.right;
        Attack.Side left = attack.left;
        side(right, WHEEL_RIGHT_ARM, WHEEL_RIGHT_BLADE, WHEEL_RIGHT_OWN_HAND, WHEEL_RIGHT_OWN_BLADE);
        side(left, WHEEL_LEFT_ARM, WHEEL_LEFT_BLADE, WHEEL_LEFT_OWN_HAND, WHEEL_LEFT_OWN_BLADE);
        takeBack(right, true, from, until);
        takeBack(left, false, from, until);
        right.lag = 0.9D;
        right.blade = new double[][]{key(0, RIGHT_BLADE), {2.6, -8, -24}, {stands, -6, -30}, key(stands + 8.0D, RIGHT_BLADE)};
        right.length = new double[][]{{0, 0}, {2.6, 0}, {Math.max(letGo, 3.4), 0.2 + 0.5 * Curves.smooth((letGo - 2.6) / 2.4)}, {stands - 0.5, 0.15}, {stands, 0}};
        List<double[]> chain = spinning(letGo);
        chain.add(key(Math.max(letGo, 2.8D), -9, Timing.spun(letGo)));
        chain.add(key(stands, -6, Timing.stopEnd(letGo)));
        right.chain = chain.toArray(double[][]::new);
        right.ownBlade = with(before(WHEEL_RIGHT_OWN_BLADE, 3.0D), key(stands, 6, 0), key(stands + 8.0D, RIGHT_OWN_BLADE));
        left.ownBlade = with(before(WHEEL_LEFT_OWN_BLADE, 3.0D), key(stands, -6, 50), key(stands + 8.0D, LEFT_OWN_BLADE));
        return attack;
    }
}
