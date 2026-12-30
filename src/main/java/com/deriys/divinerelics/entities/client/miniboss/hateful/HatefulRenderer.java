package com.deriys.divinerelics.entities.client.miniboss.hateful;

import com.deriys.divinerelics.entities.client.miniboss.MiniBossRenderer;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.hateful.Hateful;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;

public class HatefulRenderer extends MiniBossRenderer<Hateful> {
    private static final float SHADOW = 0.6F;
    /** Of the frame that is being drawn. The game's own goes on while it is paused. */
    private float partialTick;

    public HatefulRenderer(EntityRendererProvider.Context context) {
        super(context, DREntityTypes.HATEFUL.get(), "hateful", 0.9F, SHADOW, HatefulShow::new);
        this.glows("hateful_glow", hateful -> HatefulGlow.calm(hateful.getMove(), this.seconds(hateful)));
        this.glows("hateful_glow_rage", hateful -> HatefulGlow.rage(hateful.getMove(), this.seconds(hateful), hateful.getRoars()));
        this.addLayer(new HuskLayer(this, picture("hateful_husk_arms"), hateful -> HatefulGlow.husk(hateful.getMove(), this.seconds(hateful), HatefulGlow.Husk.ARMS)));
        this.addLayer(new HuskLayer(this, picture("hateful_husk_body"), hateful -> HatefulGlow.husk(hateful.getMove(), this.seconds(hateful), HatefulGlow.Husk.BODY)));
        for (int i = 0; i < HatefulGlow.EMBERS; i++) {
            int number = i;
            this.glows("hateful_embers_" + (i + 1), hateful -> HatefulGlow.embers(hateful.getMove(), this.seconds(hateful), number));
        }
    }

    private double seconds(Hateful hateful) {
        return hateful.getMoveTick(this.partialTick) / 20.0D;
    }

    /** How much of her throws a shadow: from half a second on she rises out of the ground, and after her death nothing of her is left at 1.8 seconds. */
    private double isThere(Hateful hateful) {
        if (hateful.isDoing(BossMove.INTRO)) {
            return (this.seconds(hateful) - 0.5D) / 0.6D;
        }
        return hateful.isDoing(BossMove.DEATH) ? (1.8D - this.seconds(hateful)) / 0.45D : 1.0D;
    }

    @Override
    public void render(Hateful hateful, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        this.partialTick = partialTick;
        BossMove move = hateful.getMove();
        boolean hidden = move == null && !hateful.isIntroduced(); // in her very first tick she would stand there before she comes out of the ground
        this.shadowRadius = hidden ? 0.0F : SHADOW * (float) Mth.clamp(this.isThere(hateful), 0.0D, 1.0D);
        if (!hidden) {
            super.render(hateful, yaw, partialTick, poseStack, buffers, packedLight);
        }
    }
}
