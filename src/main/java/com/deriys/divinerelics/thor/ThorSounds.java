package com.deriys.divinerelics.thor;

import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.entities.ai.thor.ThorAttackState;
import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.init.DRSounds;
import com.deriys.divinerelics.sound.RelicSound;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import org.jetbrains.annotations.Nullable;

import static com.deriys.divinerelics.entities.entity.ThrownMjolnir.*;

/** The sounds of Thor's attacks. */
public final class ThorSounds {
    /** His arrival and his last words are heard within so many times 16 blocks. */
    public static final float FAR_SOUND = 4.0F;
    /** As far as an attack reaches, at least this much of its loudness is left. Only beyond that it gets quieter than this. */
    static final double KEEPS = 0.6D;
    /** Whoever is so close to him, in blocks, hears all of his attacks like that, also those that do not reach so far. */
    static final double CLOSE = 16.0D;
    /** From how far away he attacks at most, in blocks, unless the settings say something else. */
    static final double FARTHEST = 50.0D;
    /** What he says, and the snap with which he calls his hammer, is as loud everywhere in the fight. */
    public static final float VOICE = reaching(FARTHEST);

    private ThorSounds() {
    }

    /** With which volume a sound has to be played to keep {@link #KEEPS} of its loudness over so many blocks. Minecraft lets it fade evenly over 16 blocks times the volume. */
    static float reaching(double blocks) {
        return (float) (Math.max(CLOSE, blocks) / (1.0D - KEEPS) / 16.0D);
    }

    /** From how far away he hits somebody with this attack, in blocks. */
    private static double reach(ThorAttackState state) {
        return switch (state) {
            case CLAP_ATTACK -> DivineRelicsCommonConfig.THOR_CLAP_RADIUS.get();
            case GROUND_ATTACK -> DivineRelicsCommonConfig.THOR_GROUND_RADIUS.get();
            case MJOLNIR_THROW -> Math.min(DivineRelicsCommonConfig.THOR_FOLLOW_RANGE.get(), 2.0D * FARTHEST);
            case SHOCKWAVE, LIGHTNING_ATTACK -> DivineRelicsCommonConfig.THOR_SHOCKWAVE_RANGE.get();
            default -> 0.0D;
        };
    }

    /** Every recording starts so long before the blow that its own blow is heard exactly then. */
    public static void play(ThorEntity thor, ThorAttackState state, int tick) {
        int untilHit = state.ticksUntilHit(tick);
        boolean starts = tick == 0;
        switch (state) {
            case MELEE_ATTACK, MELEE_ATTACK_LEFT, MELEE_ATTACK_RIGHT -> playShort(thor, untilHit == 12, DRSounds.THOR_MELEE_ATTACK.get(), reach(state));
            case LEG_ATTACK -> playShort(thor, starts, DRSounds.THOR_LEG_ATTACK.get(), reach(state));
            case CLAP_ATTACK -> playShort(thor, starts, DRSounds.THOR_CLAP_ATTACK.get(), reach(state));
            case GROUND_ATTACK -> playShort(thor, starts, DRSounds.THOR_GROUND_ATTACK.get(), reach(state));
            case MJOLNIR_THROW, SHOCKWAVE, LIGHTNING_ATTACK -> playWhole(thor, starts, whole(state), reach(state));
            default -> {
            }
        }
    }

    @Nullable
    private static SoundEvent whole(ThorAttackState state) {
        return switch (state) {
            case MJOLNIR_THROW -> DRSounds.THOR_MJOLNIR_THROW_ATTACK.get();
            case SHOCKWAVE -> DRSounds.THOR_SHOCKWAVE_ATTACK.get();
            case LIGHTNING_ATTACK -> DRSounds.THOR_LIGHTNING_ATTACK.get();
            default -> null;
        };
    }

    /** He comes down from the sky: one recording of all of it, or, as long as that is missing, its parts. The clients know which. */
    public static void arrives(ThorEntity thor, RelicSound sound, float volume) {
        thor.level.playSound(null, thor.getOnPos(), sound.get(), SoundSource.HOSTILE, volume, 1.0F);
    }

    /** For a sound that has everything in it, from the first movement to the blow: it always plays at the same speed, or the two would drift apart. */
    private static void playWhole(ThorEntity thor, boolean now, SoundEvent sound, double reach) {
        if (now) {
            thor.level.playSound(null, thor.getOnPos(), sound, SoundSource.HOSTILE, reaching(reach), 1.0F);
        }
    }

    private static void playShort(ThorEntity thor, boolean now, SoundEvent sound, double reach) {
        if (now) {
            thor.level.playSound(null, thor.getOnPos(), sound, SoundSource.HOSTILE, reaching(reach), thor.getRandom().nextFloat() * 0.1F + 0.95F);
        }
    }

    /** The sound of a far attack, of the clap and of the quake has the blows in it. They must not be heard any more if he is beaten before them. */
    public static void silence(ThorEntity thor) {
        SoundEvent sound = !thor.isAttacking() ? null : switch (thor.getAttackState()) {
            case CLAP_ATTACK -> DRSounds.THOR_CLAP_ATTACK.get();
            case GROUND_ATTACK -> DRSounds.THOR_GROUND_ATTACK.get();
            default -> whole(thor.getAttackState());
        };
        if (sound != null && thor.level instanceof ServerLevel serverLevel) {
            serverLevel.getChunkSource().broadcast(thor, new ClientboundStopSoundPacket(sound.getLocation(), SoundSource.HOSTILE));
        }
    }
}
