package com.deriys.divinerelics.gametest.support;

import com.deriys.divinerelics.entities.client.render.ReturnPose;
import com.deriys.divinerelics.recall.ReturnFlight;
import com.deriys.divinerelics.recall.ReturningWeapon;
import com.deriys.divinerelics.entities.entity.ThrownMjolnir;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Writes down how a called weapon flies back on the screen of its owner, and says what was wrong with it. */
public final class WayBack<E extends ReturningWeapon> {
    private final Arena arena;
    private final TestPlayer owner;
    private final E weapon;
    private final ClientCopy<E> screen;
    private final List<Vec3> places = new ArrayList<>();
    /** How the weapon is turned on the screen: its angle in the plane of its flight, and the direction of that plane. */
    private final List<float[]> turns = new ArrayList<>();
    private Vec3 onServer;
    private double farthestFromServer;
    private double lastDistanceToHand;

    private WayBack(Arena arena, TestPlayer owner, E weapon) {
        this.arena = arena;
        this.owner = owner;
        this.weapon = weapon;
        this.screen = ClientCopy.of(owner, weapon);
        for (int i = 0; i < 4; i++) {
            this.screen.tick(); // everything the owner has seen of it so far, the throw included, until it lies still
        }
        this.places.add(this.screen.entity().position());
        this.turns.add(this.turn());
        this.onServer = weapon.position();
    }

    private float[] turn() {
        E shown = this.screen.entity();
        ReturnFlight flight = shown.returnFlight();
        if (flight.path() == null) {
            return new float[]{shown.restingAngle(1.0F), shown.getYRot()};
        }
        ReturnPose.Style style = shown instanceof ThrownMjolnir ? ReturnPose::hammer : ReturnPose::axe;
        ReturnPose pose = style.at(flight.path(), flight.age(), ReturnFlight.hand(this.owner, 1.0F), flight.restYaw(), flight.restAngle());
        return new float[]{pose.angle(), pose.yaw()};
    }

    /** Start this when the weapon has come to rest, right before it is called. */
    public static <E extends ReturningWeapon> WayBack<E> watch(Arena arena, TestPlayer owner, E weapon) {
        WayBack<E> way = new WayBack<>(arena, owner, weapon);
        arena.everyTick(way::tick);
        return way;
    }

    private void tick() {
        if (this.weapon.isRemoved()) {
            return;
        }
        this.screen.tick();
        if (this.screen.entity().isReturning()) {
            Vec3 place = this.screen.entity().position();
            this.places.add(place);
            this.turns.add(this.turn());
            // A client only knows what the server did one tick ago.
            this.farthestFromServer = Math.max(this.farthestFromServer, place.distanceTo(this.onServer));
            this.lastDistanceToHand = place.distanceTo(ReturnFlight.hand(this.owner, 1.0F));
        }
        this.onServer = this.weapon.position();
    }

    /**
     * From slow to fast, without a jerk, in a curve on the right side of the owner, right into the hand.
     *
     * @param breaksLoose how many degrees it may turn in each of the first two ticks, in which it only breaks loose. That depends on how it lies there
     */
    public void expectSmoothCurve(double leastSwing, float breaksLoose) {
        int ticks = this.places.size() - 1;
        this.arena.expect(ticks >= 8, "The way back should be seen on the screen, but lasted only " + ticks + " ticks");
        List<Double> steps = new ArrayList<>();
        for (int i = 1; i <= ticks; i++) {
            steps.add(this.places.get(i).distanceTo(this.places.get(i - 1)));
        }
        String speeds = "; blocks per tick: " + steps.stream().map(step -> String.format(Locale.ROOT, "%.2f", step)).toList();
        this.arena.expect(steps.get(0) < 0.25D, "It should break loose slowly" + speeds);
        for (int i = 1; i < steps.size(); i++) {
            this.arena.expect(steps.get(i) > steps.get(i - 1) - 0.15D && steps.get(i) < steps.get(i - 1) + 0.8D, "It should get faster evenly, but jerks in tick " + (i + 1) + speeds);
        }
        this.arena.expect(this.farthestFromServer < 0.5D, "Client and server should agree where it is, but are " + this.farthestFromServer + " blocks apart");
        this.arena.expect(this.lastDistanceToHand < 0.5D, "It should disappear in the hand, but was still " + this.lastDistanceToHand + " blocks away");

        for (int i = 1; i < this.turns.size(); i++) {
            float angle = Math.abs(Mth.wrapDegrees(this.turns.get(i)[0] - this.turns.get(i - 1)[0]));
            float yaw = Math.abs(Mth.wrapDegrees(this.turns.get(i)[1] - this.turns.get(i - 1)[1]));
            float most = i <= 2 ? breaksLoose : 100.0F;
            this.arena.expect(angle < most && yaw < most, "It should turn smoothly from the way it lay there, but in tick " + i + " it turns by " + angle + " and " + yaw + " degrees; angles: "
                    + this.turns.stream().map(turn -> Math.round(turn[0])).toList());
        }

        Vec3 start = this.places.get(0);
        Vec3 way = ReturnFlight.hand(this.owner, 1.0F).subtract(start);
        Vec3 right = new Vec3(way.z, 0.0D, -way.x).normalize(); // as seen by the owner, who looks at the weapon
        double swing = this.places.stream().mapToDouble(place -> place.subtract(start).dot(right)).max().orElse(0.0D);
        this.arena.expect(swing > leastSwing, "It should swing out to the right of its owner, but only by " + swing + " blocks");
    }
}
