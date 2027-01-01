package com.deriys.divinerelics.miniboss;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.init.DRSounds;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The music of every boss, and one sound for every move, heard from the beginning of the move. The moves last as long as in the original games. A recording of one is called
 * {@code <boss>_<move>.ogg}; until it lies in the folder, Minecraft's own sounds stand in for it. Besides, there is what happens to the bosses, and to what they throw or send off: nobody
 * knows beforehand when that lands. What the great bosses shout is not in the recordings of their attacks, see {@link com.deriys.divinerelics.boss.BossVoice}.
 * {@link com.deriys.divinerelics.sound.RelicSound} explains how those recordings are called.
 */
public final class BossSounds {
    /** Whoever loses so much health at once cries out louder. */
    private static final float HEAVY = 15.0F;
    /** The volume of a cry of pain: 16 blocks away 60 percent of it are left, as of what bosses throw. */
    public static final float CRIES = 2.5F;
    private static final List<String> BOSSES = List.of("hateful", "traveller", "frost_ancient", "dreki", "sigrun", "hrolf");
    private static final Map<String, RegistryObject<SoundEvent>> SOUNDS = new HashMap<>();

    private BossSounds() {
    }

    /** Together with the other sounds of the mod, when the game starts. */
    public static void register() {
        register("hateful", "fight_music", "fight_ending", "hurt", "slam", "flurry", "cleave", "spin", "wave", "roar", "dash", "stagger", "death", "intro");
        register("traveller", "fight_music", "fight_ending", "hurt", "intro", "sweep_attack", "slam_attack", "spin_attack", "charge_attack", "planted_attack", "stagger", "death");
        register("frost_ancient", "fight_music", "fight_ending", "hurt", "intro", "core_burst", "beam", "ice_missiles", "arm_smash", "stagger", "death");
        register("dreki", "fight_music", "fight_ending", "hurt", "lunge_bite", "tail_sweep", "snap", "grab", "discharge", "spit", "stagger", "death", "intro");
        register("hateful", "idle_loop", "step", "hurt_heavy", "flames_start", "flames_loop", "flames_pass", "flames_hit", "flames_end", "burns_loop");
        register("traveller", "idle_loop", "step", "hurt_heavy");
        register("frost_ancient", "idle_loop", "step", "hurt_stone", "core_loop", "missile_launch", "missile_loop", "missile_hit", "missile_wall", "missile_back", "missile_core");
        register("dreki", "idle_loop", "step", "spark_launch", "spark_loop", "spark_pass", "spark_hit", "spark_ground", "net_loop", "net_sting", "net_end");
        register("sigrun", "fight_music", "fight_ending", "hurt", "hurt_heavy", "step", "intro", "wing_combo", "wing_spear", "lunge", "plunge", "plunge_thrice", "swoop", "feathers", "pillars", "ice", "hammer", "flash", "scythe", "guard", "dodge", "fury", "stagger", "death", "hurt_wings", "idle_loop", "idle_fury_loop", "hover_loop", "burning_loop", "shout", "shout_long", "laugh", "cry_valhalla");
        register("hrolf", "fight_music", "fight_ending", "hurt", "hurt_heavy", "step", "intro", "smoke_fall", "leap_fist", "sword_leap", "leap_back", "maul_spin", "poison_slam", "mace_clap", "storm", "fire_orbs", "bifrost", "wrath", "stagger", "death",
                "grave_loop", "grave_pulse", "grave_wake", "grave_burst", "ship_rises", "ship_sinks", "ship_melts", "fire_launch", "fire_loop", "fire_pass", "fire_hit", "pool_loop", "storm_long", "idle_loop", "idle_late_loop", "shout", "shout_long", "groan", "cry_kneel", "cry_bow", "cry_bifrost");
    }

    private static void register(String boss, String... moves) {
        for (String move : moves) {
            String name = boss + "_" + move;
            SOUNDS.put(name, DRSounds.SOUND_EVENTS.register(name, () -> new SoundEvent(new ResourceLocation(DivineRelics.MODID, name))));
        }
    }

    @Nullable
    public static SoundEvent of(String boss, String move) {
        RegistryObject<SoundEvent> sound = SOUNDS.get(boss + "_" + move);
        return sound == null ? null : sound.get();
    }

    /** Whether an event of the mod, by its name, belongs to one of these bosses. */
    public static boolean isOfBoss(String event) {
        return BOSSES.stream().anyMatch(boss -> event.startsWith(boss + "_"));
    }

    /** What is heard at a place of something that a boss has thrown or sent off. */
    public static void play(Level level, Vec3 place, String boss, String event, float volume) {
        level.playSound(null, place.x, place.y, place.z, of(boss, event), SoundSource.HOSTILE, volume, 0.96F + 0.08F * level.random.nextFloat());
    }

    /** Whether somebody who has lost so much health at once is badly hurt. */
    public static boolean isHeavy(float lost) {
        return lost >= HEAVY;
    }

    /** Whoever hears it now does not hear it any more. */
    public static void silence(MiniBoss boss, String recording) {
        SoundEvent sound = of(boss.getBossName(), recording);
        if (sound != null && boss.level instanceof ServerLevel level) {
            level.getChunkSource().broadcast(boss, new ClientboundStopSoundPacket(sound.getLocation(), boss.getSoundSource()));
        }
    }
}
