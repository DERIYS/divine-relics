package com.deriys.divinerelics.runic;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.blades.BladesFight;
import com.deriys.divinerelics.blades.BladesServer;
import com.deriys.divinerelics.core.networking.DRMessages;
import com.deriys.divinerelics.core.networking.packets.RunicActionS2CPacket;
import com.deriys.divinerelics.core.networking.packets.RunicRestS2CPacket;
import com.deriys.divinerelics.core.networking.packets.ThorKnockbackS2CPacket;
import com.deriys.divinerelics.effects.Zapped;
import com.deriys.divinerelics.flight.HammerFlight;
import com.deriys.divinerelics.leviathan.IcedLegs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** The server's side of the runic attacks: it checks what the players' clients say, and lets the attacks do their work. */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID)
public final class RunicServer {
    /** The messages of a client do not come at an even pace. This many ticks early is all right. */
    private static final int LEEWAY = 6;
    /** Nor does a server always keep up with the clock: this part of a long rest may still be left. */
    private static final int SLOW_SERVER = 20;
    /** Their waiting times go on while somebody is dead, in another world or not here at all. */
    private static final Map<UUID, RunicServer> PLAYERS = new HashMap<>();

    private final RunicFight fight = new RunicFight();
    @Nullable
    private Strike strike;
    /** How this player moved right before an explosion pushed them in the middle of a runic attack, until they move the next time. */
    @Nullable
    private Vec3 beforeExplosion;
    /** The tick of the server in which this was counted last. */
    private int lastTick = -1;

    private RunicServer() {
    }

    /** What the runes of a player are doing, or {@code null} if they never used them. */
    @Nullable
    public static RunicFight of(Player player) {
        RunicServer runes = PLAYERS.get(player.getUUID());
        return runes == null ? null : runes.fight;
    }

    /** Whether a runic attack holds this player right now, so that they can do nothing else. Their own game may be a moment ahead. */
    private static boolean isBusy(Player player) {
        RunicFight fight = of(player);
        return fight != null && fight.act() != null && !fight.act().isFree(LEEWAY);
    }

    /** How much of a push somebody takes: only a little while a runic attack holds them, because then they stand firm. */
    public static double pushed(LivingEntity target) {
        RunicFight fight = target instanceof Player player && !player.level.isClientSide ? of(player) : null;
        return fight != null && fight.act() != null && fight.act().holdsFeet() ? RunicSettings.PUSHED.get() : 1.0D;
    }

    /** Minecraft's own pushes. */
    @SubscribeEvent
    public static void onKnockBack(LivingKnockBackEvent event) {
        event.setStrength(event.getStrength() * (float) pushed(event.getEntity()));
    }

    /** Nobody can change how hard an explosion pushes. So whoever stands firm is told right afterwards how fast they really are. */
    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate event) {
        for (Entity entity : event.getAffectedEntities()) {
            if (entity instanceof ServerPlayer player && pushed(player) < 1.0D && PLAYERS.get(player.getUUID()).beforeExplosion == null) {
                PLAYERS.get(player.getUUID()).beforeExplosion = player.getDeltaMovement();
            }
        }
    }

    private void standFirm(ServerPlayer player) {
        Vec3 push = player.getDeltaMovement().subtract(this.beforeExplosion);
        if (push.lengthSqr() > 0.0D) { // not behind a wall
            player.setDeltaMovement(this.beforeExplosion.add(push.scale(RunicSettings.PUSHED.get())));
            DRMessages.sendToPlayer(new ThorKnockbackS2CPacket(player.getDeltaMovement()), player);
        }
        this.beforeExplosion = null;
    }

    // ---------------------------------------------------------------- what the players' clients say

    public static void handle(ServerPlayer player, RunicAction action) {
        RunicServer runes = PLAYERS.computeIfAbsent(player.getUUID(), key -> new RunicServer());
        if (!runes.allows(player, action)) {
            runes.stop(player);
            return;
        }
        if (action.type() == RunicAction.Type.BEGIN) {
            runes.finish();
        }
        runes.fight.follow(action, player.getYRot());
        if (action.type() == RunicAction.Type.BEGIN) {
            runes.strike = action.attack().newStrike();
            runes.strike.begin(player, runes.fight.act());
            BladesServer.perform(player, runes.fight.act());
        }
        DRMessages.sendToTrackingEntity(new RunicActionS2CPacket(player.getId(), action), player); // their own client has begun already
    }

    private boolean allows(ServerPlayer player, RunicAction action) {
        RunicAct act = this.fight.act();
        return switch (action.type()) {
            case BEGIN -> {
                RunicAttack attack = action.attack();
                BladesFight blades = BladesServer.of(player);
                yield canUse(player) && attack == Runes.in(player.getMainHandItem(), attack.heavy) && this.fight.wait(attack) <= Math.max(LEEWAY, this.fight.wholeWait(attack) / SLOW_SERVER)
                        && (act == null || act.isFree(LEEWAY)) && (blades == null || blades.isReadyForRunes(LEEWAY));
            }
            case LET_GO -> act != null && act.attack() == RunicAttack.WRATH_OF_THE_FROST_ANCIENT && act.time() >= RunicAct.BEAM_MAY_END - LEEWAY;
            case RESET -> false;
        };
    }

    /** The last things an attack does come right before it lets go of the player. Whoever is a moment ahead of the server and goes on at once must not lose them. */
    private void finish() {
        RunicAct act = this.fight.act();
        while (act != null && this.strike != null && !act.isFree()) {
            act.tick(act.yaw());
            this.strike.tick((int) act.time());
        }
        this.strike = null;
    }

    /** Whether a player is able to use a runic attack at all. */
    public static boolean canUse(Player player) {
        return player.isAlive() && !player.isSpectator() && !player.isUsingItem() && !player.isPassenger() && !player.isSleeping() && !player.isFallFlying() && !Zapped.holds(player) && !Frozen.isFrozen(player) && !IcedLegs.hold(player)
                && !HammerFlight.carries(player);
    }

    /** A player puts another rune into the weapon they hold. */
    public static void choose(ServerPlayer player, RunicAttack attack) {
        ItemStack stack = player.getMainHandItem();
        if (!isBusy(player)) {
            Runes.put(stack, attack);
        }
    }

    // ---------------------------------------------------------------- every tick

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        RunicServer runes = event.player instanceof ServerPlayer ? PLAYERS.get(event.player.getUUID()) : null;
        if (runes != null && event.phase == TickEvent.Phase.END) {
            runes.tick((ServerPlayer) event.player);
        } else if (runes != null && runes.beforeExplosion != null) { // before they move
            runes.standFirm((ServerPlayer) event.player);
        }
    }

    private void tick(ServerPlayer player) {
        int now = player.server.getTickCount();
        this.fight.passes(this.lastTick < 0 ? 0 : now - this.lastTick - 1);
        this.lastTick = now;
        RunicAct act = this.fight.act();
        if (act != null && this.strike != null && this.strike.isOver(player)) {
            this.stop(player);
        } else if (act != null && (RunicAttack.Weapon.of(player.getMainHandItem()) != act.attack().weapon || !player.isAlive())) {
            if (act.isFree(LEEWAY)) {
                this.finish();
            }
            this.stop(player);
        }
        act = this.fight.act(); // it may be over after this tick, but its last moments still count
        this.fight.tick(player.getYRot());
        if (act != null && this.strike != null && act.time() > act.before()) {
            this.strike.tick((int) act.time());
        }
        if (this.fight.act() == null) {
            this.strike = null;
        }
        if (this.fight.hasRestChanged()) {
            this.tellRest(player);
        }
    }

    /** Nothing goes on any more. An attack that has begun has to rest all the same. */
    private void stop(ServerPlayer player) {
        this.fight.cancel();
        this.strike = null;
        DRMessages.sendToTrackingEntityAndSelf(new RunicActionS2CPacket(player.getId(), RunicAction.RESET), player);
        this.tellRest(player);
    }

    private void tellRest(ServerPlayer player) {
        DRMessages.sendToPlayer(new RunicRestS2CPacket(this.fight.rests()), player);
    }

    /** No ordinary blow in between. */
    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        if (!event.getEntity().level.isClientSide && isBusy(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    /** No shield, no throwing and no eating either. The client asks for itself, see RunicClient. */
    @SubscribeEvent
    public static void onUse(LivingEntityUseItemEvent.Start event) {
        if (!event.getEntity().level.isClientSide && event.getEntity() instanceof Player player && isBusy(player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRightClick(PlayerInteractEvent.RightClickItem event) {
        if (!event.getLevel().isClientSide && isBusy(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    // ---------------------------------------------------------------- coming and going

    /** The player's client has a new player now, who does not know how long the attacks still have to rest. */
    private static void comesBack(Player player) {
        RunicServer runes = PLAYERS.get(player.getUUID());
        if (runes != null && player instanceof ServerPlayer here) {
            runes.fight.cancel();
            runes.strike = null;
            runes.fight.passes(runes.lastTick < 0 ? 0 : here.server.getTickCount() - runes.lastTick);
            runes.lastTick = here.server.getTickCount();
            runes.tellRest(here);
        }
    }

    @SubscribeEvent
    public static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        RunicServer runes = PLAYERS.get(event.getEntity().getUUID());
        if (runes != null) { // only the waiting times are remembered
            runes.fight.cancel();
            runes.strike = null;
        }
    }

    @SubscribeEvent
    public static void onLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        comesBack(event.getEntity());
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        comesBack(event.getEntity());
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        comesBack(event.getEntity());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        PLAYERS.clear();
    }
}
