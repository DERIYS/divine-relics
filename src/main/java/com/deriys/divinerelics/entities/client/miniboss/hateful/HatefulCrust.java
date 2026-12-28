package com.deriys.divinerelics.entities.client.miniboss.hateful;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.entities.client.blades.FireRenderType;
import com.deriys.divinerelics.entities.client.blades.GroundPatches;
import com.deriys.divinerelics.entities.client.runic.Canvas;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.List;

/**
 * The ground that breaks open where the Hateful comes out: a dark crust in plates that glows in the cracks and cools down. It lies on the pixels of the blocks and follows them over
 * steps. The alpha of a pixel in its picture says from which number on it is there, as with frozen ground.
 */
@OnlyIn(Dist.CLIENT)
final class HatefulCrust {
    private static final RenderType PICTURE = FireRenderType.ground(new ResourceLocation(DivineRelics.MODID, "textures/entity/hateful_crust.png"));
    /** Its pictures are so many pixels wide, side by side in so many columns and rows. */
    private static final int SIZE = 112;
    private static final int COLUMNS = 4;
    private static final int ROWS = 3;
    /** The dark crust while it spreads, and while it crumbles. Then come the glowing cracks, each for how old it is, in ticks. */
    private static final int SPREADS = 0;
    private static final int CRUMBLES = 1;
    private static final double[] COOLS = {0.5D, 1.2D, 2.5D, 5.0D, 9.0D, 14.0D, 21.0D, 30.0D, 42.0D, 58.0D};
    private static final double SPREADING = 2.2D;
    private static final double CRUMBLING = 16.0D;
    private static final double LIFE = 86.0D;
    /** Pixels with less alpha are not drawn. */
    private static final double LEAST = 0.1D;

    private HatefulCrust() {
    }

    static void open(ClientLevel level, Vec3 place) {
        Vec3 middle = new Vec3(Math.round(place.x * 16.0D) / 16.0D, place.y, Math.round(place.z * 16.0D) / 16.0D);
        double half = SIZE / 32.0D;
        List<GroundPatches.Patch> patches = GroundPatches.around(level, middle, half, half);
        RunicEffects.solid(LIFE, 0.0D, (canvas, age, part) -> {
            double left = (LIFE - age) / CRUMBLING;
            boolean spreads = age < SPREADING;
            draw(canvas, patches, middle, spreads ? SPREADS : CRUMBLES, spreads ? 0.42D + 0.58D * Curves.smooth(age / SPREADING) : left, false);
            draw(canvas, patches, middle, CRUMBLES + 1 + picture(age), left, true);
        });
    }

    /** The picture of the glow that is nearest to this age. */
    static int picture(double age) {
        int i = 0;
        while (i < COOLS.length - 1 && age > (COOLS[i] + COOLS[i + 1]) / 2.0D) {
            i++;
        }
        return i;
    }

    private static void draw(Canvas canvas, List<GroundPatches.Patch> patches, Vec3 middle, int tile, double there, boolean glows) {
        VertexConsumer buffer = canvas.buffers().getBuffer(PICTURE);
        int alpha = (int) Math.ceil(255.0D * (LEAST + (1.0D - LEAST) * Mth.clamp(there, 0.0D, 1.0D)));
        for (GroundPatches.Patch patch : patches) {
            for (int corner = 0; corner < 4; corner++) {
                double x = corner < 2 ? patch.fromX() : patch.toX();
                double z = corner == 0 || corner == 3 ? patch.fromZ() : patch.toZ();
                Vec3 place = new Vec3(x, patch.height() + (glows ? 0.017D : 0.014D), z).subtract(canvas.view.eye);
                buffer.vertex(canvas.view.pose, (float) place.x, (float) place.y, (float) place.z)
                        .uv((float) (((x - middle.x) * 16.0D + SIZE / 2.0D) / SIZE + tile % COLUMNS) / COLUMNS, (float) (((z - middle.z) * 16.0D + SIZE / 2.0D) / SIZE + tile / COLUMNS) / ROWS)
                        .color(255, 255, 255, alpha).uv2(glows ? LightTexture.FULL_BRIGHT : patch.light()).endVertex();
            }
        }
    }
}
