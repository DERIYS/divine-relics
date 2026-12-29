package com.deriys.divinerelics.init;

import com.deriys.divinerelics.DivineRelics;
import net.minecraft.network.syncher.EntityDataSerializer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/** Kinds of values that entities can tell their clients, besides those of Minecraft. */
public final class DREntityData {
    private static final DeferredRegister<EntityDataSerializer<?>> SERIALIZERS = DeferredRegister.create(ForgeRegistries.Keys.ENTITY_DATA_SERIALIZERS, DivineRelics.MODID);

    /** A place in the world, exactly. Minecraft only has whole blocks. */
    public static final EntityDataSerializer<Vec3> PLACE = EntityDataSerializer.simple((buffer, place) -> {
        buffer.writeDouble(place.x);
        buffer.writeDouble(place.y);
        buffer.writeDouble(place.z);
    }, buffer -> new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble()));

    static {
        SERIALIZERS.register("place", () -> PLACE);
    }

    private DREntityData() {
    }

    public static void register(IEventBus bus) {
        SERIALIZERS.register(bus);
    }
}
