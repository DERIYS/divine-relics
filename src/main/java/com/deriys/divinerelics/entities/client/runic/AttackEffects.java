package com.deriys.divinerelics.entities.client.runic;

import com.deriys.divinerelics.runic.RunicAttack;
import com.deriys.divinerelics.runic.RunicEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;

/** What the runic attacks of one weapon look and sound like. */
@OnlyIn(Dist.CLIENT)
interface AttackEffects {
    /** @param time how many ticks ago the attack began */
    void tick(Performer performer, RunicAttack attack, int time);

    /** What is fixed to the weapon or the hands, in every frame. */
    void draw(Performer performer, RunicAttack attack, Canvas canvas, double time);

    /** Something that only the server knew. */
    void hear(Player player, RunicEvent event);

    /** The player at this computer is in another world now. Whoever still knew somebody from the old one would keep all of it in memory. */
    default void forget() {
    }

    /** Whom an event is about, if this client knows them. */
    @Nullable
    static LivingEntity target(Player player, RunicEvent event) {
        return event.target() >= 0 && player.level.getEntity(event.target()) instanceof LivingEntity target ? target : null;
    }

    /** Where it happens: in the middle of them, or else at the place the server has named. */
    static Vec3 middle(@Nullable LivingEntity target, RunicEvent event) {
        return target == null ? event.place() : Shapes.middle(target);
    }

    static AttackEffects of(RunicAttack.Weapon weapon) {
        return switch (weapon) {
            case LEVIATHAN_AXE -> AxeEffects.INSTANCE;
            case DRAUPNIR_SPEAR -> SpearEffects.INSTANCE;
            case BLADES_OF_CHAOS -> BladesEffects.INSTANCE;
            case MJOLNIR -> MjolnirEffects.INSTANCE;
        };
    }

    static AttackEffects of(RunicEvent.Kind kind) {
        return switch (kind) {
            case FROZEN, BEAM_MEETS, BEAM_HITS, BEAM_BLAST, CRESCENT_HITS, ICE_GROWS, MORE_ICE_GROWS, SPIKE_BURSTS, ANVIL_HITS, ANVIL_WAVE_HITS, STORM_HITS, GUST_HITS -> AxeEffects.INSTANCE;
            case LUNGE_HITS, STAB_HITS, LAST_THRUST_HITS, AREA, AREA_STAYS, SPEAR_FALLS, SPEAR_HITS, WHIRLWIND, WHIRLWIND_IS_AT, WHIRL_HITS -> SpearEffects.INSTANCE;
            case CYCLONE_HITS, FLARE_FLIES, FLARE_BITES, FLARE_BURSTS, PIECE_FLIES, STONE_RISES, STONE_FALLS, BLADES_TEAR -> BladesEffects.INSTANCE;
            case BOLT_HITS, BOLT_STRIKES, RIFT_RUNS, RIFT_HITS, HUNT_FLIES, HUNT_HITS, STAR_AREA, STAR_FALLS, STAR_HITS, CLAP_HITS, CLAP_ECHOES, EYE_HITS -> MjolnirEffects.INSTANCE;
        };
    }
}
