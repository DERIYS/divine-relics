package com.deriys.divinerelics.blades;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/** Keeps the movements that have been worked out. The usual ones are made once; for pull, flight and wheel there is one for every distance and moment. */
public final class Motions {
    private static final int KEPT = 48;
    /** Where a target ends that is pulled, in front of the player. */
    public static final double PULLED_TO = 2.3D;
    /** How far away a target is counts in tenths of a block. */
    private static final double STEPS_PER_BLOCK = 10.0D;
    private static final Map<String, Motion> READY = new LinkedHashMap<>(64, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Motion> eldest) {
            return this.size() > KEPT;
        }
    };

    private Motions() {
    }

    private static Motion get(String name, Supplier<Motion> maker) {
        synchronized (READY) {
            Motion motion = READY.get(name);
            if (motion != null) {
                return motion;
            }
        }
        Motion made = maker.get();
        synchronized (READY) {
            READY.put(name, made);
        }
        return made;
    }

    /** Works out what is needed most often, so that the first blow does not have to wait. May be called from any thread. */
    public static void prepare() {
        calm();
        for (int cut = 1; cut <= Timing.CUTS; cut++) {
            cuts(cut);
        }
        miss();
        spin();
    }

    public static Motion calm() {
        return get("calm", () -> new Motion(Moves.calm(), null));
    }

    /** The five cuts, broken off after a number of them. */
    public static Motion cuts(int number) {
        return get("cuts" + number, () -> new Motion(Moves.cuts(number), null));
    }

    public static Motion miss() {
        return get("miss", () -> new Motion(Moves.miss(), null));
    }

    public static double rounded(double far) {
        return Math.round(far * STEPS_PER_BLOCK) / STEPS_PER_BLOCK;
    }

    /** @param letGo when the button was let go, 0 if it was not */
    public static Motion pull(double far, double letGo) {
        double distance = rounded(far);
        int from = Timing.dragFrom(distance);
        int until = Timing.dragUntil(distance);
        return get("pull" + distance + "/" + letGo, () -> new Motion(Moves.pull(distance, letGo), tick -> {
            double stops = letGo > 0.0D ? Math.min(tick, letGo) : tick;
            return new Vec3(0.05D * dragged(stops, from, until), 1.35D + hop(stops, from, until), Mth.lerp(dragged(stops, from, until), distance, PULLED_TO) - 0.2D);
        }));
    }

    /** How much of its way the target has made: slowly at first, then faster and faster. */
    public static double dragged(double tick, int from, int until) {
        double part = Mth.clamp((tick - from) / (until - from), 0.0D, 1.0D);
        return part * part * (1.7D - 0.7D * part);
    }

    /** How high it hops on the way. */
    public static double hop(double tick, int from, int until) {
        double part = Mth.clamp((tick - from) / (until - from), 0.0D, 1.0D);
        return 2.8D * part * (1.0D - part);
    }

    public static Motion fly(double far, double letGo) {
        double distance = rounded(far);
        return get("fly" + distance + "/" + letGo, () -> new Motion(Moves.fly(distance, letGo), tick -> new Vec3(0.0D, 1.95D, distance - 0.5D)));
    }

    /** The wheel while nobody knows yet when it will strike. */
    public static Motion spin() {
        return wheel(Timing.LONGEST_SPIN, false);
    }

    public static Motion wheel(int letGo, boolean near) {
        return get("wheel" + letGo + near, () -> new Motion(Moves.wheel(letGo, near), near ? null : tick -> new Vec3(0.0D, 0.12D, FireWheel.AHEAD)));
    }

    public static Motion wheelStopped(int letGo) {
        return get("stopped" + letGo, () -> new Motion(Moves.wheelStopped(letGo), null));
    }
}
