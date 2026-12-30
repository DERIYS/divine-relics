package com.deriys.divinerelics.entities.client.render;

import com.deriys.divinerelics.entities.client.motosignir.MotosignirClient;
import org.jetbrains.annotations.Nullable;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Vector3f;
import com.mojang.math.Vector4f;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib3.core.IAnimatable;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import software.bernie.geckolib3.model.AnimatedGeoModel;
import software.bernie.geckolib3.renderers.geo.GeoEntityRenderer;

import java.util.IdentityHashMap;
import java.util.Map;

/** Draws a creature with a GeckoLib model, with less work than GeckoLib itself (see {@link SolidBone}), and without remembering it afterwards. */
public abstract class CreatureRenderer<T extends LivingEntity & IAnimatable> extends GeoEntityRenderer<T> {
    /** The bones that carry all others. When resources are reloaded there are new ones, but also new renderers. */
    private final Map<GeoBone, SolidBone> roots = new IdentityHashMap<>();
    /** Only there to be used over and over again. */
    private final Vector4f direction = new Vector4f();
    private final Vector3f normal = new Vector3f();
    private float size = 1.0F;

    protected CreatureRenderer(EntityRendererProvider.Context context, AnimatedGeoModel<T> model) {
        super(context, model);
    }

    /** How much larger or smaller it is drawn than its model is. */
    protected final void drawnAt(float size) {
        this.size = size;
    }

    /** Stunned by the Motosignir every creature trembles. The game's own ones are pushed aside by an event that GeckoLib never fires. */
    @Override
    public Vec3 getRenderOffset(T creature, float partialTick) {
        return super.getRenderOffset(creature, partialTick).add(MotosignirClient.trembles(creature, partialTick));
    }

    /** GeckoLib asks for it once in every picture, right before it draws the body. So this is where its size belongs. */
    @Override
    public RenderType getRenderType(T creature, float partialTick, PoseStack poseStack, @Nullable MultiBufferSource buffers, @Nullable VertexConsumer buffer, int packedLight, ResourceLocation texture) {
        if (this.size != 1.0F) {
            poseStack.scale(this.size, this.size, this.size);
        }
        return super.getRenderType(creature, partialTick, poseStack, buffers, buffer, packedLight, texture);
    }

    @Override
    public void render(T creature, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        try {
            super.render(creature, yaw, partialTick, poseStack, buffers, packedLight);
        } finally {
            this.animatable = null; // or the last one that was ever drawn would stay in the memory, together with its whole world, see also LastCreature
        }
    }

    @Override
    public void renderRecursively(GeoBone bone, PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
        this.roots.computeIfAbsent(bone, SolidBone::of).draw(poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha, this.direction, this.normal);
    }
}
