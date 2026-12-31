package com.deriys.divinerelics.entities.client.miniboss;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.miniboss.BossSounds;
import com.deriys.divinerelics.miniboss.MiniBoss;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

/**
 * The music of a fight with a mini boss. As with Thor it is a "record": announced like one, as loud as one, and equally loud everywhere. Every client plays
 * it by itself for as long as it knows the boss, which is also as long as it shows its bar. So whoever comes later or comes back needs nothing from the server.
 */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, value = Dist.CLIENT)
public final class BossMusic implements MusicTurns.Speaker<MiniBoss> {
    /** For so many ticks the music fades out when the player gets away. */
    private static final float FADE = 40.0F;
    /** An ending counts as over after so many ticks at the latest: a sound that was muted in the middle would count as playing for ever. */
    static final int LONGEST_ENDING = 200;
    /** When it could not be played, it is tried again after so many ticks. */
    private static final int NEXT_TRY = 20;
    /** Minecraft plays records at four times the volume, but nothing louder than it was recorded. So they only get quieter in the last quarter of the slider. */
    private static final float RECORD = 4.0F;

    private static BossMusic music = new BossMusic();

    private final MusicTurns<MiniBoss> turns = new MusicTurns<>(this);
    @Nullable
    private Tune tune;
    @Nullable
    private MiniBoss announced;
    private int pause;

    private BossMusic() {
    }

    static void tick(MiniBoss boss) {
        if (!boss.isAsleep()) {
            music.turns.tick(boss, !boss.isDeadOrDying());
        }
    }

    /** The player leaves this world. Minecraft silences everything then, and nothing here may hold on to the world. */
    @SubscribeEvent
    public static void onUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            music = new BossMusic();
        }
    }

    /** Minecraft's own background music does not begin during a fight and its ending. */
    @SubscribeEvent
    public static void onSound(PlaySoundEvent event) {
        if (event.getSound() != null && event.getSound().getSource() == SoundSource.MUSIC && music.isPlaying()) {
            event.setSound(null);
        }
    }

    @Override
    public void begin(MiniBoss boss) {
        if (--this.pause > 0 || !this.play(boss, "fight_music", true)) {
            return;
        }
        Minecraft.getInstance().getMusicManager().stopPlaying();
        if (!boss.equals(this.announced)) {
            this.announced = boss;
            Minecraft.getInstance().gui.setNowPlaying(Component.translatable("sounds.divinerelics." + boss.getBossName() + "_fight_music"));
        }
    }

    @Override
    public void keep(MiniBoss boss) {
        if (this.tune != null) {
            this.tune.boss = boss;
        }
    }

    @Override
    public void end(MiniBoss boss) {
        if (this.tune != null) {
            Minecraft.getInstance().getSoundManager().stop(this.tune);
        }
        this.play(boss, "fight_ending", false);
    }

    @Override
    public boolean isPlaying() {
        return this.tune != null && !this.tune.isStopped() && volume(SoundSource.RECORDS) > 0.0F && Minecraft.getInstance().getSoundManager().isActive(this.tune);
    }

    /** @return whether it can be heard now */
    private boolean play(MiniBoss boss, String name, boolean loops) {
        this.tune = null; // once the player has turned it off, Minecraft says for ever that the old one is still playing
        SoundEvent sound = BossSounds.of(boss.getBossName(), name);
        if (sound == null || volume(SoundSource.MASTER) <= 0.0F || volume(SoundSource.RECORDS) <= 0.0F) { // its subtitle would be shown all the same
            return false;
        }
        SoundManager sounds = Minecraft.getInstance().getSoundManager();
        this.tune = new Tune(sound, boss, loops);
        sounds.play(this.tune);
        boolean heard = sounds.isActive(this.tune);
        this.pause = heard ? 0 : NEXT_TRY;
        return heard;
    }

    /** What the player has set for this kind of sound, from 0 to 1. */
    private static float volume(SoundSource kind) {
        return Minecraft.getInstance().options.getSoundSourceVolume(kind);
    }

    /** One piece of music, at the player's own ears. */
    static final class Tune extends AbstractTickableSoundInstance {
        @Nullable
        private MiniBoss boss;
        private int age;
        /** 1 near the boss, and less while it fades out. */
        private float near = 1.0F;

        Tune(SoundEvent sound, @Nullable MiniBoss boss, boolean loops) {
            super(sound, SoundSource.RECORDS, SoundInstance.createUnseededRandom());
            this.boss = boss;
            this.looping = loops;
            this.volume = RECORD;
            this.relative = true;
            this.attenuation = Attenuation.NONE;
        }

        @Override
        public void tick() {
            if (this.looping) {
                this.fade(this.boss == null || this.boss.isRemoved(), BossMusic.volume(SoundSource.RECORDS));
            } else if (++this.age > LONGEST_ENDING) {
                this.stop();
            }
        }

        /** @param slider what the player has set for records, from 0 to 1 */
        void fade(boolean away, float slider) {
            this.near = Mth.clamp(this.near + (away ? -1.0F : 1.0F) / FADE, 0.0F, 1.0F);
            this.volume = this.near * (slider * RECORD <= 1.0F ? RECORD : 1.0F / slider); // or most of the fading would be above what can be heard
            if (this.near <= 0.0F) {
                this.stop();
            }
        }

        /** Before it is multiplied with what the player has set. */
        float getLoudness() {
            return this.volume;
        }
    }
}
