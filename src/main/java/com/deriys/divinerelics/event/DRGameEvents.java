package com.deriys.divinerelics.event;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.capabilities.DRCapabilities;
import com.deriys.divinerelics.capabilities.stuck_spears.StuckSpearsProvider;
import com.deriys.divinerelics.core.networking.DRMessages;
import com.deriys.divinerelics.core.networking.packets.CallLeviathanC2SPacket;
import com.deriys.divinerelics.core.networking.packets.CallMjolnirC2SPacket;
import com.deriys.divinerelics.core.networking.packets.StuckSpearsS2CPacket;
import com.deriys.divinerelics.effects.BifrostDodge;
import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback;
import com.deriys.divinerelics.thor.RedAttackDamage;
import com.deriys.divinerelics.entities.entity.RelicLightning;
import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.entities.entity.ThorShockwave;
import com.deriys.divinerelics.entities.entity.ThrownDraupnirSpear;
import com.deriys.divinerelics.entities.entity.ThrownMjolnir;
import com.deriys.divinerelics.flight.HammerDive;
import com.deriys.divinerelics.flight.HammerFlight;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.items.GuardianShield;
import com.deriys.divinerelics.items.ShieldParry;
import com.deriys.divinerelics.items.ShieldReactions;
import com.deriys.divinerelics.items.ShieldTiming;
import com.deriys.divinerelics.items.WeaponOwner;
import com.deriys.divinerelics.thor.ThorMusic;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityStruckByLightningEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.event.entity.living.ShieldBlockEvent;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.MissingMappingsEvent;

import java.util.Set;

/** What happens in the game, on the server and on the clients. The logic is in the features themselves. */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID)
public class DRGameEvents {

    // ---------------------------------------------------------------- attacks

    @SubscribeEvent
    public static void onAttack(LivingAttackEvent event) {
        LivingEntity victim = event.getEntity();
        Entity attacker = event.getSource().getEntity();
        Entity directAttacker = event.getSource().getDirectEntity();

        // Attacks that are always ignored come first, so that nobody dodges or parries them.
        if (WeaponOwner.spares(victim, attacker, directAttacker)) {
            event.setCanceled(true);
        } else if (!victim.getLevel().isClientSide && BifrostDodge.canDodge(victim, attacker, directAttacker)) {
            // Dodged, so it never reaches the shield, or the same attack would be dodged and parried at once.
            BifrostDodge.dodge(victim, attacker, victim.position().subtract(attacker.position()));
            event.setCanceled(true);
        } else if (victim instanceof Player player && !player.getLevel().isClientSide && ShieldParry.defend(player, event.getSource(), event.getAmount())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onProjectileImpact(ProjectileImpactEvent event) {
        BifrostDodge.letFlyPast(event);
    }

    /** Runs last, so it only sees potions that really break. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPotionBreaks(ProjectileImpactEvent event) {
        ShieldParry.onPotionBreaks(event);
    }

    @SubscribeEvent
    public static void onEffectApplied(MobEffectEvent.Applicable event) {
        ShieldParry.onEffectApplied(event);
    }

    @SubscribeEvent
    public static void onItemUse(LivingEntityUseItemEvent.Start event) {
        ShieldTiming.onRaise(event);
    }

    @SubscribeEvent
    public static void onShieldBlock(ShieldBlockEvent event) {
        LivingEntity entity = event.getEntity();
        if (event.getDamageSource() instanceof RedAttackDamage) {
            event.setCanceled(true); // the shield does not block, so all of the damage gets through
            return;
        }
        Entity attacker = event.getDamageSource().getDirectEntity();
        if (attacker instanceof ThrownMjolnir || attacker instanceof ThrownDraupnirSpear) {
            if (!(entity.getUseItem().getItem() instanceof GuardianShield)) {
                event.setCanceled(true);
            }
        }
    }

    /** Runs last, so it only sees blocks that really happen: Thor's attacks still push through those. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onShieldBlocked(ShieldBlockEvent event) {
        if (event.getBlockedDamage() > 0.0F) {
            boolean parried = ThorShieldKnockback.onShieldBlock(event.getEntity());
            if (event.getEntity() instanceof Player player) {
                if (parried) {
                    ShieldReactions.queueParryRelease(player);
                } else {
                    ShieldReactions.onBlocked(player, event.getDamageSource());
                }
            }
        }
    }

    @SubscribeEvent
    public static void onShockwaveBursts(ExplosionEvent.Detonate event) {
        if (event.getExplosion().getDamageSource().getDirectEntity() instanceof ThorShockwave wave) {
            event.getAffectedEntities().removeIf(wave::hasStruck);
        }
    }

    @SubscribeEvent
    public static void onLightningStrike(EntityStruckByLightningEvent event) {
        RelicLightning.strike(event);
    }

    // ---------------------------------------------------------------- players

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.player.level.isClientSide) {
            return;
        }
        if (event.phase == TickEvent.Phase.START) {
            HammerDive.track(event.player);
        } else {
            ShieldReactions.finishParry(event.player);
            ShieldReactions.finishAxe(event.player);
            ShieldTiming.track(event.player);
        }
    }

    @SubscribeEvent
    public static void onPlayerFall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            HammerDive.land(player, event);
        }
    }

    @SubscribeEvent
    public static void onItemPickup(EntityItemPickupEvent event) {
        ItemStack itemStack = event.getItem().getItem();
        CompoundTag tag = itemStack.getTag();
        if (tag != null && tag.isEmpty()) {
            // Repairs stacks that older versions tagged with an empty "{}" on pickup, which made them refuse to stack with identical
            // untagged items. Vanilla normalises empty tags to null as well.
            itemStack.setTag(null);
        }
        if (!WeaponOwner.claim(event.getEntity(), itemStack)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRightClickEmpty(PlayerInteractEvent.RightClickEmpty event) {
        callWeapons(event);
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        callWeapons(event);
    }

    /** With an empty hand: the thrown weapons come back, or a sneaking player goes to the hammer. */
    private static void callWeapons(PlayerInteractEvent event) {
        Player player = event.getEntity();
        // Both events fire once per hand, and the one for blocks also on the server, where sending to the server throws: on a
        // dedicated server no door, lever or chest could be used with an empty hand.
        if (player.getLevel().isClientSide && event.getHand() == InteractionHand.MAIN_HAND && player.getMainHandItem().isEmpty()) {
            DRMessages.sendToServer(new CallMjolnirC2SPacket(HammerFlight.holdsSneakKey(player)));
            DRMessages.sendToServer(new CallLeviathanC2SPacket());
        }
    }

    @SubscribeEvent
    public static void onPlayerDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof Player player) {
            ThorMusic.rememberDeath(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerCloned(PlayerEvent.Clone event) {
        DRCapabilities.carryOver(event.getOriginal(), event.getEntity());
        if (event.getEntity() instanceof ServerPlayer player) {
            if (event.isWasDeath()) {
                ThorMusic.afterRespawn(event.getOriginal(), player);
            } else { // back from the End
                ThorMusic.fallsSilent(player);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLogOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!event.getEntity().getLevel().isClientSide) {
            ThorMusic.fallsSilent(event.getEntity());
        }
    }

    /** After a crash nobody has logged out. */
    @SubscribeEvent
    public static void onPlayerLogIn(PlayerEvent.PlayerLoggedInEvent event) {
        ThorMusic.fallsSilent(event.getEntity());
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        ThorMusic.fallsSilent(event.getEntity());
    }

    // ---------------------------------------------------------------- creatures and saved worlds

    @SubscribeEvent
    public static void onAttachCapabilities(AttachCapabilitiesEvent<Entity> event) {
        DRCapabilities.attach(event);
    }

    @SubscribeEvent
    public static void onEntityJoinWorld(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof ThorEntity thor && !thor.level.isClientSide && !thor.isSummoningComplete()) {
            thor.beginSummoning();
        }
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof LivingEntity entity) {
            entity.getCapability(StuckSpearsProvider.STUCK_SPEARS).ifPresent(cap -> {
                // A client starts out without spears for a new entity, so there is only something to tell it if there are any.
                if (!cap.getSpears().isEmpty()) {
                    DRMessages.sendToPlayer(new StuckSpearsS2CPacket(entity.getId(), cap.getSpears()), (ServerPlayer) event.getEntity());
                }
            });
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        ThorShieldKnockback.forget();
        ShieldParry.forget();
    }

    private static final Set<String> REMOVED_PROFESSIONS = Set.of("brok_master", "sindri_master");
    /** Mjölnir's flight with Riptide, which is gone. */
    private static final String REMOVED_SOUND = "mjolnir_riptide";
    /** The Leviathan Axe no longer needs one. Whoever has made one gets back the steel it has cost. */
    private static final String REMOVED_HANDLE = "leviathan_handle";

    /**
     * Brok and Sindri were once villagers with their own professions. Vanilla handed those professions out to
     * random zombie villagers and to villagers taking some job sites, so they were removed. Saves still list them:
     * this drops them silently, and villagers or zombie villagers that had one simply become unemployed.
     */
    @SubscribeEvent
    public static void onMissingMappings(MissingMappingsEvent event) {
        for (MissingMappingsEvent.Mapping<VillagerProfession> mapping : event.getMappings(ForgeRegistries.Keys.VILLAGER_PROFESSIONS, DivineRelics.MODID)) {
            if (REMOVED_PROFESSIONS.contains(mapping.getKey().getPath())) {
                mapping.ignore();
            }
        }
        for (MissingMappingsEvent.Mapping<Item> mapping : event.getMappings(ForgeRegistries.Keys.ITEMS, DivineRelics.MODID)) {
            if (mapping.getKey().getPath().equals(REMOVED_HANDLE)) {
                mapping.remap(DRItems.PERFECT_ASGARDIAN_STEEL_INGOT.get());
            }
        }
        for (MissingMappingsEvent.Mapping<SoundEvent> mapping : event.getMappings(ForgeRegistries.Keys.SOUND_EVENTS, DivineRelics.MODID)) {
            if (mapping.getKey().getPath().equals(REMOVED_SOUND)) {
                mapping.ignore();
            }
        }
    }
}
