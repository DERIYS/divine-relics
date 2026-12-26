package com.deriys.divinerelics.init;

import com.deriys.divinerelics.leviathan.ThrownLeviathanAxe;
import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.entity.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class DREntitiyTypes {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, DivineRelics.MODID);

    public static final RegistryObject<EntityType<DraugrEntity>> DRAUGR =
            ENTITY_TYPES.register("draugr",
                    () -> EntityType.Builder.of(DraugrEntity::new, MobCategory.MONSTER)
                            .sized(0.7F, 1.8F)
                            .build(new ResourceLocation(DivineRelics.MODID, "draugr").toString()));

    public static final RegistryObject<EntityType<HelWalkerEntity>> HEL_WALKER =
            ENTITY_TYPES.register("hel_walker",
                    () -> EntityType.Builder.of(HelWalkerEntity::new, MobCategory.MONSTER)
                            .sized(0.7F, 1.8F)
                            .build(new ResourceLocation(DivineRelics.MODID, "hel_walker").toString()));

    public static final RegistryObject<EntityType<BrokEntity>> BROK =
            ENTITY_TYPES.register("brok",
                    () -> EntityType.Builder.of(BrokEntity::new, MobCategory.CREATURE)
                            .sized(0.5F, 1.6F)
                            .build(new ResourceLocation(DivineRelics.MODID, "brok").toString()));

    public static final RegistryObject<EntityType<SindriEntity>> SINDRI =
            ENTITY_TYPES.register("sindri",
                    () -> EntityType.Builder.of(SindriEntity::new, MobCategory.CREATURE)
                            .sized(0.5F, 1.6F)
                            .build(new ResourceLocation(DivineRelics.MODID, "sindri").toString()));

    public static final RegistryObject<EntityType<ThorEntity>> THOR =
            ENTITY_TYPES.register("thor",
                    () -> EntityType.Builder.of(ThorEntity::new, MobCategory.MONSTER)
                            .sized(1F, 2.8F)
                            .build(new ResourceLocation(DivineRelics.MODID, "thor").toString()));

    public static final RegistryObject<EntityType<ThrownDraupnirSpear>> THROWN_DRAUPNIR_SPEAR =
            ENTITY_TYPES.register("thrown_draupnir_spear",
                    () -> EntityType.Builder.of(ThrownDraupnirSpear::create, MobCategory.MISC)
                            .sized(0.5F, 0.5F)
                            .build(new ResourceLocation(DivineRelics.MODID, "thrown_draupnir_spear").toString()));

    public static final RegistryObject<EntityType<ThrownMjolnir>> THROWN_MJOLNIR =
            ENTITY_TYPES.register("thrown_mjolnir",
                    () -> EntityType.Builder.of(ThrownMjolnir::create, MobCategory.MISC)
                            .sized(0.5F, 0.5F)
                            .clientTrackingRange(10) // in chunks: it pulls its owner from up to 100 blocks away, who has to see it
                            .build(new ResourceLocation(DivineRelics.MODID, "thrown_mjolnir").toString()));

    public static final RegistryObject<EntityType<ThrownLeviathanAxe>> THROWN_LEVIATHAN =
            ENTITY_TYPES.register("thrown_leviathan_axe",
                    () -> EntityType.Builder.of(ThrownLeviathanAxe::create, MobCategory.MISC)
                            .sized(0.5F, 0.5F)
                            .build(new ResourceLocation(DivineRelics.MODID, "thrown_leviathan").toString()));

    /** Lightning called down by a relic or by Thor. */
    public static final RegistryObject<EntityType<LightningBolt>> RELIC_LIGHTNING =
            ENTITY_TYPES.register("relic_lightning",
                    () -> EntityType.Builder.<LightningBolt>of(RelicLightning::new, MobCategory.MISC)
                            .noSave()
                            .sized(0.0F, 0.0F)
                            .clientTrackingRange(16)
                            .updateInterval(Integer.MAX_VALUE)
                            .build(new ResourceLocation(DivineRelics.MODID, "relic_lightning").toString()));

    /** The wave of lightning that Thor sends over the ground. The clients move it themselves, so no positions are sent. */
    public static final RegistryObject<EntityType<ThorShockwave>> THOR_SHOCKWAVE =
            ENTITY_TYPES.register("thor_shockwave",
                    () -> EntityType.Builder.<ThorShockwave>of(ThorShockwave::new, MobCategory.MISC)
                            .noSave()
                            .noSummon()
                            .fireImmune()
                            .sized(0.5F, 0.5F)
                            .clientTrackingRange(8)
                            .updateInterval(Integer.MAX_VALUE)
                            .build(new ResourceLocation(DivineRelics.MODID, "thor_shockwave").toString()));

    /** A red circle on the ground that lightning is about to strike. */
    public static final RegistryObject<EntityType<ThorLightningTrap>> THOR_LIGHTNING_TRAP =
            ENTITY_TYPES.register("thor_lightning_trap",
                    () -> EntityType.Builder.<ThorLightningTrap>of(ThorLightningTrap::new, MobCategory.MISC)
                            .noSave()
                            .noSummon()
                            .fireImmune()
                            .sized(0.5F, 0.1F)
                            .clientTrackingRange(8)
                            .updateInterval(Integer.MAX_VALUE)
                            .build(new ResourceLocation(DivineRelics.MODID, "thor_lightning_trap").toString()));

    public static void register(IEventBus eventBus) {
        ENTITY_TYPES.register(eventBus);
    }
}
