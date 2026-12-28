package com.deriys.divinerelics.entities.client.miniboss;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.client.motosignir.MotosignirClient;
import com.deriys.divinerelics.entities.client.render.GlowLayer;
import com.deriys.divinerelics.entities.client.render.StuckSpearLayer;
import com.deriys.divinerelics.miniboss.MiniBoss;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib3.renderers.geo.GeoEntityRenderer;

import java.util.function.Function;
import java.util.function.ToDoubleFunction;

/** Draws a mini boss, and tells its {@link BossShow} where its weapons are. */
public abstract class MiniBossRenderer<T extends MiniBoss> extends GeoEntityRenderer<T> {
    private final float scale;

    /** @param show makes what belongs to one of them: sparks, dust, light */
    protected MiniBossRenderer(EntityRendererProvider.Context context, EntityType<T> type, String name, float scale, float shadow, Function<T, BossShow<T>> show) {
        super(context, new MiniBossModel<>(name));
        this.scale = scale;
        this.shadowRadius = shadow;
        this.addLayer(new StuckSpearLayer<>(this));
        BossViews.register(type, show);
    }

    /** A picture of the same layout as the texture that glows in the dark, as strongly as it says. */
    protected final void glows(String picture, ToDoubleFunction<T> strength) {
        this.addLayer(new GlowLayer<>(this, picture(picture)).withStrength(strength).onEverySide());
    }

    /** The same with several pictures on one sheet, shown one after the other. */
    protected final void glows(String sheet, int columns, int rows, int ticksPerPicture, ToDoubleFunction<T> strength) {
        this.addLayer(new GlowLayer<>(this, picture(sheet), columns, rows, ticksPerPicture).withStrength(strength).onEverySide());
    }

    protected static ResourceLocation picture(String name) {
        return new ResourceLocation(DivineRelics.MODID, "textures/entity/" + name + ".png");
    }

    @Override
    public ResourceLocation getTextureLocation(T boss) {
        return this.modelProvider.getTextureResource(boss);
    }

    @Override
    public RenderType getRenderType(T boss, float partialTick, PoseStack poseStack, @Nullable MultiBufferSource buffers,
                                    @Nullable VertexConsumer buffer, int packedLight, ResourceLocation texture) {
        poseStack.scale(this.scale, this.scale, this.scale);
        return super.getRenderType(boss, partialTick, poseStack, buffers, buffer, packedLight, texture);
    }

    /** Stunned by the Motosignir they tremble, like every creature. */
    @Override
    public Vec3 getRenderOffset(T boss, float partialTick) {
        return super.getRenderOffset(boss, partialTick).add(MotosignirClient.trembles(boss, partialTick));
    }

    @Override
    public void render(T boss, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        super.render(boss, yaw, partialTick, poseStack, buffers, packedLight);
        // After the boss itself, because all of its kind share the bones: they are in the pose of the one drawn last.
        BossShow<?> show = BossViews.of(boss);
        if (show != null) {
            show.drawn(this.modelProvider.getModel(this.modelProvider.getModelResource(boss)), this.scale, partialTick);
        }
    }
}
