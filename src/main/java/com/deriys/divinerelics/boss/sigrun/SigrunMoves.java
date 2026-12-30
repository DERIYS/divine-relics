package com.deriys.divinerelics.boss.sigrun;

import com.deriys.divinerelics.boss.BossWays;
import com.deriys.divinerelics.entities.ai.foes.AttackArea;
import com.deriys.divinerelics.miniboss.BossFlight;
import com.deriys.divinerelics.miniboss.BossMark;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossStreak;
import com.deriys.divinerelics.miniboss.BossWarning;
import com.deriys.divinerelics.miniboss.traveller.PlantedSword;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

/** Everything Sigrun does. The times are those of her animations, and the ranges are measured from body to body. */
public final class SigrunMoves {
    private static final BossWays WAYS = new BossWays("sigrun");
    /** From the middle of her to the middle of a player there is so much more than from body to body. */
    private static final double BODIES = 0.75D;
    /** Around a plunge the ground is red so far. */
    public static final double PLUNGE_RADIUS = 3.0D;
    /** From this second on she does not turn any more with her hammer, so that the red ring under her stays where the light will strike. */
    public static final double HAMMER_FIXED = 2.35D;

    public static final BossMove INTRO = BossMove.of(BossMove.INTRO, 6.2D).way(WAYS.of(BossMove.INTRO));
    public static final BossMove STAGGER = BossMove.of(BossMove.STAGGER, 2.0D).lies(0.85D, 1.10D);
    public static final BossMove DEATH = BossMove.of(BossMove.DEATH, 4.6D);
    public static final BossMove WING_COMBO = move("wing_combo", 2.75D, 2.6D, 5.2D).hits(0.97D, 2.12D, 2.36D).weight(4).cooldown(3.0D).freeFrom(2.52D)
            .flies(BossFlight.of(0.76D, 0.97D, 2.4D), BossFlight.of(1.93D, 2.12D, 2.65D), BossFlight.of(2.14D, 2.36D, 2.75D));
    public static final BossMove WING_SPEAR = move("wing_spear", 1.9D, 3.2D, 5.6D).hits(0.98D).weight(3).cooldown(4.0D).freeFrom(1.45D).warns(BossWarning.Kind.YELLOW, 0.13D)
            .flies(BossFlight.of(0.78D, 0.98D, 3.2D));
    public static final BossMove LUNGE = move("lunge", 1.9D, 6.0D, 16.0D).inStreakFrom(4.0D).hits(1.13D).weight(4).cooldown(6.0D).warns(BossWarning.Kind.YELLOW, 0.28D)
            .flies(BossFlight.of(0.24D, 1.13D, 2.0D));
    public static final BossMove PLUNGE = move("plunge", 2.38D, 2.5D, 11.0D).hits(1.36D).weight(3).cooldown(7.0D).freeFrom(2.02D).red().warns(BossWarning.Kind.RED, 0.51D)
            .marks(BossMark.of(0.51D, 0.76D, 1.36D, PLUNGE_RADIUS)).flies(BossFlight.of(0.42D, 1.36D, 0.35D)).covers(AttackArea.there(PLUNGE_RADIUS));
    public static final BossMove PLUNGE_THRICE = move("plunge_thrice", 5.04D, 2.5D, 11.0D).hits(1.36D, 2.54D, 4.02D).weight(3).cooldown(16.0D).red().warns(BossWarning.Kind.RED, 0.51D, 1.69D, 2.66D)
            .marks(BossMark.of(0.51D, 0.76D, 1.36D, PLUNGE_RADIUS), BossMark.of(1.69D, 1.94D, 2.54D, PLUNGE_RADIUS), BossMark.of(3.17D, 3.42D, 4.02D, PLUNGE_RADIUS))
            .flies(BossFlight.of(0.42D, 1.36D, 0.35D), BossFlight.of(1.76D, 2.54D, 0.35D), BossFlight.of(3.06D, 4.02D, 0.35D)).inTurn();
    public static final BossMove SWOOP = move("swoop", 2.1D, 3.0D, 6.3D).hits(0.78D).weight(3).cooldown(6.0D).flies(BossFlight.of(0.40D, 0.78D, 0.9D));
    public static final BossMove FEATHERS = move("feathers", 2.6D, 3.5D, 14.0D).hits(1.0D, 1.4D, 1.87D).weight(2).cooldown(10.0D).freeFrom(2.16D)
            .turns(new double[]{0.15D, 0.58D}, new double[]{0.72D, 0.98D}, new double[]{1.14D, 1.46D});
    public static final BossMove PILLARS = move("pillars", 2.9D, 3.0D, 14.0D).hits(1.33D, 1.80D).weight(3).cooldown(12.0D).red().warns(BossWarning.Kind.RED, 0.48D)
            .turns(new double[]{0.15D, 0.95D}, new double[]{1.34D, 1.50D}).inTurn();
    public static final BossMove ICE = move("ice", 5.9D, 4.5D, 16.0D).hits(2.64D, 3.36D, 3.90D, 4.65D, 5.16D).weight(2).cooldown(16.0D).freeFrom(5.50D)
            .turns(new double[]{0.30D, 1.30D}, new double[]{1.88D, 2.30D}, new double[]{2.60D, 3.02D}, new double[]{3.14D, 3.56D}, new double[]{3.89D, 4.31D}, new double[]{4.40D, 4.82D}).inTurn();
    public static final BossMove HAMMER = move("hammer", 4.3D, 3.0D, 12.0D).hits(2.98D).weight(3).cooldown(12.0D).red().warns(BossWarning.Kind.RED, 0.66D).turns(new double[]{0.15D, 1.0D}, new double[]{1.95D, HAMMER_FIXED}).covers(AttackArea.around(12.0D));
    public static final BossMove FLASH = move("flash", 3.4D, 2.5D, 12.0D).hits(2.27D).weight(2).cooldown(16.0D).freeFrom(3.06D).red().warns(BossWarning.Kind.RED, 0.56D).turns(new double[]{0.15D, 1.0D}, new double[]{1.20D, 2.10D}).covers(AttackArea.around(14.0D));
    public static final BossMove SCYTHE = move("scythe", 3.1D, 2.6D, 5.8D).hits(1.02D, 1.92D, 2.48D).weight(3).cooldown(8.0D).warns(BossWarning.Kind.YELLOW, 0.17D, 1.12D, 1.98D)
            .flies(BossFlight.of(0.78D, 1.02D, 2.6D), BossFlight.of(1.68D, 1.92D, 2.5D), BossFlight.of(2.26D, 2.48D, 2.35D)).covers(AttackArea.there(2.2D));
    /** Her answer to somebody who strikes her again and again. She never chooses it by itself. While her wings close she turns to them, wherever they stand. */
    public static final BossMove GUARD = BossMove.of("guard", 2.7D).way(WAYS.of("guard")).hits(2.30D).cooldown(8.0D).freeFrom(2.52D).turns(new double[]{0.0D, 0.25D}, new double[]{0.60D, 2.05D});
    /** Only within a streak: one beat of her wings away from her enemy, and the same movement towards them. */
    public static final BossMove DODGE = move("dodge", 0.75D, 0.0D, 12.0D).weight(0).freeFrom(0.60D);
    public static final BossMove DASH = move("dodge", 0.75D, 0.0D, 9.0D).weight(0).freeFrom(0.52D).flies(BossFlight.of(0.08D, 0.48D, 3.4D));
    public static final BossMove FURY = BossMove.of("fury", 3.0D).unstoppable().way(WAYS.of("fury")).hits(1.62D).red().warns(BossWarning.Kind.RED, 0.77D);

    /** The clients know them by their place in this list. */
    public static final List<BossMove> ALL = List.of(INTRO, STAGGER, DEATH, WING_COMBO, WING_SPEAR, LUNGE, PLUNGE, PLUNGE_THRICE, SWOOP, FEATHERS, PILLARS, ICE, HAMMER, FLASH, SCYTHE, GUARD, DODGE, DASH, FURY);
    /** What she only does in her second phase. */
    public static final Set<BossMove> OF_HER_FURY = Set.of(PLUNGE_THRICE, PILLARS, ICE, HAMMER, FLASH);
    /** What brings her so high into the air that a ceiling could be in the way. */
    public static final Set<BossMove> IN_THE_AIR = Set.of(PLUNGE, PLUNGE_THRICE, SWOOP, FEATHERS, PILLARS, ICE, HAMMER, FLASH);

    /** Nearer than that, in blocks between the two bodies, she could not begin any of her attacks. */
    public static final double CLOSEST = ALL.stream().filter(move -> move.getWeight() > 0).mapToDouble(BossMove::getNearest).min().orElse(0.0D);
    /** What she does then: one beat of her wings backwards, and an attack that brings her back. */
    public static final List<BossStreak> BREAKS_AWAY = List.of(BossStreak.of(DODGE, LUNGE), BossStreak.of(DODGE, WING_SPEAR), BossStreak.of(DODGE, FEATHERS));
    public static final BossStreak DOORS = BossStreak.of(GUARD, DODGE, LUNGE);
    public static final List<BossStreak> STREAKS = List.of(
            BossStreak.of(WING_COMBO, WING_SPEAR), // the last wing blow throws them just as far as the spear reaches, and it breaks the shield they still hold up
            DOORS, // the burst makes the distance that the lunge needs
            BossStreak.of(FEATHERS, LUNGE), // blind behind a shield, and the lunge breaks it
            BossStreak.of(PLUNGE, SWOOP), // the landing throws them back just as far as the swoop reaches
            ofHerFury(FLASH, HAMMER), // whoever looked into the light does not see the ring that runs over the ground
            ofHerFury(FLASH, DASH, SCYTHE), // whoever is blind holds up a shield, and the scythe breaks it
            ofHerFury(ICE, PILLARS), // behind a shield, on ground that begins to burn
            ofHerFury(WING_COMBO, WING_SPEAR, PLUNGE_THRICE));

    // ---------------------------------------------------------------- what leaves her

    /** The ticks at which her feathers and her ice fly off. They land with the blows. */
    private static final int[] FEATHERS_THROWN = ticks(0.60D, 1.00D, 1.48D);
    private static final int[] ICE_THROWN = ticks(2.30D, 3.02D, 3.56D, 4.31D, 4.82D);
    /** So many ticks before that she has made up her mind where they go, so that everybody sees them fly there. */
    public static final int AIMS_BEFORE = 2;
    /** The two places on the ground where the fire comes down. The second one is marked before the first has struck. */
    public static final List<BossMark> PILLAR_MARKS = List.of(BossMark.of(0.48D, 0.68D, 1.33D, 1.5D), BossMark.of(0.95D, 1.16D, 1.80D, 1.9D));
    /** So many blocks ahead of her the light of her hammer strikes the ground, and so far around it everybody is struck. */
    public static final double HAMMER_AHEAD = 1.7D;
    public static final double HAMMER_RADIUS = 2.0D;
    public static final BossMark HAMMER_MARK = BossMark.of(2.10D, HAMMER_FIXED, 2.98D, HAMMER_RADIUS);
    /** The ring that runs out from there, 13 blocks a second. */
    public static final PlantedSword.Ring HAMMER_RING = new PlantedSword.Ring(HAMMER.getHit(0), 0.5D, 14.0D, 21, 1.0D);

    private SigrunMoves() {
    }

    /** @param nearest from where she may begin it, and {@code farthest}: from middle to middle, as the demo measures it */
    private static BossMove move(String name, double seconds, double nearest, double farthest) {
        return BossMove.of(name, seconds).way(WAYS.of(name)).range(Math.max(0.0D, nearest - BODIES), farthest - BODIES);
    }

    /** For her second phase only. The part of her health says so to everybody who asks; she herself goes by her phase, see {@link Sigrun#isFit}. */
    private static BossStreak ofHerFury(BossMove... moves) {
        return BossStreak.of(moves).below(0.5D);
    }

    private static int[] ticks(double... seconds) {
        return Arrays.stream(seconds).mapToInt(BossMove::ticks).toArray();
    }

    /** When what she throws in a move flies off, blow by blow. Empty for everything else. */
    public static int[] thrown(BossMove move) {
        return move == FEATHERS ? FEATHERS_THROWN : move == ICE ? ICE_THROWN : new int[0];
    }

    /** How high above the ground a move brings her. */
    static double height(BossMove move) {
        double highest = 0.0D;
        for (int tick = 0; tick <= move.getDuration(); tick++) {
            highest = Math.max(highest, move.up(tick));
        }
        return highest;
    }
}
