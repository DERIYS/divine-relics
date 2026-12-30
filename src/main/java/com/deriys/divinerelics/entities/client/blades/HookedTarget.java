package com.deriys.divinerelics.entities.client.blades;

import com.deriys.divinerelics.blades.BladesFight;
import com.deriys.divinerelics.blades.BladesTargets;
import com.deriys.divinerelics.blades.Motions;
import com.deriys.divinerelics.blades.Timing;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;

/** Whoever hangs on the chain of the Blades of Chaos is pulled and kicked away on this client as well, without waiting for the server. */
@OnlyIn(Dist.CLIENT)
final class HookedTarget {
    private static final int SERVER_IS_BEHIND = 4;
    /** For so many ticks after the second cut the target is moved here. By then it has landed on the server as well. */
    private static final int KICK_LASTS = 10;

    private final BladesFight fight;
    /** Where the target was when the chain began to pull it. */
    @Nullable
    private Vec3 pulledFrom;
    /** Whom the second cut has kicked away, and with what push. They fly on, whatever the player does next. */
    @Nullable
    private LivingEntity kicked;
    private Vec3 kick = Vec3.ZERO;
    private int kickedFor;

    HookedTarget(BladesFight fight) {
        this.fight = fight;
    }

    /**
     * Before the target of a hook moves in this tick. The game shows others a few ticks late, so the second blade would cut while the target is still on its way.
     * Instead it is pulled and kicked away right here, in the same way as on the server, and goes back to what the server says a moment later.
     */
    void drag(Player player) {
        if (this.kicked != null) {
            this.flyAway();
            return;
        }
        BladesFight.Act act = this.fight.act();
        LivingEntity target = act != null && act.kind == BladesFight.Kind.PULL && player.level.getEntity(act.target()) instanceof LivingEntity living ? living : null;
        if (target == null || act.letGo() > 0 || !target.isAlive() || target instanceof LocalPlayer) {
            this.pulledFrom = null;
            return;
        }
        int from = Timing.dragFrom(act.far());
        int until = Timing.dragUntil(act.far());
        double next = act.time() + 1.0D;
        if (this.pulledFrom != null && act.time() >= Timing.secondCuts(false, act.far()) && BladesTargets.hasArrived(player, target)) {
            this.kick = BladesTargets.kick(player, target).scale(BladesTargets.gives(target));
            this.pulledFrom = target.position();
            this.kicked = target;
            this.kickedFor = 0;
            this.flyAway();
            return;
        }
        if (next < from || next > until + SERVER_IS_BEHIND) {
            return;
        }
        if (this.pulledFrom == null) {
            if (next > from + 2.0D) {
                return; // it did not hold on, or a wall is in the way
            }
            this.pulledFrom = target.position();
        }
        this.move(target, this.pulledFrom.lerp(BladesTargets.pulledTo(player.position(), target.position(), target), Motions.dragged(next, from, until)).add(0.0D, Motions.hop(next, from, until), 0.0D));
    }

    private void flyAway() {
        if (this.pulledFrom != null && this.kickedFor < KICK_LASTS) {
            this.kickedFor++;
            this.move(this.kicked, this.pulledFrom.add(BladesTargets.flown(this.kick, this.kickedFor)));
        } else {
            this.pulledFrom = null;
            this.kicked = null;
        }
    }

    /** From here on only the server knows where the target is, if something is in its way. */
    private void move(LivingEntity target, Vec3 there) {
        if (target.level.noCollision(target, target.getBoundingBox().move(there.subtract(target.position())).deflate(0.05D))) {
            target.lerpTo(there.x, there.y, there.z, target.getYRot(), target.getXRot(), 1, false);
        } else {
            this.pulledFrom = null;
        }
    }

    /** Where the hook sticks in somebody: in the upper half of the body, on the side of the player. */
    static Vec3 stuckAt(Vec3 player, LivingEntity target, float partialTick) {
        Vec3 place = target.getPosition(partialTick);
        Vec3 back = player.subtract(place).multiply(1.0D, 0.0D, 1.0D);
        return place.add(0.0D, target.getBbHeight() * 0.6D, 0.0D).add(back.lengthSqr() < 0.01D ? Vec3.ZERO : back.normalize().scale(target.getBbWidth() * 0.35D));
    }
}
