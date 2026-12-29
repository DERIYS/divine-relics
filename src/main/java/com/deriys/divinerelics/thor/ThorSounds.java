package com.deriys.divinerelics.thor;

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
    /** Sounds that belong to his far attacks are heard within so many times 16 blocks: he throws at enemies much farther away than 16. */
    public static final float FAR_SOUND = 4.0F;
    /** What he says is heard within so many times 16 blocks, so that nobody misses it in the fight. */
    public static final float VOICE = 3.0F;

    private ThorSounds() {
    }

    /** Every recording starts so long before the blow that its own blow is heard exactly then. */
    public static void play(ThorEntity thor, ThorAttackState state, int tick) {
        int untilHit = state.ticksUntilHit(tick);
        boolean starts = tick == 0;
        switch (state) {
            case MELEE_ATTACK, MELEE_ATTACK_LEFT, MELEE_ATTACK_RIGHT -> playShort(thor, untilHit == 12, DRSounds.THOR_MELEE_ATTACK.get());
            case LEG_ATTACK -> playShort(thor, starts, DRSounds.THOR_LEG_ATTACK.get());
            case CLAP_ATTACK -> playShort(thor, starts, DRSounds.THOR_CLAP_ATTACK.get());
            case GROUND_ATTACK -> playShort(thor, starts, DRSounds.THOR_GROUND_ATTACK.get());
            case MJOLNIR_THROW, SHOCKWAVE, LIGHTNING_ATTACK -> playWhole(thor, starts, whole(state));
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
    private static void playWhole(ThorEntity thor, boolean now, SoundEvent sound) {
        if (now) {
            thor.level.playSound(null, thor.getOnPos(), sound, SoundSource.HOSTILE, FAR_SOUND, 1.0F);
        }
    }

    private static void playShort(ThorEntity thor, boolean now, SoundEvent sound) {
        if (now) {
            thor.level.playSound(null, thor.getOnPos(), sound, SoundSource.HOSTILE, 1.0f, thor.getRandom().nextFloat() * 0.1F + 0.95F);
        }
    }

    /** The sound of a far attack has all of its blows in it. They must not be heard any more if he dies before them. */
    public static void silence(ThorEntity thor) {
        SoundEvent sound = thor.isAttacking() ? whole(thor.getAttackState()) : null;
        if (sound != null && thor.level instanceof ServerLevel serverLevel) {
            serverLevel.getChunkSource().broadcast(thor, new ClientboundStopSoundPacket(sound.getLocation(), SoundSource.HOSTILE));
        }
    }
}
