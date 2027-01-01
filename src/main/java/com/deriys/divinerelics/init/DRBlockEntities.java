package com.deriys.divinerelics.init;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.boss.hrolf.grave.HrolfGraveEntity;
import com.deriys.divinerelics.miniboss.spot.BossSpotEntity;
import com.deriys.divinerelics.progression.crater.CrystalEntity;
import com.deriys.divinerelics.progression.find.FindEntity;

import com.deriys.divinerelics.gateway.MysticGatewayEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** The blocks that know more than their state. */
public class DRBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, DivineRelics.MODID);

    public static final RegistryObject<BlockEntityType<HrolfGraveEntity>> HROLF_GRAVE = BLOCK_ENTITIES.register("hrolf_grave",
            () -> BlockEntityType.Builder.of(HrolfGraveEntity::new, DRBlocks.HROLF_GRAVE.get()).build(null));

    public static final RegistryObject<BlockEntityType<BossSpotEntity>> BOSS_SPOT = BLOCK_ENTITIES.register("boss_spot",
            () -> BlockEntityType.Builder.of(BossSpotEntity::new, DRBlocks.BOSS_SPOT.get()).build(null));

    public static final RegistryObject<BlockEntityType<MysticGatewayEntity>> MYSTIC_GATEWAY = BLOCK_ENTITIES.register("mystic_gateway",
            () -> BlockEntityType.Builder.of(MysticGatewayEntity::new, DRBlocks.MYSTIC_GATEWAY.get()).build(null));

    public static final RegistryObject<BlockEntityType<FindEntity>> FIND = BLOCK_ENTITIES.register("find",
            () -> BlockEntityType.Builder.of(FindEntity::new, DRBlocks.FIND.get()).build(null));

    public static final RegistryObject<BlockEntityType<CrystalEntity>> BIFROST_CRYSTAL = BLOCK_ENTITIES.register("bifrost_crystal",
            () -> BlockEntityType.Builder.of(CrystalEntity::new, DRBlocks.BIFROST_CRYSTAL.get()).build(null));

    public static void register(IEventBus eventBus) {
        BLOCK_ENTITIES.register(eventBus);
    }
}
