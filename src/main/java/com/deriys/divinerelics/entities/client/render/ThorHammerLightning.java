package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.entities.ai.thor.ThorAttackState;
import com.deriys.divinerelics.entities.client.SyncedAnimationController;
import com.deriys.divinerelics.entities.client.thor.DefeatShow;
import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.google.common.collect.MapMaker;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix4f;
import com.mojang.math.Vector3f;
import com.mojang.math.Vector4f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import software.bernie.geckolib3.geo.render.built.GeoCube;
import software.bernie.geckolib3.geo.render.built.GeoModel;
import software.bernie.geckolib3.geo.render.built.GeoQuad;
import software.bernie.geckolib3.geo.render.built.GeoVertex;
import software.bernie.geckolib3.util.RenderUtils;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * The lightning around Mjölnir while Thor fights with it: it crackles around its head, leaves a streak behind it in a swing, and flashes when
 * the hammer leaps from his belt into his hand and back. Everything starts from where the hammer is in the pose that was just drawn.
 */
final class ThorHammerLightning {
    /** The bone with the head of the hammer. */
    private static final String HEAD = "plains";
    private static final int GLOW = 0x2B8FE0;
    private static final int LIGHT = 0xBFE9FF;
    /** How long the flash between belt and hand lasts, in ticks. */
    private static final double LEAP_TICKS = 4.0D;
    /** How long a streak can be seen, in ticks, and how fast the hammer has to be for one, in blocks per tick. */
    private static final double STREAK_TICKS = 3.2D;
    private static final double STREAK_SPEED = 0.3D;

    private final Map<ResourceLocation, Head> heads = new HashMap<>();
    /**
     * One memory for each object, not for each {@code equals}: two entities with the same number are equal for the game. After a respawn, or when he
     * comes into view again, Thor is a new object with his old number whose clock starts at 0. With the memory of the old one the time since the
     * last leap was negative, and thousands of huge bolts burst out of him.
     */
    private final Map<ThorEntity, Memory> memories = new MapMaker().weakKeys().makeMap();

    /** The way through the bones to the head of the hammer, and its middle. Looked up once for each model. */
    private record Head(GeoModel model, List<GeoBone> bones, Vector3f middle) {
    }

    private record Place(double time, Vec3 position) {
    }

    private static final class Memory {
        private final Deque<Place> places = new ArrayDeque<>();
        /** Where it was seen last, from Thor's feet. */
        private Vec3 last;
        private Vec3 leaptFrom;
        private double leaptAt = Double.NEGATIVE_INFINITY;
        private boolean inHands;
    }

    /** @param poseStack at Thor's feet, not turned with him */
    void render(ThorEntity thor, ResourceLocation modelFile, GeoModel model, float scale, float partialTick, PoseStack poseStack, MultiBufferSource buffers) {
        Head head = this.heads.get(modelFile);
        if (head == null || head.model != model) {
            head = find(model);
            this.heads.put(modelFile, head);
        }
        Memory memory = this.memories.computeIfAbsent(thor, key -> new Memory());
        if (head.bones.isEmpty()) { // the hammer is flying
            memory.places.clear();
            memory.last = null;
            return;
        }
        double time = thor.tickCount + partialTick;
        Vec3 place = this.place(thor, head, scale, partialTick);
        Vec3 feet = thor.getPosition(partialTick).add(thor.drawnAway(partialTick));
        if (memory.inHands != thor.hasMjolnirInHands()) {
            memory.inHands = thor.hasMjolnirInHands();
            memory.leaptFrom = memory.last;
            memory.leaptAt = memory.last == null ? Double.NEGATIVE_INFINITY : time;
            memory.places.clear();
        }
        memory.last = place;

        float left = flash(time - memory.leaptAt);
        float power = this.power(thor, partialTick);
        if (power <= 0.0F && left <= 0.0F) {
            memory.places.clear();
            return;
        }
        VertexConsumer buffer = buffers.getBuffer(UnshadedRenderType.LIGHTNING);
        Matrix4f matrix = poseStack.last().pose();
        long seed = thor.getId() * 104729L + thor.tickCount * 7919L;
        Random random = new Random(seed);
        if (left > 0.0F) {
            for (int i = 0; i < 3; i++) {
                LightningArc.draw(buffer, matrix, memory.leaptFrom, place, seed + i, 0.035D, left);
            }
            power = Math.max(power, 1.3F * left);
        }
        for (int i = 0; i < Math.round(7.0F * power); i++) {
            Vec3 way = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
            LightningArc.draw(buffer, matrix, place.add(way.scale(0.2D)), place.add(way.scale(0.42D + 0.34D * power * random.nextDouble())), seed + 31L * i, 0.018D, Math.min(1.0F, 0.6F + 0.4F * power));
        }
        this.streak(buffer, matrix, feet, memory, place, time, random);
    }

    /** How bright the flash between belt and hand still is, from 1 down to 0, so many ticks after the leap. Never more than that, whatever the clocks say. */
    static float flash(double ticks) {
        return ticks >= 0.0D && ticks < LEAP_TICKS ? (float) (1.0D - ticks / LEAP_TICKS) : 0.0F;
    }

    /** From 0 to about 1.4: how wildly it crackles. It wakes with the attack, and in the shockwave it grows while he gathers his strength. */
    private float power(ThorEntity thor, float partialTick) {
        ThorAttackState state = thor.getAttackState();
        if (thor.defeat().isOn() && thor.hasMjolnirInHands()) {
            return (float) DefeatShow.crackles(thor.defeat(), partialTick);
        }
        if (!thor.isAttacking() || !thor.hasMjolnirInHands()) {
            return 0.0F;
        }
        double tick = SyncedAnimationController.ticksSince(thor.level, thor.getAttackStartTime(), partialTick);
        int end = switch (state) {
            case MELEE_ATTACK -> 34;
            case MELEE_ATTACK_LEFT, MELEE_ATTACK_RIGHT -> 19;
            case MJOLNIR_THROW -> 26;
            case SHOCKWAVE -> 31;
            case LIGHTNING_ATTACK -> 61;
            case ARRIVAL -> 48;
            default -> 0;
        };
        double power = Mth.clamp(Math.min((tick - 4.0D) / 2.5D, (end - tick) / 3.0D), 0.0D, 1.0D);
        if (state == ThorAttackState.SHOCKWAVE) {
            power *= 0.75D + 0.7D * Mth.clamp((tick - 9.0D) / 9.0D, 0.0D, 1.0D);
        }
        return (float) power;
    }

    /** The way the hammer has just come: a soft band of light that gets thinner and fades, with a thin bolt in it. */
    private void streak(VertexConsumer buffer, Matrix4f matrix, Vec3 feet, Memory memory, Vec3 place, double time, Random random) {
        Deque<Place> places = memory.places;
        Vec3 now = feet.add(place);
        if (places.isEmpty() || places.peekFirst().position.distanceToSqr(now) > 0.0025D) {
            places.addFirst(new Place(time, now));
        }
        while (places.size() > 1 && time - places.peekLast().time > STREAK_TICKS) {
            places.removeLast();
        }
        if (places.size() < 3) {
            return;
        }
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(feet);
        List<LightningArc.Piece> bolt = new ArrayList<>();
        Iterator<Place> way = places.iterator();
        Place last = way.next();
        Vec3 from = last.position.subtract(feet);
        Vec3 fromKink = from;
        Vec3 fromSide = null;
        float fromAlpha = 0.0F;
        while (way.hasNext()) {
            Place next = way.next();
            Vec3 to = next.position.subtract(feet);
            Vec3 along = from.subtract(to);
            double speed = along.length() / Math.max(1.0E-3D, last.time - next.time);
            float fresh = (float) Math.max(0.0D, 1.0D - (time - next.time) / STREAK_TICKS);
            float alpha = fresh * fresh * (float) Mth.clamp((speed - STREAK_SPEED) / STREAK_SPEED, 0.0D, 1.0D);
            // Always turned to the eye, so it is a band of the same width from everywhere.
            Vec3 across = along.cross(eye.subtract(to));
            Vec3 side = across.lengthSqr() < 1.0E-8D ? Vec3.ZERO : across.normalize().scale(0.05D + 0.17D * fresh);
            if (fromSide != null) {
                for (int edge = -1; edge <= 1; edge += 2) {
                    vertex(buffer, matrix, from, LIGHT, fromAlpha);
                    vertex(buffer, matrix, from.add(fromSide.scale(edge)), GLOW, 0.0F);
                    vertex(buffer, matrix, to.add(side.scale(edge)), GLOW, 0.0F);
                    vertex(buffer, matrix, to, LIGHT, alpha);
                }
            }
            Vec3 kink = to.add(0.05D * random.nextGaussian(), 0.05D * random.nextGaussian(), 0.05D * random.nextGaussian());
            if (alpha > 0.1F && kink.distanceToSqr(fromKink) > 0.02D) {
                bolt.add(new LightningArc.Piece(fromKink, kink, 0.018D * fresh, 0.018D * fresh, fresh, false));
                fromKink = kink;
            } else if (alpha <= 0.1F) {
                fromKink = to;
            }
            last = next;
            from = to;
            fromSide = side;
            fromAlpha = alpha;
        }
        LightningArc.drawCore(buffer, matrix, bolt);
    }

    private static void vertex(VertexConsumer buffer, Matrix4f matrix, Vec3 place, int color, float alpha) {
        buffer.vertex(matrix, (float) place.x, (float) place.y, (float) place.z).color(color >> 16 & 255, color >> 8 & 255, color & 255, (int) (235.0F * alpha)).endVertex();
    }

    /** Where the head of the hammer is, from Thor's feet: the same turns and moves as when he is drawn. */
    private Vec3 place(ThorEntity thor, Head head, float scale, float partialTick) {
        PoseStack pose = new PoseStack();
        pose.mulPose(Vector3f.YP.rotationDegrees(180.0F - Mth.rotLerp(partialTick, thor.yBodyRotO, thor.yBodyRot)));
        pose.scale(scale, scale, scale);
        for (GeoBone bone : head.bones) {
            RenderUtils.prepMatrixForBone(pose, bone);
        }
        Vector4f place = new Vector4f(head.middle.x(), head.middle.y(), head.middle.z(), 1.0F);
        place.transform(pose.last().pose());
        return new Vec3(place.x(), place.y(), place.z());
    }

    private static Head find(GeoModel model) {
        List<GeoBone> bones = new ArrayList<>();
        for (GeoBone bone = model.getBone(HEAD).orElse(null); bone != null; bone = bone.parent) {
            bones.add(0, bone);
        }
        Vector3f middle = new Vector3f();
        if (!bones.isEmpty()) {
            // The largest of its cubes is the head itself, the others are its edges.
            GeoCube largest = null;
            for (GeoCube cube : bones.get(bones.size() - 1).childCubes) {
                if (largest == null || volume(cube) > volume(largest)) {
                    largest = cube;
                }
            }
            int corners = 0;
            for (GeoQuad quad : largest == null ? new GeoQuad[0] : largest.quads) {
                for (GeoVertex vertex : quad == null ? new GeoVertex[0] : quad.vertices) {
                    middle.add(vertex.position);
                    corners++;
                }
            }
            middle.mul(1.0F / Math.max(1, corners));
        }
        return new Head(model, bones, middle);
    }

    private static float volume(GeoCube cube) {
        return cube.size.x() * cube.size.y() * cube.size.z();
    }
}
