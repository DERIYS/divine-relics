package com.deriys.divinerelics.miniboss.frostancient;

import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback.OnShield;
import com.deriys.divinerelics.miniboss.BossBlow;
import com.deriys.divinerelics.runic.Frozen;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * The beam of cold out of his open chest, on the server. It goes where his chest points in the animation: he turns his trunk from his right to his left
 * while it burns. On top of that he follows his enemy, but more slowly than one walks.
 */
public final class FrostBeam {
    /** The first and the last tick of it. */
    public static final int BEGINS = 36;
    public static final int ENDS = 56;
    /** As far as it reaches where nothing is in its way. */
    public static final double REACH = 16.0D;
    /** It is as thick as a player. */
    private static final double HALF_WIDTH = 0.35D;
    /** Degrees a tick. */
    private static final float FOLLOWS = 0.6F;
    /** Up and down it follows a little faster, and at most so many degrees from where his chest points: an enemy may stand on a slope. */
    private static final float TILTS = 2.0F;
    private static final float FARTHEST_DOWN = 35.0F;
    private static final float FARTHEST_UP = 20.0F;
    /** It hurts the same one no more often than this, in ticks. */
    private static final int BETWEEN = 2;
    private static final int CHILLS = 40;
    private static final int EVERY_ICE = 3;
    /** It ends a little before what it meets, so the ice lies on the right side of a wall. */
    private static final double BEFORE = 0.05D;
    /** The columns of {@link #WAY}: how far ahead, to his right and up the core is, and which way the chest points, in degrees. */
    private static final int AHEAD = 1;
    private static final int RIGHT = 2;
    private static final int UP = 3;
    private static final int POINTS_LEFT = 4;
    private static final int POINTS_UP = 5;
    /** Read off the animation. The first column is the tick. */
    private static final double[][] WAY = {
            {36, 0.75D, 0.34D, 2.35D, -22.0D, -19.6D}, {38, 0.66D, 0.39D, 2.33D, -24.0D, -17.7D}, {40, 0.61D, 0.38D, 2.36D, -24.0D, -16.7D},
            {42, 0.59D, 0.34D, 2.37D, -20.7D, -16.2D}, {44, 0.60D, 0.23D, 2.39D, -14.7D, -15.8D}, {46, 0.61D, 0.10D, 2.40D, -6.7D, -15.4D},
            {48, 0.61D, -0.03D, 2.41D, 2.0D, -15.0D}, {50, 0.60D, -0.18D, 2.43D, 10.9D, -14.5D}, {52, 0.57D, -0.31D, 2.44D, 18.6D, -14.2D},
            {54, 0.55D, -0.37D, 2.44D, 23.5D, -14.0D}, {56, 0.53D, -0.39D, 2.44D, 25.1D, -14.2D}};

    private final FrostAncient ancient;
    /** Whom it has met, how often, and when it may hurt them again. */
    private final Map<Integer, Touch> met = new HashMap<>();

    private static final class Touch {
        private int count;
        private int next;
    }

    FrostBeam(FrostAncient ancient) {
        this.ancient = ancient;
    }

    static boolean burnsAt(int tick) {
        return tick >= BEGINS && tick <= ENDS;
    }

    /** One of the numbers of {@link #WAY} at a tick. @param which its column */
    static double number(int which, double tick) {
        double place = Mth.clamp((tick - BEGINS) / 2.0D, 0.0D, WAY.length - 1.0D);
        int before = Math.min((int) place, WAY.length - 2);
        return Mth.lerp(place - before, WAY[before][which], WAY[before + 1][which]);
    }

    /** Where it begins at a tick of the move, when he stands there and faces that way. */
    public static Vec3 from(Vec3 feet, float yaw, double tick) {
        Vec3 forward = Vec3.directionFromRotation(0.0F, yaw);
        double ahead = number(AHEAD, tick);
        double right = number(RIGHT, tick);
        return feet.add(forward.x * ahead - forward.z * right, number(UP, tick), forward.z * ahead + forward.x * right);
    }

    /** @param tilt so many degrees higher than his chest points. @return which way it goes then */
    public static Vec3 way(float yaw, double tick, float tilt) {
        return Vec3.directionFromRotation((float) -number(POINTS_UP, tick) - tilt, (float) (yaw - number(POINTS_LEFT, tick)));
    }

    /** How much higher or lower than usual it has to go for this one. */
    private float wantedTilt(@Nullable LivingEntity target) {
        if (target == null) {
            return 0.0F;
        }
        Vec3 way = target.position().subtract(this.ancient.position());
        return Mth.clamp((float) Math.toDegrees(Math.atan2(way.y, Math.max(1.5D, way.horizontalDistance()))), -FARTHEST_DOWN, FARTHEST_UP);
    }

    /** Where it ends: at the first block in its way. */
    public static Vec3 end(Level level, FrostAncient ancient, Vec3 from, Vec3 way) {
        return level.clip(new ClipContext(from, from.add(way.scale(REACH)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, ancient)).getLocation().subtract(way.scale(BEFORE));
    }

    /** Whether it leaves ice at its end in this tick. */
    public static boolean laysIceAt(int tick) {
        return (tick - BEGINS) % EVERY_ICE == 0;
    }

    /** Every tick of the move. */
    void tick(int tick) {
        if (tick < BEGINS) {
            this.met.clear();
        }
        if (!burnsAt(tick)) {
            return;
        }
        this.ancient.follow(FOLLOWS);
        float wanted = this.wantedTilt(this.ancient.aimsAt());
        this.ancient.setBeamTilt(tick == BEGINS ? wanted : Mth.approach(this.ancient.getBeamTilt(), wanted, TILTS));
        Vec3 from = from(this.ancient.position(), this.ancient.getYRot(), tick);
        Vec3 to = end(this.ancient.level, this.ancient, from, way(this.ancient.getYRot(), tick, this.ancient.getBeamTilt()));
        if (laysIceAt(tick)) {
            this.ancient.getIcyGround().lay(to, IcyGround.OF_BEAM);
        }
        AABB room = new AABB(from, to).inflate(1.0D);
        for (LivingEntity victim : this.ancient.level.getEntitiesOfClass(LivingEntity.class, room, victim -> victim != this.ancient
                && victim.getBoundingBox().inflate(HALF_WIDTH).clip(from, to).isPresent())) {
            Touch touch = this.met.computeIfAbsent(victim.getId(), id -> new Touch());
            if (tick >= touch.next && touch.count < FrostAncientSettings.BEAM_MOST.get()) {
                touch.next = tick + BETWEEN;
                touch.count++;
                this.strike(victim, touch, number(POINTS_LEFT, tick));
            }
        }
    }

    /** It pushes along its own way, also whoever holds up a shield. Whoever parries it has turned it aside: this beam does nothing more to them. */
    private void strike(LivingEntity victim, Touch touch, double left) {
        double push = touch.count == 1 ? 1.2D : 0.9D;
        victim.invulnerableTime = 0; // every hit counts, also right after another one
        BossBlow blow = BossBlow.of(this.ancient, FrostAncientSettings.BEAM_DAMAGE.get()).onShield(OnShield.HOLDS, 1.0D)
                .throwing(push * Math.cos(left * Mth.DEG_TO_RAD), -push * Math.sin(left * Mth.DEG_TO_RAD), 0.0D)
                .also(hurt -> {
                    Frozen.slow(hurt, CHILLS);
                    if (touch.count == FrostAncientSettings.BEAM_MOST.get()) { // the last one, so nothing hits somebody who cannot move
                        Frozen.freeze(hurt, FrostAncientSettings.BEAM_FREEZES.get());
                    }
                }).whenParried(parried -> touch.count = FrostAncientSettings.BEAM_MOST.get());
        this.ancient.strikeFromAfar(true, () -> blow.one(victim));
    }
}
