package com.deriys.divinerelics.entities.client.spear;

import com.deriys.divinerelics.blades.Turn;
import com.deriys.divinerelics.entities.client.WeaponGrip;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * How the spear lies in the hand, compared with how the game holds it. It belongs to the hand, so whoever moves the arm afterwards takes the spear along.
 *
 * @param slide how far the shaft has slid through the hand, towards its tip
 */
@OnlyIn(Dist.CLIENT)
public record SpearHold(Turn turn, double slide) {
    /** The hand holds the spear in the middle of its model. */
    public static final Vec3 GRIP = new Vec3(8.0D, 8.0D, 8.0D);
    public static final SpearHold AS_THE_GAME = new SpearHold(Turn.NONE, 0.0D);

    /** @param game where the game would hold the spear in this arm */
    public WeaponGrip of(WeaponGrip game) {
        Turn turn = game.turn().times(this.turn);
        return WeaponGrip.of(game.place().add(turn.apply(0.0D, this.slide, 0.0D)), turn, game.size());
    }
}
