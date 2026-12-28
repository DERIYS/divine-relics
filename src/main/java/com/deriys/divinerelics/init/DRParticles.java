package com.deriys.divinerelics.init;

import com.deriys.divinerelics.DivineRelics;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class DRParticles {

    public static final DeferredRegister<ParticleType<?>> PARTICLE_TYPES
            = DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, DivineRelics.MODID);

    /** What a thrown Draupnir Spear gives off at its glowing end. */
    public static final RegistryObject<SimpleParticleType> SPEAR_SPARK = PARTICLE_TYPES.register("spear_spark",
            () -> new SimpleParticleType(false));

    /** The wind of a flying Draupnir Spear during one tick. Its "speed" is the way the spear flies in that tick. */
    public static final RegistryObject<SimpleParticleType> SPEAR_WIND = PARTICLE_TYPES.register("spear_wind",
            () -> new SimpleParticleType(false));

    /** Splinters of wood and metal of a Draupnir Spear that has burst. */
    public static final RegistryObject<SimpleParticleType> SPEAR_SHARD = PARTICLE_TYPES.register("spear_shard",
            () -> new SimpleParticleType(false));

    /** The cold of the Leviathan Axe: mist that spreads and sinks, fluttering snow, and splinters of ice. */
    public static final RegistryObject<SimpleParticleType> FROST_MIST = PARTICLE_TYPES.register("frost_mist",
            () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> FROST_FLAKE = PARTICLE_TYPES.register("frost_flake",
            () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> FROST_SHARD = PARTICLE_TYPES.register("frost_shard",
            () -> new SimpleParticleType(false));
    /** All of them at once, where the axe hits. Its "speed" is the direction in which the ice bursts away. */
    public static final RegistryObject<SimpleParticleType> FROST_BURST = PARTICLE_TYPES.register("frost_burst",
            () -> new SimpleParticleType(true));

    /** A small glowing bolt from Mjolnir. Its "speed" is the way to its other end. */
    public static final RegistryObject<SimpleParticleType> LIGHTNING_ARC = PARTICLE_TYPES.register("lightning_arc",
            () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> THUNDER_SMOKE = PARTICLE_TYPES.register("thunder_smoke",
            () -> new SimpleParticleType(false));
    /** Bolts and smoke where Mjolnir hits. Its "speed" is the direction in which they burst away. */
    public static final RegistryObject<SimpleParticleType> THUNDER_BURST = PARTICLE_TYPES.register("thunder_burst",
            () -> new SimpleParticleType(true));

    /** A player comes down with Mjolnir after a flight: like Thor's smash with both fists. The length of its "speed" is how hard, 1 is as hard as his. */
    public static final RegistryObject<SimpleParticleType> HAMMER_LANDING = PARTICLE_TYPES.register("hammer_landing",
            () -> new SimpleParticleType(true));

    /** A thrown Mjolnir has bounced off a block and comes down on the ground: much less than a blow. */
    public static final RegistryObject<SimpleParticleType> HAMMER_THUD = PARTICLE_TYPES.register("hammer_thud",
            () -> new SimpleParticleType(true));

    /** What Thor's blows look like. The "speed" is the direction in which he looks; its length is how far the blow reaches. */
    public static final RegistryObject<SimpleParticleType> THOR_STRIKE = PARTICLE_TYPES.register("thor_strike",
            () -> new SimpleParticleType(true));
    public static final RegistryObject<SimpleParticleType> THOR_CLAP = PARTICLE_TYPES.register("thor_clap",
            () -> new SimpleParticleType(true));
    public static final RegistryObject<SimpleParticleType> THOR_QUAKE = PARTICLE_TYPES.register("thor_quake",
            () -> new SimpleParticleType(true));
    public static final RegistryObject<SimpleParticleType> THOR_SLAM = PARTICLE_TYPES.register("thor_slam",
            () -> new SimpleParticleType(true));
    /** What his shockwave throws up in one tick. The length of its "speed" is half its width. */
    public static final RegistryObject<SimpleParticleType> THOR_WAVE = PARTICLE_TYPES.register("thor_wave",
            () -> new SimpleParticleType(true));
    /** The red ring that announces an attack no shield can stop. */
    public static final RegistryObject<SimpleParticleType> THOR_WARNING = PARTICLE_TYPES.register("thor_warning",
            () -> new SimpleParticleType(true));
    /** Lightning has struck a red circle on the ground. The "speed" in x is its radius. */
    public static final RegistryObject<SimpleParticleType> THOR_STRUCK_ZONE = PARTICLE_TYPES.register("thor_struck_zone",
            () -> new SimpleParticleType(true));

    /** One tick of his fall out of the sky. The "speed" is his way in this tick; without any, it is the moment at which he appears up there. */
    public static final RegistryObject<SimpleParticleType> THOR_FALL = PARTICLE_TYPES.register("thor_fall",
            () -> new SimpleParticleType(true));
    /** Lightning still runs over him after his landing. The "speed" in x is how much of it is left, from 1 to 0. */
    public static final RegistryObject<SimpleParticleType> THOR_CRACKLE = PARTICLE_TYPES.register("thor_crackle",
            () -> new SimpleParticleType(true));
    /** He has landed: his fight begins. The "speed" is the direction in which he looks; its length is how far the blow reaches. */
    public static final RegistryObject<SimpleParticleType> THOR_LANDING = PARTICLE_TYPES.register("thor_landing",
            () -> new SimpleParticleType(true));

    public static void register(IEventBus eventBus) {
        PARTICLE_TYPES.register(eventBus);
    }
}
