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

    public static void register(IEventBus eventBus) {
        PARTICLE_TYPES.register(eventBus);
    }
}
