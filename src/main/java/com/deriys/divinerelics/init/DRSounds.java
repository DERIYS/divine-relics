package com.deriys.divinerelics.init;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.miniboss.BossSounds;
import com.deriys.divinerelics.sound.RelicSound;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class DRSounds {

    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, DivineRelics.MODID);

    public static final RegistryObject<SoundEvent> DRAUGR_ATTACK =
            registerSoundEvent("draugr_attack");
    public static final RegistryObject<SoundEvent> DRAUGR_AMBIENT_1 =
            registerSoundEvent("draugr_ambient_1");
    public static final RegistryObject<SoundEvent> DRAUGR_AMBIENT_2 =
            registerSoundEvent("draugr_ambient_2");
    public static final RegistryObject<SoundEvent> DRAUGR_AMBIENT_3 =
            registerSoundEvent("draugr_ambient_3");
    public static final RegistryObject<SoundEvent> DRAUGR_BLOW =
            registerSoundEvent("draugr_blow");
    public static final RegistryObject<SoundEvent> DRAUGR_HURT =
            registerSoundEvent("draugr_hurt");
    public static final RegistryObject<SoundEvent> DRAUGR_DEATH =
            registerSoundEvent("draugr_death");
    public static final RegistryObject<SoundEvent> DRAUGR_STEP =
            registerSoundEvent("draugr_step");

    public static final RegistryObject<SoundEvent> HEL_WALKER_ATTACK_1 =
            registerSoundEvent("hel_walker_attack_1");
    public static final RegistryObject<SoundEvent> HEL_WALKER_ATTACK_2 =
            registerSoundEvent("hel_walker_attack_2");
    public static final RegistryObject<SoundEvent> HEL_WALKER_ATTACK_3 =
            registerSoundEvent("hel_walker_attack_3");

    public static final RegistryObject<SoundEvent> HEL_WALKER_AMBIENT_1 =
            registerSoundEvent("hel_walker_ambient_1");
    public static final RegistryObject<SoundEvent> HEL_WALKER_AMBIENT_2 =
            registerSoundEvent("hel_walker_ambient_2");
    public static final RegistryObject<SoundEvent> HEL_WALKER_AMBIENT_3 =
            registerSoundEvent("hel_walker_ambient_3");
    public static final RegistryObject<SoundEvent> HEL_WALKER_AMBIENT_4 =
            registerSoundEvent("hel_walker_ambient_4");
    public static final RegistryObject<SoundEvent> HEL_WALKER_AMBIENT_5 =
            registerSoundEvent("hel_walker_ambient_5");
    public static final RegistryObject<SoundEvent> HEL_WALKER_AMBIENT_6 =
            registerSoundEvent("hel_walker_ambient_6");

    public static final RegistryObject<SoundEvent> HEL_WALKER_HIT_1 =
            registerSoundEvent("hel_walker_hit_1");
    public static final RegistryObject<SoundEvent> HEL_WALKER_HIT_2 =
            registerSoundEvent("hel_walker_hit_2");
    public static final RegistryObject<SoundEvent> HEL_WALKER_HIT_3 =
            registerSoundEvent("hel_walker_hit_3");
    public static final RegistryObject<SoundEvent> HEL_WALKER_HIT_4 =
            registerSoundEvent("hel_walker_hit_4");
    public static final RegistryObject<SoundEvent> HEL_WALKER_HIT_5 =
            registerSoundEvent("hel_walker_hit_5");
    public static final RegistryObject<SoundEvent> HEL_WALKER_BLOW =
            registerSoundEvent("hel_walker_blow");
    public static final RegistryObject<SoundEvent> HEL_WALKER_DEATH =
            registerSoundEvent("hel_walker_death");
    public static final RegistryObject<SoundEvent> HEL_WALKER_STEP =
            registerSoundEvent("hel_walker_step");

    public static final RegistryObject<SoundEvent> THOR_FIGHT_MUSIC =
            registerSoundEvent("thor_fight_music");
    public static final RegistryObject<SoundEvent> THOR_FIGHT_MUSIC_LOOP =
            registerSoundEvent("thor_fight_music_loop");
    public static final RegistryObject<SoundEvent> THOR_MELEE_ATTACK =
            registerSoundEvent("thor_melee_attack");
    public static final RegistryObject<SoundEvent> THOR_LEG_ATTACK =
            registerSoundEvent("thor_leg_attack");
    public static final RegistryObject<SoundEvent> THOR_CLAP_ATTACK =
            registerSoundEvent("thor_clap_attack");
    public static final RegistryObject<SoundEvent> THOR_GROUND_ATTACK =
            registerSoundEvent("thor_ground_attack");
    /** Its four strikes are heard 1.33, 1.87, 2.38 and 2.90 seconds after it starts, and the attack is built around that. */
    public static final RegistryObject<SoundEvent> THOR_LIGHTNING_ATTACK =
            registerSoundEvent("thor_lightning_attack");
    /** The wave breaks loose 1.25 seconds after it starts, exactly when it does in the attack. */
    public static final RegistryObject<SoundEvent> THOR_SHOCKWAVE_ATTACK =
            registerSoundEvent("thor_mjolnir_shockwave_attack");
    /** The hammer leaves his hand 1.2 seconds after it starts. */
    public static final RegistryObject<SoundEvent> THOR_MJOLNIR_THROW_ATTACK =
            registerSoundEvent("thor_mjolnir_throw_attack");
    public static final RegistryObject<SoundEvent> THOR_AMBIENT_1 =
            registerSoundEvent("thor_ambient_1");
    public static final RegistryObject<SoundEvent> THOR_AMBIENT_2 =
            registerSoundEvent("thor_ambient_2");
    public static final RegistryObject<SoundEvent> THOR_AMBIENT_3 =
            registerSoundEvent("thor_ambient_3");
    public static final RegistryObject<SoundEvent> THOR_AMBIENT_4 =
            registerSoundEvent("thor_ambient_4");
    public static final RegistryObject<SoundEvent> THOR_AMBIENT_5 =
            registerSoundEvent("thor_ambient_5");
    public static final RegistryObject<SoundEvent> THOR_AMBIENT_6 =
            registerSoundEvent("thor_ambient_6");
    public static final RegistryObject<SoundEvent> THOR_AMBIENT_7 =
            registerSoundEvent("thor_ambient_7");
    public static final RegistryObject<SoundEvent> THOR_AMBIENT_8 =
            registerSoundEvent("thor_ambient_8");
    public static final RegistryObject<SoundEvent> THOR_AMBIENT_9 =
            registerSoundEvent("thor_ambient_9");
    public static final RegistryObject<SoundEvent> THOR_AMBIENT_DUMBASS =
            registerSoundEvent("thor_ambient_dumbass");
    public static final RegistryObject<SoundEvent> THOR_DEATH_SOUND =
            registerSoundEvent("thor_death_sound");

    public static final RegistryObject<SoundEvent> MOTOSIGNIR_SOUND_WAVE =
            registerSoundEvent("motosignir_sound_wave");

    public static final RegistryObject<SoundEvent> DRAUPNIR_SPEAR_THROWING =
            registerSoundEvent("draupnir_spear_throwing");
    public static final RegistryObject<SoundEvent> DRAUPNIR_SPEAR_LANDING =
            registerSoundEvent("draupnir_spear_landing", 32);
    public static final RegistryObject<SoundEvent> DRAUPNIR_SPEAR_HIT =
            registerSoundEvent("draupnir_spear_hit");
    public static final RegistryObject<SoundEvent> DRAUPNIR_SPEAR_EXPLOSION_HIT =
            registerSoundEvent("draupnir_spear_explosion_hit");
    public static final RegistryObject<SoundEvent> DRAUPNIR_SPEAR_EXPLOSION =
            registerSoundEvent("draupnir_spear_explosion");

    public static final RegistryObject<SoundEvent> MJOLNIR_THROWING =
            registerSoundEvent("mjolnir_throw");
    public static final RegistryObject<SoundEvent> MJOLNIR_IMPACT =
            registerSoundEvent("mjolnir_ground_impact", 250);
    public static final RegistryObject<SoundEvent> MJOLNIR_RETURN =
            registerSoundEvent("mjolnir_return");
    public static final RegistryObject<SoundEvent> MJOLNIR_PIERCE =
            registerSoundEvent("mjolnir_pierce");
    public static final RegistryObject<SoundEvent> MJOLNIR_THUNDER =
            registerSoundEvent("mjolnir_thunder", 250);

    public static final RegistryObject<SoundEvent> GUARDIAN_SHIELD_OPEN =
            registerSoundEvent("guardian_shield_open");
    public static final RegistryObject<SoundEvent> GUARDIAN_SHIELD_PARRY =
            registerSoundEvent("guardian_shield_parry");

    public static final RegistryObject<SoundEvent> LEVIATHAN_AXE_IMPACT =
            registerSoundEvent("leviathan_ground_impact", 250);
    public static final RegistryObject<SoundEvent> LEVIATHAN_AXE_PIERCE =
            registerSoundEvent("leviathan_pierce");
    public static final RegistryObject<SoundEvent> LEVIATHAN_AXE_RETURN =
            registerSoundEvent("leviathan_return");
    public static final RegistryObject<SoundEvent> LEVIATHAN_AXE_THROW =
            registerSoundEvent("leviathan_throw");
    /** The called axe lands in the hand. */
    public static final RegistryObject<SoundEvent> LEVIATHAN_AXE_CATCH =
            registerSoundEvent("leviathan_catch");

    public static final RegistryObject<SoundEvent> HARMONY =
            registerSoundEvent("harmony");

    public static final RegistryObject<SoundEvent> SCAPE_THEME =
            registerSoundEvent("scape_theme");

    /** A Mystic Gateway builds itself up. The blows of its stones come on top of it, one by one. */
    public static final RegistryObject<SoundEvent> MYSTIC_GATEWAY_ASSEMBLE = registerSoundEvent("mystic_gateway_assemble");
    public static final RegistryObject<SoundEvent> MYSTIC_GATEWAY_DISASSEMBLE = registerSoundEvent("mystic_gateway_disassemble");
    public static final RegistryObject<SoundEvent> MYSTIC_GATEWAY_STONE = registerSoundEvent("mystic_gateway_stone");
    public static final RegistryObject<SoundEvent> MYSTIC_GATEWAY_REFUSE = registerSoundEvent("mystic_gateway_refuse");
    public static final RegistryObject<SoundEvent> MYSTIC_GATEWAY_OPEN = registerSoundEvent("mystic_gateway_open");
    public static final RegistryObject<SoundEvent> MYSTIC_GATEWAY_PASS = registerSoundEvent("mystic_gateway_pass");
    /** The hum of one that stands, and of its open door. */
    public static final RegistryObject<SoundEvent> MYSTIC_GATEWAY_LOOP = registerSoundEvent("mystic_gateway_loop");
    public static final RegistryObject<SoundEvent> MYSTIC_GATEWAY_OPEN_LOOP = registerSoundEvent("mystic_gateway_open_loop");

    public static RegistryObject<SoundEvent> registerSoundEvent(String name) {
        return SOUND_EVENTS.register(name, () -> new SoundEvent(new ResourceLocation(DivineRelics.MODID, name)));
    }

    /** @param reach how many blocks away players are told about it, whatever its volume is */
    public static RegistryObject<SoundEvent> registerSoundEvent(String name, int reach) {
        return SOUND_EVENTS.register(name, () -> new SoundEvent(new ResourceLocation(DivineRelics.MODID, name), reach));
    }

    public static void register(IEventBus eventBus) {
        BossSounds.register();
        RelicSound.register();
        SOUND_EVENTS.register(eventBus);
    }
}
