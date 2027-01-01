package com.deriys.divinerelics.entities.client.boss.hrolf;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.boss.hrolf.grave.GraveState;
import com.deriys.divinerelics.boss.hrolf.grave.HrolfGraveEntity;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.deriys.divinerelics.entities.client.runic.Shapes;
import com.deriys.divinerelics.entities.client.runic.Canvas;
import com.deriys.divinerelics.entities.client.render.UnshadedRenderType;
import com.deriys.divinerelics.entities.client.CameraView;
import com.deriys.divinerelics.entities.client.blades.BladesFire;
import com.deriys.divinerelics.entities.client.sound.HeldSound;
import com.deriys.divinerelics.entities.client.sound.LoopTrack;
import com.deriys.divinerelics.entities.client.sound.Recordings;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.miniboss.BossSounds;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The light that stands over King Hrolf's grave as long as it sleeps in its place, and the smoke that crawls out from under the slab. Both breathe with its runes. Every so often a low pulse goes
 * through it and draws the smoke back. Whoever comes near with the hilt in their hand makes all of it stronger.
 * Nothing of it is remembered from picture to picture: where each piece of smoke is follows from the time alone.
 */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, value = Dist.CLIENT)
public final class GraveLight {
    /** One breath, as long as that of the runes, see {@link GraveShow}. */
    private static final double BREATH = 80.0D;
    /** From one pulse to the next, and how long it holds the smoke. */
    private static final double PULSE = 210.0D;
    private static final double HOLDS = 26.0D;

    /** It fades in between these distances, in blocks. */
    private static final double SEEN_FROM = 94.0D;
    private static final double CLEAR_FROM = 78.0D;

    private static final double HIGH = 46.0D;
    private static final double WIDE = 1.05D;
    /** Here the light is strongest. Below that it grows out of the stone. */
    private static final double GROWS = 2.3D;
    /** From the middle of the slab to somewhat before its face: down there the light lies on the stone instead of being cut off by it. */
    private static final double AHEAD = 0.62D;
    private static final double[] HEIGHTS = {0.0D, 0.35D, 0.8D, 1.3D, 1.8D, 2.4D, 3.2D, 4.4D, 6.0D, 8.5D, 12.0D, 17.0D, 24.0D, 33.0D, HIGH};
    /** A beam that is not higher than this is divided evenly. */
    private static final double LOW = 12.0D;
    private static final int STRIPS = 20;
    private static final int STRANDS = 3;

    private static final int PUFFS = 60;
    /** More of it seeps out of the cracks and trenches around the slab and crawls away over the snow. */
    private static final int SEEPS = 56;
    private static final int CRACKS_UP_TO = 7;
    /** White snow swallows it: by day it is denser by this much. */
    private static final double DENSER_BY_DAY = 0.55D;
    private static final int[] SMOKE = {0x1C7A50, 0x127047, 0x2A9C66, 0x0C5638};
    private static final double IN_THE_DARK = 0.42D;
    /** Smoke is only seen from so near. */
    private static final double SMOKE_NEAR = 40.0D;

    private static final double FEELS_HILT = 9.0D;

    /** What is different from grave to grave: how much it longs for the hilt, and its sounds. */
    private static final class Mood {
        private double longs;
        private double longed;
        private long pulses = -1L;
        private final LoopTrack hum = new LoopTrack();
        /** Where the ground is open around the slab, counted from the grave. */
        private List<Vec3> cracks = List.of();
    }

    private static final Map<HrolfGraveEntity, Mood> MOODS = new WeakHashMap<>();

    private GraveLight() {
    }

    /** How deep its breath is at that moment, from 0 to 1. */
    private static double breath(double now) {
        return 0.5D - 0.5D * Math.cos(Mth.TWO_PI * now / BREATH);
    }

    /** From 0 to 1 and back, every time a pulse goes through it. */
    private static double pulse(double now) {
        double since = Mth.positiveModulo(now, PULSE);
        return since > HOLDS ? 0.0D : Math.pow(Math.sin(Math.PI * Math.sqrt(since / HOLDS)), 2.0D);
    }

    /** How much it longs for the hilt that is near, from 0 to 1. */
    static double longs(HrolfGraveEntity grave, float partialTick) {
        Mood mood = MOODS.get(grave);
        return mood == null ? 0.0D : Mth.lerp(partialTick, mood.longed, mood.longs);
    }

    /** Every tick of a grave that sleeps in its place, or wakes. */
    static void tick(HrolfGraveEntity grave) {
        Mood mood = MOODS.computeIfAbsent(grave, some -> new Mood());
        if (grave.getState() != GraveState.ASLEEP) {
            return;
        }
        Vec3 ground = grave.getMiddle();
        boolean isNear = grave.getLevel().players().stream().anyMatch(player -> holdsHilt(player) && player.position().closerThan(ground, FEELS_HILT));
        if (mood.cracks.isEmpty() || (int) grave.getAge(0.0F) % 200 == 0) {
            mood.cracks = cracks(grave);
        }
        mood.longed = mood.longs;
        mood.longs += ((isNear ? 1.0D : 0.0D) - mood.longs) * 0.06D;

        int age = (int) grave.getAge(0.0F);
        mood.hum.play(BossSounds.of("hrolf", "grave_loop"), event -> HeldSound.loop(event, SoundSource.BLOCKS, () -> !grave.isRemoved() && grave.getState() == GraveState.ASLEEP)
                .at(() -> ground.add(0.0D, 1.0D, 0.0D)).loud(() -> 0.7D + 0.3D * mood.longs));
        long pulses = (long) Math.floor(BladesFire.now() / PULSE);
        if (pulses != mood.pulses && mood.pulses >= 0L) {
            Recordings.play(BossSounds.of("hrolf", "grave_pulse"), SoundSource.BLOCKS, ground.add(0.0D, 0.5D, 0.0D), 1.0D);
        }
        mood.pulses = pulses;
        if (Shapes.some() < 0.07D + 0.30D * mood.longs) { // a spark comes off the stone and rises
            double side = Shapes.both();
            Vec3 foot = ground.add(1.1D * side, 0.15D + 0.5D * Shapes.some(), 0.9D * Shapes.both());
            KingShapes.bit(foot, new Vec3(0.006D * Shapes.both(), 0.030D + 0.035D * Shapes.some(), 0.006D * Shapes.both()), 34.0D + 26.0D * Shapes.some(), 0.985D, 0.0D, 1.6D, 0.020D, KingLight.KING);
        }
    }

    /** Flagstones that lie deeper than the snow, and bare earth. */
    private static List<Vec3> cracks(HrolfGraveEntity grave) {
        List<Vec3> cracks = new ArrayList<>();
        for (BlockPos place : BlockPos.betweenClosed(grave.getBlockPos().offset(-CRACKS_UP_TO, -1, -CRACKS_UP_TO), grave.getBlockPos().offset(CRACKS_UP_TO, -1, CRACKS_UP_TO))) {
            Vec3 from = Vec3.atBottomCenterOf(place).subtract(grave.getMiddle());
            VoxelShape shape = grave.getLevel().getBlockState(place).getCollisionShape(grave.getLevel(), place);
            if (from.horizontalDistance() > 1.0D && from.horizontalDistance() < CRACKS_UP_TO && !shape.isEmpty() && shape.max(Direction.Axis.Y) < 0.99D && grave.getLevel().getBlockState(place.above()).isAir()) {
                cracks.add(from);
            }
        }
        return cracks;
    }

    private static boolean holdsHilt(Player player) {
        return player.getMainHandItem().is(DRItems.SKOFNUNG_HILT.get()) || player.getOffhandItem().is(DRItems.SKOFNUNG_HILT.get());
    }

    /** Later than all other light: Minecraft draws the clouds after that, and they would lie over the beam although they are far behind it. */
    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER || level == null || MOODS.isEmpty()) {
            return;
        }
        CameraView view = new CameraView(event.getPoseStack(), event.getCamera(), BladesFire.now(event.getPartialTick()));
        KingBrush brush = new KingBrush(new Canvas(view, level, KingBrush.BUFFERS, event.getPartialTick(), false));
        for (HrolfGraveEntity grave : MOODS.keySet()) {
            double near = (SEEN_FROM - grave.getMiddle().distanceTo(view.eye)) / (SEEN_FROM - CLEAR_FROM);
            if (near > 0.0D && !grave.isRemoved() && grave.getLevel() == level) {
                if (grave.getState() == GraveState.ASLEEP) {
                    sleeps(brush, grave, Math.min(1.0D, near), event.getPartialTick());
                } else if (grave.getState() == GraveState.WAKE) {
                    wakes(brush, grave, Math.min(1.0D, near), event.getPartialTick());
                }
            }
        }
        PoseStack turned = RenderSystem.getModelViewStack(); // in this step Minecraft has turned everything with the camera already, and the brush does that by itself
        turned.pushPose();
        turned.setIdentity();
        RenderSystem.applyModelViewMatrix();
        KingBrush.BUFFERS.endBatch(UnshadedRenderType.LIGHTNING);
        KingBrush.BUFFERS.endBatch(KingBrush.Pictures.ABOVE);
        turned.popPose();
        RenderSystem.applyModelViewMatrix();
    }

    private static void sleeps(KingBrush brush, HrolfGraveEntity grave, double share, float partialTick) {
        Vec3 ground = grave.getMiddle();
        double now = brush.canvas().now();
        double longs = longs(grave, partialTick);
        double pulse = pulse(now);
        double breath = breath(now);
        brush.field(ground, 1.9D + 0.5D * breath + 2.2D * pulse + longs, share * (0.12D + 0.08D * breath + 0.18D * pulse + 0.14D * longs), KingLight.KING);
        if (ground.distanceTo(brush.canvas().view.eye) < SMOKE_NEAR) {
            smoke(brush, grave, share, longs, now);
        }
        beam(brush, ground, HIGH, 1.0D + 0.12D * breath + 0.25D * longs, share * (0.52D + 0.16D * breath + 0.14D * pulse + 0.30D * longs), now);
    }

    /** The key turns, and the light becomes stronger until the stone bursts. Where a grave stands without its place the beam only comes now, and is lower. */
    private static void wakes(KingBrush brush, HrolfGraveEntity grave, double share, float partialTick) {
        double part = Mth.clamp(grave.getAge(partialTick) / GraveState.WAKE.getTicks(), 0.0D, 1.0D);
        double high = grave.hasShip() ? HIGH : 3.1D + 6.5D * Curves.smooth(part * 1.4D);
        beam(brush, grave.getMiddle(), high, 1.0D + 0.6D * part, share * (grave.hasShip() ? 0.60D + 0.4D * part : Curves.smooth(part * 3.0D - 0.5D) * (0.3D + 0.7D * part)), brush.canvas().now());
    }

    // ---------------------------------------------------------------- the beam

    /**
     * A column of light that grows out of the stone: it lies over the slab, has no edges, sways a little, and gets thinner and fainter upwards. It always shows its broad side.
     *
     * @param wide   1 as it usually is
     * @param strong from 0 to 1
     */
    static void beam(KingBrush brush, Vec3 ground, double high, double wide, double strong, double now) {
        Vec3 eye = brush.canvas().view.eye;
        Vec3 to = eye.subtract(ground).multiply(1.0D, 0.0D, 1.0D);
        to = to.lengthSqr() < 1.0E-4D ? new Vec3(0.0D, 0.0D, 1.0D) : to.normalize();
        Vec3 side = new Vec3(-to.z, 0.0D, to.x);
        double far = Math.max(1.0D, eye.distanceTo(ground) / 26.0D); // from far away it is drawn a little wider, or one would not see it
        Vec3[] middles = new Vec3[HEIGHTS.length];
        double[] halves = new double[HEIGHTS.length];
        double[] alphas = new double[HEIGHTS.length];
        for (int i = 0; i < HEIGHTS.length; i++) {
            double up = high < LOW ? high * Math.pow((double) i / (HEIGHTS.length - 1), 1.3D) : HEIGHTS[i] * (HEIGHTS[i] > LOW ? high / HIGH : 1.0D);
            double part = up / high;
            double ahead = AHEAD * (1.0D - Curves.smooth((up - 1.4D) / 2.2D));
            double sways = 0.05D * Math.min(3.0D, up) * Math.sin(now * 0.021D + up * 0.42D) * (1.0D - 0.6D * part);
            middles[i] = ground.add(0.0D, up + 0.05D, 0.0D).add(to.scale(ahead)).add(side.scale(sways));
            halves[i] = WIDE * wide * far * (1.0D - 0.62D * part) * (0.82D + 0.18D * Curves.smooth(up / 1.6D)) * (1.0D + 0.07D * Math.sin(now * 0.034D - up * 0.6D));
            alphas[i] = strong * Curves.smooth(up / GROWS) * (0.5D + 0.5D * Curves.smooth((up - 1.5D) / 1.4D)) * Math.pow(1.0D - part, 1.35D) * (1.0D + 0.14D * Math.sin(now * 0.05D - up * 0.75D));
        }
        for (int i = 1; i < HEIGHTS.length; i++) {
            for (int strip = 0; strip < STRIPS; strip++) {
                double left = 2.0D * strip / STRIPS - 1.0D;
                double right = 2.0D * (strip + 1) / STRIPS - 1.0D;
                double middle = Math.abs(left + right) * 0.5D;
                int color = middle < 0.16D ? mix(KingLight.KING.bright(), KingLight.KING.core(), 0.75D) : middle < 0.34D ? mix(KingLight.KING.bright(), KingLight.KING.core(), 0.35D)
                        : middle < 0.60D ? KingLight.KING.bright() : mix(KingLight.KING.bright(), KingLight.KING.deep(), 0.5D);
                brush.face(middles[i - 1].add(side.scale(left * halves[i - 1])), middles[i - 1].add(side.scale(right * halves[i - 1])), middles[i].add(side.scale(right * halves[i])),
                        middles[i].add(side.scale(left * halves[i])), color, alphas[i - 1] * across(left), alphas[i - 1] * across(right), alphas[i] * across(right), alphas[i] * across(left));
            }
        }
        for (int strand = 0; strand < STRANDS; strand++) { // finer light that winds up in it
            Vec3[] way = new Vec3[18];
            for (int i = 0; i < way.length; i++) {
                double up = 0.9D + Math.min(high - 1.0D, 13.0D) * i / (way.length - 1);
                double turn = now * 0.030D + strand * Mth.TWO_PI / STRANDS - up * (0.55D + 0.12D * strand);
                double out = 0.30D * wide * (1.0D - 0.5D * i / way.length);
                way[i] = ground.add(0.0D, up, 0.0D).add(to.scale(AHEAD * (1.0D - Curves.smooth((up - 1.4D) / 2.2D)))).add(Math.cos(turn) * out, 0.0D, Math.sin(turn) * out);
            }
            double own = strand * 2.1D;
            brush.line(way, 0.016D, at -> 0.55D * strong * Math.sin(Math.PI * Math.min(1.0D, at * 2.2D + 0.02D) * 0.5D) * (1.0D - at) * (0.55D + 0.45D * Math.sin(at * 11.0D - now * 0.07D + own)), KingLight.KING, 0.5D);
        }
    }

    /** How strong the light is so far from its middle: it fades out and has no edge. */
    private static double across(double aside) {
        double left = 1.0D - aside * aside;
        return left * left * (0.42D + 0.58D * Math.exp(-7.0D * aside * aside));
    }

    private static int mix(int from, int to, double part) {
        int color = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            color |= (int) Mth.lerp(part, from >> shift & 255, to >> shift & 255) << shift;
        }
        return color;
    }

    // ---------------------------------------------------------------- the smoke

    private static void smoke(KingBrush brush, HrolfGraveEntity grave, double share, double longs, double now) {
        Vec3 ground = grave.getMiddle();
        Vec3 ahead = Vec3.atLowerCornerOf(grave.getFacing().getNormal());
        Vec3 right = Vec3.atLowerCornerOf(grave.getFacing().getClockWise().getNormal());
        int light = LevelRenderer.getLightColor(grave.getLevel(), new BlockPos(ground.add(0.0D, 1.0D, 0.0D)));
        double sky = LightTexture.sky(light) * ((ClientLevel) grave.getLevel()).getSkyDarken(1.0F);
        double bright = Mth.lerp(Math.max(LightTexture.block(light), sky) / 15.0D, IN_THE_DARK, 1.0D);
        double thick = 1.0D + DENSER_BY_DAY * Mth.clamp(sky / 15.0D, 0.0D, 1.0D);
        double back = pulse(now);
        int count = (int) Math.round(PUFFS * (0.72D + 0.28D * longs));
        for (int i = 0; i < count; i++) {
            double life = 120.0D + 70.0D * Shapes.chance(i, 1.0D);
            double ran = now + 400.0D * Shapes.chance(i, 2.0D);
            double round = Math.floor(ran / life);
            double part = ran / life - round;
            double angle = Mth.TWO_PI * ((i * 0.381966D + 0.19D * Shapes.chance(i + 31.0D * (round % 64.0D), 3.0D)) % 1.0D);
            double out = part * (0.9D + 1.5D * Shapes.chance(i + 17.0D * (round % 64.0D), 4.0D)) * (1.0D + 0.35D * longs) * (1.0D - 0.45D * back);
            double curl = 0.16D * Math.sin(now * 0.035D + i * 1.7D) * part;
            double x = Math.cos(angle) * (1.05D + out) - Math.sin(angle) * curl; // the slab is wider than it is deep
            double z = Math.sin(angle) * (0.62D + out) + Math.cos(angle) * curl;
            Vec3 place = ground.add(right.scale(x)).add(ahead.scale(z));
            double size = 0.20D + 0.34D * part + 0.05D * Shapes.chance(i, 5.0D);
            place = brush.onGround(place, ground.y + 0.6D, size * 0.55D + 0.05D * part);
            if (Math.abs(place.y - ground.y) > 1.6D) {
                continue;
            }
            double dense = thick * share * (0.34D + 0.16D * longs + 0.10D * breath(now)) * Math.min(1.0D, part * 7.0D) * Math.pow(1.0D - part, 0.8D);
            brush.puff(place, size, dense, SMOKE[i % SMOKE.length], Shapes.chance(i, 6.0D) * 0.99D, bright);
        }
        Mood mood = MOODS.get(grave);
        if (mood != null) {
            seep(brush, grave, mood.cracks, thick * share, longs, bright, now);
        }
    }

    /** Out of the cracks: it wells up, tips over the edge and crawls away from the slab, low over the ground. A pulse holds it back as well. */
    private static void seep(KingBrush brush, HrolfGraveEntity grave, List<Vec3> cracks, double dense, double longs, double bright, double now) {
        Vec3 ground = grave.getMiddle();
        double back = pulse(now);
        for (int i = 0; i < SEEPS && !cracks.isEmpty(); i++) {
            double life = 170.0D + 90.0D * Shapes.chance(i, 11.0D);
            double ran = now + 700.0D * Shapes.chance(i, 12.0D);
            double round = Math.floor(ran / life) % 64.0D;
            double part = ran / life - Math.floor(ran / life);
            Vec3 from = cracks.get((int) (Shapes.chance(i + 13.0D * round, 13.0D) * 0.999D * cracks.size()));
            double angle = Math.atan2(from.z, from.x) + 1.1D * (Shapes.chance(i + 19.0D * round, 14.0D) - 0.5D) + 0.25D * Math.sin(now * 0.02D + i);
            double out = Curves.smooth(part * 1.15D - 0.12D) * (1.6D + 2.0D * Shapes.chance(i + 23.0D * round, 15.0D)) * (1.0D - 0.30D * back);
            double size = 0.20D + 0.38D * part;
            double high = part < 0.14D ? Mth.lerp(part / 0.14D, -0.35D, size * 0.5D) : size * 0.5D;
            Vec3 place = ground.add(from.x + 0.3D * (Shapes.chance(i, 16.0D) - 0.5D) + Math.cos(angle) * out, 0.0D, from.z + 0.3D * (Shapes.chance(i, 17.0D) - 0.5D) + Math.sin(angle) * out);
            place = part < 0.14D ? place.add(0.0D, high, 0.0D) : brush.onGround(place, ground.y + 0.6D, high);
            if (Math.abs(place.y - ground.y) < 1.6D) {
                brush.puff(place, size, dense * (0.30D + 0.14D * longs) * Math.min(1.0D, part * 8.0D) * Math.pow(1.0D - part, 0.9D), SMOKE[(i + 1) % SMOKE.length], Shapes.chance(i, 18.0D) * 0.99D, bright);
            }
        }
    }

    static void forget(HrolfGraveEntity grave) {
        MOODS.remove(grave);
    }

    /** Whether somebody is near enough to see the light. */
    static boolean isNear(HrolfGraveEntity grave) {
        return RunicEffects.isNear(grave.getMiddle());
    }
}
