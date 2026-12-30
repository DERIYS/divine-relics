package com.deriys.divinerelics.entities.client.ice;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.entities.client.blades.FireRenderType;
import com.deriys.divinerelics.items.LeviathanAxe;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.math.Matrix4f;
import com.mojang.math.Vector4f;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.ItemTransforms.TransformType;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/**
 * The light around the two circles of a charged axe, and the cold that gathers in them. It has to be drawn after the axe. So every axe that is drawn leaves behind where it is, and
 * the light follows when everything else is there: for the one in front of the own eyes at the end of the hands, for all others at the end of the world.
 */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, value = Dist.CLIENT)
final class CircleLight {
    private static final int COLD = 0x8CD9FF;
    private static final int[] SPARKS = {0xFFFFFF, 0xBFEFFF, 0x74E8F0, COLD};
    /** So long a spark flies until it is in the circles. */
    private static final int GATHERS = 9;
    private static final double GATHERS_FROM = 12.0D;
    private static final int RAYS = 11;
    /** Close to the own eyes the sparks fly less far. */
    private static final double OWN = 0.55D;

    /** Nothing has to be turned any more. */
    private static final Matrix4f AS_IT_IS = Matrix4f.createScaleMatrix(1.0F, 1.0F, 1.0F);

    /** An axe in this picture. Its places are already seen from the eye: to the right, up and behind. */
    private record Lit(Vec3[] circles, Vec3 across, double size, AxeCharge charge) {
    }

    private static final List<Lit> IN_THE_WORLD = new ArrayList<>();
    private static final List<Lit> IN_FRONT = new ArrayList<>();
    private static final MultiBufferSource.BufferSource BUFFERS = MultiBufferSource.immediate(new BufferBuilder(4096));
    /** Axes in inventories shine without light. */
    private static boolean drawsWorld;

    private CircleLight() {
    }

    /** @param pose where the middle of the item is right now */
    static void remember(TransformType type, Matrix4f pose, AxeCharge charge) {
        boolean own = type.firstPerson();
        if (!own && !drawsWorld) {
            return;
        }
        Vec3[] circles = {seen(pose, ChargedAxeModel.CIRCLES[0], 1.0F), seen(pose, ChargedAxeModel.CIRCLES[1], 1.0F)};
        Vec3 across = seen(pose, new Vec3(0.0D, 0.0D, 1.0D), 0.0F);
        (own ? IN_FRONT : IN_THE_WORLD).add(new Lit(circles, across.normalize(), own ? OWN : 1.0D, charge));
    }

    private static Vec3 seen(Matrix4f pose, Vec3 place, float moved) {
        Vector4f v = new Vector4f((float) place.x, (float) place.y, (float) place.z, moved);
        v.transform(pose);
        return new Vec3(v.x(), v.y(), v.z());
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            IN_THE_WORLD.clear();
            IN_FRONT.clear(); // with a crossbow in the left hand nobody asks for that one
            drawsWorld = true;
        } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            drawsWorld = false;
            draw(IN_THE_WORLD);
        }
    }

    /** The game asks for the left hand after it has drawn the right one. */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void onHand(RenderHandEvent event) {
        if (event.getHand() == InteractionHand.OFF_HAND && !IN_FRONT.isEmpty()) {
            if (event.getMultiBufferSource() instanceof MultiBufferSource.BufferSource buffers) {
                buffers.endBatch();
            }
            draw(IN_FRONT);
        }
    }

    private static void draw(List<Lit> all) {
        if (all.isEmpty()) {
            return;
        }
        VertexConsumer out = BUFFERS.getBuffer(FireRenderType.LIGHT);
        for (Lit lit : all) {
            shine(out, lit);
            if (lit.charge.held() >= 0.0D) {
                gather(out, lit);
            }
        }
        BUFFERS.endBatch();
        all.clear();
    }

    /** Small and close, so that the steel keeps its colours. */
    private static void shine(VertexConsumer out, Lit lit) {
        double glow = lit.charge.glow();
        double more = Math.max(0.0D, glow - 1.0D);
        for (Vec3 circle : lit.circles) {
            for (int side = -1; side <= 1; side += 2) {
                Vec3 normal = lit.across.scale(side);
                Vec3 place = circle.add(normal.scale(0.045D));
                double front = Mth.clamp(-3.0D * place.normalize().dot(normal), 0.0D, 1.0D);
                glow(out, place, 0.088D + 0.040D * more, 0.52D * Math.min(1.3D, glow) * front);
                glow(out, place, 0.23D + 0.12D * more, 0.26D * Math.min(1.6D, glow) * front);
            }
        }
    }

    private static void glow(VertexConsumer out, Vec3 place, double half, double strong) {
        if (strong > 0.02D) {
            FireRenderType.picture(out, AS_IT_IS, FireRenderType.GLOW, place.add(-half, half, 0.0D), place.add(-half, -half, 0.0D), place.add(half, -half, 0.0D), place.add(half, half, 0.0D), COLD, (float) Math.min(1.0D, strong), LightTexture.FULL_BRIGHT);
        }
    }

    /** Sparks are drawn into the circles, more and more of them. When the axe is charged, a last burst flies apart. */
    private static void gather(VertexConsumer out, Lit lit) {
        double held = lit.charge.held();
        double charged = LeviathanAxe.CHARGED_AFTER;
        Vec3 middle = lit.circles[0].add(lit.circles[1]).scale(0.5D);
        for (int born = Math.max((int) GATHERS_FROM, Mth.floor(held) - GATHERS); born <= Math.min(held, charged - 1.0D); born++) {
            double part = born / charged;
            int sparks = born == (int) charged - 7 ? 7 : Grain.at(lit.charge.whose(), born, 1) < 0.10D + 0.55D * part * part ? part > 0.75D ? 2 : 1 : 0;
            for (int i = 0; i < sparks; i++) {
                double age = (held - born - Grain.at(born, i, 2)) / GATHERS;
                if (age > 0.0D && age < 1.0D) {
                    Vec3 way = way(lit.charge.whose() + born, i);
                    double from = (0.55D + 0.35D * part) * (0.6D + 0.6D * Grain.at(born, i, 3)) * lit.size;
                    double far = (1.0D - Curves.smooth(age)) * from;
                    dart(out, middle.add(way.scale(far + 0.09D * from + 0.10D * far)), middle.add(way.scale(far)), 0.012D * lit.size, SPARKS[i & 3], 0.9D * Math.sin(Math.PI * Math.min(1.0D, age * 1.15D + 0.08D)));
                }
            }
        }
        double since = held - charged;
        if (since < 0.0D || since > 7.0D) {
            return;
        }
        glow(out, middle, 0.36D * lit.size * (0.55D + 0.6D * (1.0D - (1.0D - since / 7.0D) * (1.0D - since / 7.0D))), 0.4D * Math.pow(1.0D - since / 7.0D, 1.4D));
        for (int i = 0; i < RAYS; i++) {
            double over = since / (6.0D * (0.6D + 0.4D * Grain.at(i, 4, 0)));
            if (over < 1.0D) {
                Vec3 way = way(lit.charge.whose() + 77, i);
                double radius = 0.42D * lit.size;
                double far = 0.16D * radius + radius * (0.55D + 0.6D * Grain.at(i, 5, 0)) * 0.4D * (1.0D - Math.pow(0.6D, since)) / 0.4D;
                double length = radius * (0.22D + 0.4D * Grain.at(i, 6, 0)) * Math.min(1.0D, since * 0.8D) * (1.0D - over * 0.7D);
                dart(out, middle.add(way.scale(far - length)), middle.add(way.scale(far)), 0.018D * lit.size, SPARKS[i & 3], 1.0D - over * over);
            }
        }
    }

    private static Vec3 way(int a, int b) {
        double up = Grain.at(a, b, 8) * 2.0D - 1.0D;
        double angle = Grain.at(a, b, 9) * Mth.TWO_PI;
        double flat = Math.sqrt(1.0D - up * up);
        return new Vec3(Math.cos(angle) * flat, up, Math.sin(angle) * flat);
    }

    /** A pointed line of light from its tail to its head. */
    private static void dart(VertexConsumer out, Vec3 tail, Vec3 head, double width, int color, double strong) {
        Vec3 side = head.subtract(tail).cross(head).normalize().scale(width);
        Vec3 middle = tail.lerp(head, 0.72D);
        Vec3[] corners = {tail, middle.add(side), head, middle.subtract(side)};
        for (int i = 0; i < 4; i++) {
            FireRenderType.vertex(out, AS_IT_IS, corners[i], FireRenderType.WHITE.x() + 2.0F, FireRenderType.WHITE.y() + 2.0F, color, i == 0 ? 0.0F : (float) Mth.clamp(strong, 0.0D, 1.0D), LightTexture.FULL_BRIGHT);
        }
    }
}
