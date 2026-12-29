package com.deriys.divinerelics.entities.client.sound;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

/** A sound that goes along with something: a loop that lasts as long as the game wants it to, or a whole movement that can be broken off. It never begins or ends with a click. */
@OnlyIn(Dist.CLIENT)
public final class HeldSound extends AbstractTickableSoundInstance {
    /** Ticks until a loop is as loud as it should be, and until nothing is left of a sound that ends. */
    private static final int COMES = 2;
    private static final int GOES = 4;

    private BooleanSupplier lasts;
    private Supplier<Vec3> place = () -> Vec3.ZERO;
    private DoubleSupplier loudness = () -> 1.0D;
    private DoubleSupplier height = () -> 1.0D;
    private float share;
    private boolean ends;

    private HeldSound(SoundEvent event, SoundSource source, boolean loops, BooleanSupplier lasts) {
        super(event, source, SoundInstance.createUnseededRandom());
        this.lasts = lasts;
        this.looping = loops;
        this.delay = 0;
        this.share = loops ? 0.0F : 1.0F; // a movement begins with its first moment
    }

    /** @param lasts as soon as this is not true any more, it fades out */
    public static HeldSound loop(SoundEvent event, SoundSource source, BooleanSupplier lasts) {
        return new HeldSound(event, source, true, lasts);
    }

    /** Plays once, to its end if nothing breaks it off. */
    public static HeldSound once(SoundEvent event, SoundSource source, BooleanSupplier lasts) {
        return new HeldSound(event, source, false, lasts);
    }

    /** What a player does: it goes along with them to its end. What somebody does themselves is right in their ears, or it would come from one side as soon as they move. */
    static HeldSound with(SoundEvent event, boolean own, Supplier<Vec3> place, BooleanSupplier lasts) {
        HeldSound sound = once(event, SoundSource.PLAYERS, lasts);
        return own ? sound.inTheEars() : sound.at(place);
    }

    /** Heard from this place, wherever that moves. */
    public HeldSound at(Supplier<Vec3> place) {
        this.place = place;
        return this.updated();
    }

    /** Right in the ears of the player at this computer. */
    public HeldSound inTheEars() {
        this.relative = true;
        this.attenuation = Attenuation.NONE;
        return this.updated();
    }

    /** How loud, from 0 to 1, or more to be heard from farther away than the 16 blocks or what {@code sounds.json} says. */
    public HeldSound loud(DoubleSupplier loudness) {
        this.loudness = loudness;
        return this.updated();
    }

    /** How high, and how fast: 1 is as it was recorded. */
    public HeldSound high(DoubleSupplier height) {
        this.height = height;
        return this.updated();
    }

    private HeldSound updated() {
        Vec3 now = this.place.get();
        this.x = now.x;
        this.y = now.y;
        this.z = now.z;
        this.volume = (float) this.loudness.getAsDouble() * this.share;
        this.pitch = (float) this.height.getAsDouble();
        return this;
    }

    /** Fades out now, whatever else it was waiting for. */
    public void end() {
        this.ends = true;
    }

    boolean isEnding() {
        return this.ends;
    }

    /** It is not heard yet when it begins, and Minecraft would not even start it. */
    @Override
    public boolean canStartSilent() {
        return true;
    }

    @Override
    public void tick() {
        this.ends |= !this.lasts.getAsBoolean();
        this.share = this.ends ? this.share - 1.0F / GOES : Math.min(1.0F, this.share + 1.0F / COMES);
        if (this.share <= 0.01F) {
            this.stop();
            this.lasts = () -> false; // Minecraft may keep a sound that was turned off until the world is left, but not what it went along with
            this.place = () -> Vec3.ZERO;
            this.loudness = () -> 0.0D;
            this.height = () -> 1.0D;
            return;
        }
        if (this.ends) {
            this.volume = (float) this.loudness.getAsDouble() * this.share; // it stays where it was: what it followed may be in somebody's hand now, or gone
        } else {
            this.updated();
        }
    }
}
