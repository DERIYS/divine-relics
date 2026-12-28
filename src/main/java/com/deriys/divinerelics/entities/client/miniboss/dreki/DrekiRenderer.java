package com.deriys.divinerelics.entities.client.miniboss.dreki;

import com.deriys.divinerelics.entities.client.miniboss.MiniBossRenderer;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.dreki.Dreki;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import software.bernie.geckolib3.geo.render.built.GeoModel;

import java.util.Map;

/** Draws the Dreki. On top of its animations its neck looks at its enemy, and its body leans on uneven ground. */
public class DrekiRenderer extends MiniBossRenderer<Dreki> {
    private static final float SHADOW = 1.5F;
    private static final float PIXELS = 16.0F;
    private static final String ROOT = "dreki";
    private static final String[] NECK = {"neck", "neck_front", "head"};

    /** Pairs of seconds and strength. Its eyes go out when it dies and are dull while it lies staggered. */
    private static final Map<String, double[][]> EYES = Map.of(
            BossMove.STAGGER, new double[][]{{0.0D, 1.0D}, {0.6D, 0.35D}, {2.3D, 0.35D}, {2.7D, 1.0D}},
            BossMove.DEATH, new double[][]{{1.9D, 1.0D}, {3.0D, 0.0D}});
    /** The lightning under its skin swells in these movements, also before it is charged. */
    private static final Map<String, double[][]> STORM = Map.of(
            "discharge", new double[][]{{0.0D, 0.1D}, {0.17D, 0.4D}, {0.40D, 1.0D}, {0.60D, 1.0D}, {0.95D, 0.9D}, {1.4D, 0.1D}},
            "spit", new double[][]{{0.0D, 0.2D}, {0.18D, 0.5D}, {0.42D, 1.0D}, {0.52D, 0.9D}, {0.75D, 0.3D}, {1.3D, 0.2D}},
            BossMove.DEATH, new double[][]{{0.0D, 0.4D}, {0.25D, 1.0D}, {0.6D, 0.35D}, {0.85D, 0.9D}, {1.05D, 0.2D}, {1.5D, 0.35D}, {2.2D, 0.05D}, {2.8D, 0.0D}},
            BossMove.STAGGER, new double[][]{{0.0D, 0.0D}},
            BossMove.INTRO, new double[][]{{0.0D, 0.0D}});
    /** From half of its health on it breathes in its skin all the time. */
    private static final double[][] BREATHES = {{0.0D, 0.75D}, {1.4D, 1.0D}, {2.6D, 0.7D}, {3.9D, 1.0D}, {6.0D, 0.75D}};
    private static final double BREATH = 6.0D;

    private boolean bent;

    public DrekiRenderer(EntityRendererProvider.Context context) {
        super(context, DREntityTypes.DREKI.get(), "dreki", 1.0F, SHADOW, DrekiShow::new);
        this.dissolves("dreki_dissolve", Dreki.DISSOLVES, Dreki.DISSOLVED, 0.5D, 0.85D);
        this.glows("dreki_glow", dreki -> EYES.containsKey(name(dreki)) ? strength(EYES.get(name(dreki)), seconds(dreki)) : 1.0D);
        this.glows("dreki_charge_glow", 6, 4, 2, DrekiRenderer::storm);
    }

    private static String name(Dreki dreki) {
        BossMove move = dreki.getMove();
        return move == null ? "" : move.getName();
    }

    private static double seconds(Dreki dreki) {
        return dreki.getMoveTick(Minecraft.getInstance().getFrameTime()) / 20.0D;
    }

    private static double storm(Dreki dreki) {
        double[][] keys = STORM.get(name(dreki));
        double swells = keys == null ? 0.0D : strength(keys, seconds(dreki));
        if (!dreki.isCharged() || dreki.isDoing(BossMove.STAGGER) || dreki.isDoing(BossMove.DEATH)) {
            return swells;
        }
        return Math.max(swells, strength(BREATHES, (dreki.tickCount + Minecraft.getInstance().getFrameTime()) / 20.0D % BREATH));
    }

    /** Evenly between the keys, as in the pictures the user has approved. */
    private static double strength(double[][] keys, double seconds) {
        int next = 0;
        while (next < keys.length && keys[next][0] <= seconds) {
            next++;
        }
        if (next == 0 || next == keys.length) {
            return keys[Math.min(next, keys.length - 1)][1];
        }
        double[] before = keys[next - 1];
        return Mth.lerp((seconds - before[0]) / (keys[next][0] - before[0]), before[1], keys[next][1]);
    }

    @Override
    public void render(Dreki dreki, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        this.shadowRadius = dreki.isHidden() ? 0.0F : SHADOW; // a shadow would give away where it breaks out
        super.render(dreki, yaw, partialTick, poseStack, buffers, packedLight);
        if (dreki.getShow() instanceof DrekiShow show) {
            DrekiVictimView.draw(dreki, show.mouth(), show.leftOfMouth(), partialTick, poseStack, buffers, packedLight);
        }
        if (this.bent) { // not when it is invisible
            this.bent = false;
            this.bend(dreki, partialTick, -1.0F);
        }
    }

    /** The bones are in the pose of the animation now. All of its kind share them, so {@link #render} puts them back. */
    @Override
    public void renderEarly(Dreki dreki, PoseStack poseStack, float partialTick, MultiBufferSource buffers, @Nullable VertexConsumer buffer, int packedLight, int packedOverlay,
                            float red, float green, float blue, float alpha) {
        if (!this.bent) {
            this.bent = true;
            this.bend(dreki, partialTick, 1.0F);
        }
        super.renderEarly(dreki, poseStack, partialTick, buffers, buffer, packedLight, packedOverlay, red, green, blue, alpha);
    }

    private void bend(Dreki dreki, float partialTick, float share) {
        GeoModel model = this.modelProvider.getModel(this.modelProvider.getModelResource(dreki));
        GeoBone root = model.getBone(ROOT).orElseThrow();
        root.setRotationX(root.getRotationX() + share * dreki.getFooting().pitch(partialTick) * Mth.DEG_TO_RAD);
        root.setPositionY(root.getPositionY() + share * (float) dreki.getFooting().height(partialTick) * PIXELS);
        float look = share * dreki.getNeck(partialTick) * Mth.DEG_TO_RAD / NECK.length;
        for (String name : NECK) {
            GeoBone bone = model.getBone(name).orElseThrow();
            bone.setRotationY(bone.getRotationY() - look);
        }
    }
}
