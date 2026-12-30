package com.deriys.divinerelics.entities.client.miniboss;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.client.motosignir.MotosignirClient;
import com.deriys.divinerelics.entities.client.render.CreatureRenderer;
import com.deriys.divinerelics.entities.client.render.GlowLayer;
import com.deriys.divinerelics.entities.client.render.StuckSpearLayer;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.MiniBoss;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib3.geo.render.built.GeoModel;
import software.bernie.geckolib3.renderers.geo.GeoLayerRenderer;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;

/** Draws a mini boss, and tells its {@link BossShow} where its weapons are. */
public abstract class MiniBossRenderer<T extends MiniBoss> extends CreatureRenderer<T> {
    private final float scale;
    private final List<Glow<T>> glows = new ArrayList<>();
    /** How it dissolves when it dies, if it does. */
    @Nullable
    private Dissolving dissolving;

    /** A glow picture on a boss that is dissolving. */
    private record Glow<T>(RenderType type, ToDoubleFunction<T> strength) {
    }

    /**
     * @param from      the tick of its death at which the first pixels go
     * @param until     and the one at which nothing is left
     * @param holds     up to which part of that time a spear can stick in it
     * @param shadowEnd from which part on nothing is left that could throw a shadow
     */
    private record Dissolving(RenderType whole, RenderType going, int from, int until, double holds, double shadowEnd) {
    }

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
        this.addLayer(new GlowLayer<>(this, picture(picture)).withStrength(this.whileWhole(strength)).onEverySide());
        this.glows.add(new Glow<>(Dissolve.glow(picture(picture)), strength));
    }

    /** What dissolves has its glow from {@link Dissolve}. */
    private ToDoubleFunction<T> whileWhole(ToDoubleFunction<T> strength) {
        return boss -> this.dissolved(boss) > 0.0F ? 0.0D : strength.applyAsDouble(boss);
    }

    /** The same with several pictures on one sheet, shown one after the other. */
    protected final void glows(String sheet, int columns, int rows, int ticksPerPicture, ToDoubleFunction<T> strength) {
        this.addLayer(new GlowLayer<>(this, picture(sheet), columns, rows, ticksPerPicture).withStrength(this.whileWhole(strength)).onEverySide());
    }

    /** When it dies it dissolves, see {@link Dissolving} for the numbers. {@code picture} says when which pixel goes, see {@link Dissolve}. */
    protected final void dissolves(String picture, int from, int until, double holds, double shadowEnd) {
        this.dissolving = new Dissolving(Dissolve.whole(picture(picture)), Dissolve.edge(picture(picture)), from, until, holds, shadowEnd);
    }

    /** How much of it has dissolved, from 0 to 1. */
    private float dissolved(T boss) {
        if (this.dissolving == null || !boss.isDoing(BossMove.DEATH)) {
            return 0.0F;
        }
        double tick = boss.getMoveTick(Minecraft.getInstance().getFrameTime());
        return (float) Mth.clamp((tick - this.dissolving.from) / (this.dissolving.until - this.dissolving.from), 0.0D, 1.0D);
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
        if (this.dissolving != null) {
            this.shadowStrength = (float) Math.max(0.0D, 1.0D - this.dissolved(boss) / this.dissolving.shadowEnd);
        }
        super.render(boss, yaw, partialTick, poseStack, buffers, packedLight);
        // After the boss itself, because all of its kind share the bones: they are in the pose of the one drawn last.
        BossShow<?> show = BossViews.of(boss);
        if (show != null) {
            show.drawn(this.modelProvider.getModel(this.modelProvider.getModelResource(boss)), this.scale, partialTick);
        }
    }

    @Override
    protected void renderLayer(PoseStack poseStack, MultiBufferSource buffers, int packedLight, T boss, float limbSwing, float limbSwingAmount, float partialTick,
                               float rotation, float headYaw, float headPitch, MultiBufferSource source, GeoLayerRenderer<T> layer) {
        if (!(layer instanceof StuckSpearLayer) || this.dissolving == null || this.dissolved(boss) < this.dissolving.holds) {
            super.renderLayer(poseStack, buffers, packedLight, boss, limbSwing, limbSwingAmount, partialTick, rotation, headYaw, headPitch, source, layer);
        }
    }

    @Override
    public void render(GeoModel model, T boss, float partialTick, RenderType type, PoseStack poseStack, @Nullable MultiBufferSource buffers,
                       @Nullable VertexConsumer buffer, int light, int overlay, float red, float green, float blue, float alpha) {
        float gone = this.dissolved(boss);
        if (gone <= 0.0F || buffers == null) {
            super.render(model, boss, partialTick, type, poseStack, buffers, buffer, light, overlay, red, green, blue, alpha);
            return;
        }
        // One after the other, each is drawn as soon as the next one asks for its buffer.
        super.render(model, boss, partialTick, this.dissolving.whole, poseStack, buffers, null, light, overlay, 1.0F, 1.0F, 1.0F, Math.min(1.0F, gone + Dissolve.EDGE));
        super.render(model, boss, partialTick, RenderType.entityDecal(this.getTextureLocation(boss)), poseStack, buffers, null, light, overlay, red, green, blue, 1.0F);
        for (Glow<T> glow : this.glows) {
            float strength = (float) glow.strength.applyAsDouble(boss);
            if (strength > 0.0F) {
                super.render(model, boss, partialTick, glow.type, poseStack, buffers, null, light, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, Math.min(1.0F, strength));
            }
        }
        super.render(model, boss, partialTick, this.dissolving.going, poseStack, buffers, null, light, overlay, 1.0F, 1.0F, 1.0F, gone);
    }
}
