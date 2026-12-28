package com.deriys.divinerelics.miniboss;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.init.DRSounds;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * The music of every mini boss, and one sound for every move, heard from the beginning of the move. The moves last as long as in the original games, so a recording of
 * one simply takes the place of its entry in {@code sounds.json}, called {@code <boss>_<move>}. Until then Minecraft's own sounds stand in for them.
 */
public final class BossSounds {
    private static final Map<String, RegistryObject<SoundEvent>> SOUNDS = new HashMap<>();

    private BossSounds() {
    }

    /** Together with the other sounds of the mod, when the game starts. */
    public static void register() {
        register("hateful", "fight_music", "fight_ending", "hurt", "slam", "flurry", "cleave", "spin", "wave", "roar", "dash", "stagger", "death", "intro");
        register("traveller", "fight_music", "fight_ending", "hurt", "intro", "sweep_attack", "slam_attack", "spin_attack", "charge_attack", "planted_attack", "stagger", "death");
        register("frost_ancient", "fight_music", "fight_ending", "hurt", "intro", "core_burst", "beam", "ice_missiles", "arm_smash", "stagger", "death");
        register("dreki", "fight_music", "fight_ending", "hurt", "lunge_bite", "tail_sweep", "snap", "grab", "discharge", "spit", "stagger", "death", "intro");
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
}
