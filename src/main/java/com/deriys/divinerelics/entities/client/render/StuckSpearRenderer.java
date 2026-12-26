package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.capabilities.stuck_spears.StuckSpear;
import com.deriys.divinerelics.capabilities.stuck_spears.StuckSpears;
import com.deriys.divinerelics.capabilities.stuck_spears.StuckSpearsProvider;
import com.deriys.divinerelics.entities.entity.ThrownDraupnirSpear;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import com.mojang.math.Vector4f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import software.bernie.geckolib3.geo.render.built.GeoModel;

import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Supplier;

/**
 * Draws the Draupnir spears stuck in an entity and lets them give off the same particles as spears landed in blocks.
 * <p>
 * Vanilla renderers reach this through RenderLivingEvent; GeckoLib renderers never fire that event, so they have a
 * {@link StuckSpearLayer}.
 */
@OnlyIn(Dist.CLIENT)
public final class StuckSpearRenderer {
    /** Several spears in the same entity send their particles this many ticks apart. */
    private static final int PARTICLE_STAGGER = 5;
    /** Entities younger than this, in ticks, have just come into sight: the spears in them were there before. */
    private static final int JUST_SEEN_TICKS = 5;
    /** When the spears that are still getting shorter went in, on the clock of {@link #now()}. */
    private static final Map<StuckSpear, Double> HIT_AT = new HashMap<>();
    /** Client ticks, without those of the paused game. */
    private static int ticks;
    /** Entities that have spears stuck in them, for the particles (weak: forgotten once the entity is unloaded). */
    private static final Set<LivingEntity> WITH_SPEARS = Collections.newSetFromMap(new WeakHashMap<>());
    /** The part of its GeckoLib model each stuck spear is fixed to (weak: forgotten once the entity is unloaded). */
    private static final Map<LivingEntity, Map<StuckSpear, Placed>> PLACED = new WeakHashMap<>();

    private StuckSpearRenderer() {
    }

    /** Draws the spears stuck in {@code entity}; {@code poseStack} must be at the entity's position (renderer origin). */
    public static void render(LivingEntity entity, PoseStack poseStack, MultiBufferSource buffer, int packedLight, float partialTick) {
        if (entity.isInvisible()) {
            return;
        }
        // Runs for every rendered living entity every frame: no capturing lambda, bail out early without spears.
        StuckSpears cap = entity.getCapability(StuckSpearsProvider.STUCK_SPEARS).orElse(null);
        if (cap == null || cap.getSpears().isEmpty()) {
            return;
        }
        float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);

        for (StuckSpear stuckSpear : cap.getSpears()) {
            poseStack.pushPose();
            // Spears are recorded in the entity's body frame, so they turn along with the body.
            poseStack.mulPose(Vector3f.YP.rotationDegrees(-bodyYaw));
            poseStack.mulPose(Vector3f.ZP.rotationDegrees(-fallen(entity, partialTick)));
            // The model sits where the spear went in, along its flight direction, with the tip buried in the entity.
            Vec3 origin = stuckSpear.modelOrigin();
            poseStack.translate(origin.x, origin.y, origin.z);
            poseStack.mulPose(stuckSpear.modelRotation());
            poseStack.scale(StuckSpear.RENDER_SCALE, StuckSpear.RENDER_SCALE, StuckSpear.RENDER_SCALE);

            ThrownSpearDrawing.draw(poseStack, buffer, packedLight, secondsSinceHit(stuckSpear));
            poseStack.popPose();
        }
    }

    /**
     * Draws the spears stuck in {@code entity} on its GeckoLib model, each fixed to the part it hit; {@code poseStack}
     * must be in the space of that model (as it is for layers).
     */
    static void renderOnModel(LivingEntity entity, Supplier<GeoModel> modelSupplier, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        if (entity.isInvisible()) {
            return;
        }
        StuckSpears cap = entity.getCapability(StuckSpearsProvider.STUCK_SPEARS).orElse(null);
        if (cap == null || cap.getSpears().isEmpty()) {
            return;
        }
        GeoModel model = modelSupplier.get();
        // The renderers draw their models at different scales.
        Vector4f unit = new Vector4f(1.0F, 0.0F, 0.0F, 0.0F);
        unit.transform(poseStack.last().pose());
        float scale = (float) Math.sqrt(unit.x() * unit.x() + unit.y() * unit.y() + unit.z() * unit.z());

        List<StuckSpear> spears = cap.getSpears();
        Map<StuckSpear, Placed> placed = PLACED.computeIfAbsent(entity, key -> new HashMap<>());
        if (placed.size() > spears.size()) {
            placed.keySet().retainAll(spears);
        }
        for (StuckSpear stuckSpear : spears) {
            Placed place = placed.get(stuckSpear);
            GeoBone bone = place == null ? null : model.getBone(place.anchor.bone).orElse(null);
            if (bone == null) {
                // Newly stuck, or the entity switched to a model without that part (Thor has three).
                SpearAnchor anchor = SpearAnchor.find(model, stuckSpear, scale);
                bone = anchor == null ? null : model.getBone(anchor.bone).orElse(null);
                if (bone == null) {
                    continue;
                }
                place = new Placed(anchor);
                placed.put(stuckSpear, place);
            }
            place.particlePoint = place.anchor.pointFromTip(bone, StuckSpear.PARTICLE_DISTANCE_FROM_TIP, scale);

            poseStack.pushPose();
            SpearAnchor.moveToBone(poseStack, bone);
            poseStack.translate(place.anchor.origin.x(), place.anchor.origin.y(), place.anchor.origin.z());
            poseStack.mulPose(place.anchor.rotation);
            float spearScale = StuckSpear.RENDER_SCALE / scale;
            poseStack.scale(spearScale, spearScale, spearScale);
            ThrownSpearDrawing.draw(poseStack, buffer, packedLight, secondsSinceHit(stuckSpear));
            poseStack.popPose();
        }
    }

    /** How far a dying body has fallen over, in degrees, as the game's own renderer turns it. */
    private static float fallen(LivingEntity entity, float partialTick) {
        return entity.deathTime <= 0 ? 0.0F : 90.0F * Math.min(1.0F, Mth.sqrt((entity.deathTime + partialTick - 1.0F) / 20.0F * 1.6F));
    }

    /** In ticks. */
    private static double now() {
        return ticks + Minecraft.getInstance().getPartialTick();
    }

    private static double secondsSinceHit(StuckSpear spear) {
        if (spear.isWhole()) {
            return 0.0D;
        }
        Double hitAt = HIT_AT.get(spear);
        return hitAt == null ? Double.MAX_VALUE : Math.max(0.0D, now() - hitAt) / 20.0D;
    }

    /** Called whenever an entity's stuck spears change on this client. */
    public static void onSpearsChanged(LivingEntity entity, List<StuckSpear> before, List<StuckSpear> spears) {
        if (entity.tickCount >= JUST_SEEN_TICKS) {
            for (StuckSpear spear : spears) {
                if (spear.form == StuckSpear.Form.FOLDS && !before.contains(spear)) {
                    HIT_AT.put(spear, now());
                }
            }
        }
        if (!spears.isEmpty()) {
            WITH_SPEARS.add(entity);
        } else {
            WITH_SPEARS.remove(entity);
            PLACED.remove(entity);
        }
    }

    /** Called once per client tick. */
    public static void tickParticles() {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            WITH_SPEARS.clear();
            HIT_AT.clear();
            return;
        }
        if (Minecraft.getInstance().isPaused()) {
            return;
        }
        ticks++;
        // Not now(): during a tick the game still has the fraction of the last picture, and the slide would end too early.
        HIT_AT.values().removeIf(hitAt -> ticks - hitAt >= ThrownSpearDrawing.SLIDE_SECONDS * 20.0D);
        long gameTime = level.getGameTime();
        Iterator<LivingEntity> iterator = WITH_SPEARS.iterator();
        while (iterator.hasNext()) {
            LivingEntity entity = iterator.next();
            StuckSpears cap = entity.getCapability(StuckSpearsProvider.STUCK_SPEARS).orElse(null);
            if (entity.isRemoved() || entity.level != level || cap == null || cap.getSpears().isEmpty()) {
                iterator.remove();
                continue;
            }
            if (!entity.isAlive() || entity.isInvisible()) {
                continue;
            }
            Map<StuckSpear, Placed> placed = PLACED.getOrDefault(entity, Map.of());
            // Staggered per entity and per spear, so they do not puff in unison.
            long turn = gameTime + entity.getId();
            for (StuckSpear stuckSpear : cap.getSpears()) {
                turn += PARTICLE_STAGGER;
                if (turn % ThrownDraupnirSpear.STUCK_PARTICLE_INTERVAL != 0 || HIT_AT.containsKey(stuckSpear)) {
                    continue;
                }
                Placed place = placed.get(stuckSpear);
                Vec3 end = StuckSpear.bodyToWorld(place != null ? place.particlePoint : stuckSpear.pointFromTip(StuckSpear.PARTICLE_DISTANCE_FROM_TIP),
                        entity.position(), entity.yBodyRot);
                ThrownDraupnirSpear.spawnSpearParticle(level, end.x, end.y, end.z);
            }
        }
    }

    /** A spear on a GeckoLib model, and where its back end was when it was last drawn (in the entity's body frame). */
    private static final class Placed {
        private final SpearAnchor anchor;
        private Vec3 particlePoint;

        private Placed(SpearAnchor anchor) {
            this.anchor = anchor;
        }
    }
}
