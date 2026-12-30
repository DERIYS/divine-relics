package com.deriys.divinerelics.entities.client.sound;

import com.deriys.divinerelics.bounce.HammerBounce;
import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.entities.entity.ThrownDraupnirSpear;
import com.deriys.divinerelics.entities.entity.ThrownMjolnir;
import com.deriys.divinerelics.leviathan.ThrownLeviathanAxe;
import com.deriys.divinerelics.recall.ReturnPath;
import com.deriys.divinerelics.recall.ReturningWeapon;
import com.deriys.divinerelics.sound.RelicSound;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

/**
 * What one hears of a thrown weapon on its way: a loop for as long as it flies, tumbles, falls or comes back, and what lies in between. Every client goes by what it sees itself.
 * What the weapon hits is heard when the server says so.
 */
@OnlyIn(Dist.CLIENT)
public final class WeaponSounds {
    /** What a thrown weapon does. */
    enum Way {FLIES, TUMBLES, FALLS, RESTS, COMES_BACK}

    /** The recording of its last moment before the hand is loudest so many ticks after it begins (0.4 seconds). */
    private static final int BEFORE_THE_HAND = 8;
    /** Slower than this, in blocks per tick, it does not fly, but drops. */
    private static final double SLOWEST = 0.5D;
    /** So long after it has landed the shaft of the spear slides together, in seconds. */
    private static final double SLIDES = 0.2D;

    private final AbstractArrow weapon;
    private final LoopTrack loops = new LoopTrack();
    private final FlyPast past = new FlyPast();
    /** Only the axe has it. */
    @Nullable
    private final FrostSounds frost;
    private Way way = Way.RESTS;
    private boolean arrives;
    private boolean slid;

    private WeaponSounds(AbstractArrow weapon) {
        this.weapon = weapon;
        this.frost = weapon instanceof ThrownLeviathanAxe axe ? new FrostSounds(axe) : null;
    }

    /** Every tick of a thrown weapon. @param sounds what this has returned for it the last time */
    public static Object tick(AbstractArrow weapon, @Nullable Object sounds) {
        WeaponSounds ours = sounds instanceof WeaponSounds known ? known : new WeaponSounds(weapon);
        ours.tick();
        return ours;
    }

    private void tick() {
        if (this.frost != null) {
            this.frost.tick();
        }
        Way before = this.way;
        this.way = this.wayNow();
        boolean isThors = this.weapon.getOwner() instanceof ThorEntity; // the sound of his attack has everything in it but the way back
        RelicSound loop = isThors && this.way != Way.COMES_BACK ? null : this.loop(this.way);
        this.loops.play(loop == null ? null : loop.get(), event -> HeldSound.loop(event, SoundSource.PLAYERS, () -> !this.weapon.isRemoved()).at(this::place).loud(this::loudness).high(this::height));
        if (isThors) {
            return;
        }
        if (this.weapon instanceof ThrownMjolnir) {
            if (this.way == Way.FALLS && before == Way.TUMBLES) {
                this.play(RelicSound.MJOLNIR_TOP);
            }
            if (before != this.way && this.way == Way.COMES_BACK) {
                this.past.again();
            }
            boolean rushes = this.way == Way.FLIES || this.way == Way.COMES_BACK;
            if (rushes && this.weapon.getOwner() != Minecraft.getInstance().player && this.past.isNow(this.place(), this.weapon.getDeltaMovement(), ear())) {
                this.play(RelicSound.MJOLNIR_PASS);
            }
        } else if (this.weapon instanceof ThrownLeviathanAxe && this.way == Way.TUMBLES && before != Way.TUMBLES) {
            this.play(RelicSound.LEVIATHAN_OFF);
        } else if (this.weapon instanceof ThrownDraupnirSpear spear && !this.slid && spear.secondsSinceLanding(1.0F) >= SLIDES) {
            this.slid = true;
            if (spear.secondsSinceLanding(1.0F) < 1.0D) { // otherwise it has been there for long
                this.play(RelicSound.DRAUPNIR_SPEAR_SHORT);
            }
        }
        this.comeToTheHand();
    }

    private void comeToTheHand() {
        ReturnPath path = this.weapon instanceof ReturningWeapon returning && this.way == Way.COMES_BACK ? returning.returnFlight().path() : null;
        if (path == null) {
            this.arrives = false;
        } else if (!this.arrives && path.duration() - ((ReturningWeapon) this.weapon).returnFlight().age() <= BEFORE_THE_HAND) {
            this.arrives = true;
            this.play(this.weapon instanceof ThrownMjolnir ? RelicSound.MJOLNIR_BACK_END : RelicSound.LEVIATHAN_BACK_END);
        }
    }

    /** It is heard from where the weapon is, also while that flies on: the last whoosh begins far away and ends in the hand. */
    private void play(RelicSound sound) {
        Recordings.playAlong(sound.get(), SoundSource.PLAYERS, this::place);
    }

    /** Caught, it is gone at once, although the player has not quite seen it arrive. What still sounds of it is in the hand. */
    private Vec3 place() {
        Entity owner = this.weapon.isRemoved() && this.way == Way.COMES_BACK ? this.weapon.getOwner() : null;
        return owner == null ? this.weapon.position() : owner.position().add(0.0D, owner.getBbHeight() * 0.6D, 0.0D);
    }

    private static Vec3 ear() {
        return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
    }

    /** From 0 to 1, how far it is on its way back; 0 on every other way. */
    private double comes() {
        ReturnPath path = this.weapon instanceof ReturningWeapon returning && returning.isReturning() ? returning.returnFlight().path() : null;
        return path == null ? 0.0D : Math.min(1.0D, path.time(((ReturningWeapon) this.weapon).returnFlight().age()));
    }

    /** On its way back it gets faster and faster, and one hears that. */
    private double loudness() {
        return this.way == Way.COMES_BACK ? 0.75D + 0.25D * this.comes() : 1.0D;
    }

    private double height() {
        return this.way == Way.COMES_BACK ? 0.95D + 0.15D * this.comes() : 1.0D;
    }

    private Way wayNow() {
        if (!(this.weapon instanceof ReturningWeapon returning)) {
            return this.weapon instanceof ThrownDraupnirSpear spear && spear.isLanded() ? Way.RESTS : way(false, false, false, this.weapon.getDeltaMovement().length());
        }
        boolean bounces = returning.bounce().isShown() && !returning.bounce().hasLanded();
        boolean falls = bounces && returning.bounce().path() instanceof HammerBounce bounce && bounce.isFalling(returning.bounce().time(1.0F));
        double speed = returning.isStuck() || returning.bounce().hasLanded() || returning.relaxed ? 0.0D : this.weapon.getDeltaMovement().length();
        return way(returning.isReturning() && returning.returnFlight().path() != null, bounces, falls, speed);
    }

    static Way way(boolean comesBack, boolean bounces, boolean falls, double speed) {
        if (comesBack) {
            return Way.COMES_BACK;
        }
        if (bounces) {
            return falls ? Way.FALLS : Way.TUMBLES;
        }
        return speed > SLOWEST ? Way.FLIES : Way.RESTS;
    }

    @Nullable
    private RelicSound loop(Way way) {
        if (way == Way.RESTS && this.frost != null && this.frost.crackles()) {
            return RelicSound.LEVIATHAN_FROST_FROZEN_LOOP;
        }
        return this.weapon instanceof ThrownMjolnir ? hammerLoop(way) : this.weapon instanceof ThrownLeviathanAxe ? axeLoop(way) : way == Way.FLIES ? RelicSound.DRAUPNIR_SPEAR_FLY_LOOP : null;
    }

    @Nullable
    static RelicSound hammerLoop(Way way) {
        return switch (way) {
            case FLIES -> RelicSound.MJOLNIR_FLY_LOOP;
            case TUMBLES -> RelicSound.MJOLNIR_TUMBLE_LOOP;
            case FALLS -> RelicSound.MJOLNIR_FALL_LOOP;
            case COMES_BACK -> RelicSound.MJOLNIR_BACK_LOOP;
            case RESTS -> null;
        };
    }

    @Nullable
    static RelicSound axeLoop(Way way) {
        return switch (way) {
            case FLIES -> RelicSound.LEVIATHAN_FLY_LOOP;
            case TUMBLES, FALLS -> RelicSound.LEVIATHAN_TUMBLE_LOOP;
            case COMES_BACK -> RelicSound.LEVIATHAN_BACK_LOOP;
            case RESTS -> null;
        };
    }
}
