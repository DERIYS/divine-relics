package com.deriys.divinerelics.init;

import com.deriys.divinerelics.boss.hrolf.Hrolf;
import com.deriys.divinerelics.boss.hrolf.HrolfFire;
import com.deriys.divinerelics.boss.sigrun.Sigrun;
import com.deriys.divinerelics.leviathan.ThrownLeviathanAxe;
import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.entity.*;
import com.deriys.divinerelics.miniboss.dreki.Dreki;
import com.deriys.divinerelics.miniboss.dreki.DrekiSpark;
import com.deriys.divinerelics.miniboss.frostancient.FrostAncient;
import com.deriys.divinerelics.miniboss.frostancient.IceMissile;
import com.deriys.divinerelics.miniboss.hateful.Hateful;
import com.deriys.divinerelics.miniboss.hateful.HatefulFire;
import com.deriys.divinerelics.miniboss.traveller.Traveller;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class DREntityTypes {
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
                            .clientTrackingRange(10) // in chunks: it flies up to 100 blocks far, and one hears it all the way
                            .build(new ResourceLocation(DivineRelics.MODID, "thrown_leviathan").toString()));

    // ---- the mini bosses
    public static final RegistryObject<EntityType<Hateful>> HATEFUL =
            ENTITY_TYPES.register("hateful",
                    () -> EntityType.Builder.of(Hateful::new, MobCategory.MONSTER)
                            .fireImmune()
                            .sized(0.9F, 2.3F)
                            .clientTrackingRange(10)
                            .build(new ResourceLocation(DivineRelics.MODID, "hateful").toString()));

    /** The fire that runs away from her axes. The clients move it themselves, so no positions are sent. */
    public static final RegistryObject<EntityType<HatefulFire>> HATEFUL_FIRE =
            ENTITY_TYPES.register("hateful_fire",
                    () -> EntityType.Builder.<HatefulFire>of(HatefulFire::new, MobCategory.MISC)
                            .noSave()
                            .noSummon()
                            .fireImmune()
                            .sized(0.5F, 0.5F)
                            .clientTrackingRange(8)
                            .updateInterval(Integer.MAX_VALUE)
                            .build(new ResourceLocation(DivineRelics.MODID, "hateful_fire").toString()));

    public static final RegistryObject<EntityType<Traveller>> TRAVELLER =
            ENTITY_TYPES.register("traveller",
                    () -> EntityType.Builder.of(Traveller::new, MobCategory.MONSTER)
                            .fireImmune()
                            .sized(0.9F, 2.75F)
                            .clientTrackingRange(10)
                            .build(new ResourceLocation(DivineRelics.MODID, "traveller").toString()));

    public static final RegistryObject<EntityType<FrostAncient>> FROST_ANCIENT =
            ENTITY_TYPES.register("frost_ancient",
                    () -> EntityType.Builder.of(FrostAncient::new, MobCategory.MONSTER)
                            .fireImmune()
                            .sized(1.8F, 3.2F)
                            .clientTrackingRange(10)
                            .build(new ResourceLocation(DivineRelics.MODID, "frost_ancient").toString()));

    public static final RegistryObject<EntityType<IceMissile>> ICE_MISSILE =
            ENTITY_TYPES.register("ice_missile",
                    () -> EntityType.Builder.<IceMissile>of(IceMissile::new, MobCategory.MISC)
                            .noSave()
                            .noSummon()
                            .fireImmune()
                            .sized(0.7F, 0.7F)
                            .clientTrackingRange(8)
                            .updateInterval(20)
                            .build(new ResourceLocation(DivineRelics.MODID, "ice_missile").toString()));

    public static final RegistryObject<EntityType<Dreki>> DREKI =
            ENTITY_TYPES.register("dreki",
                    () -> EntityType.Builder.of(Dreki::new, MobCategory.MONSTER)
                            .fireImmune()
                            .sized(1.9F, 1.7F)
                            .clientTrackingRange(10)
                            .build(new ResourceLocation(DivineRelics.MODID, "dreki").toString()));

    /** The ball of lightning that the Dreki spits, and the net it leaves on the ground. Clients let it fly by themselves. */
    public static final RegistryObject<EntityType<DrekiSpark>> DREKI_SPARK =
            ENTITY_TYPES.register("dreki_spark",
                    () -> EntityType.Builder.<DrekiSpark>of(DrekiSpark::new, MobCategory.MISC)
                            .noSave()
                            .noSummon()
                            .fireImmune()
                            .sized(0.5F, 0.5F)
                            .clientTrackingRange(8)
                            .updateInterval(20)
                            .build(new ResourceLocation(DivineRelics.MODID, "dreki_spark").toString()));

    public static final RegistryObject<EntityType<Sigrun>> SIGRUN =
            ENTITY_TYPES.register("sigrun",
                    () -> EntityType.Builder.of(Sigrun::new, MobCategory.MONSTER)
                            .fireImmune()
                            .sized(0.9F, 2.6F)
                            .clientTrackingRange(10)
                            .build(new ResourceLocation(DivineRelics.MODID, "sigrun").toString()));

    public static final RegistryObject<EntityType<Hrolf>> HROLF =
            ENTITY_TYPES.register("hrolf",
                    () -> EntityType.Builder.of(Hrolf::new, MobCategory.MONSTER)
                            .fireImmune()
                            .sized(1.0F, 3.0F)
                            .clientTrackingRange(10)
                            .build(new ResourceLocation(DivineRelics.MODID, "hrolf").toString()));

    /** One of King Hrolf's balls of fire. Clients let it fly by themselves. */
    public static final RegistryObject<EntityType<HrolfFire>> HROLF_FIRE =
            ENTITY_TYPES.register("hrolf_fire",
                    () -> EntityType.Builder.<HrolfFire>of(HrolfFire::new, MobCategory.MISC)
                            .noSave()
                            .noSummon()
                            .fireImmune()
                            .sized(0.7F, 0.7F)
                            .clientTrackingRange(8)
                            .updateInterval(20)
                            .build(new ResourceLocation(DivineRelics.MODID, "hrolf_fire").toString()));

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
