package com.deriys.divinerelics.entities.client.miniboss.hateful;

import com.deriys.divinerelics.entities.client.miniboss.MiniBossRenderer;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.hateful.Hateful;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;

public class HatefulRenderer extends MiniBossRenderer<Hateful> {
    private static final float SHADOW = 0.6F;

    public HatefulRenderer(EntityRendererProvider.Context context) {
        super(context, DREntityTypes.HATEFUL.get(), "hateful", 0.9F, SHADOW, HatefulShow::new);
        this.glows("hateful_glow", hateful -> HatefulGlow.calm(hateful.getMove(), seconds(hateful)));
        this.glows("hateful_glow_rage", hateful -> HatefulGlow.rage(hateful.getMove(), seconds(hateful), hateful.getRoars()));
        this.addLayer(new HuskLayer(this, picture("hateful_husk_arms"), hateful -> HatefulGlow.husk(hateful.getMove(), seconds(hateful), HatefulGlow.Husk.ARMS)));
        this.addLayer(new HuskLayer(this, picture("hateful_husk_body"), hateful -> HatefulGlow.husk(hateful.getMove(), seconds(hateful), HatefulGlow.Husk.BODY)));
        for (int i = 0; i < HatefulGlow.EMBERS; i++) {
            int number = i;
            this.glows("hateful_embers_" + (i + 1), hateful -> HatefulGlow.embers(hateful.getMove(), seconds(hateful), number));
        }
    }

    private static double seconds(Hateful hateful) {
        return hateful.getMoveTick(Minecraft.getInstance().getFrameTime()) / 20.0D;
    }

    @Override
    public void render(Hateful hateful, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        BossMove move = hateful.getMove();
        boolean hidden = move == null && !hateful.isIntroduced(); // in her very first tick she would stand there before she comes out of the ground
        double seconds = hateful.getMoveTick(partialTick) / 20.0D;
        double there = hidden ? 0.0D : move == null ? 1.0D : move.getName().equals(BossMove.INTRO) ? (seconds - 0.5D) / 0.6D : move.getName().equals(BossMove.DEATH) ? (1.8D - seconds) / 0.45D : 1.0D;
        this.shadowRadius = SHADOW * (float) Mth.clamp(there, 0.0D, 1.0D);
        if (!hidden) {
            super.render(hateful, yaw, partialTick, poseStack, buffers, packedLight);
        }
    }
}
