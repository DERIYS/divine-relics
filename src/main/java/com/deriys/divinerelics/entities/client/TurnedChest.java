package com.deriys.divinerelics.entities.client;

import com.deriys.divinerelics.blades.Motion;
import com.deriys.divinerelics.blades.Turn;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.function.UnaryOperator;

/**
 * The chest of a posed player that turns around the hips and takes with it what hangs on it.
 *
 * @param hips  they stay where they are
 * @param moved how the chest is turned now, compared with before
 */
@OnlyIn(Dist.CLIENT)
public record TurnedChest(Vec3 hips, Turn moved) {
    private static final double HIPS = 12.0D * Motion.PIXEL;

    /** Turns the chest of a model. The head goes along, but the eyes stay where they look. The arms are still to come, see {@link #hang}. */
    public static TurnedChest of(PlayerModel<?> model, UnaryOperator<Turn> how) {
        Turn before = PlayerPose.turn(model.body);
        Vec3 hips = PlayerPose.place(model.body).subtract(before.apply(0.0D, HIPS, 0.0D));
        Turn turned = how.apply(before);
        TurnedChest chest = new TurnedChest(hips, turned.times(before.reversed()));
        PlayerPose.set(model.body, chest.place(model.body), turned);
        PlayerPose.set(model.head, chest.place(model.head), PlayerPose.turn(model.head));
        return chest;
    }

    /** Where something that hangs on it is now. */
    private Vec3 place(ModelPart part) {
        return this.hips.add(this.moved.apply(PlayerPose.place(part).subtract(this.hips)));
    }

    /** How something that hangs on it is turned now, if it does nothing by itself. */
    public Turn carried(ModelPart part) {
        return this.moved.times(PlayerPose.turn(part));
    }

    /** Hangs an arm on it that is turned like this. It turns around the middle of its shoulder. */
    public void hang(ModelPart arm, boolean leftArm, boolean slim, Turn turn) {
        Vec3 middle = PlayerPose.shoulder(leftArm, slim);
        PlayerPose.set(arm, this.place(arm).add(this.carried(arm).apply(middle)).subtract(turn.apply(middle)), turn);
    }
}
