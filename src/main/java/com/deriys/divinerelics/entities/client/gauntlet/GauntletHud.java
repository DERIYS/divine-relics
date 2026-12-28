package com.deriys.divinerelics.entities.client.gauntlet;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.client.blades.BladesFire;
import com.deriys.divinerelics.entities.client.blades.BladesHud;
import com.deriys.divinerelics.runic.RunicAttack;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Matrix4f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** A small bridge beside the hotbar that gets shorter and shorter: how long one is still protected. Only while the hands hold something else, because the gauntlet shows it by itself. */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class GauntletHud {
    static final int WIDTH = 23;
    static final int HEIGHT = 13;
    /** The signs of the runes and of the blades are there first, each of them two stones with a gap. */
    private static final int TWO_SIGNS = 2 * 19 + 4;
    private static final double OUTER = 11.7D;
    private static final double INNER = 4.6D;
    private static final int RIM = 0x120C26;
    private static final int OVER = 0x2A2442;
    /** From here on it is paler, so that one sees that it is about to end. */
    private static final double SOON = 0.2D;

    private GauntletHud() {
    }

    @SubscribeEvent
    public static void onGuiOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "heimdall_gauntlet", GauntletHud::render);
    }

    public static void render(ForgeGui gui, PoseStack poseStack, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        Wearer wearer = GauntletClient.wearerOf(mc.player);
        if (wearer == null || !wearer.isProtected() || Wearer.wornOn(mc.player) != null || mc.options.hideGui || mc.player.isSpectator()) {
            return;
        }
        RunicAttack.Weapon weapon = RunicAttack.Weapon.of(mc.player.getMainHandItem());
        int signs = weapon == null ? 0 : weapon == RunicAttack.Weapon.BLADES_OF_CHAOS ? 2 : 1;
        draw(poseStack.last().pose(), width / 2 + BladesHud.BESIDE_THE_HOTBAR + BladesHud.beside(mc, mc.player) + signs * TWO_SIGNS, height - 19, wearer.left(BladesFire.now(partialTick)));
    }

    private static void draw(Matrix4f pose, int x, int y, double left) {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int row = 0; row < HEIGHT; row++) {
            for (int column = 0; column < WIDTH; column++) {
                int color = pixel(column, row, left);
                if (color >= 0) {
                    corner(buffer, pose, x + column, y + row + 1, color);
                    corner(buffer, pose, x + column + 1, y + row + 1, color);
                    corner(buffer, pose, x + column + 1, y + row, color);
                    corner(buffer, pose, x + column, y + row, color);
                }
            }
        }
        BufferUploader.drawWithShader(buffer.end());
    }

    /** The colour of one pixel, or -1 where there is no bridge. It gets shorter from the right to the left. */
    static int pixel(int column, int row, double left) {
        double aside = column - WIDTH / 2;
        double up = HEIGHT - 0.5D - row;
        double radius = Math.hypot(aside, up * 0.98D);
        if (radius > OUTER || radius < INNER) {
            return -1;
        }
        if (radius > 11.0D || radius < 5.2D) {
            return RIM;
        }
        return 1.0D - Math.atan2(up, aside) / Math.PI < left ? Bifrost.pale(Bifrost.hue(1.0D - (radius - 5.2D) / 5.8D), left < SOON ? 0.35D : 0.05D) : OVER;
    }

    private static void corner(BufferBuilder buffer, Matrix4f pose, int x, int y, int color) {
        buffer.vertex(pose, x, y, 0.0F).color(color >> 16 & 255, color >> 8 & 255, color & 255, 255).endVertex();
    }
}
