package com.deriys.divinerelics.gametest.support;

import com.deriys.divinerelics.bounce.WeaponPose;
import com.deriys.divinerelics.entities.client.render.ReturnPose;
import com.deriys.divinerelics.entities.entity.ThrownMjolnir;
import com.deriys.divinerelics.recall.ReturnFlight;
import com.deriys.divinerelics.recall.ReturningWeapon;
import net.minecraft.util.Mth;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Follows a thrown weapon that bounces off, on the server and on the screen of its owner, and writes down what one sees there. */
public final class BounceWatch<E extends ReturningWeapon> {
    /** How many pictures there are in a tick. */
    private static final int PICTURES = 4;
    /** A weapon that moves less than this from one picture to the next seems to stand still. */
    private static final double STILL = 0.04D;
    /** So many ticks after the hit it is on its way up and must not stand still. Later it does so at the top. */
    private static final int COMES_OFF = 5;

    private final Arena arena;
    private final TestPlayer owner;
    public final E weapon;
    public final ClientCopy<E> screen;
    private final Predicate<E> hasHit;
    private final int clockAhead;
    private final int mayBeBehind;
    /** The end of the handle, where a jump can be seen best, and the heavy point around which everything turns. */
    private final double[] handle;
    private final double[] middle;
    public final List<String> jumps = new ArrayList<>();
    /** Where it was on the server in the last ticks. A client only knows what the server did one tick ago. Without a pause in which it could catch up, it may be another one behind. */
    private final Deque<Vec3> onServer = new ArrayDeque<>();
    public double highest = Double.NEGATIVE_INFINITY;
    public double farthestJump;
    public double farthestFromServer;
    /** How long it stands still at most before it comes off, in ticks. */
    public double longestPause;
    private int still;
    public int ticks;
    public int ticksShown;
    public boolean landed;

    private BounceWatch(Arena arena, TestPlayer owner, E weapon, Predicate<E> hasHit, int clockAhead) {
        this.arena = arena;
        this.owner = owner;
        this.weapon = weapon;
        this.screen = ClientCopy.of(owner, weapon);
        this.hasHit = hasHit;
        this.clockAhead = clockAhead;
        this.handle = weapon instanceof ThrownMjolnir ? new double[]{0.0D, 1.1D} : new double[]{0.356D, 1.75D};
        this.middle = weapon instanceof ThrownMjolnir ? new double[]{0.0D, 0.17D} : new double[]{0.356D, 0.42D};
        this.mayBeBehind = weapon instanceof ThrownMjolnir ? 2 : 1;
        this.onServer.add(weapon.position());
    }

    /**
     * Follows the weapon as soon as its owner can see it.
     *
     * @param hasHit     whether it has hit what it bounces off, on the server
     * @param clockAhead by how many ticks the clock of the player's game differs from the one of the server
     */
    public static <E extends ReturningWeapon> void start(Arena arena, TestPlayer owner, E weapon, Predicate<E> hasHit, int clockAhead, Consumer<BounceWatch<E>> asSoonAsItFlies) {
        start(arena, owner, weapon, hasHit, clockAhead, null, asSoonAsItFlies);
    }

    /**
     * @param behind how many ticks the weapon on the screen is behind the one on the server; negative if it is ahead. In the game all of that happens,
     *               because both only count to twenty a second and not together. {@code null}: as it comes
     */
    public static <E extends ReturningWeapon> void start(Arena arena, TestPlayer owner, E weapon, Predicate<E> hasHit, int clockAhead, @Nullable Integer behind, Consumer<BounceWatch<E>> asSoonAsItFlies) {
        arena.when(() -> ClientCopy.of(owner, weapon) != null, () -> {
            BounceWatch<E> watch = new BounceWatch<>(arena, owner, weapon, hasHit, clockAhead);
            while (behind != null && watch.screen.entity().tickCount < weapon.tickCount - behind) {
                watch.screen.tick();
            }
            arena.everyTick(watch::tick);
            asSoonAsItFlies.accept(watch);
        });
    }

    private void tick() {
        if (this.weapon.isRemoved()) {
            return;
        }
        WeaponPose before = this.drawn(1.0F);
        ServerLevelData clock = (ServerLevelData) this.arena.level().getLevelData();
        clock.setGameTime(clock.getGameTime() + this.clockAhead);
        this.screen.tick();
        clock.setGameTime(clock.getGameTime() - this.clockAhead);
        WeaponPose after = this.drawn(0.0F);
        double jump = place(after, this.handle).distanceTo(place(before, this.handle));
        if (this.hasHit.test(this.weapon) && jump > 0.05D) {
            this.jumps.add(String.format(Locale.ROOT, "%.2f in tick %d, from %s to %s", jump, this.ticks, before, after));
            this.farthestJump = Math.max(this.farthestJump, jump);
        }
        if (this.hasHit.test(this.weapon) && !this.landed) {
            this.ticks++;
            this.ticksShown += this.screen.entity().bounce().isShown() ? 1 : 0;
            this.highest = Math.max(this.highest, this.arena.relative(this.weapon.position()).y);
            this.lookForAPause();
            Vec3 shown = this.screen.entity().position();
            double nearest = this.onServer.stream().mapToDouble(shown::distanceTo).min().orElseThrow();
            if (this.onServer.size() == this.mayBeBehind) {
                this.farthestFromServer = Math.max(this.farthestFromServer, Math.min(nearest, shown.distanceTo(this.weapon.position())));
            }
            this.landed = this.weapon.isStuck();
        }
        this.onServer.add(this.weapon.position());
        if (this.onServer.size() > this.mayBeBehind) {
            this.onServer.remove();
        }
    }

    private void lookForAPause() {
        for (int i = 1; i <= PICTURES && this.ticks <= COMES_OFF; i++) {
            double step = place(this.drawn((float) i / PICTURES), this.middle).distanceTo(place(this.drawn((i - 1.0F) / PICTURES), this.middle));
            this.still = step < STILL ? this.still + 1 : 0;
            this.longestPause = Math.max(this.longestPause, (double) this.still / PICTURES);
        }
    }

    private static Vec3 place(WeaponPose pose, double[] point) {
        return pose.point(point[0], point[1]);
    }

    /** Where the end of the handle is on the screen. */
    public Vec3 handle() {
        return place(this.drawn(1.0F), this.handle);
    }

    /** How the weapon is drawn, {@code partialTick} after the last tick. */
    private WeaponPose drawn(float partialTick) {
        E shown = this.screen.entity();
        ReturnFlight flight = shown.returnFlight();
        if (flight.path() != null) {
            double age = Math.max(0.0D, flight.age() - 1 + partialTick);
            ReturnPose.Style style = shown instanceof ThrownMjolnir ? ReturnPose::hammer : ReturnPose::axe;
            ReturnPose pose = style.at(flight.path(), age, ReturnFlight.hand(this.owner, 1.0F), flight.restYaw(), flight.restAngle());
            float bounced = (float) Math.max(0.0D, 1.0D - flight.path().time(age) / 0.25D);
            bounced = bounced * bounced * (3.0F - 2.0F * bounced);
            return new WeaponPose(pose.position(), pose.yaw(), shown.bounce().restLean() * bounced, pose.angle(), shown.bounce().restTwist() * bounced);
        }
        return shown.bounce().isShown() ? shown.bounce().pose(partialTick)
                : new WeaponPose(shown.getPosition(partialTick), Mth.rotLerp(partialTick, shown.yRotO, shown.getYRot()), 0.0F, shown.restingAngle(partialTick), 0.0F);
    }
}
