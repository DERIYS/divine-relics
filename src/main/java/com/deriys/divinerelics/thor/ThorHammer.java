package com.deriys.divinerelics.thor;

import com.deriys.divinerelics.entities.ai.thor.ThorAttackState;
import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.entities.entity.ThrownMjolnir;
import com.deriys.divinerelics.init.DRItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** Server: where Thor's Mjölnir is. It hangs on his belt, he takes it into his hand for some attacks, and once he has thrown it he waits until it is back. */
public final class ThorHammer {
    /** Thor gives up on a thrown hammer that did not come back in time (removed, stuck in a non-ticking chunk...). */
    private static final int RETURN_TIMEOUT = 400;
    /** How long he still holds Mjölnir after catching it, before it goes back to his belt. */
    private static final int HOLD_AFTER_CATCH_TICKS = 8;
    /** How long after catching Mjölnir he is eager to send a shockwave after it. */
    private static final int FOLLOW_UP_TICKS = 60;

    private final ThorEntity thor;
    /** The hammer he has thrown and not caught yet. */
    @Nullable
    private UUID thrown;
    private int ticksWaiting;
    private boolean wasAway;
    private int holdsCaught;
    private int followUpTicks;

    public ThorHammer(ThorEntity thor) {
        this.thor = thor;
    }

    public boolean isThrown() {
        return this.thrown != null;
    }

    /** Whether this is the hammer he has thrown and not caught yet. */
    public boolean isThrown(ThrownMjolnir hammer) {
        return hammer.getUUID().equals(this.thrown);
    }

    /** The hammer he has thrown, or {@code null} if it is not loaded or not there any more. */
    @Nullable
    public Entity findThrown() {
        return this.thrown != null && this.thor.level instanceof ServerLevel level ? level.getEntity(this.thrown) : null;
    }

    /** Whether he has caught Mjölnir a moment ago and likes to go on with a shockwave. */
    public boolean wantsToFollowUp() {
        return this.followUpTicks > 0;
    }

    /** It is only in his hand when an attack needs it, or for a moment after he caught it. */
    public void tick(boolean attacking, boolean attacksWithIt) {
        boolean isAway = !this.thor.hasMjolnir();
        if (this.wasAway && !isAway) {
            this.holdsCaught = HOLD_AFTER_CATCH_TICKS;
            this.followUpTicks = FOLLOW_UP_TICKS;
        } else {
            this.followUpTicks = Math.max(0, this.followUpTicks - 1);
            this.holdsCaught = Math.max(0, this.holdsCaught - 1);
        }
        this.wasAway = isAway;
        this.thor.setHasMjolnirInHands(!isAway && (attacking ? attacksWithIt : this.holdsCaught > 0));
    }

    /** While it is away he calls it back as soon as it has hit something, and catches it. */
    public void tickWaiting() {
        if (!this.thor.waitsForMjolnir()) {
            this.ticksWaiting = 0;
            return;
        }
        Entity hammer = this.findThrown();
        if (hammer instanceof ThrownMjolnir mjolnir) {
            if (mjolnir.isOnGround() || mjolnir.hasHit()) {
                mjolnir.setReturning(true);
            }
            if (mjolnir.isReturning() && mjolnir.returnFlight().hasArrived()) {
                this.catchIt(mjolnir);
            }
        }
        // Without a timeout a lost hammer left Thor waiting forever: he never threw again (boss soft-lock).
        if (this.thor.waitsForMjolnir() && ++this.ticksWaiting > RETURN_TIMEOUT) {
            this.catchIt(hammer);
        }
    }

    public void throwAt(Vec3 aim) {
        this.thor.setHasMjolnirInHands(false);
        this.thor.setWaitsForMjolnir(true);
        ThrownMjolnir hammer = new ThrownMjolnir(this.thor.level, this.thor, new ItemStack(DRItems.MJOLNIR.get()));
        hammer.shootMjolnirAt(this.thor, aim);
        hammer.pickup = AbstractArrow.Pickup.DISALLOWED;
        hammer.setNoGravity(true);
        this.thor.level.addFreshEntity(hammer);
        this.thrown = hammer.getUUID();
    }

    /** He has it back, wherever it was. */
    public void catchIt(@Nullable Entity hammer) {
        ThorAttackState attack = this.thor.getAttackState();
        if (attack != ThorAttackState.CLAP_ATTACK && attack != ThorAttackState.GROUND_ATTACK) {
            this.thor.setHasMjolnirInHands(true);
        }
        if (hammer instanceof ThrownMjolnir mjolnir && mjolnir.isReturning()) {
            mjolnir.caughtByThor();
        } else if (hammer != null) {
            hammer.discard();
        }
        this.thor.setWaitsForMjolnir(false);
        this.thrown = null;
        this.ticksWaiting = 0;
    }

    public void save(CompoundTag tag) {
        if (this.thrown != null) {
            tag.putUUID("ThrownMjolnirUUID", this.thrown);
        }
    }

    public void load(CompoundTag tag) {
        if (tag.hasUUID("ThrownMjolnirUUID")) {
            this.thrown = tag.getUUID("ThrownMjolnirUUID");
        }
    }
}
