package com.deriys.divinerelics.entities.client.blades;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.blades.FireWheel;
import com.deriys.divinerelics.blades.Timing;
import com.deriys.divinerelics.entities.client.CameraShake;
import com.deriys.divinerelics.entities.client.sound.Recordings;
import com.deriys.divinerelics.sound.RelicSound;
import com.deriys.divinerelics.util.GroundSurface;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * What the strike of a fire wheel looks and sounds like: the ground glows, then a flash, a ball of fire that turns to soot, a skirt of fire along the ground, burning
 * pieces and blocks of earth, and smaller explosions that run on.
 */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, value = Dist.CLIENT)
public final class FireWheelEffects {
    private static final double TOO_FAR_AWAY = 96.0D;
    private static final int CORNERS = 24;
    private static final List<Later> LATER = new ArrayList<>();
    private static int ticks;

    private record Later(int due, ClientLevel level, Runnable what) {
    }

    private FireWheelEffects() {
    }

    /** @param places the big explosion first, then all the small ones */
    public static void start(ClientLevel level, @Nullable Entity owner, boolean charged, Vec3 direction, List<Vec3> places) {
        if (places.isEmpty() || Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(places.get(0)) > TOO_FAR_AWAY) {
            return;
        }
        FireWheel.Size size = FireWheel.Size.of(charged);
        Vec3 spot = places.get(0);
        hitGround(level, owner, spot, charged, size.wide());
        after(level, Timing.FUSE, () -> {
            explode(level, owner, spot, size.wide(), 1.0D, direction);
            CameraShake.start(spot, charged ? 1.2F : 0.9F);
            if (!Recordings.play(RelicSound.BLADES_WHEEL_EXPLODE.get(), SoundSource.PLAYERS, spot, 1.0D)) {
                sound(level, spot, SoundEvents.GENERIC_EXPLODE, charged ? 1.6F : 1.2F, charged ? 0.62F : 0.8F);
                sound(level, spot, SoundEvents.FIRECHARGE_USE, 0.9F, 0.55F);
            }
        });
        for (int i = 1; i < places.size(); i++) {
            Vec3 place = places.get(i).add(BladesFire.both() * 0.12D, 0.0D, BladesFire.both() * 0.12D); // or they would look like a row of copies
            RelicSound burst = i == places.size() - 1 && Recordings.has(RelicSound.BLADES_WHEEL_LAST.get()) ? RelicSound.BLADES_WHEEL_LAST : RelicSound.BLADES_WHEEL_SMALL;
            after(level, Timing.FUSE + size.delay(i), () -> {
                BladesFire.Group group = explode(level, owner, place, size.narrow() * (0.92D + 0.2D * BladesFire.random().nextDouble()), 0.62D, direction);
                BurntGround burnt = new BurntGround(level, charged ? BurntGround.Size.SMALL_CHARGED : BurntGround.Size.SMALL, place, BladesFire.now());
                group.burnt.add(burnt);
                group.lasts(burnt.end());
                CameraShake.start(place, 0.35F);
                if (!Recordings.play(burst.get(), SoundSource.PLAYERS, place, 1.0D)) {
                    sound(level, place, SoundEvents.GENERIC_EXPLODE, 0.5F, 1.15F + 0.3F * BladesFire.random().nextFloat());
                }
            });
        }
    }

    private static void after(ClientLevel level, int delay, Runnable what) {
        LATER.add(new Later(ticks + delay, level, what));
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase == TickEvent.Phase.END && !mc.isPaused()) {
            ticks++;
            if (!LATER.isEmpty()) {
                List<Later> due = LATER.stream().filter(later -> later.due <= ticks).toList();
                LATER.removeAll(due);
                due.stream().filter(later -> later.level == mc.level).forEach(later -> later.what.run());
            }
        }
    }

    public static void sound(ClientLevel level, Vec3 place, SoundEvent sound, float volume, float pitch) {
        level.playLocalSound(place.x, place.y, place.z, sound, SoundSource.PLAYERS, volume, pitch, false);
    }

    /** The blade is in the ground: it begins to glow from inside, dust and stones jump up. */
    private static void hitGround(ClientLevel level, @Nullable Entity owner, Vec3 spot, boolean charged, double wide) {
        BladesFire.Group group = new BladesFire.Group(owner, null);
        BurntGround burnt = new BurntGround(level, charged ? BurntGround.Size.BIG_CHARGED : BurntGround.Size.BIG, spot, BladesFire.now() + 1.0D);
        group.burnt.add(burnt);
        group.lights.add(new BladesFire.Light(BladesFire.now() - 0.5D, 3.0D, spot, wide * 0.6D, heights(level, spot, wide * 0.6D)));
        group.lasts(burnt.end());
        BladesFire.add(group);
        BladesFire.sparks(spot.add(0.0D, 0.1D, 0.0D), new Vec3(0.0D, 0.5D, 0.0D), 14);
        dust(level, spot, 14, 0.12D);
        if (!Recordings.play(RelicSound.BLADES_WHEEL_GROUND.get(), SoundSource.PLAYERS, spot, 1.0D)) {
            sound(level, spot, SoundEvents.ANVIL_LAND, 0.35F, 0.55F);
        }
    }

    /** How high the ground is around a place, compared with it. */
    public static float[] heights(ClientLevel level, Vec3 place, double radius) {
        float[] heights = new float[CORNERS];
        for (int i = 0; i < CORNERS; i++) {
            double angle = Mth.TWO_PI * i / CORNERS;
            double ground = GroundSurface.nearest(level, place.x + Math.cos(angle) * radius, place.z + Math.sin(angle) * radius, place.y, 1, 2);
            heights[i] = Double.isInfinite(ground) ? 0.0F : (float) (ground - place.y);
        }
        return heights;
    }

    private static BlockState groundAt(ClientLevel level, Vec3 spot) {
        return level.getBlockState(new BlockPos(spot.x, spot.y - 0.2D, spot.z));
    }

    /** The game's own dust, in the colours of the ground. */
    public static void dust(ClientLevel level, Vec3 spot, int count, double speed) {
        BlockState ground = groundAt(level, spot);
        if (ground.getRenderShape() == RenderShape.INVISIBLE) {
            return;
        }
        for (int i = 0; i < count; i++) {
            double angle = Mth.TWO_PI * BladesFire.random().nextDouble();
            level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), spot.x + Math.cos(angle) * 0.4D, spot.y + 0.1D, spot.z + Math.sin(angle) * 0.4D, Math.cos(angle) * speed * 2.0D, 0.15D, Math.sin(angle) * speed * 2.0D);
        }
    }

    /** An explosion of fire without the ground that burns. */
    public static void blast(ClientLevel level, @Nullable Entity owner, Vec3 ground, double size, double dense, Vec3 direction) {
        explode(level, owner, ground, size, dense, direction);
    }

    /** Black ground with glowing dots that stays for a while. */
    public static void burn(ClientLevel level, Vec3 spot, boolean large) {
        BladesFire.Group group = new BladesFire.Group(null, null);
        BurntGround burnt = new BurntGround(level, large ? BurntGround.Size.SMALL_CHARGED : BurntGround.Size.SMALL, spot, BladesFire.now());
        group.burnt.add(burnt);
        group.lasts(burnt.end());
        BladesFire.add(group);
    }

    /**
     * All of it leaves at once and is stopped hard by the air.
     *
     * @param size      how far it reaches
     * @param dense     fewer pieces for the small ones
     * @param direction where the blow came with; little flies back towards the player
     */
    private static BladesFire.Group explode(ClientLevel level, @Nullable Entity owner, Vec3 ground, double size, double dense, Vec3 direction) {
        RandomSource random = BladesFire.random();
        double now = BladesFire.now() - 0.5D;
        double large = Math.pow(size, 0.62D); // the pieces of a wide one are not as much larger as it is wider
        double many = size * dense * BladesFire.amount();
        double floor = ground.y;
        Vec3 spot = ground.add(0.0D, 0.2D, 0.0D);
        BladesFire.Group group = new BladesFire.Group(owner, new AABB(ground, ground).inflate(size * 2.0D + 3.0D, size + 6.0D, size * 2.0D + 3.0D));
        group.flashes.add(new BladesFire.Flash(now, spot.add(0.0D, 0.25D * size, 0.0D), 0.95D * size));
        group.lights.add(new BladesFire.Light(now, 5.0D + size, ground, size * 1.75D, heights(level, ground, size * 1.75D)));
        group.rings.add(new BladesFire.Ring(now + 0.3D, 4.6D, ground, size * 1.6D, heights(level, ground, size * 1.6D)));
        int balls = (int) Math.round(13.0D * many);
        for (int i = 0; i < balls; i++) { // the ball itself, evenly all around
            double angle = (i + random.nextDouble()) / balls * Mth.TWO_PI * 2.4D;
            double y = Math.pow(random.nextDouble(), 0.8D) * 0.96D;
            double flat = Math.sqrt(1.0D - y * y);
            fly(group, now + random.nextDouble() * 0.5D, spot, new Vec3(Math.cos(angle) * flat, y, Math.sin(angle) * flat), direction, size, size * (0.24D + 0.15D * random.nextDouble()) * (1.0D + 0.25D * y),
                    large * (0.23D + 0.17D * random.nextDouble()), 8.0D + 6.0D * random.nextDouble() + 1.6D * size, 0.0D, 0.64D, floor);
        }
        for (int i = 0; i < Math.round(5.0D * many); i++) { // soot that rises
            double angle = Mth.TWO_PI * random.nextDouble();
            fly(group, now + 0.5D + random.nextDouble() * 1.8D, spot, new Vec3(Math.cos(angle) * 0.6D, 0.5D, Math.sin(angle) * 0.6D), direction, size, size * 0.10D, large * (0.33D + 0.17D * random.nextDouble()),
                    13.0D + 8.0D * random.nextDouble() + 2.2D * size, 0.085D + 0.075D * random.nextDouble(), 0.80D, floor);
        }
        int skirt = (int) Math.round(11.0D * many);
        for (int i = 0; i < skirt; i++) { // a skirt of fire along the ground
            double angle = (i + random.nextDouble() * 0.7D) / skirt * Mth.TWO_PI;
            fly(group, now + random.nextDouble() * 0.5D, spot, new Vec3(Math.cos(angle), 0.05D, Math.sin(angle)), direction, size, size * (0.40D + 0.09D * random.nextDouble()), large * (0.13D + 0.08D * random.nextDouble()),
                    6.0D + 4.0D * random.nextDouble(), 0.0D, 0.70D, floor);
        }
        for (int i = 0; i < Math.round(4.0D * many) + 2; i++) { // burning pieces
            double angle = Mth.TWO_PI * random.nextDouble();
            double far = 0.09D + 0.20D * random.nextDouble();
            group.add(new BladesFire.Piece(BladesFire.Kind.FLAMING, now + random.nextDouble() * 0.5D, 15.0D + 11.0D * random.nextDouble(), spot.add(0.0D, 0.3D, 0.0D),
                    new Vec3(Math.cos(angle) * far, 0.30D + 0.28D * random.nextDouble(), Math.sin(angle) * far), 1.0D, 0.07D, 0.055D + 0.05D * random.nextDouble(), random.nextDouble(), floor));
        }
        BlockState earth = groundAt(level, ground);
        if (earth.getRenderShape() != RenderShape.INVISIBLE && !earth.isAir()) {
            group.ground = Minecraft.getInstance().getBlockRenderer().getBlockModelShaper().getParticleIcon(earth);
            for (int i = 0; i < Math.round(4.5D * many) + 1; i++) { // blocks of earth
                double angle = Mth.TWO_PI * random.nextDouble();
                double far = (0.05D + 0.15D * random.nextDouble()) * Math.min(1.4D, large);
                double thick = random.nextDouble();
                group.add(new BladesFire.Piece(BladesFire.Kind.EARTH, now + random.nextDouble() * 0.4D, 24.0D + 12.0D * random.nextDouble(), ground.add(Math.cos(angle) * 0.3D * size, 0.12D, Math.sin(angle) * 0.3D * size),
                        new Vec3(Math.cos(angle) * far, (0.30D + 0.30D * random.nextDouble()) * Math.min(1.25D, large), Math.sin(angle) * far), 1.0D, 0.08D, (0.13D + 0.15D * thick * thick) * Math.min(1.35D, large), random.nextDouble(), floor));
            }
        }
        dust(level, ground, (int) Math.round(8.0D * many), 0.16D * size);
        for (int i = 0; i < Math.round(2.0D * many); i++) {
            level.addParticle(ParticleTypes.LARGE_SMOKE, spot.x + BladesFire.both() * size * 0.5D, spot.y + 0.4D, spot.z + BladesFire.both() * size * 0.5D, 0.0D, 0.06D, 0.0D);
        }
        BladesFire.sparks(spot.add(0.0D, 0.2D, 0.0D), new Vec3(0.0D, 0.3D, 0.0D), (int) Math.round(6.0D * size * dense));
        BladesFire.add(group);
        return group;
    }

    private static void fly(BladesFire.Group group, double born, Vec3 spot, Vec3 way, Vec3 direction, double reach, double speed, double size, double life, double up, double drag, double floor) {
        double along = way.dot(direction);
        double push = along < 0.0D ? 1.0D + 0.62D * along : 1.0D + 0.22D * along;
        group.add(new BladesFire.Piece(BladesFire.Kind.BALL, born, life, spot.add(way.scale(0.10D * reach * push)), way.scale(speed * push).add(0.0D, up, 0.0D), drag, -0.014D, size, BladesFire.random().nextDouble() * 0.999D, floor));
    }
}
