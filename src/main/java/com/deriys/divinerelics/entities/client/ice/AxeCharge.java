package com.deriys.divinerelics.entities.client.ice;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.items.LeviathanAxe;
import com.deriys.divinerelics.leviathan.ThrownLeviathanAxe;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;

/**
 * How far one axe is charged in this picture.
 *
 * @param glow  how brightly the two circles burn: 0 as always in the hand, 1 charged, and more while they flare up
 * @param frost how much of its head is white, from 0 to 1
 * @param held  for how many ticks it has been held ready, or -1 if it is not
 * @param whose whose axe it is, or the axe in the air: always the same number for the same one
 */
@OnlyIn(Dist.CLIENT)
record AxeCharge(double glow, double frost, double held, int whose) {
    static final AxeCharge NONE = new AxeCharge(0.0D, 0.0D, -1.0D, 0);
    /** In the beginning nothing is seen: whoever only throws it quickly does not see it charge. */
    private static final double STARTS = 12.0D;
    private static final double BEFORE = 0.30D;
    private static final double FROST_GROWS = 9.0D;

    /** @param seed the number of the entity, if nobody holds the axe */
    static AxeCharge of(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity holder, int seed) {
        if (holder != null) {
            return holder.isUsingItem() && holder.getUseItem() == stack ? held(holder.getTicksUsingItem() + Minecraft.getInstance().getPartialTick(), LeviathanAxe.CHARGED_AFTER, holder.getId()) : NONE;
        }
        return level != null && level.getEntity(seed) instanceof ThrownLeviathanAxe axe && axe.isCharged() ? new AxeCharge(AxeFrost.glow(axe), 1.0D, -1.0D, seed) : NONE;
    }

    /** @param ticks for how long it has been held ready @param charged how long it takes */
    static AxeCharge held(double ticks, double charged, int whose) {
        double since = ticks - charged;
        double glow = since < 0.0D ? BEFORE * Math.pow(Curves.smooth((ticks - STARTS) / Math.max(1.0D, charged - STARTS)), 1.5D) : 1.0D + 1.5D * Math.exp(-since / 3.2D) * Curves.smooth(since / 1.2D);
        return new AxeCharge(glow, Curves.smooth(since / FROST_GROWS), ticks, whose);
    }

    boolean isSeen() {
        return this.glow > 0.0D || this.frost > 0.0D || this.held > STARTS;
    }
}
