package com.deriys.divinerelics.entities.client.gateway;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.peaks.ValkyriePeaks;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nullable;

/**
 * What one sees between two worlds on the way through a Mystic Gateway: the light of the door, which fades as soon as the other side can be drawn. Minecraft would show a wall of earth.
 */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, value = Dist.CLIENT)
public final class StepThroughLight {
    private static final int LIGHT = 0xF4F9FF;
    private static final double FADES = 14.0D;

    /** The world in which the player was in the last tick. */
    @Nullable
    private static ResourceKey<Level> last;
    /** Ticks since the light began to fade. */
    private static double fading = FADES;

    private StepThroughLight() {
    }

    @SubscribeEvent
    public static void onScreen(ScreenEvent.Opening event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (event.getNewScreen() != null && event.getNewScreen().getClass() == ReceivingLevelScreen.class && minecraft.level != null && last != null && last != minecraft.level.dimension()
                && (last == ValkyriePeaks.WORLD || ValkyriePeaks.isIn(minecraft.level))) {
            event.setNewScreen(new Between());
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            Minecraft minecraft = Minecraft.getInstance();
            last = minecraft.level == null ? null : minecraft.level.dimension();
            fading = minecraft.screen instanceof Between ? 0.0D : Math.min(FADES, fading + 1.0D);
        }
    }

    @SubscribeEvent
    public static void onHud(RenderGuiEvent.Post event) {
        if (fading < FADES) {
            double left = 1.0D - Mth.clamp((fading + event.getPartialTick()) / FADES, 0.0D, 1.0D);
            cover(event.getPoseStack(), event.getWindow(), left * left);
        }
    }

    private static void cover(PoseStack poseStack, Window window, double strong) {
        int alpha = (int) (255.0D * strong);
        if (alpha > 3) {
            GuiComponent.fill(poseStack, 0, 0, window.getGuiScaledWidth(), window.getGuiScaledHeight(), alpha << 24 | LIGHT);
        }
    }

    /** As long as nothing of the other side is there. */
    private static final class Between extends ReceivingLevelScreen {
        /** It waits for everything that can be seen, but not longer than so many ticks. */
        private static final int PATIENCE = 40;
        /** Between two pieces of the land there may be nothing to do for a tick. */
        private static final int SURE = 3;

        private boolean hasReceived;
        private int age;
        private int complete;

        @Override
        public void loadingPacketsReceived() {
            super.loadingPacketsReceived();
            this.hasReceived = true;
        }

        @Override
        public void tick() {
            this.age++;
            boolean isDrawn = this.hasReceived && this.minecraft.player != null && this.minecraft.levelRenderer.isChunkCompiled(this.minecraft.player.blockPosition());
            this.complete = isDrawn && this.minecraft.levelRenderer.hasRenderedAllChunks() ? this.complete + 1 : 0;
            if (this.complete >= SURE || isDrawn && this.age >= PATIENCE) {
                this.onClose();
            }
        }

        @Override
        public void render(@NotNull PoseStack poseStack, int mouseX, int mouseY, float partialTick) {
            cover(poseStack, this.minecraft.getWindow(), 1.0D);
        }
    }
}
