package com.deriys.divinerelics.entities.client.gauntlet;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.entities.client.blades.BladesFire;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.opengl.GL11;

import java.util.List;

/** Draws {@link Figure}s out of light. One can look through them, but they do not shine through themselves: of every figure only what is in front can be seen. */
@OnlyIn(Dist.CLIENT)
final class LightFigures {
    /** From the feet: below that nothing moves along with the upper part of the body, and above the other height all of it does. */
    private static final double HIPS = 0.6D;
    private static final double CHEST = 1.1D;
    private static final double FAINTEST = 0.12D;

    private LightFigures() {
    }

    /**
     * @param feet   where they stand
     * @param aside  moved by that
     * @param upper  what is above the hips is moved by that as well
     * @param gone   how much of it has crumbled away, from 0 to 1
     * @param behind so much farther away than it really is, without looking smaller: only what sticks out behind the player is to be seen
     */
    record Ghost(Figure figure, Vec3 feet, Vec3 aside, Vec3 upper, int color, double strong, double gone, double behind) {
        /** An edge of light around somebody. */
        static Ghost edge(Figure figure, Vec3 feet, Vec3 aside, int color, double strong, double behind) {
            return new Ghost(figure, feet, aside, Vec3.ZERO, color, strong, 0.0D, behind);
        }
    }

    static void draw(BladesFire.View view, List<Ghost> ghosts) {
        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        for (Ghost ghost : ghosts) {
            if (ghost.strong < FAINTEST || ghost.gone >= 0.9D) {
                continue;
            }
            RenderSystem.colorMask(false, false, false, false); // first only how far away everything is
            RenderSystem.depthMask(true);
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            for (Figure.Part part : ghost.figure.parts()) {
                draw(view, ghost, part, LightPictures.of(part.picture()).crumbles(), (float) (1.0D - ghost.gone));
            }
            RenderSystem.colorMask(true, true, true, true); // then what is in front
            RenderSystem.depthMask(false);
            RenderSystem.depthFunc(GL11.GL_EQUAL);
            for (Figure.Part part : ghost.figure.parts()) {
                draw(view, ghost, part, LightPictures.of(part.picture()).shines(), (float) Math.min(1.0D, ghost.strong));
            }
        }
        RenderSystem.depthMask(true);
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static void draw(BladesFire.View view, Ghost ghost, Figure.Part part, DynamicTexture picture, float alpha) {
        RenderSystem.setShaderTexture(0, picture.getId());
        Vec3 from = ghost.figure.origin().subtract(view.eye).add(ghost.aside);
        double feet = ghost.feet.y - ghost.figure.origin().y;
        double farther = 1.0D + ghost.behind / Math.max(0.5D, ghost.feet.distanceTo(view.eye));
        boolean bends = ghost.upper != Vec3.ZERO;
        int red = ghost.color >> 16 & 255;
        int green = ghost.color >> 8 & 255;
        int blue = ghost.color & 255;
        int strong = Math.round(alpha * 255.0F);
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        float[] corners = part.corners();
        for (int i = 0; i < corners.length; i += Figure.NUMBERS) {
            double up = bends ? Curves.smooth((corners[i + 1] - feet - HIPS) / (CHEST - HIPS)) : 0.0D;
            buffer.vertex(view.pose, (float) ((from.x + corners[i] + ghost.upper.x * up) * farther), (float) ((from.y + corners[i + 1] + ghost.upper.y * up) * farther),
                    (float) ((from.z + corners[i + 2] + ghost.upper.z * up) * farther)).uv(corners[i + 3], corners[i + 4]).color(red, green, blue, strong).endVertex();
        }
        BufferUploader.drawWithShader(buffer.end());
    }
}
