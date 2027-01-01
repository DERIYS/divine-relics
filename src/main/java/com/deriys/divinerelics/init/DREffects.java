package com.deriys.divinerelics.init;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.effects.BifrostProtection;
import com.deriys.divinerelics.effects.Rage;
import com.deriys.divinerelics.effects.Zapped;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class DREffects {

    public static DeferredRegister<MobEffect> MOB_EFFECTS
            = DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, DivineRelics.MODID);

    public static RegistryObject<MobEffect> BIFROST_PROTECTION = MOB_EFFECTS.register("bifrost_protection",
            () -> new BifrostProtection(MobEffectCategory.BENEFICIAL, 10439102));

    /** Struck by the lightning in one of Thor's red circles: cannot move for a moment. */
    public static RegistryObject<MobEffect> ZAPPED = MOB_EFFECTS.register("zapped",
            () -> new Zapped(MobEffectCategory.HARMFUL, 0x4CB4F6));

    /** See {@link com.deriys.divinerelics.progression.reward.BerserkersWrath}. */
    public static RegistryObject<MobEffect> BERSERKERS_WRATH = MOB_EFFECTS.register("berserkers_wrath",
            () -> new Rage(MobEffectCategory.BENEFICIAL, 0xBD2420));

    public static void register(IEventBus eventBus) {
        MOB_EFFECTS.register(eventBus);
    }
}
