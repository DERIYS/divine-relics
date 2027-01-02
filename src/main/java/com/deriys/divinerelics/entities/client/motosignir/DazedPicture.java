package com.deriys.divinerelics.entities.client.motosignir;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import javax.annotation.Nullable;

/** The finished picture of the world, as a staggering player sees it: double and pale, with dull golden rings that pulse in from its edges. It is drawn over the picture, and under what Minecraft writes on it. */
@OnlyIn(Dist.CLIENT)
final class DazedPicture {
    /** How much of the picture each of the two copies makes up, and from which strength on it is so much. */
    private static final double SHARE = 0.30D;
    private static final double DOUBLE_FROM = 0.4D;
    /** The copies are so much larger than the picture, so that less of their edges can be seen. */
    private static final double LARGER = 1.02D;
    private static final int PALE = 0x7C766A;
    private static final double PALENESS = 0.22D;
    private static final int DULL_GOLD = 0xB98A3A;
    private static final double RING = 0.34D;
    /** The edges glow as long as the rings come. */
    private static final double EDGE = 0.26D;
    private static final double EDGE_BEGINS = 0.85D;
    private static final double CORNERS = 1.45D;
    /** Half the width of a ring. */
    private static final double WIDTH = 0.11D;
    private static final int AROUND = 64;
    private static final double[] COS = new double[AROUND + 1];
    private static final double[] SIN = new double[AROUND + 1];

    static {
        for (int i = 0; i <= AROUND; i++) {
            COS[i] = Math.cos(Mth.TWO_PI * i / AROUND);
            SIN[i] = Math.sin(Mth.TWO_PI * i / AROUND);
        }
    }

    /** The picture before anything of this was drawn on it. Only there while somebody staggers. */
    @Nullable
    private RenderTarget copy;

    /**
     * @param strong    how much is left of it
     * @param distorted the same, as far as the player's settings allow distortions
     * @param time      since it began, in ticks
     */
    void draw(double strong, double distorted, double time) {
        Minecraft minecraft = Minecraft.getInstance();
        double width = minecraft.getWindow().getWidth() / minecraft.getWindow().getGuiScale(); // Minecraft's own numbers are rounded
        double height = minecraft.getWindow().getHeight() / minecraft.getWindow().getGuiScale();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        if (distorted > 0.0D) {
            this.twice(minecraft.getMainRenderTarget(), width, height, distorted, time);
        }
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        corner(buffer, 0.0D, height, PALE, PALENESS * strong);
        corner(buffer, width, height, PALE, PALENESS * strong);
        corner(buffer, width, 0.0D, PALE, PALENESS * strong);
        corner(buffer, 0.0D, 0.0D, PALE, PALENESS * strong);
        band(buffer, width, height, EDGE_BEGINS, 0.0D, CORNERS, EDGE * strong);
        for (int i = 0; i < StaggerLook.RINGS; i++) {
            double way = StaggerLook.way(time, i);
            if (way >= 0.0D) {
                double radius = StaggerLook.radius(way);
                double bright = RING * strong * StaggerLook.bright(way);
                band(buffer, width, height, radius - WIDTH, 0.0D, radius, bright);
                band(buffer, width, height, radius, bright, radius + WIDTH, 0.0D);
            }
        }
        Tesselator.getInstance().end();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    }

    /** Lays two copies of the picture over it, one to each side. */
    private void twice(RenderTarget picture, double width, double height, double distorted, double time) {
        int texture = this.copied(picture);
        double aside = StaggerLook.aside(time);
        double apart = StaggerLook.apart(time) * distorted * height;
        double x = Math.cos(aside) * apart;
        double y = Math.sin(aside) * apart;
        double turned = StaggerLook.turned(time) * distorted * Mth.DEG_TO_RAD;
        double share = SHARE * Math.min(1.0D, distorted / DOUBLE_FROM);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, texture);
        layOver(width, height, x, y, turned, share / (1.0D - share)); // the second one covers a part of it again
        layOver(width, height, -x, -y, -turned, share);
    }

    /** @param x how far it lies to the right of its place, in the units of the screen, like {@code y} downwards */
    private static void layOver(double width, double height, double x, double y, double turned, double strong) {
        double cos = Math.cos(turned) / LARGER;
        double sin = Math.sin(turned) / LARGER;
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, (float) strong);
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        for (int i = 0; i < 4; i++) {
            double right = i == 1 || i == 2 ? 0.5D * width : -0.5D * width;
            double down = i < 2 ? 0.5D * height : -0.5D * height;
            double u = (cos * (right - x) + sin * (down - y)) / width;
            double v = (cos * (down - y) - sin * (right - x)) / height;
            buffer.vertex(0.5D * width + right, 0.5D * height + down, 0.0D).uv((float) (0.5D + u), (float) (0.5D - v)).endVertex(); // pictures are stored upside down
        }
        Tesselator.getInstance().end();
    }

    /** @return the texture with a copy of the picture as it is now */
    private int copied(RenderTarget picture) {
        if (this.copy == null) {
            this.copy = new TextureTarget(picture.width, picture.height, false, Minecraft.ON_OSX);
            this.copy.setFilterMode(GL11.GL_LINEAR);
        } else if (this.copy.width != picture.width || this.copy.height != picture.height) {
            this.copy.resize(picture.width, picture.height, Minecraft.ON_OSX);
            this.copy.setFilterMode(GL11.GL_LINEAR);
        }
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, picture.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, this.copy.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, picture.width, picture.height, 0, 0, picture.width, picture.height, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
        // Minecraft leaves parts of its picture see-through, which nobody notices there. The copy has to be solid.
        this.copy.bindWrite(false);
        RenderSystem.colorMask(false, false, false, true);
        RenderSystem.clearColor(0.0F, 0.0F, 0.0F, 1.0F);
        RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
        RenderSystem.clearColor(0.0F, 0.0F, 0.0F, 0.0F);
        RenderSystem.colorMask(true, true, true, true);
        picture.bindWrite(true);
        return this.copy.getColorTextureId();
    }

    /** An oval band around the middle of the picture, as wide and high as that, from one radius and strength to another. */
    private static void band(BufferBuilder buffer, double width, double height, double inner, double innerStrong, double outer, double outerStrong) {
        for (int i = 0; i < AROUND; i++) {
            onOval(buffer, width, height, i, inner, innerStrong);
            onOval(buffer, width, height, i, outer, outerStrong);
            onOval(buffer, width, height, i + 1, outer, outerStrong);
            onOval(buffer, width, height, i + 1, inner, innerStrong);
        }
    }

    private static void onOval(BufferBuilder buffer, double width, double height, int corner, double radius, double strong) {
        corner(buffer, 0.5D * width * (1.0D + COS[corner] * radius), 0.5D * height * (1.0D + SIN[corner] * radius), DULL_GOLD, strong);
    }

    private static void corner(BufferBuilder buffer, double x, double y, int color, double strong) {
        buffer.vertex(x, y, 0.0D).color(color >> 16 & 255, color >> 8 & 255, color & 255, (int) (255.0D * strong)).endVertex();
    }

    /** It is over: the copy would only take up memory. */
    void close() {
        if (this.copy != null) {
            this.copy.destroyBuffers();
            this.copy = null;
        }
    }
}
