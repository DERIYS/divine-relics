package com.deriys.divinerelics.runic;

import com.deriys.divinerelics.blades.BladesFlight;
import com.deriys.divinerelics.blades.BladesTargets;
import com.deriys.divinerelics.runic.strikes.HuldraCharge;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** How the runic attacks move the player who uses them. As always in Minecraft, only the player's own client does that. */
public final class RunicMovement {
    private RunicMovement() {
    }

    /** Before the player moves in this tick. */
    public static void moveOwn(Player player, RunicAct act) {
        if (act == null || act.isFree() || player.isPassenger()) {
            return;
        }
        if (act.attack() == RunicAttack.HULDRA_CHARGE && act.time() >= HuldraCharge.LEAVES) {
            charge(player, act);
        } else {
            BladesFlight.step(player, act.yaw(), act.attack().ahead(act.before(), act.time()));
        }
    }

    /** Until somebody is right in front, or a wall. */
    private static void charge(Player player, RunicAct act) {
        Vec3 ahead = Wielder.ahead(act.yaw());
        double way = HuldraCharge.speed((int) act.time());
        LivingEntity target = HuldraCharge.inTheWay(player, ahead, HuldraCharge.reach((int) act.time()), entity -> BladesTargets.canHit(player, entity));
        if (target != null) {
            way = Math.min(way, HuldraCharge.untilInFront(player, ahead, target));
            act.lands();
        }
        double before = player.getY();
        player.move(MoverType.SELF, ahead.scale(way));
        if (player.horizontalCollision && player.getY() <= before) {
            act.lands();
        }
        player.resetFallDistance();
    }
}
