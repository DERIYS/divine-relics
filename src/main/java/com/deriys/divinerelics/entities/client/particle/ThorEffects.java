package com.deriys.divinerelics.entities.client.particle;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.client.CameraShake;
import com.deriys.divinerelics.init.DRParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Puts together what Thor's blows and the landing of a player with Mjölnir look like, from rings, small bolts, smoke and pieces of the ground. */
@OnlyIn(Dist.CLIENT)
public final class ThorEffects {
    private static final Vec3 UP = new Vec3(0.0D, 1.0D, 0.0D);

    private ThorEffects() {
    }

    /** The hammer hits: sparks fly on in the direction of the blow. */
    private static void strike(ClientLevel level, Vec3 place, Vec3 forward) {
        ring(level, place, ShockRingParticle.Plane.CAMERA, forward, 0.1D, 0.9D, 0.05D, ShockRingParticle.LIGHT_BLUE, 5, 0);
        for (int i = 0; i < 6 * FrostParticle.amount(); i++) {
            Vec3 way = FrostParticle.outwards(level.random, forward).add(forward.scale(0.4D)).normalize();
            bolt(level, place, way.scale(0.6D + 0.8D * level.random.nextDouble()), 0.028D, 2 + level.random.nextInt(3), 0);
        }
    }

    /** The thunder clap: the air bursts away from his hands, and the shock runs over the ground all around him. */
    private static void clap(ClientLevel level, Vec3 hands, Vec3 forward, double reach) {
        RandomSource random = level.random;
        double amount = FrostParticle.amount();
        CameraShake.start(hands, 0.45F);
        engine().add(new FlashParticle(level, hands, 1.5D, 5));
        engine().add(new SparkShowerParticle(level, hands, (int) (34 * amount), 0.2D, 0.20D, 0.22D, forward.scale(0.75D), 1.6D));
        ring(level, hands, ShockRingParticle.Plane.ACROSS, forward, 0.2D, 3.1D, 0.16D, 0xF2FAFF, 9, 0);
        ring(level, hands.add(forward.scale(0.5D)), ShockRingParticle.Plane.ACROSS, forward, 0.1D, 1.7D, 0.07D, ShockRingParticle.BLUE, 8, 2);
        Vec3 feet = new Vec3(hands.x - forward.x * 1.35D, hands.y - 1.6D, hands.z - forward.z * 1.35D);
        for (int i = 0; i < 3; i++) {
            ring(level, feet, ShockRingParticle.Plane.GROUND, forward, 0.6D, reach + 0.5D, 0.20D - 0.04D * i, i == 0 ? ShockRingParticle.LIGHT_BLUE : ShockRingParticle.BLUE, 11, 2 * i);
        }
        for (int i = 0; i < 15 * amount; i++) {
            Vec3 way = forward.add(0.45D * random.nextGaussian(), 0.28D * random.nextGaussian(), 0.45D * random.nextGaussian()).normalize();
            bolt(level, hands.add(way.scale(0.4D + 1.2D * random.nextDouble())), way.scale(1.0D + 1.6D * random.nextDouble()), 0.03D, 2 + random.nextInt(4), random.nextInt(4));
        }
        later(level, feet, () -> smokeAround(level, feet, 1.0D, 26, 0.38D)); // the ground is swept clean around him
    }

    /** Both fists smash the ground: energy bursts out below them, stones fly, and dust rolls outwards. */
    private static void quake(ClientLevel level, Vec3 middle, Vec3 forward, double reach) {
        CameraShake.start(middle, 1.0F);
        smash(level, middle, forward, reach, 1.0D, 0.55D);
    }

    /** A player comes down with Mjölnir after a flight: the same with a single blow, and as hard as they fell. */
    private static void landing(ClientLevel level, Vec3 place, double power) {
        CameraShake.start(place, (float) (0.7D * power)); // whoever lands is right in the middle of it
        smash(level, place, UP, 5.0D * power, power, 0.0D);
    }

    /** A thrown Mjölnir comes down after it has bounced off: a ring of light, short bolts over the ground, a few pieces of it. The view stays still, nothing explodes. */
    private static void thud(ClientLevel level, Vec3 place) {
        RandomSource random = level.random;
        double amount = FrostParticle.amount();
        ring(level, place, ShockRingParticle.Plane.GROUND, UP, 0.3D, 1.8D, 0.13D, ShockRingParticle.LIGHT_BLUE, 6, 0);
        for (int i = 0; i < 9 * amount; i++) {
            double angle = Mth.TWO_PI * (i + 0.7D * random.nextDouble()) / (9.0D * amount);
            Vec3 way = new Vec3(Math.cos(angle), 0.0D, Math.sin(angle));
            bolt(level, place.add(way.scale(0.2D + 0.5D * random.nextDouble())).add(0.0D, 0.07D, 0.0D), way.scale(0.8D + 1.1D * random.nextDouble()).add(0.0D, 0.16D * random.nextDouble(), 0.0D),
                    0.024D, 3 + random.nextInt(4), random.nextInt(4));
        }
        stones(level, place, 0.2D, (int) (10 * amount), 0.10D, 0.24D);
        smokeAround(level, place, 0.25D, 8, 0.10D);
    }

    /**
     * @param power 1 for Thor's fists; everything but the rings grows with it
     * @param aside how far the two blows land to the left and to the right of the middle
     */
    private static void smash(ClientLevel level, Vec3 middle, Vec3 forward, double reach, double power, double aside) {
        RandomSource random = level.random;
        double amount = FrostParticle.amount() * power;
        engine().add(new GroundCracksParticle(level, middle, 2.4D * power, 8));
        engine().add(new ImpactCrownParticle(level, middle, 2.2D * power, 1.7D * power, 8));
        engine().add(new SparkShowerParticle(level, middle, (int) (30 * amount), 1.0D, 0.36D, 0.50D));
        for (int i = 0; i < 3; i++) {
            ring(level, middle, ShockRingParticle.Plane.GROUND, forward, 0.4D, reach + 1.0D, 0.22D - 0.05D * i, i == 0 ? 0xF2FAFF : ShockRingParticle.LIGHT_BLUE, 14, 2 * i);
        }
        for (int fist = -1; fist <= 1; fist += 2) {
            Vec3 place = middle.add(forward.z * aside * fist, 0.08D, -forward.x * aside * fist);
            for (int i = 0; i < 9; i++) {
                double angle = Mth.TWO_PI * (i + 0.5D * random.nextDouble()) / 9.0D;
                bolt(level, place, new Vec3(Math.cos(angle), 0.02D, Math.sin(angle)).scale(power * (1.1D + 1.3D * random.nextDouble())), 0.04D, 6 + random.nextInt(8), 0);
            }
            // Around the feet of whoever stands in the middle of it, not right in front of their eyes.
            stones(level, place, aside > 0.0D ? 0.3D : 1.1D * power, (int) (20 * amount), 0.34D, 0.55D);
        }
        later(level, middle, () -> {
            smokeAround(level, middle, 1.2D * power, 28, 0.42D * power);
            dust(level, middle, (int) (9 * amount), 0.9D * power);
        });
    }

    /**
     * The hammer comes down on the ground: energy bursts out of it like a crown of flames, sparks and stones fly, and the view trembles.
     *
     * @param reach how far the ring runs; everything else grows with it
     */
    private static void slam(ClientLevel level, Vec3 place, Vec3 forward, double reach) {
        RandomSource random = level.random;
        double amount = FrostParticle.amount();
        double power = reach / 2.6D;
        CameraShake.start(place, (float) (0.62D * power));
        engine().add(new GroundCracksParticle(level, place, 1.5D * power, 6));
        engine().add(new ImpactCrownParticle(level, place, 1.6D * power, 2.3D * power, 9));
        engine().add(new SparkShowerParticle(level, place, (int) (55 * power * amount), 0.4D, 0.34D, 0.62D));
        ring(level, place, ShockRingParticle.Plane.GROUND, forward, 0.3D, 1.35D * reach, 0.20D * power, 0xF2FAFF, 10, 0);
        ring(level, place, ShockRingParticle.Plane.GROUND, forward, 0.2D, 0.85D * reach, 0.12D, ShockRingParticle.LIGHT_BLUE, 10, 2);
        for (int i = 0; i < 14 * amount; i++) {
            double angle = Mth.TWO_PI * random.nextDouble();
            bolt(level, place.add(0.0D, 0.06D, 0.0D), new Vec3(Math.cos(angle), 0.7D * random.nextDouble() * random.nextDouble(), Math.sin(angle)).scale(power * (1.0D + 1.6D * random.nextDouble())), 0.045D, 3 + random.nextInt(6), random.nextInt(4));
        }
        stones(level, place, 0.3D, (int) (34 * power * amount), 0.24D, 0.62D);
        later(level, place, () -> {
            smokeAround(level, place, 0.6D, 16, 0.26D * power);
            dust(level, place, (int) (9 * power * amount), 0.5D * power);
        });
    }

    /** He tears through the clouds: bolts break out of him, and smoke stays behind on his way. */
    private static void fall(ClientLevel level, Vec3 place, Vec3 way) {
        RandomSource random = level.random;
        double amount = FrostParticle.amount();
        for (int i = 0; i < 3 * amount; i++) {
            Vec3 aside = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize().scale(1.6D + 2.2D * random.nextDouble());
            bolt(level, place.subtract(way.scale(random.nextDouble())), aside.subtract(way.scale(0.5D)), 0.07D, 3 + random.nextInt(4), 0);
        }
        for (int i = 0; i < 4 * amount; i++) {
            Vec3 from = place.subtract(way.scale(random.nextDouble())).add(0.4D * random.nextGaussian(), 0.4D * random.nextGaussian(), 0.4D * random.nextGaussian());
            FrostParticle.add(DRParticles.THUNDER_SMOKE.get(), from, way.scale(0.04D), 6.0F);
        }
    }

    /** What is left of the lightning runs over him and the ground around him while he gets up. */
    private static void crackle(ClientLevel level, Vec3 feet, double strength) {
        RandomSource random = level.random;
        for (int i = 0; i < 5; i++) {
            if (random.nextDouble() > strength) {
                continue;
            }
            double angle = Mth.TWO_PI * random.nextDouble();
            Vec3 out = new Vec3(Math.cos(angle), 0.0D, Math.sin(angle));
            if (i < 2) {
                bolt(level, feet.add(out.scale(0.7D)).add(0.0D, 0.4D + 1.4D * random.nextDouble(), 0.0D), new Vec3(-out.z, 0.8D * random.nextGaussian(), out.x).scale(0.7D), 0.022D, 2 + random.nextInt(3), 0);
            } else {
                bolt(level, feet.add(out.scale(0.9D + 2.4D * random.nextDouble())).add(0.0D, 0.06D, 0.0D), out.scale(0.6D + random.nextDouble()).add(0.0D, 0.15D * random.nextDouble(), 0.0D), 0.03D, 3 + random.nextInt(4), 0);
            }
        }
    }

    /** The sky opens where he comes from: a flash that one sees from the ground, and huge bolts in all directions. */
    private static void sky(ClientLevel level, Vec3 place) {
        RandomSource random = level.random;
        engine().add(new FlashParticle(level, place, 16.0D, 7));
        for (int i = 0; i < 9; i++) {
            Vec3 way = new Vec3(random.nextGaussian(), 0.6D * random.nextGaussian(), random.nextGaussian()).normalize().scale(12.0D + 14.0D * random.nextDouble());
            bolt(level, place, way, 0.32D, 6 + random.nextInt(6), random.nextInt(4));
        }
    }

    /**
     * Thor strikes the ground and his fight begins: the strongest of all his blows. Lightning stands on the way he came, a wide crown of flames shoots
     * up, the ground splashes in all directions, and rings and branches of lightning run out as far as the blow reaches.
     */
    private static void arrive(ClientLevel level, Vec3 place, Vec3 forward, double reach) {
        RandomSource random = level.random;
        double amount = FrostParticle.amount();
        CameraShake.start(place, 1.7F);
        engine().add(new GroundCracksParticle(level, place, 2.4D, 7));
        engine().add(new ImpactCrownParticle(level, place, 3.4D, 3.6D, 11));
        engine().add(new ImpactCrownParticle(level, place, 1.7D, 5.0D, 9));
        engine().add(new SparkShowerParticle(level, place, (int) (130 * amount), 1.2D, 0.52D, 0.95D));
        for (int i = 0; i < 4; i++) {
            ring(level, place, ShockRingParticle.Plane.GROUND, forward, 0.6D, reach + 1.0D, 0.42D - 0.08D * i, i == 0 ? 0xF2FAFF : ShockRingParticle.LIGHT_BLUE, 17, 3 * i);
        }
        Vec3 sky = new Vec3(-forward.x * 20.0D, 16.0D, -forward.z * 20.0D);
        for (int i = 0; i < 5; i++) {
            Vec3 foot = place.add(0.7D * random.nextGaussian(), 0.0D, 0.7D * random.nextGaussian());
            Vec3 way = sky.scale(0.7D + 0.6D * random.nextDouble()).add(3.0D * random.nextGaussian(), 2.0D * random.nextGaussian(), 3.0D * random.nextGaussian());
            bolt(level, foot, way, 0.13D, 6 + 2 * i, i);
        }
        for (int i = 0; i < 34 * amount; i++) {
            double angle = Mth.TWO_PI * random.nextDouble();
            Vec3 way = new Vec3(Math.cos(angle), 0.0D, Math.sin(angle));
            double start = 5.5D * random.nextDouble() * random.nextDouble();
            bolt(level, place.add(way.scale(start)).add(0.0D, 0.07D, 0.0D), way.scale(1.6D + 2.6D * random.nextDouble()).add(0.0D, 0.25D * random.nextDouble(), 0.0D),
                    0.055D, 4 + random.nextInt(7), (int) (1.6D * start) + random.nextInt(4));
        }
        stones(level, place, 0.8D, (int) (55 * amount), 0.36D, 0.95D);
        stones(level, place, 2.2D, (int) (45 * amount), 0.30D, 0.62D);
        later(level, place, () -> {
            smokeAround(level, place, 2.2D, 34, 0.66D); // it rolls away from him, so that one sees him kneel
            dust(level, place.subtract(forward.scale(2.0D)), (int) (8 * amount), 1.2D);
        });
    }

    /** One tick of the shockwave: the ground breaks open along its front, stones fly aside, and dust rises behind it. */
    private static void wave(ClientLevel level, Vec3 place, Vec3 forward, double halfWidth) {
        RandomSource random = level.random;
        double amount = FrostParticle.amount();
        for (int i = 0; i < 9 * amount; i++) {
            double aside = 2.0D * random.nextDouble() - 1.0D;
            Vec3 from = place.add(-forward.z * aside * halfWidth, 0.1D, forward.x * aside * halfWidth).subtract(forward.scale(random.nextDouble()));
            Vec3 way = new Vec3(-forward.z * aside * 0.22D, 0.22D + 0.30D * random.nextDouble(), forward.x * aside * 0.22D).add(forward.scale(0.16D * random.nextDouble()));
            stone(level, from, way, 1.4F + 1.6F * random.nextFloat());
        }
        for (int i = 0; i < 4 * amount; i++) {
            double aside = halfWidth * (2.0D * random.nextDouble() - 1.0D);
            Vec3 from = place.add(-forward.z * aside, 0.15D, forward.x * aside).subtract(forward.scale(0.6D + random.nextDouble()));
            FrostParticle.add(DRParticles.THUNDER_SMOKE.get(), from, forward.scale(0.10D).add(0.0D, 0.05D, 0.0D), 3.4F);
        }
        for (int i = 0; i < 3 * amount; i++) {
            double aside = halfWidth * (2.0D * random.nextDouble() - 1.0D);
            Vec3 way = new Vec3(random.nextGaussian(), 0.3D * random.nextDouble(), random.nextGaussian()).normalize().scale(0.7D + 0.8D * random.nextDouble());
            bolt(level, place.add(-forward.z * aside, 0.07D, forward.x * aside), way, 0.035D, 3 + random.nextInt(5), 0);
        }
    }

    /** A red ring grows out of Thor. */
    private static void warn(ClientLevel level, Vec3 chest) {
        ring(level, chest, ShockRingParticle.Plane.CAMERA, UP, 0.35D, 2.1D, 0.09D, ShockRingParticle.RED, 14, 0);
        ring(level, chest, ShockRingParticle.Plane.CAMERA, UP, 0.2D, 1.5D, 0.05D, ShockRingParticle.RED, 12, 2);
    }

    /** Lightning has struck a red circle: the whole circle flashes, thick bolts stand in it, sparks spray up, and branches of lightning run on over the ground. */
    private static void struckZone(ClientLevel level, Vec3 place, double radius) {
        RandomSource random = level.random;
        double amount = FrostParticle.amount();
        CameraShake.start(place, 0.55F);
        engine().add(new GroundCracksParticle(level, place, radius * 0.8D, 6));
        engine().add(new ImpactCrownParticle(level, place, radius * 0.95D, 1.9D, 9));
        engine().add(new SparkShowerParticle(level, place, (int) (70 * amount), radius * 0.45D, 0.24D, 0.78D));
        ring(level, place, ShockRingParticle.Plane.GROUND, UP, radius * 0.5D, radius * 2.0D, 0.18D, ShockRingParticle.LIGHT_BLUE, 9, 0);
        for (int i = 0; i < 3; i++) { // thick at the ground, thinner and thinner towards the sky, where the bolt of the entity goes on
            Vec3 foot = place.add(0.35D * random.nextGaussian(), 0.0D, 0.35D * random.nextGaussian());
            Vec3 sky = new Vec3(1.1D * random.nextGaussian(), 9.0D + 4.0D * random.nextDouble(), 1.1D * random.nextGaussian());
            bolt(level, foot, sky, 0.075D, 4 + 2 * i, i);
        }
        for (int i = 0; i < 18 * amount; i++) {
            double angle = Mth.TWO_PI * random.nextDouble();
            Vec3 way = new Vec3(Math.cos(angle), 0.0D, Math.sin(angle));
            Vec3 from = place.add(way.scale(radius * 0.9D * random.nextDouble())).add(0.0D, 0.06D, 0.0D);
            bolt(level, from, way.scale(0.9D + 1.5D * random.nextDouble()).add(0.0D, 0.10D * random.nextDouble(), 0.0D), 0.036D, 3 + random.nextInt(5), random.nextInt(13));
        }
        stones(level, place, 0.3D, (int) (22 * amount), 0.22D, 0.58D);
        later(level, place, () -> {
            smokeAround(level, place, radius * 0.5D, 14, 0.20D);
            dust(level, place, (int) (7 * amount), radius * 0.35D);
        });
    }

    /** Dust that rises where the ground has burst and hangs in the air for a while. */
    private static void dust(ClientLevel level, Vec3 place, int count, double spread) {
        for (int i = 0; i < count; i++) {
            RandomSource random = level.random;
            Vec3 from = place.add(spread * random.nextGaussian(), 0.2D, spread * random.nextGaussian());
            FrostParticle.add(DRParticles.THUNDER_SMOKE.get(), from, new Vec3(0.02D * random.nextGaussian(), 0.10D + 0.14D * random.nextDouble(), 0.02D * random.nextGaussian()), 5.0F);
        }
    }

    private static void ring(ClientLevel level, Vec3 place, ShockRingParticle.Plane plane, Vec3 forward, double from, double to, double width, int color, int lifetime, int delay) {
        engine().add(new ShockRingParticle(level, place, plane, forward, from, to, width, color, lifetime, delay));
    }

    /** The flash first, then the smoke, see {@link LaterParticle}. */
    private static void later(ClientLevel level, Vec3 place, Runnable effect) {
        engine().add(new LaterParticle(level, place, 5, effect));
    }

    private static void bolt(ClientLevel level, Vec3 from, Vec3 way, double width, int lifetime, int delay) {
        engine().add(new LightningParticle(level, from, way, width, lifetime, delay));
    }

    /** One piece of the ground at this place flies off. */
    private static void stone(ClientLevel level, Vec3 place, Vec3 way, float size) {
        BlockPos pos = new BlockPos(place.x, place.y - 0.3D, place.z);
        BlockState block = level.getBlockState(pos);
        if (block.getRenderShape() == RenderShape.INVISIBLE) {
            return;
        }
        Particle piece = engine().createParticle(new BlockParticleOption(ParticleTypes.BLOCK, block).setPos(pos), place.x, place.y, place.z, 0.0D, 0.0D, 0.0D);
        if (piece != null) {
            piece.setParticleSpeed(way.x, way.y, way.z);
            piece.scale(size);
        }
    }

    /** Pieces of the ground jump up, at the distance {@code start} from the place that is hit. */
    private static void stones(ClientLevel level, Vec3 place, double start, int count, double aside, double up) {
        for (int i = 0; i < count; i++) {
            double angle = Mth.TWO_PI * level.random.nextDouble();
            double speed = aside * (0.3D + level.random.nextDouble());
            stone(level, place.add(Math.cos(angle) * start, 0.1D, Math.sin(angle) * start),
                    new Vec3(Math.cos(angle) * speed, up * (0.3D + 0.7D * level.random.nextDouble()), Math.sin(angle) * speed), 1.0F + 1.4F * level.random.nextFloat());
        }
    }

    private static void smokeAround(ClientLevel level, Vec3 place, double start, int count, double speed) {
        int number = Math.max(1, (int) (count * FrostParticle.amount()));
        for (int i = 0; i < number; i++) {
            double angle = Mth.TWO_PI * (i + level.random.nextDouble()) / number;
            Vec3 way = new Vec3(Math.cos(angle), 0.0D, Math.sin(angle));
            FrostParticle.add(DRParticles.THUNDER_SMOKE.get(), place.add(way.scale(start)).add(0.0D, 0.15D, 0.0D),
                    way.scale(speed * (0.6D + 0.6D * level.random.nextDouble())).add(0.0D, 0.03D, 0.0D), 3.2F);
        }
    }

    private static ParticleEngine engine() {
        return Minecraft.getInstance().particleEngine;
    }

    /** See {@link FrostParticle.FrostRegistration} for why this class must have a name of its own. */
    @Mod.EventBusSubscriber(modid = DivineRelics.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class ThorEffectsRegistration {
        private ThorEffectsRegistration() {
        }

        /** They only set off the others, so there is never a particle to return. */
        @SubscribeEvent
        public static void register(RegisterParticleProvidersEvent event) {
            event.register(DRParticles.THOR_STRIKE.get(), (options, level, x, y, z, xWay, yWay, zWay) -> {
                strike(level, new Vec3(x, y, z), new Vec3(xWay, yWay, zWay).normalize());
                return null;
            });
            event.register(DRParticles.THOR_CLAP.get(), (options, level, x, y, z, xWay, yWay, zWay) -> {
                Vec3 way = new Vec3(xWay, yWay, zWay);
                clap(level, new Vec3(x, y, z), way.normalize(), way.length());
                return null;
            });
            event.register(DRParticles.THOR_QUAKE.get(), (options, level, x, y, z, xWay, yWay, zWay) -> {
                Vec3 way = new Vec3(xWay, yWay, zWay);
                quake(level, new Vec3(x, y, z), way.normalize(), way.length());
                return null;
            });
            event.register(DRParticles.HAMMER_LANDING.get(), (options, level, x, y, z, xWay, yWay, zWay) -> {
                landing(level, new Vec3(x, y, z), new Vec3(xWay, yWay, zWay).length());
                return null;
            });
            event.register(DRParticles.HAMMER_THUD.get(), (options, level, x, y, z, xWay, yWay, zWay) -> {
                thud(level, new Vec3(x, y, z));
                return null;
            });
            event.register(DRParticles.THOR_SLAM.get(), (options, level, x, y, z, xWay, yWay, zWay) -> {
                Vec3 way = new Vec3(xWay, yWay, zWay);
                slam(level, new Vec3(x, y, z), way.normalize(), way.length());
                return null;
            });
            event.register(DRParticles.THOR_WAVE.get(), (options, level, x, y, z, xWay, yWay, zWay) -> {
                Vec3 way = new Vec3(xWay, yWay, zWay);
                wave(level, new Vec3(x, y, z), way.normalize(), way.length());
                return null;
            });
            event.register(DRParticles.THOR_WARNING.get(), (options, level, x, y, z, xWay, yWay, zWay) -> {
                warn(level, new Vec3(x, y, z));
                return null;
            });
            event.register(DRParticles.THOR_FALL.get(), (options, level, x, y, z, xWay, yWay, zWay) -> {
                Vec3 way = new Vec3(xWay, yWay, zWay);
                if (way.lengthSqr() < 1.0E-6D) {
                    sky(level, new Vec3(x, y, z));
                } else {
                    fall(level, new Vec3(x, y, z), way);
                }
                return null;
            });
            event.register(DRParticles.THOR_CRACKLE.get(), (options, level, x, y, z, strength, yWay, zWay) -> {
                crackle(level, new Vec3(x, y, z), strength);
                return null;
            });
            event.register(DRParticles.THOR_LANDING.get(), (options, level, x, y, z, xWay, yWay, zWay) -> {
                Vec3 way = new Vec3(xWay, yWay, zWay);
                arrive(level, new Vec3(x, y, z), way.normalize(), way.length());
                return null;
            });
            event.register(DRParticles.THOR_STRUCK_ZONE.get(), (options, level, x, y, z, radius, yWay, zWay) -> {
                struckZone(level, new Vec3(x, y, z), radius);
                return null;
            });
        }
    }
}
