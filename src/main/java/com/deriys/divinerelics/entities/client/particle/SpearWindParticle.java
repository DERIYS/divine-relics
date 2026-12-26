package com.deriys.divinerelics.entities.client.particle;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.init.DRParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * A streak of air that a flying Draupnir Spear leaves behind. It winds around the way of the spear, the same way round as the
 * spear turns, comes out behind the tip, drifts after the spear and gets shorter from behind.
 */
@OnlyIn(Dist.CLIENT)
public class SpearWindParticle extends WindLineParticle {
    /** Blocks between two streaks. */
    private static final double DISTANCE = 19.0D / 16.0D;
    /** How many ticks a streak stays. */
    private static final double STAYS = 7.0D;
    /** How far the tip is ahead of the position of the spear, in blocks. */
    private static final double TIP_AHEAD = 0.44D;
    /** How far a streak winds around the way, in degrees per block. */
    private static final double WINDING = 41.6D;
    /** From one streak to the next they start this much further round, so they spread evenly. */
    private static final double GOLDEN_ANGLE = 137.5D;

    private static int streaks;

    private final Vec3 start;
    private final Vec3 direction;
    private final Vec3 side;
    private final Vec3 out;
    /** Blocks per tick. */
    private final double speed;
    /** How far a streak can go before it meets a wall. */
    private final double room;
    private final double angle;
    private final double radius;
    private final double length;

    /** @param passes the part of the first tick after which the spear passes the start of the streak */
    private SpearWindParticle(ClientLevel level, Vec3 start, Vec3 direction, double speed, double passes) {
        super(level, start, passes, STAYS, 0.25D / 16.0D, 0.62F);
        this.start = start;
        this.direction = direction;
        this.speed = speed;
        // Side, direction and out are right-handed like the x, y and z of the spear's model.
        this.side = SpearBlast.across(direction);
        this.out = this.side.cross(direction);
        this.angle = streaks++ * GOLDEN_ANGLE + 50.0D * (this.random.nextDouble() - 0.5D);
        this.radius = (3.6D + 2.8D * this.random.nextDouble()) / 16.0D;
        this.length = (17.0D + 13.0D * this.random.nextDouble()) / 16.0D;
        Vec3 farthest = start.add(direction.scale(2.5D));
        this.room = level.clip(new ClipContext(start, farthest, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null)).getLocation().distanceTo(start);
    }

    @Override
    Vec3 point(double share, double part, double ticks) {
        double back = this.length * 0.75D * part * part;
        double along = back + (this.length * (1.0D - 0.1D * part) - back) * share;
        double turned = Math.toRadians(this.angle + WINDING * along);
        double wide = this.radius * (1.0D + 0.35D * part);
        along += 9.0D / 16.0D * part;
        if (along > Math.min(this.room, ticks * this.speed + TIP_AHEAD)) {
            return null;
        }
        return this.start.add(this.direction.scale(along)).add(this.side.scale(wide * Math.cos(turned))).add(this.out.scale(-wide * Math.sin(turned)));
    }

    /** See {@link FrostParticle.FrostRegistration} for why this class must have a name of its own. */
    @Mod.EventBusSubscriber(modid = DivineRelics.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class SpearWindRegistration {
        private SpearWindRegistration() {
        }

        @SubscribeEvent
        public static void register(RegisterParticleProvidersEvent event) {
            event.register(DRParticles.SPEAR_WIND.get(), sprites -> {
                WindLineParticle.sprites = sprites;
                return (options, level, x, y, z, xWay, yWay, zWay) -> {
                    Vec3 from = new Vec3(x, y, z);
                    Vec3 way = new Vec3(xWay, yWay, zWay);
                    double speed = way.length();
                    long count = Math.max(1L, Math.round(speed / DISTANCE));
                    for (int i = 0; i < count; i++) {
                        double passes = (double) i / count;
                        Minecraft.getInstance().particleEngine.add(new SpearWindParticle(level, from.add(way.scale(passes)), way.scale(1.0D / speed), speed, passes));
                    }
                    return null; // it only sets off the streaks
                };
            });
        }
    }
}
