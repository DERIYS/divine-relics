package com.deriys.divinerelics.entities.client.sound;

import com.deriys.divinerelics.leviathan.IceGrip;
import com.deriys.divinerelics.leviathan.ThrownLeviathanAxe;
import com.deriys.divinerelics.sound.RelicSound;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

/**
 * What one hears of the ice of one charged axe (LA-22). Every client goes by what it sees of it: on its screen the axe arrives a little later than on the server, and one would hear the
 * ice close before it has.
 */
@OnlyIn(Dist.CLIENT)
public final class FrostSounds {
    /** So long after the hit all of the ice is there, in ticks. From then on it crackles softly. */
    private static final double WHOLE = 12.0D;
    /** Whoever sees the ice for the first time later than this, in ticks after the hit, does not hear the hit any more. */
    private static final double NEWS = 5.0D;

    private final ThrownLeviathanAxe axe;
    private boolean hasHit;
    private boolean isOver;
    private boolean hasFrozenLegs;
    private int hurt;
    /** The middle of whom the ice holds, or has held: when they go to pieces with it, they are gone before one hears how it ends. */
    @Nullable
    private Vec3 place;

    FrostSounds(ThrownLeviathanAxe axe) {
        this.axe = axe;
    }

    /** Every tick of the axe. */
    void tick() {
        IceGrip ice = this.axe.ice();
        double age = ice.age(1.0F);
        LivingEntity victim = ice.victim();
        if (victim != null && age >= 0.0D) {
            this.place = victim.position().add(0.0D, 0.5D * victim.getBbHeight(), 0.0D);
            if (!this.hasHit && isNews(age)) {
                this.play(RelicSound.LEVIATHAN_FROST_HIT);
                // It is longer than the ice may last, and one must not hear it close when it is broken already.
                Minecraft.getInstance().getSoundManager().play(HeldSound.once(RelicSound.LEVIATHAN_FROST_GROW.get(), SoundSource.PLAYERS, ice::isHolding).at(() -> this.place));
            }
            this.hasHit = true;
            int hurtNow = victim.hurtTime;
            if (hurtNow > this.hurt && !isNews(age) && ice.isHolding() && !this.axe.isReturning()) { // the blow of the axe that breaks the ice comes a moment before the break
                this.play(RelicSound.LEVIATHAN_FROST_STRUCK);
            }
            this.hurt = hurtNow;
        }
        if (!this.isOver && ice.end() != null) {
            this.isOver = true;
            if (this.place != null) {
                this.play(of(ice.end()));
            }
        }
        if (!this.hasFrozenLegs && this.axe.level.getEntity(ice.whoseLegs()) instanceof Player player) {
            this.hasFrozenLegs = true;
            Recordings.playAnyway(RelicSound.LEVIATHAN_FROST_LEGS.get(), SoundSource.PLAYERS, player.position(), 1.0D);
        }
    }

    /** The legs of a player come loose. The axe may be far away by then. */
    public static void legsComeLoose(Vec3 feet) {
        Recordings.playAnyway(RelicSound.LEVIATHAN_FROST_LEGS_BREAK.get(), SoundSource.PLAYERS, feet, 1.0D);
    }

    boolean crackles() {
        return this.axe.ice().isHolding() && isWhole(this.axe.ice().age(1.0F));
    }

    private void play(RelicSound sound) {
        Recordings.playAnyway(sound.get(), SoundSource.PLAYERS, this.place, 1.0D);
    }

    static boolean isNews(double age) {
        return age < NEWS;
    }

    static boolean isWhole(double age) {
        return age >= WHOLE;
    }

    /** How the ice goes. */
    static RelicSound of(IceGrip.End end) {
        return switch (end) {
            case BREAKS -> RelicSound.LEVIATHAN_FROST_BREAK;
            case SHATTERS -> RelicSound.LEVIATHAN_FROST_SHATTER;
            case MELTS -> RelicSound.LEVIATHAN_FROST_MELT;
        };
    }
}
