package com.deriys.divinerelics.miniboss;

import com.deriys.divinerelics.entities.ai.foes.AttackArea;

import javax.annotation.Nullable;
import java.util.List;
import java.util.stream.IntStream;

/**
 * One movement of a mini boss that plays out from beginning to end: an attack, the introduction, a stagger or the death. The times are those of its
 * animation, which are those of the original games, so that its sounds fit. All times are written in seconds, as in the {@code attacks.json} of the
 * models, and kept in ticks.
 */
public final class BossMove {
    /** Moves that are never chosen for a fight: every mini boss has them. */
    public static final String INTRO = "intro";
    public static final String STAGGER = "stagger";
    public static final String DEATH = "death";

    private final String name;
    private final int duration;
    private int[] hits = {};
    private boolean red;
    private double nearest;
    private double farthest = -1.0D;
    /** From how far away it may follow in a streak, or -1 for half of the usual distance. */
    private double nearestInStreak = -1.0D;
    private int weight = 1;
    private int cooldown;
    private int aimsUntil = -1;
    private float turnSpeed = 12.0F;
    /** So many ticks before each of its blows it stops turning, or -1 if it only aims at the beginning. */
    private int settles = -1;
    private int freeFrom;
    private boolean unstoppable;
    /** Where it hurts, or null if it only reaches whom it is aimed at. */
    @Nullable
    private AttackArea area;
    /** Whether each of its blows may go for somebody else. */
    private boolean inTurn;
    /** Whether all its blows belong to one stroke. */
    private boolean oneStroke;
    /** Between these two ticks of a stagger it lies there, and it looks the same at both. */
    @Nullable
    private int[] lies;
    /** Seconds, blocks ahead of where it began, and blocks up if there is a third number. Straight lines in between. */
    private double[][] way = {};
    private List<BossFlight> flights = List.of();
    /** From which tick to which it turns towards its enemy, softly. Only for bosses that fly. */
    private int[][] turns = {};
    private List<BossWarning> warnings = List.of();
    private List<BossMark> marks = List.of();

    private BossMove(String name, double seconds) {
        this.name = name;
        this.duration = ticks(seconds);
        this.freeFrom = this.duration - 1; // in its last tick the next one may begin, or it would stand there idly for a moment in between
    }

    /** @param name what the animation is called behind {@code animation.<boss>.} */
    public static BossMove of(String name, double seconds) {
        return new BossMove(name, seconds);
    }

    public static int ticks(double seconds) {
        return (int) Math.round(seconds * 20.0D);
    }

    /** Whether this second of a move is in this tick. */
    public static boolean isAt(int tick, double seconds) {
        return tick == ticks(seconds);
    }

    /** From this second of a move to that one, both included. */
    public static boolean isBetween(int tick, double from, double to) {
        return tick >= ticks(from) && tick <= ticks(to);
    }

    /** When its blows land. */
    public BossMove hits(double... seconds) {
        this.hits = new int[seconds.length];
        for (int i = 0; i < seconds.length; i++) {
            this.hits[i] = ticks(seconds[i]);
        }
        return this;
    }

    /** It cannot be blocked or parried. */
    public BossMove red() {
        this.red = true;
        return this;
    }

    /** From how far away it is begun, in blocks between the two bodies. Without this it is never chosen by itself. */
    public BossMove range(double nearest, double farthest) {
        this.nearest = nearest;
        this.farthest = farthest;
        return this;
    }

    /** In a streak it may begin from so near. Without this from half as near as usual. */
    public BossMove inStreakFrom(double blocks) {
        this.nearestInStreak = blocks;
        return this;
    }

    /** How often it is chosen compared with the others that would do. */
    public BossMove weight(int weight) {
        this.weight = weight;
        return this;
    }

    /** Seconds from its beginning until it may be chosen again. */
    public BossMove cooldown(double seconds) {
        this.cooldown = ticks(seconds);
        return this;
    }

    /** Until when it turns towards its enemy, and how fast in degrees a tick. Otherwise until a quarter of a second before the first blow. */
    public BossMove aims(double untilSeconds, double degrees) {
        this.aimsUntil = ticks(untilSeconds);
        this.turnSpeed = (float) degrees;
        return this;
    }

    /** It goes on turning after its enemy, also between its blows, until so many seconds before each of them. After the last one it does not turn any more. */
    public BossMove follows(double secondsBefore, double degrees) {
        this.settles = ticks(secondsBefore);
        this.turnSpeed = (float) degrees;
        return this;
    }

    /** From then on the next attack may begin, as in the games; undisturbed the animation plays on. */
    public BossMove freeFrom(double seconds) {
        this.freeFrom = ticks(seconds);
        return this;
    }

    /** No parry and no runic attack brings it down in the middle of this, because it becomes another one with it. */
    public BossMove unstoppable() {
        this.unstoppable = true;
        return this;
    }

    /** Where it hurts, roughly: if several are there it likes to do this. */
    public BossMove covers(AttackArea area) {
        this.area = area;
        return this;
    }

    /** Every blow of it is aimed anew at a place of its own: if several fight the boss, each of them gets one after the other. */
    public BossMove inTurn() {
        this.inTurn = true;
        return this;
    }

    /** All its blows belong to one and the same stroke: whoever parries any of them has parried the whole attack. */
    public BossMove oneStroke() {
        this.oneStroke = true;
        return this;
    }

    /** Between these two seconds of a stagger it lies there, and it looks the same at both: so it can stay down for longer, or get up sooner. */
    public BossMove lies(double from, double to) {
        this.lies = new int[]{ticks(from), ticks(to)};
        return this;
    }

    /** How the game carries it: seconds, blocks ahead of where it began, and blocks up if it leaves the ground. */
    public BossMove way(double[]... keys) {
        this.way = keys;
        return this;
    }

    /** In these parts of its way it goes right to its enemy. */
    public BossMove flies(BossFlight... flights) {
        this.flights = List.of(flights);
        return this;
    }

    /** From when to when it turns towards where its enemy is now, once for every blow: pairs of seconds. */
    public BossMove turns(double[]... seconds) {
        this.turns = new int[seconds.length][];
        for (int i = 0; i < seconds.length; i++) {
            this.turns[i] = new int[]{ticks(seconds[i][0]), ticks(seconds[i][1])};
        }
        return this;
    }

    /** A ring at each of these seconds says what helps against the blow that follows. */
    public BossMove warns(BossWarning.Kind kind, double... seconds) {
        BossWarning[] rings = new BossWarning[seconds.length];
        for (int i = 0; i < seconds.length; i++) {
            rings[i] = new BossWarning(ticks(seconds[i]), kind);
        }
        this.warnings = List.of(rings);
        return this;
    }

    /** The places on the ground that it hits, one after the other. */
    public BossMove marks(BossMark... marks) {
        this.marks = List.of(marks);
        return this;
    }

    public String getName() {
        return this.name;
    }

    public int getDuration() {
        return this.duration;
    }

    public boolean isRed() {
        return this.red;
    }

    @Nullable
    public AttackArea getArea() {
        return this.area;
    }

    public boolean isInTurn() {
        return this.inTurn;
    }

    /** By how many degrees it can turn before its first blow, or before it goes ahead. */
    public double getTurn() {
        return IntStream.range(0, this.getWindUp()).filter(this::aimsAt).count() * this.turnSpeed;
    }

    public boolean isUnstoppable() {
        return this.unstoppable;
    }

    public double getNearest() {
        return this.nearest;
    }

    public double getFarthest() {
        return this.farthest;
    }

    /** Whether its enemy is too near for it in the middle of a streak: the attack before has not thrown them away, and there is nobody to go after. */
    public boolean isTooNearInStreak(double distance) {
        return distance < (this.nearestInStreak < 0.0D ? this.nearest / 2.0D : this.nearestInStreak);
    }

    /** Whether it gets to its enemy in the middle of a streak. All of them reach a little farther than from where they are usually chosen. */
    public boolean reachesInStreak(double distance) {
        return !this.isTooNearInStreak(distance) && distance <= this.farthest + 0.7D;
    }

    public int getWeight() {
        return this.farthest < 0.0D ? 0 : this.weight;
    }

    public int getCooldown() {
        return this.cooldown;
    }

    public int getFreeFrom() {
        return this.freeFrom;
    }

    @Nullable
    public int[] getLies() {
        return this.lies;
    }

    public float getTurnSpeed() {
        return this.turnSpeed;
    }

    /** Whether it still turns towards its enemy at this tick. */
    public boolean aimsAt(int tick) {
        if (this.settles >= 0) {
            for (int hit : this.hits) {
                if (tick <= hit) {
                    return tick < hit - this.settles;
                }
            }
            return false;
        }
        return tick < (this.aimsUntil >= 0 ? this.aimsUntil : this.hits.length == 0 ? 0 : this.hits[0] - 5);
    }

    public boolean hitsAt(int tick) {
        return this.hitNumber(tick) >= 0;
    }

    /** Which of its blows lands at this tick, counted from 0, or -1. */
    public int hitNumber(int tick) {
        for (int i = 0; i < this.hits.length; i++) {
            if (this.hits[i] == tick) {
                return i;
            }
        }
        return -1;
    }

    /** Whether a blow that strikes at this tick is its last one. A weapon goes through somebody a little before or after its moment, so whatever is nearer to the last blow belongs to that. */
    public boolean isLastBlow(int tick) {
        int last = this.hits.length - 1;
        return last < 1 || this.oneStroke || 2 * tick > this.hits[last - 1] + this.hits[last];
    }

    /** For so many ticks it only gathers strength: nothing strikes, and it stays where it is. */
    public int getWindUp() {
        int still = this.isCarried() ? (int) (this.way[0][0] * 20.0D) : this.duration;
        return this.hits.length == 0 ? still : Math.min(still, this.hits[0]);
    }

    /** How many blows it has. */
    public int getHits() {
        return this.hits.length;
    }

    /** The tick of a blow. */
    public int getHit(int number) {
        return this.hits[number];
    }

    /** Whether the game carries it ahead at some time. */
    public boolean isCarried() {
        return this.way.length > 0;
    }

    /** Whether it is on its way ahead at this tick. */
    public boolean isCarriedAt(double tick) {
        return this.isCarried() && tick + 1.0D > this.way[0][0] * 20.0D && tick < this.way[this.way.length - 1][0] * 20.0D;
    }

    /** The flight that it is on at this tick. */
    @Nullable
    public BossFlight flightAt(int tick) {
        for (BossFlight flight : this.flights) {
            if (flight.isOn(tick)) {
                return flight;
            }
        }
        return null;
    }

    public List<BossFlight> getFlights() {
        return this.flights;
    }

    public int[][] getTurns() {
        return this.turns;
    }

    public List<BossWarning> getWarnings() {
        return this.warnings;
    }

    public List<BossMark> getMarks() {
        return this.marks;
    }

    /** How many blocks ahead of its beginning it is at this tick. */
    public double ahead(double tick) {
        return this.along(tick, 1);
    }

    /** How many blocks above the ground it is at this tick. */
    public double up(double tick) {
        return this.along(tick, 2);
    }

    private double along(double tick, int side) {
        if (this.way.length == 0 || this.way[0].length <= side) {
            return 0.0D;
        }
        double seconds = tick / 20.0D;
        for (int i = 1; i < this.way.length; i++) {
            if (seconds < this.way[i][0]) {
                double part = Math.max(0.0D, seconds - this.way[i - 1][0]) / (this.way[i][0] - this.way[i - 1][0]);
                return this.way[i - 1][side] + part * (this.way[i][side] - this.way[i - 1][side]);
            }
        }
        return this.way[this.way.length - 1][side];
    }

    @Override
    public String toString() {
        return this.name;
    }
}
