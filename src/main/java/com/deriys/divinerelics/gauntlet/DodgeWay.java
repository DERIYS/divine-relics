package com.deriys.divinerelics.gauntlet;

import com.deriys.divinerelics.effects.BifrostProtection;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket.RelativeArgument;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/** Where a dodge leads: to where the wearer walks, or straight aside if they stand. If there is no safe spot, it is the closest direction that has one. */
public final class DodgeWay {
    static final double SHORTEST = 0.5D;
    static final double LONGEST = 2.0D;
    /** So many degrees are between two directions that are tried one after the other. */
    private static final double FAN = 22.5D;
    /** How far a dodge may lead up: not at all, onto a carpet, a slab, or a block. */
    private static final double[] UP = {0.0D, 0.0625D, 0.5625D, 1.0D};
    /** So high above the ground the feet may get by that, also out of a jump. A fence is higher. */
    private static final double HIGHEST = 1.0D;
    private static final double LEANS = 0.05D;
    private static final double A_LITTLE = 1.0E-4D;
    /** Whoever stands on the ground does so again afterwards, at most so much lower. Whoever is in the air stays there, but may have the ground so far below. */
    private static final double DOWN = 1.0625D;
    private static final double GROUND_BELOW = 2.0D;
    /** Nobody may end on an edge with only a corner of their body: below the middle the ground is hardly lower than below the rest. */
    private static final double STEADY = 0.6D;
    private static final double MIDDLE = 0.05D;
    /** The way is looked at in steps. They are shorter than a body is wide, so that not even a pane can hide in between. */
    private static final double STEP = 0.25D;
    /** The middle of the wearer passes so far beside the attacker. A shoulder may brush them, or the wearer would have to swerve too far. */
    private static final double AROUND_ATTACKER = 0.15D;
    /** Whoever already touches the attacker must not go further towards them than that: the cosine of the angle in between. */
    private static final double PAST_ATTACKER = 0.2D;

    private DodgeWay() {
    }

    /**
     * All directions around somebody, the best one first.
     *
     * @param walks where they walk, or {@code null} if they stand
     * @param blow  where the blow goes
     * @param left  whether somebody who stands rather goes to their left, seen along the blow
     */
    static List<Vec3> directions(@Nullable Vec3 walks, Vec3 blow, boolean left) {
        List<Vec3> directions = new ArrayList<>();
        if (walks != null) {
            directions.add(walks);
            for (double turn = FAN; turn < 180.0D; turn += FAN) {
                directions.add(turned(walks, turn));
                directions.add(turned(walks, -turn));
            }
            directions.add(turned(walks, 180.0D));
            return directions;
        }
        double side = left ? 1.0D : -1.0D;
        for (double back = 0.0D; back < 90.0D; back += FAN) { // more and more backwards
            directions.add(turned(blow, side * (90.0D - back)));
            directions.add(turned(blow, side * (back - 90.0D)));
        }
        directions.add(blow);
        for (double ahead = FAN; ahead < 90.0D; ahead += FAN) { // and only then towards the attacker
            directions.add(turned(blow, side * (90.0D + ahead)));
            directions.add(turned(blow, side * (-90.0D - ahead)));
        }
        return directions;
    }

    /** Around the vertical, seen from above to the left. */
    private static Vec3 turned(Vec3 way, double degrees) {
        double cos = Math.cos(Math.toRadians(degrees));
        double sin = Math.sin(Math.toRadians(degrees));
        return new Vec3(way.x * cos + way.z * sin, 0.0D, way.z * cos - way.x * sin);
    }

    /** @param blow where the blow goes */
    public static Vec3 find(LivingEntity wearer, Entity attacker, Vec3 blow) {
        Vec3 level = blow.multiply(1.0D, 0.0D, 1.0D);
        Vec3 flat = level.lengthSqr() < 1.0E-8D ? new Vec3(1.0D, 0.0D, 0.0D) : level.normalize(); // straight from above any side is fine
        double far = SHORTEST + wearer.getRandom().nextDouble() * (LONGEST - SHORTEST);
        for (Vec3 way : directions(Walking.of(wearer), flat, wearer.getRandom().nextBoolean())) {
            if (leadsThrough(wearer, attacker, way.scale(LONGEST))) {
                continue; // nor is a short step right up to the attacker a dodge: whoever walks at them slips past
            }
            for (double length : new double[]{far, (far + SHORTEST) / 2.0D, SHORTEST}) {
                Vec3 spot = leadsThrough(wearer, attacker, way.scale(length)) ? null : spot(wearer, way.scale(length));
                if (spot != null) {
                    return spot;
                }
            }
        }
        return aLittle(wearer, attacker);
    }

    /** Without any safe spot around: a small step within the own block, or none at all. The attack misses either way. */
    private static Vec3 aLittle(LivingEntity wearer, Entity attacker) {
        Vec3 place = wearer.position();
        Vec3 way = new Vec3(Mth.floor(place.x) + 0.3D + 0.4D * wearer.getRandom().nextDouble() - place.x, 0.0D, Mth.floor(place.z) + 0.3D + 0.4D * wearer.getRandom().nextDouble() - place.z);
        Vec3 spot = leadsThrough(wearer, attacker, way) ? null : spot(wearer, way);
        return spot == null ? place : spot;
    }

    /** Puts somebody there without turning their view, whatever they look at meanwhile. */
    public static void putAt(LivingEntity wearer, Vec3 place) {
        if (wearer instanceof ServerPlayer player) {
            player.connection.teleport(place.x, place.y, place.z, player.getYRot(), player.getXRot(), EnumSet.of(RelativeArgument.Y_ROT, RelativeArgument.X_ROT));
        } else {
            wearer.teleportTo(place.x, place.y, place.z);
        }
        Walking.putAt(wearer, place);
    }

    /** The safe spot at the end of that way, or {@code null} if something is in between, if there is no room for the body, or no ground below it. */
    @Nullable
    private static Vec3 spot(LivingEntity wearer, Vec3 wished) {
        AABB body = wearer.getBoundingBox();
        boolean stands = wearer.isOnGround();
        double height = stands ? 0.0D : falls(wearer, body, GROUND_BELOW);
        for (double up : UP) {
            if (up > 0.0D && (up + height > HIGHEST || !wearer.getLevel().noCollision(wearer, body.deflate(A_LITTLE).expandTowards(0.0D, up, 0.0D)))) {
                return null; // nobody can jump that high, or something is above the head
            }
            AABB lifted = body.move(0.0D, up, 0.0D);
            Vec3 way = along(wearer, lifted, wished);
            AABB there = lifted.move(way);
            double down = up + (stands ? DOWN : GROUND_BELOW);
            double falls = falls(wearer, there, down);
            double middle = falls(wearer, there.deflate(there.getXsize() / 2.0D - MIDDLE, 0.0D, there.getZsize() / 2.0D - MIDDLE), down);
            if (middle >= Math.min(down - A_LITTLE, falls + STEADY)) {
                continue;
            }
            Vec3 lands = wearer.position().add(way.x, up - falls, way.z);
            Vec3 spot = stands || falls < up ? lands : wearer.position().add(way);
            if (isFree(wearer, lifted.deflate(A_LITTLE), way) && BifrostProtection.hasRoomFor(wearer, spot) && BifrostProtection.hasRoomFor(wearer, lands)) {
                return spot;
            }
        }
        return null;
    }

    /** Whoever runs along a wall also leans against it a little. That must not keep them from dodging along it. */
    private static Vec3 along(LivingEntity wearer, AABB body, Vec3 way) {
        Vec3 slides = Entity.collideBoundingBox(wearer, way, body, wearer.getLevel(), List.of());
        return slides.distanceTo(way) < LEANS ? slides : way;
    }

    /** How far this body would fall until it stands on something, at most {@code most}. */
    private static double falls(LivingEntity wearer, AABB body, double most) {
        return -Entity.collideBoundingBox(wearer, new Vec3(0.0D, -most, 0.0D), body, wearer.getLevel(), List.of()).y;
    }

    private static boolean isFree(LivingEntity wearer, AABB body, Vec3 way) {
        int steps = Mth.ceil(way.length() / STEP);
        for (int i = 1; i <= steps; i++) {
            if (!wearer.getLevel().noCollision(wearer, body.move(way.scale((double) i / steps)))) {
                return false;
            }
        }
        return true;
    }

    private static boolean leadsThrough(LivingEntity wearer, Entity attacker, Vec3 way) {
        AABB body = attacker.getBoundingBox();
        if (body.intersects(wearer.getBoundingBox().move(way)) && !body.intersects(wearer.getBoundingBox())) {
            return true;
        }
        Vec3 from = wearer.getBoundingBox().getCenter();
        Vec3 there = body.getCenter().subtract(from).multiply(1.0D, 0.0D, 1.0D);
        AABB around = body.inflate(AROUND_ATTACKER, 1.0D, AROUND_ATTACKER);
        return around.contains(from) ? way.dot(there) > PAST_ATTACKER * way.length() * there.length() : around.clip(from, from.add(way)).isPresent();
    }
}
