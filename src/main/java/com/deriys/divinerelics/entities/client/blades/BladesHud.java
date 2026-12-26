package com.deriys.divinerelics.entities.client.blades;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.blades.BladesControl;
import com.deriys.divinerelics.blades.BladesFight;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.gui.overlay.ForgeGui;

/** Two small signs next to the hotbar, because one item has two waiting times: hook and fire wheel. Below them, how far the blades are charged. */
@OnlyIn(Dist.CLIENT)
public final class BladesHud {
    private static final ResourceLocation PICTURE = new ResourceLocation(DivineRelics.MODID, "textures/gui/blades_of_chaos.png");
    private static final int SIGN = 16;
    public static final int BESIDE_THE_HOTBAR = 91 + 7;
    /** What Minecraft puts beside the hotbar as well: the sword that fills up, or the item in the other hand. */
    private static final int INDICATOR = 22;
    private static final int OFFHAND = 29;
    private static final int STEPS = 10;
    private static final int[] CHARGE = {0xFF8C2408, 0xFFA8300A, 0xFFC43F0C, 0xFFD9500F, 0xFFE86412, 0xFFF27816, 0xFFFA8B1C, 0xFFFF9D28, 0xFFFFAE3C, 0xFFFFC65A};

    private BladesHud() {
    }

    public static void render(ForgeGui gui, PoseStack poseStack, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        BladesControl control = BladesClient.control();
        if (control == null || mc.player == null || mc.options.hideGui || mc.player.isSpectator()) {
            return;
        }
        BladesFight fight = control.fight();
        int x = width / 2 + BESIDE_THE_HOTBAR + beside(mc, mc.player);
        int y = height - 21;
        boolean refused = control.wasJustRefused();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        sign(poseStack, x, y, 0, fight.hookWait(), BladesFight.hookCooldown(), partialTick, refused);
        sign(poseStack, x + SIGN + 3, y, 1, fight.wheelWait(), BladesFight.wheelCooldown(), partialTick, refused);
        float charge = fight.charge() * STEPS;
        boolean full = fight.isCharged();
        for (int i = 0; i < STEPS; i++) {
            int left = x + (i * 7 + 1) / 2;
            boolean on = full || charge > i + 0.05F;
            GuiComponent.fill(poseStack, left, y + SIGN + 1, left + 3, y + SIGN + 3, on ? full && (mc.player.tickCount / 3 + i) % 4 == 0 ? 0xFFFFF2A8 : CHARGE[full ? 9 : i] : 0x90000000);
        }
        RenderSystem.disableBlend();
    }

    /** How much farther to the right there is room, because of what the game itself shows there. */
    public static int beside(Minecraft mc, Player player) {
        int more = mc.options.attackIndicator().get() == AttackIndicatorStatus.HOTBAR && player.getMainArm() == HumanoidArm.RIGHT ? INDICATOR : 0;
        return player.getMainArm() == HumanoidArm.LEFT && !player.getOffhandItem().isEmpty() ? OFFHAND : more;
    }

    /** Dark while the attack still has to wait; it fills up from below. */
    private static void sign(PoseStack poseStack, int x, int y, int number, int wait, int whole, float partialTick, boolean refused) {
        float left = wait <= 0 ? 0.0F : Mth.clamp((wait - partialTick) / Math.max(1, whole), 0.0F, 1.0F);
        int dark = Mth.ceil(left * SIGN);
        RenderSystem.setShaderTexture(0, PICTURE);
        if (dark > 0) {
            float red = refused ? 0.75F : 0.32F;
            RenderSystem.setShaderColor(red, refused ? 0.25F : 0.32F, refused ? 0.2F : 0.34F, 0.85F);
            GuiComponent.blit(poseStack, x, y, number * SIGN, 0.0F, SIGN, dark, 64, 32);
        }
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        if (dark < SIGN) {
            GuiComponent.blit(poseStack, x, y + dark, number * SIGN, dark, SIGN, SIGN - dark, 64, 32);
        }
    }
}
