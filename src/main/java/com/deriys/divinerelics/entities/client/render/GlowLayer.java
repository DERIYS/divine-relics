package com.deriys.divinerelics.entities.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.slf4j.Logger;
import software.bernie.geckolib3.core.IAnimatable;
import software.bernie.geckolib3.geo.render.built.GeoModel;
import software.bernie.geckolib3.model.provider.GeoModelProvider;
import software.bernie.geckolib3.renderers.geo.GeoLayerRenderer;
import software.bernie.geckolib3.renderers.geo.IGeoRenderer;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;

/**
 * Draws the parts of a mob that glow in the dark (emissive texture).
 * <p>
 * The glow texture has the same layout as the mob's own one and is empty where nothing glows. Its opaque pixels are
 * always drawn at full brightness, half-transparent ones shine more softly. It can also be a sheet of such pictures, which
 * are then shown one after the other.
 */
public class GlowLayer<T extends LivingEntity & IAnimatable> extends GeoLayerRenderer<T> {
    private static final Logger LOGGER = LogUtils.getLogger();

    private final ResourceLocation glowTexture;
    private final RenderType glow;
    private final GlowFrames frames;
    private ToDoubleFunction<T> strength = mob -> 1.0D;
    private boolean evenly;
    /** By model file: a mob can have several, such as Thor with and without his hammer. */
    private final Map<ResourceLocation, GlowingParts> glowingParts = new HashMap<>();

    /** @param model the model they belong to. GeckoLib makes a new one when resources are reloaded. */
    private record GlowingParts(GeoModel model, List<GlowingBone> bones) {
    }

    /** A glow that never changes. */
    public GlowLayer(IGeoRenderer<T> renderer, ResourceLocation glowTexture) {
        this(renderer, glowTexture, GlowFrames.STILL);
    }

    /** An animated glow: {@code glowSheet} holds {@code columns} x {@code rows} frames, and each is shown for {@code ticksPerFrame}. */
    public GlowLayer(IGeoRenderer<T> renderer, ResourceLocation glowSheet, int columns, int rows, int ticksPerFrame) {
        this(renderer, glowSheet, new GlowFrames(columns, rows, ticksPerFrame));
    }

    private GlowLayer(IGeoRenderer<T> renderer, ResourceLocation glowTexture, GlowFrames frames) {
        super(renderer);
        this.glowTexture = glowTexture;
        this.glow = this.getRenderType(glowTexture);
        this.frames = frames;
    }

    /** Lets the glow grow and fade: from 0, where nothing glows, to 1. */
    public GlowLayer<T> withStrength(ToDoubleFunction<T> strength) {
        this.strength = strength;
        return this;
    }

    /** Lets it shine as brightly from below and from the sides as from above, like a light of its own. */
    public GlowLayer<T> onEverySide() {
        this.evenly = true;
        return this;
    }

    @Override
    public RenderType getRenderType(ResourceLocation texture) {
        return RenderType.entityTranslucentEmissive(texture);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, T entity, float limbSwing,
                       float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        float strength = entity.isInvisible() ? 0.0F : (float) this.strength.applyAsDouble(entity);
        if (strength <= 0.0F) {
            return;
        }
        GeoModelProvider<T> provider = this.getEntityModel();
        ResourceLocation modelFile = provider.getModelResource(entity);
        GeoModel model = provider.getModel(modelFile);
        GlowingParts parts = this.glowingParts.get(modelFile);
        if (parts == null || parts.model != model) {
            parts = new GlowingParts(model, this.findGlowingParts(model));
            this.glowingParts.put(modelFile, parts);
        }
        if (!parts.bones.isEmpty()) {
            GlowingBone.draw(parts.bones, poseStack, bufferSource.getBuffer(this.glow),
                    LivingEntityRenderer.getOverlayCoords(entity, 0.0F), this.frames, this.frames.at(ageInTicks, entity.getId()), Math.min(1.0F, strength), this.evenly);
        }
    }

    private List<GlowingBone> findGlowingParts(GeoModel model) {
        try (InputStream stream = Minecraft.getInstance().getResourceManager().open(this.glowTexture);
             NativeImage texture = NativeImage.read(stream)) {
            return GlowingBone.find(model.topLevelBones, texture, this.frames);
        } catch (IOException e) {
            LOGGER.error("Could not read glow texture {}, so nothing will glow", this.glowTexture, e);
            return List.of();
        }
    }
}
