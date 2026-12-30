package com.deriys.divinerelics.runic;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.blades.BladesTargets;
import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.util.GroundSurface;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The whirlwind of the Finger of Ruin on the server. It walks ahead by itself, lifts whoever is not too heavy, carries them along and throws them out in the end.
 * <p>
 * It holds nobody fast: they are only moved by their speed, like everything in this world. So they can be hit with every weapon, and a strong enough push or pull from somebody
 * else tears them out.
 */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID)
public final class Whirlwind {
    public static final int LASTS = 108;
    public static final double SLOW_START = 0.05D;
    public static final double FAST = 0.125D;
    public static final double HELD_UP = 0.022D;
    private static final double CATCHES = 1.55D;
    private static final double HURTS = 1.75D;
    private static final double PULLS = 3.4D;
    private static final double PULL = 0.045D;
    private static final double TALL = 6.0D;
    private static final int LETS_GO = LASTS - 14;
    private static final int CATCHES_UNTIL = LASTS - 22;
    /** For so long the whirlwind leaves somebody alone whom it has let go. */
    private static final int LEAVES_ALONE = 40;
    /** An outside push this much stronger than the whirlwind frees its victim, in blocks per tick. An ordinary hit does not. */
    private static final double FREES = 0.75D;
    private static final double FASTEST = 1.6D;
    private static final double CORRECTS = 0.15D;

    private static final List<Whirlwind> ALL = new ArrayList<>();

    /** Somebody who is whirled around. */
    private static final class Victim {
        private final LivingEntity body;
        private double angle;
        private double far;
        private double high;
        private final double wantedHigh;
        private final double pace;
        private final int since;
        /** The speed they were given last. */
        @Nullable
        private Vec3 given;
        /** Where they should have been a tick ago. */
        @Nullable
        private Vec3 wanted;

        private Victim(LivingEntity body, double angle, double far, double high, double wantedHigh, double pace, int since) {
            this.body = body;
            this.angle = angle;
            this.far = far;
            this.high = high;
            this.wantedHigh = wantedHigh;
            this.pace = pace;
            this.since = since;
        }

        /** Whether somebody else has pushed or pulled them hard since then. */
        private boolean isTornAway() {
            if (this.given == null || this.body instanceof Player) {
                return false;
            }
            Vec3 expected = new Vec3(this.given.x * 0.91D, (this.given.y - 0.08D) * 0.98D, this.given.z * 0.91D);
            Vec3 now = this.body.getDeltaMovement();
            return now.distanceTo(expected) > FREES && now.length() > expected.length();
        }
    }

    private final Wielder wielder;
    private final Vec3 ahead;
    private final Map<Integer, Victim> victims = new HashMap<>();
    private final Map<Integer, Integer> leftAlone = new HashMap<>();
    private Vec3 place;
    private double pace = SLOW_START;
    private int age;

    private Whirlwind(Wielder wielder, Vec3 place, Vec3 ahead) {
        this.wielder = wielder;
        this.place = place;
        this.ahead = ahead;
    }

    public static void start(Wielder wielder, Vec3 place, Vec3 ahead) {
        Whirlwind whirlwind = new Whirlwind(wielder, place, ahead);
        ALL.add(whirlwind);
        wielder.tell(RunicEvent.Kind.WHIRLWIND, place, ahead, 0);
        Lasting.start(wielder, whirlwind::tick, whirlwind::end);
    }

    /** Something else has got hold of somebody, for example the chain of the Blades of Chaos: from now on they belong to that. */
    public static void letGo(LivingEntity target) {
        for (Whirlwind whirlwind : ALL) {
            whirlwind.release(target);
        }
    }

    public static boolean holds(LivingEntity target) {
        return ALL.stream().anyMatch(whirlwind -> whirlwind.victims.containsKey(target.getId()));
    }

    private void end() {
        this.victims.clear();
        ALL.remove(this);
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        ALL.clear();
    }

    private void release(LivingEntity target) {
        if (this.victims.remove(target.getId()) != null) {
            this.leftAlone.put(target.getId(), this.age + LEAVES_ALONE);
        }
    }

    private boolean tick() {
        this.age++;
        if (this.age > LASTS) {
            this.end();
            return false;
        }
        this.walk();
        if (this.age % 5 == 0) {
            this.wielder.tell(RunicEvent.Kind.WHIRLWIND_IS_AT, this.place, this.ahead, this.age);
        }
        for (LivingEntity target : this.wielder.around(this.place, PULLS, TALL)) {
            double far = Wielder.far(this.place, target) - target.getBbWidth() / 2.0D;
            boolean heavy = BladesTargets.isHeavy(target);
            if (!heavy && RunicServer.pushed(target) == 1.0D && !this.victims.containsKey(target.getId()) && this.age < CATCHES_UNTIL && this.leftAlone.getOrDefault(target.getId(), 0) <= this.age) {
                if (far < CATCHES) {
                    this.lift(target);
                } else {
                    Wielder.push(target, Wielder.away(this.place, target, this.ahead).scale(-PULL));
                }
            }
            if (far < HURTS && this.age % 10 == 5 && this.age < LASTS - 8) {
                this.hurt(target, heavy);
            }
        }
        for (Victim victim : List.copyOf(this.victims.values())) {
            this.whirl(victim);
        }
        return true;
    }

    private void walk() {
        boolean heldUp = this.wielder.around(this.place, 1.2D).stream().anyMatch(BladesTargets::isHeavy);
        this.pace = Mth.lerp(0.2D, this.pace, this.age < 8 ? SLOW_START : heldUp ? HELD_UP : FAST);
        Vec3 next = this.place.add(this.ahead.scale(this.pace));
        double ground = GroundSurface.nearest(this.wielder.level(), next.x, next.z, this.place.y, 1, 3);
        if (ground != GroundSurface.WALL) { // in front of a wall it stays where it is
            this.place = new Vec3(next.x, ground == GroundSurface.NONE ? this.place.y : ground, next.z);
        }
    }

    private void hurt(LivingEntity target, boolean heavy) {
        Vec3 before = target.getDeltaMovement();
        if (this.wielder.hit(target, (heavy ? RunicSettings.FINGER_WHIRL_HEAVY : RunicSettings.FINGER_WHIRL).get(), Wielder.Element.WIND, Vec3.ZERO)) {
            target.setDeltaMovement(before);
            this.wielder.tell(RunicEvent.Kind.WHIRL_HITS, target, Vec3.ZERO, 0);
        }
    }

    private void lift(LivingEntity target) {
        Vec3 way = target.position().subtract(this.place);
        target.stopRiding();
        this.victims.put(target.getId(), new Victim(target, Mth.atan2(way.z, way.x), Math.max(0.5D, way.horizontalDistance()), way.y, 1.6D + 1.7D * this.wielder.random().nextDouble(),
                0.29D + 0.08D * this.wielder.random().nextDouble(), this.age));
    }

    private void whirl(Victim victim) {
        LivingEntity body = victim.body;
        if (!body.isAlive() || body.isRemoved()) {
            this.victims.remove(body.getId());
            return;
        }
        if (victim.isTornAway()) {
            this.release(body);
            return;
        }
        if (this.age >= LETS_GO) {
            this.throwOut(victim);
            return;
        }
        int since = this.age - victim.since;
        victim.angle += victim.pace * Curves.smooth(since / 8.0D);
        victim.far = Mth.lerp(0.1D, victim.far, 0.8D + 0.15D * victim.wantedHigh);
        victim.high = Mth.lerp(0.08D, victim.high, victim.wantedHigh + 0.32D * Math.sin(since * 0.16D));
        Vec3 wanted = this.place.add(Math.cos(victim.angle) * victim.far, victim.high, Math.sin(victim.angle) * victim.far);
        Vec3 way = wanted.subtract(body.position());
        if (body instanceof Player) { // their own client moves them, a little later: chasing after the exact place would fling them around
            way = victim.wanted == null ? way.scale(CORRECTS) : wanted.subtract(victim.wanted).add(way.scale(CORRECTS));
        }
        victim.wanted = wanted;
        this.move(victim, way.length() > FASTEST ? way.normalize().scale(FASTEST) : way);
    }

    private void move(Victim victim, Vec3 speed) {
        LivingEntity body = victim.body;
        victim.given = speed;
        body.setDeltaMovement(speed);
        body.hasImpulse = true;
        body.resetFallDistance();
        if (body instanceof Player) {
            body.hurtMarked = true; // their own client moves them
        }
        if (body instanceof Mob mob) {
            mob.getNavigation().stop();
        }
    }

    /** In the end everybody flies out of it, and the ground does the rest. */
    private void throwOut(Victim victim) {
        LivingEntity body = victim.body;
        this.release(body);
        this.move(victim, new Vec3(Math.cos(victim.angle), 0.0D, Math.sin(victim.angle)).scale(0.55D).add(this.ahead.scale(0.25D)).add(0.0D, 0.42D, 0.0D));
        int[] flown = {0};
        Lasting.start(this.wielder, () -> {
            flown[0]++;
            if (!body.isAlive() || body.isRemoved() || flown[0] > 80) {
                return false;
            }
            body.resetFallDistance();
            if (flown[0] <= 3 || !body.isOnGround()) {
                return true;
            }
            this.wielder.hit(body, RunicSettings.FINGER_LANDING.get(), Wielder.Element.WIND, Vec3.ZERO);
            return false;
        });
    }
}
