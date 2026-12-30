package com.deriys.divinerelics.runic;

import com.deriys.divinerelics.util.GroundSurface;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The spikes of ice that Ivaldi's Anvil leaves behind. Whoever steps on one makes it explode: a little damage, and frozen solid for a while. Server and clients work out the
 * same spikes from the same number, so nobody has to send them. If the block below one is broken, it falls, see {@link LooseIce}.
 */
public final class IceField {
    /** They hurt nobody before they have grown. */
    private static final int GROWS = 9;
    private static final int BETWEEN_TWO = 10;
    private static final double LOW = 0.5D;
    private static final double LEAST_AHEAD = -0.2D;

    /**
     * One spike.
     *
     * @param number always the same for the same spike, even if somebody has built something where another one would be
     * @param lean where it points
     * @param late when it comes out of the ground, in ticks after the shockwave
     */
    public record Spike(int number, Vec3 place, Vec3 lean, double height, double width, double late, double life, double seed) {
        private double reach() {
            return this.width * 0.55D + 0.12D;
        }
    }

    private record Ring(int count, double far, double height, double width) {
    }

    private static final Ring[] FIRST = {new Ring(7, 1.9D, 0.7D, 0.25D), new Ring(11, 3.1D, 1.05D, 0.33D), new Ring(15, 4.3D, 0.8D, 0.28D)};
    private static final Ring[] SECOND = {new Ring(8, 2.2D, 0.8D, 0.27D), new Ring(14, 4.0D, 1.35D, 0.38D), new Ring(20, 5.9D, 1.0D, 0.32D)};
    /** How long the first ones stand: until the second shockwave breaks them. */
    private static final int UNTIL_SECOND = 22;
    private static final int LONG = 162;

    private final Wielder wielder;
    private final List<Spike> spikes;
    private final List<LooseIce> ice;
    private final boolean[] gone;
    private final Map<Integer, Integer> steppedOn = new HashMap<>();
    private int age;

    private IceField(Wielder wielder, List<Spike> spikes) {
        this.wielder = wielder;
        this.spikes = spikes;
        this.ice = spikes.stream().map(spike -> new LooseIce(spike.place)).toList();
        this.gone = new boolean[spikes.size()];
    }

    /** All spikes around a place, in the same order for everybody. */
    public static List<Spike> spikes(Level level, Vec3 middle, float yaw, int seed, boolean second) {
        RandomSource random = RandomSource.create(seed);
        List<Spike> spikes = new ArrayList<>();
        Vec3 ahead = Wielder.ahead(yaw);
        Ring[] rings = second ? SECOND : FIRST;
        int number = 0;
        for (int r = 0; r < rings.length; r++) {
            Ring ring = rings[r];
            for (int i = 0; i < ring.count; i++) {
                number++;
                double angle = (i + (r == 1 ? 0.5D : 0.0D) + both(random) * (second ? 0.26D : 0.22D)) / ring.count * Mth.TWO_PI - yaw * Mth.DEG_TO_RAD + (second ? 0.3D : 0.0D);
                Vec3 out = new Vec3(Math.sin(angle), 0.0D, Math.cos(angle));
                Vec3 place = middle.add(out.scale(ring.far + both(random) * (second ? 0.28D : 0.18D)));
                double outwards = second ? 0.50D + 0.30D * random.nextDouble() : 0.34D + 0.24D * random.nextDouble();
                Vec3 lean = out.scale(outwards).add(both(random) * 0.13D, 1.0D, both(random) * 0.13D).normalize();
                double height = ring.height * (0.7D + 0.6D * random.nextDouble());
                double width = ring.width * (0.85D + 0.35D * random.nextDouble());
                double longer = 18.0D * random.nextDouble();
                double seedOfItsOwn = random.nextDouble();
                double ground = GroundSurface.nearest(level, place.x, place.z, middle.y, 1, 2);
                if (r == 0 && out.dot(ahead) < LEAST_AHEAD || Double.isInfinite(ground) || !isOpen(level, middle, new Vec3(place.x, ground, place.z))) {
                    continue; // not at the player's own heels, and not behind walls
                }
                double late = second ? (ring.far - 0.7D) / 1.15D : (ring.far - 1.0D) * 0.95D;
                double life = second ? LONG + longer : UNTIL_SECOND + (ring.far - 0.6D) / 1.15D - late;
                spikes.add(new Spike(number, new Vec3(place.x, ground, place.z), lean, height, width, late, life, seedOfItsOwn));
            }
        }
        return spikes;
    }

    private static boolean isOpen(Level level, Vec3 middle, Vec3 place) {
        return level.clip(new ClipContext(middle.add(0.0D, Wielder.LOOKS_FROM, 0.0D), place.add(0.0D, Wielder.LOOKS_FROM, 0.0D), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null)).getType() == HitResult.Type.MISS;
    }

    private static double both(RandomSource random) {
        return random.nextDouble() * 2.0D - 1.0D;
    }

    public static void grow(Wielder wielder, Vec3 middle, float yaw, boolean second) {
        int seed = wielder.random().nextInt(Integer.MAX_VALUE);
        wielder.tell(second ? RunicEvent.Kind.MORE_ICE_GROWS : RunicEvent.Kind.ICE_GROWS, middle, new Vec3(yaw, 0.0D, 0.0D), seed);
        Lasting.start(wielder, new IceField(wielder, spikes(wielder.level(), middle, yaw, seed, second))::tick);
    }

    private boolean tick() {
        this.age++;
        boolean more = false;
        for (int i = 0; i < this.spikes.size(); i++) {
            Spike spike = this.spikes.get(i);
            if (this.gone[i] || this.age > spike.late + spike.life - 1.0D) {
                continue;
            }
            more = true;
            LooseIce ice = this.ice.get(i);
            ice.tick(this.wielder.level());
            if (this.age < spike.late + GROWS || ice.isGone()) {
                continue;
            }
            for (LivingEntity target : this.wielder.around(ice.place(), spike.reach(), LOW)) {
                if (this.steppedOn.getOrDefault(target.getId(), -BETWEEN_TWO) + BETWEEN_TWO <= this.age) {
                    this.steppedOn.put(target.getId(), this.age);
                    this.gone[i] = true;
                    this.burst(spike, ice.place(), target);
                    break;
                }
            }
        }
        return more;
    }

    private void burst(Spike spike, Vec3 place, LivingEntity target) {
        this.wielder.tell(new RunicEvent(RunicEvent.Kind.SPIKE_BURSTS, target.getId(), place, spike.lean, spike.number));
        if (this.wielder.blast(target, RunicSettings.ICE_SPIKE.get(), Wielder.Element.FROST, new Vec3(0.0D, 0.1D, 0.0D))) {
            Frozen.freezeMore(this.wielder, target, RunicSettings.ICE_SPIKE_FREEZES.get());
        }
    }
}
