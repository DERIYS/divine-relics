package com.deriys.divinerelics.flight;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.capabilities.mjolnir.MjolnirBindingProvider;
import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.core.networking.DRMessages;
import com.deriys.divinerelics.core.networking.packets.HammerFlightS2CPacket;
import com.deriys.divinerelics.sound.RelicSound;
import com.deriys.divinerelics.entities.entity.ThrownMjolnir;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.items.Mjolnir;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.event.entity.player.PlayerFlyableFallEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

import javax.annotation.Nullable;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * How a player flies with Mjölnir.
 * <ul>
 * <li>{@link Kind#PULL}: a thrown hammer pulls its owner along until they catch it.</li>
 * <li>{@link Kind#SAIL}: it pulls no more. The owner goes on by inertia until they land.</li>
 * <li>{@link Kind#DIVE}: down to where the owner looks, hammer first.</li>
 * </ul>
 * Players are moved by their own client. The server decides when a flight begins and tells everybody who can see it. From then on each
 * side works out the same movement for itself: the rider's client to move, the server to know what to expect, the others to draw it.
 * <p>
 * The flight ends when the rider's client says that they stand on the ground. The server is ahead of it by a step of up to three blocks: it
 * must not believe its own calculation. It would show the landing too early, and Minecraft would not let somebody who sneaks and seems to
 * stand on an edge go any farther: it would put them back into the air.
 */
@Mod.EventBusSubscriber(modid = DivineRelics.MODID)
public final class HammerFlight {
    public enum Kind {PULL, SAIL, DIVE}

    private static final double CATCH_DISTANCE = 2.2D;
    /** This much farther away one can still get hold of a hammer that is stuck. */
    private static final double STUCK_REACH = 0.6D;
    /** The blocks this close to a stuck hammer stay whole: they hold it, and its owner climbs up on them. */
    private static final double SPARED_AROUND_HAMMER = 3.2D;
    private static final int LONGEST_PULL = 200;
    /** Farther than this, in blocks, nobody is pulled in one tick. */
    private static final double LONGEST_STEP = 4.5D;
    /** Whoever has been pulled to the hammer and catches it in the air may throw it again, until they have been pulled this often. */
    private static final int PULLS_IN_A_ROW = 2;
    /** Up to how many blocks above a stuck hammer its owner can still get onto the ledge. */
    private static final int HIGHEST_CLIMB = 4;
    /** Air slows players down sideways by 9 percent per tick. Behind the hammer it is less, or its speed would be gone at once. */
    private static final double SAIL_DRAG = 0.965D / 0.91D;
    private static final double SAIL_MIN_SPEED = 0.35D;
    /** Whoever is pulled through a hill crashes into blocks in every tick. One hears it only this often. */
    private static final int BETWEEN_CRASHES = 6;

    /** Integrated servers share all static fields with the client, but run on another thread. */
    private static final Map<Player, HammerFlight> ON_SERVER = new WeakHashMap<>();
    private static final Map<Player, HammerFlight> ON_CLIENT = new WeakHashMap<>();
    /** Until when, in game time, a player who was pulled has to rest. Another pull before that is the second one in a row. */
    private static final Map<Player, Long> RESTING = new WeakHashMap<>();
    @Nullable
    private static Field floatingTicks;

    private Kind kind;
    private int age;
    private final int duration;
    private Vec3 heading;
    private final int hammerId;
    private boolean hammerStuck;
    private Vec3 hammerPlace = Vec3.ZERO;
    private Vec3 hammerMotion = Vec3.ZERO;
    /** How often the player has been pulled since they last stood on the ground. */
    private int pulls;
    private boolean sneaking = true;
    /** The player's own game: the sneak key is still down since the pull, see {@link #letsSneak}. */
    private boolean sneakKeyUsedUp;
    private Vec3 before = Vec3.ZERO;
    /** Server: whether the player stands on the ground, as their own client says. */
    private boolean standing;
    /** Server: how fast the player comes down. */
    private final HammerLanding landing = new HammerLanding();
    /** The speed of the pull or the dive. Minecraft's air drag slows the player's own movement down after every tick, which must not add up. */
    private Vec3 momentum;
    /** Pushes the player over the edge above the hammer, for this many more ticks. */
    private Vec3 climbing = Vec3.ZERO;
    private int climbingTicks;
    /** Server: when one has heard them crash through blocks the last time. */
    private int lastCrash = -BETWEEN_CRASHES;
    /** The player let go of the hammer in a dive. Now they fall like everybody else, until they dive again. */
    private boolean fallsAsUsual;
    /** The player's own game: which blocks it has taken away before the server did, and the way of the last step on which it did so. */
    private final LongSet cleared = new LongOpenHashSet();
    private Vec3 clearedWay = Vec3.ZERO;
    /** Server: how far the player's own game is behind. */
    private final PullDelay delay = new PullDelay();
    /** Server: whether the pull gets the player anywhere. */
    private final PullProgress progress = new PullProgress();
    /** Server: how many blocks have burst in this tick. */
    private final int[] bursts = new int[1];
    /** Server: the player's own game says that the pull is over. */
    private boolean overThere;
    /** Server: how many ticks this flight has lasted here, and of how many the player's own game has told. */
    private int ticksHere;
    private int ticksThere;

    private HammerFlight(Kind kind, int duration, Vec3 heading, int hammerId) {
        this.kind = kind;
        this.duration = duration;
        this.heading = heading;
        this.hammerId = hammerId;
    }

    private static Map<Player, HammerFlight> flights(Player player) {
        return player.level.isClientSide ? ON_CLIENT : ON_SERVER;
    }

    /** {@code null} while the player is not flying with the hammer. */
    @Nullable
    public static HammerFlight of(Player player) {
        return flights(player).get(player);
    }

    public Kind kind() {
        return this.kind;
    }

    public int age() {
        return this.age;
    }

    /** Where the flight goes, one block long. */
    public Vec3 heading() {
        return this.heading;
    }

    /** Whether the player hangs on the hammer, or has not come down again since. */
    public static boolean carries(Player player) {
        HammerFlight flight = of(player);
        return flight != null && (flight.isPowered() || !player.isOnGround());
    }

    /** Whether the hammer pulls this player along right now. */
    public static boolean isPulled(Player player) {
        HammerFlight flight = of(player);
        return flight != null && flight.isPowered();
    }

    /** Whether the hammer drags its rider through the air right now. */
    public boolean isPowered() {
        return this.kind == Kind.PULL;
    }

    // ---------------------------------------------------------------- how a flight begins, on the server

    /**
     * Pulls the player to their thrown hammer, wherever it flies or sticks.
     *
     * @return whether there is a hammer that could do so; the click has another meaning otherwise
     */
    public static boolean pullToHammer(ServerPlayer player) {
        ThrownMjolnir nearest = null;
        for (ThrownMjolnir hammer : thrownHammers(player)) {
            if (!hammer.isCalled() && !hammer.relaxed && (nearest == null || hammer.distanceToSqr(player) < nearest.distanceToSqr(player))) {
                nearest = hammer;
            }
        }
        if (nearest == null) {
            return false;
        }
        HammerFlight now = of(player);
        if (now != null && now.kind == Kind.PULL || player.isPassenger() || player.isFallFlying() || player.getAbilities().flying) {
            return true;
        }
        int earlier = now != null ? now.pulls : isResting(player) ? 1 : 0;
        startPull(player, nearest.position().subtract(player.position()).normalize(), nearest).pulls = earlier + 1;
        play(player, RelicSound.MJOLNIR_PULL_START, 1.0F);
        return true;
    }

    private static void play(ServerPlayer player, RelicSound sound, float volume) {
        player.level.playSound(null, player, sound.get(), SoundSource.PLAYERS, volume, 1.0F);
    }

    private static List<ThrownMjolnir> thrownHammers(ServerPlayer player) {
        List<ThrownMjolnir> hammers = new ArrayList<>();
        player.getCapability(MjolnirBindingProvider.MJOLNIR_BINDING).ifPresent(binding -> {
            for (String id : binding.getAll()) {
                if (((ServerLevel) player.level).getEntity(UUID.fromString(id)) instanceof ThrownMjolnir hammer && hammer.getOwner() == player) {
                    hammers.add(hammer);
                }
            }
        });
        return hammers;
    }

    /** The mark on the hammer: whoever holds it does not hurt themselves when they land, and a dive with it strikes the ground. */
    private static void carry(ServerPlayer player, ItemStack stack) {
        if (stack.getItem() instanceof Mjolnir mjolnir) {
            mjolnir.setRiptideFlying(stack, true);
        }
        player.fallDistance = 0.0F;
    }

    /** The hammer comes back into the hand of an owner who is still in the air after a flight: it carries them again. */
    public static void caughtOnTheWay(ServerPlayer owner) {
        if (of(owner) != null && !owner.isOnGround()) {
            carry(owner, owner.getMainHandItem());
        }
    }

    private static HammerFlight startPull(ServerPlayer player, Vec3 heading, ThrownMjolnir hammer) {
        HammerFlight flight = new HammerFlight(Kind.PULL, LONGEST_PULL, heading, hammer.getId());
        HammerFlight before = ON_SERVER.put(player, flight);
        flight.pulls = before == null ? 0 : before.pulls;
        Vec3 motion = hammer.bounce().isFlying() ? Vec3.ZERO : hammer.getDeltaMovement(); // it comes down close to where it is
        DRMessages.sendToTrackingEntityAndSelf(new HammerFlightS2CPacket(player.getId(), Kind.PULL, LONGEST_PULL, heading, hammer.getId(), hammer.position(), motion), player);
        return flight;
    }

    /** On the clients: a player begins to fly, or a pull is over. */
    public static void hear(Player player, Kind kind, int duration, Vec3 heading, int hammerId, Vec3 hammerPlace, Vec3 hammerMotion) {
        if (kind == Kind.SAIL) {
            HammerFlight flight = of(player);
            if (flight != null && flight.kind == Kind.PULL) {
                flight.hammerPlace = hammerPlace;
                flight.hammerStuck = duration > 0;
                Vec3 movement = flight.letGo(player);
                if (player.isLocalPlayer()) {
                    player.setDeltaMovement(movement);
                }
            }
            return;
        }
        HammerFlight flight = new HammerFlight(kind, duration, heading, hammerId);
        flight.hammerPlace = hammerPlace;
        flight.hammerMotion = hammerMotion;
        flights(player).put(player, flight);
        ThrownMjolnir hammer = flight.hammer(player);
        if (hammer != null && hammer.isStuck()) {
            hammer.setPos(hammerPlace); // if this game has it somewhere else, the player would wait for it there
        }
    }

    // ---------------------------------------------------------------- between the player's own game and the server

    /**
     * The player's own game: whether the sneak key counts. Minecraft holds whoever sneaks back at every edge, also if a hammer pulls them over it, and the server and their
     * own game see that edge in different places: the server put them back in every tick, and they hung there. So the key with which they began the pull is used up. It
     * counts again when they have let go of it, or are back on the ground.
     */
    public static boolean letsSneak(Player player, boolean keyDown) {
        HammerFlight flight = of(player);
        if (flight == null) {
            return keyDown;
        }
        flight.sneakKeyUsedUp = keyDown && (flight.sneakKeyUsedUp || flight.kind == Kind.PULL);
        return keyDown && !flight.sneakKeyUsedUp;
    }

    /** Whether the player holds the sneak key, no matter whether it counts. */
    public static boolean holdsSneakKey(Player player) {
        HammerFlight flight = of(player);
        return player.isShiftKeyDown() || flight != null && flight.sneakKeyUsedUp;
    }

    /**
     * The server: the player's own game has moved them on by one step of the pull. Where to, Minecraft says right after this.
     *
     * @param hammerId which hammer pulls them there
     * @param way      on which that game has taken all blocks away, from where the player was. Here they have to go as well, or Minecraft puts the player back in front of them: the server
     *                 also smashes what is ahead of the player, but it cannot know their way to the last corner of a block, nor how far they have come after a pause in the line.
     */
    public static void hearStep(ServerPlayer player, int hammerId, Vec3 way) {
        HammerFlight flight = of(player);
        if (flight == null) {
            return;
        }
        boolean possible = flight.isPossible(player);
        if (flight.hammerId == hammerId && (flight.kind == Kind.PULL || flight.isUnheard())) {
            if (flight.kind == Kind.PULL) {
                flight.delay.step();
            }
            if (possible && way.lengthSqr() <= LONGEST_STEP * LONGEST_STEP) {
                flight.smash(player, way);
            }
        }
    }

    /**
     * The server: the player's own game has moved them on by one step of their flight, and there this hammer does not pull them, or not any more.
     *
     * @param cleared the blocks that game has taken away. Those that are still here have to come back there, or the player would run into something they do not see.
     */
    public static void hearFreeStep(ServerPlayer player, int hammerId, long[] cleared) {
        BreakThrough.putBack(player, cleared);
        HammerFlight flight = of(player);
        if (flight != null) {
            flight.isPossible(player);
            flight.overThere |= flight.hammerId == hammerId && (flight.kind != Kind.PULL || flight.delay.hasBegun());
        }
    }

    /**
     * Server: after a pause in the line many steps come at once. Minecraft takes whoever gets that far in one tick for a cheat, so every step counts from where the last one ended.
     * No game can tell of many more ticks than there were, though.
     *
     * @return whether this can be another tick
     */
    private boolean isPossible(ServerPlayer player) {
        if (++this.ticksThere > this.ticksHere + PullDelay.LONGEST) {
            return false;
        }
        player.connection.resetPosition();
        return true;
    }

    int hammerId() {
        return this.hammerId;
    }

    /** The player's own game: the way of its last step, see {@link #hearStep}. */
    Vec3 clearedWay() {
        return this.clearedWay;
    }

    /** The player's own game: which blocks it has taken away, see {@link #hearFreeStep}. */
    LongSet cleared() {
        return this.cleared;
    }

    /** Server: the pull is over, but the player's own game has not said that it knows. What it says about where they stand is still part of the pull. */
    private boolean isUnheard() {
        return this.kind != Kind.PULL && this.delay.hasBegun() && !this.overThere && this.age <= PullProgress.LONGEST_HANG;
    }

    /** Server: whether the player is pulled, or still is in their own game. */
    static boolean isPulledSomewhere(ServerPlayer player) {
        HammerFlight flight = of(player);
        return flight != null && (flight.isPowered() || flight.isUnheard());
    }

    // ---------------------------------------------------------------- the flight itself, on both sides

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        Player player = event.player;
        HammerFlight flight = of(player);
        if (flight == null) {
            return;
        }
        if (event.phase == TickEvent.Phase.START) {
            if (!flight.beforeMoving(player)) {
                if (flight.kind == Kind.PULL && player instanceof ServerPlayer rider) {
                    flight.tellEndOfPull(rider); // the others do not know everything that can end it
                }
                end(player);
            } else if (player instanceof ServerPlayer rider) {
                flight.standing = rider.isOnGround();
                if (flight.standing && flight.kind != Kind.PULL && flight.age > 2 && !flight.isUnheard()) { // it may begin with a jump from the ground
                    land(rider, true);
                    return;
                }
                flight.landing.remember(rider.getY());
            }
            return;
        }
        if (player instanceof ServerPlayer) {
            player.setOnGround(flight.standing);
        }
        if (!flight.afterMoving(player)) {
            if (player instanceof ServerPlayer rider) {
                land(rider, false);
            } else {
                end(player);
            }
        }
    }

    /**
     * The server: the player has reached the ground, or water. Everything that happens at a landing hangs on the message of their client about
     * it, so all of it comes at the same moment.
     *
     * @return whether the hammer has smashed the ground; then its lightning belongs to it, however low the flight was
     */
    public static boolean land(ServerPlayer player, boolean onGround) {
        HammerFlight flight = of(player);
        if (flight == null || flight.kind == Kind.PULL || flight.isUnheard()) {
            return false;
        }
        flight.rest(player);
        boolean smashed = onGround && holdsHammer(player) && flight.landing.smashGround(player);
        end(player);
        // The protection ends with the flight, also if the hammer that carried the player is in another slot by now.
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.getItem() instanceof Mjolnir mjolnir && mjolnir.isRiptideFlying(stack)) {
                mjolnir.setRiptideFlying(stack, false);
            }
        }
        return smashed;
    }

    /** What falls out of the smashed blocks must not get into the hand that is about to catch the hammer: it would go into some pocket then, and not protect whoever lands. */
    @SubscribeEvent
    public static void onItemPickup(EntityItemPickupEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.getMainHandItem().isEmpty() && isPulledSomewhere(player)) {
            event.setCanceled(true);
        }
    }

    /** What {@link net.minecraftforge.event.entity.living.LivingFallEvent} is for everybody else: in creative mode nobody gets hurt. */
    @SubscribeEvent
    public static void onFallInCreativeMode(PlayerFlyableFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            land(player, true);
        }
    }

    private static void end(Player player) {
        flights(player).remove(player);
        if (player.getForcedPose() == Pose.SPIN_ATTACK) { // ours; whoever has just been seized by a Dreki has another one
            player.setForcedPose(null);
        }
    }

    private boolean beforeMoving(Player player) {
        if (!player.isAlive() || player.isRemoved() || player.isPassenger() || player.isSpectator() || player.isSleeping() || player.isFallFlying()
                || player.getAbilities().flying) {
            return false;
        }
        this.age++;
        this.ticksHere++;
        this.bursts[0] = 0;
        boolean fromHere = !player.level.isClientSide || player.isLocalPlayer(); // other players are moved by what the server says
        boolean pressed = player.isShiftKeyDown() && !this.sneaking;
        this.sneaking = player.isShiftKeyDown();
        this.beginOrEndDive(player, pressed);
        boolean climbs = this.kind == Kind.SAIL && this.climbingTicks-- > 0;
        Vec3 now = player.getDeltaMovement();
        Vec3 movement = switch (this.kind) {
            case PULL -> this.pulled(player, now);
            case DIVE -> this.dive(player);
            case SAIL -> climbs ? new Vec3(this.climbing.x, now.y, this.climbing.z) : now;
        };
        // As small as with an elytra. Minecraft draws that pose as swimming if there is no elytra, but not this one.
        // The server keeps it as long as the player's own game does: somebody upright would get stuck in the tunnel that they still fly through there.
        player.setForcedPose(this.isPowered() || this.isUnheard() ? Pose.SPIN_ATTACK : null);
        boolean hasJustLetGo = this.age == 0; // a moment ago, in pulled()
        if (fromHere && (this.kind != Kind.SAIL || climbs || hasJustLetGo)) {
            player.setDeltaMovement(movement);
        }
        this.before = player.position();
        if (this.kind == Kind.PULL || this.isUnheard()) {
            player.fallDistance = 0.0F; // only the last way down counts for the landing
        } else if (this.kind == Kind.DIVE) {
            // Minecraft holds whoever sneaks back at an edge, as long as they have hardly fallen. Nobody dives like that, see letsSneak.
            player.fallDistance = Math.max(player.fallDistance, player.getStepHeight());
        }
        if (player instanceof ServerPlayer serverPlayer) {
            forgetFloating(serverPlayer);
        }
        return true;
    }

    /** A player who sails dives when they press the sneak key, and falls as usual when they let go of the hammer. */
    private void beginOrEndDive(Player player, boolean pressed) {
        // Whoever charges the hammer for the second throw may already sneak for the pull that follows.
        if (this.kind == Kind.SAIL && pressed && holdsHammer(player) && !player.isUsingItem() && !player.isOnGround() && !player.isInWater()) {
            this.kind = Kind.DIVE;
            this.age = 1;
            this.momentum = player.getDeltaMovement();
            this.fallsAsUsual = false;
            if (player instanceof ServerPlayer diver) {
                play(diver, RelicSound.MJOLNIR_DIVE_START, 1.0F);
            }
        } else if (this.kind == Kind.DIVE && !holdsHammer(player)) {
            this.kind = Kind.SAIL;
            this.age = 1;
            this.fallsAsUsual = true;
        }
    }

    private Vec3 dive(Player player) {
        this.momentum = FlightPath.dive(this.momentum, player.getXRot(), player.getYRot(), this.age);
        this.heading = this.momentum.normalize();
        return this.momentum;
    }

    private Vec3 pulled(Player player, Vec3 movement) {
        if (this.momentum == null) {
            // Whoever stands on the ground does not fall. Gravity would lead the first moment of the pull into it, and they would dig a hole.
            this.momentum = player.isOnGround() ? movement.multiply(1.0D, 0.0D, 1.0D) : movement;
        }
        ThrownMjolnir hammer = this.hammer(player);
        // A client may not know the hammer (yet), because it is too far away. Then it flies on to where the hammer should be, until the server
        // says that the pull is over.
        boolean unseen = hammer == null && player.level.isClientSide && player.level.getEntity(this.hammerId) == null;
        boolean hangs = false;
        if (hammer != null && !player.level.isClientSide) {
            this.delay.remember(HammerSpot.of(hammer));
            hangs = this.progress.hangs(player.position(), this.heading);
        }
        if (hammer == null && !unseen || this.overThere || hangs || this.age > this.duration) {
            Vec3 next = this.letGo(player);
            if (player instanceof ServerPlayer serverPlayer) {
                this.tellEndOfPull(serverPlayer);
                if (hammer != null) {
                    hammer.call(); // it cannot bring the player to it, so it comes to them
                }
            }
            return next;
        }
        if (unseen) {
            Vec3 motion = FlightPath.towing(this.hammerMotion);
            this.goOn(player, new HammerSpot(this.hammerPlace.add(motion), motion.scale(FlightPath.HAMMER_DRAG), this.hammerStuck, false));
        } else {
            this.goOn(player, this.delay.isSlow() ? this.delay.seen().get(0) : HammerSpot.of(hammer));
        }
        return this.momentum;
    }

    /** One step closer to the hammer. Whatever is in the way has to go. */
    private void goOn(Player player, HammerSpot hammer) {
        this.hammerStuck = hammer.stuck();
        this.hammerPlace = hammer.place();
        this.hammerMotion = hammer.motion();
        Vec3 way = this.hammerPlace.subtract(centre(player));
        if (this.hammerStuck) {
            way = way.add(0.0D, 0.6D + Math.min(2.5D, 0.1D * way.horizontalDistance()), 0.0D); // over the edges in between
        }
        this.momentum = FlightPath.pull(this.momentum, way, this.hammerMotion);
        this.heading = way.normalize();
        double farthest = this.hammerPlace.distanceTo(centre(player)) - (this.hammerStuck || hammer.comesDown() ? SPARED_AROUND_HAMMER : 0.0D);
        if (player instanceof ServerPlayer serverPlayer) {
            this.smash(serverPlayer, BreakThrough.soon(this.momentum, farthest));
        } else if (player.isLocalPlayer()) {
            this.clearedWay = BreakThrough.now(this.momentum, farthest);
            BreakThrough.clearOnClient(player, this.clearedWay, this.cleared);
        }
    }

    private void smash(ServerPlayer player, Vec3 way) {
        if (BreakThrough.smash(player, way, this.bursts) && this.age - this.lastCrash >= BETWEEN_CRASHES) {
            this.lastCrash = this.age;
            play(player, RelicSound.MJOLNIR_PULL_BREAK, 1.0F);
        }
    }

    /** The pull is over. The player goes on with the speed they have, or climbs up where the hammer stuck. */
    private Vec3 letGo(Player player) {
        this.kind = Kind.SAIL;
        this.age = 0;
        return this.hammerStuck ? this.climb(player) : this.momentum == null ? player.getDeltaMovement() : this.momentum;
    }

    private void tellEndOfPull(ServerPlayer player) {
        DRMessages.sendToTrackingEntityAndSelf(new HammerFlightS2CPacket(player.getId(), Kind.SAIL, this.hammerStuck ? 1 : 0, this.heading, this.hammerId, this.hammerPlace, Vec3.ZERO), player);
    }

    /** The player grabs a hammer that sticks in a wall or in the ground, and jumps: up to the edge above it, if there is one close by. */
    private Vec3 climb(Player player) {
        Vec3 way = this.hammerPlace.subtract(player.position()).multiply(1.0D, 0.0D, 1.0D);
        Vec3 ahead = way.lengthSqr() < 0.01D ? Vec3.ZERO : way.normalize();
        Vec3 below = new Vec3(this.hammerPlace.x, Math.floor(this.hammerPlace.y), this.hammerPlace.z).add(ahead.scale(0.4D));
        for (int blocks = 0; blocks <= HIGHEST_CLIMB; blocks++) {
            Vec3 ledge = below.add(0.0D, blocks, 0.0D);
            if (player.level.noCollision(player, Player.STANDING_DIMENSIONS.makeBoundingBox(ledge.add(0.0D, 0.05D, 0.0D)))) {
                double up = 0.1D + Math.sqrt(0.17D * Math.max(0.5D, ledge.y - player.getY() + 0.7D));
                double ticksUp = up / 0.08D;
                this.climbingTicks = (int) Math.ceil(ticksUp * 1.4D);
                this.climbing = ahead.scale(Mth.clamp(ledge.subtract(player.position()).horizontalDistance() / ticksUp, 0.1D, 0.4D));
                return this.climbing.add(0.0D, up, 0.0D);
            }
        }
        return new Vec3(0.0D, 0.4D, 0.0D);
    }

    private boolean afterMoving(Player player) {
        Vec3 moved = player.position().subtract(this.before);
        if (player.level.isClientSide && !player.isLocalPlayer() && this.kind == Kind.SAIL && moved.lengthSqr() > 0.01D) {
            this.heading = this.heading.lerp(moved.normalize(), 0.4D).normalize();
        }
        switch (this.kind) {
            case PULL -> {
                if (player.horizontalCollision || player.verticalCollision) {
                    this.momentum = moved;
                }
                ThrownMjolnir hammer = this.hammer(player);
                if (hammer != null && player instanceof ServerPlayer owner && this.reaches(centre(player), hammer)) {
                    this.caught(owner, hammer);
                }
            }
            case SAIL, DIVE -> {
                if (player.level.isClientSide && player.isOnGround() || (player.isInWater() || player.isInLava()) && !this.isUnheard()) {
                    return false;
                }
                if (this.kind == Kind.DIVE && player.horizontalCollision) {
                    this.momentum = new Vec3(moved.x, this.momentum.y, moved.z); // down along the wall
                }
                Vec3 movement = player.getDeltaMovement();
                if (this.kind == Kind.SAIL && !this.fallsAsUsual && movement.horizontalDistance() > SAIL_MIN_SPEED && !player.horizontalCollision) {
                    player.setDeltaMovement(movement.multiply(SAIL_DRAG, 1.0D, SAIL_DRAG));
                }
            }
        }
        return true;
    }

    /** Whether somebody here can get hold of the hammer, now or where they still see it. */
    private boolean reaches(Vec3 place, ThrownMjolnir hammer) {
        return isInReach(place, HammerSpot.of(hammer)) || this.delay.isSlow() && this.delay.seen().stream().anyMatch(spot -> isInReach(place, spot));
    }

    private static boolean isInReach(Vec3 place, HammerSpot hammer) {
        return hammer.place().distanceTo(place) < CATCH_DISTANCE + (hammer.stuck() ? STUCK_REACH : 0.0D);
    }

    private void caught(ServerPlayer owner, ThrownMjolnir hammer) {
        this.hammerStuck = hammer.isStuck();
        this.hammerPlace = hammer.position();
        if (!hammer.catchBy(owner)) {
            return;
        }
        owner.setDeltaMovement(this.letGo(owner));
        this.tellEndOfPull(owner);
        if (this.climbingTicks > 0) {
            play(owner, RelicSound.MJOLNIR_EDGE, 1.0F);
        }
        ItemStack stack = owner.getMainHandItem();
        carry(owner, stack);
        if (!(stack.getItem() instanceof Mjolnir)) {
            return;
        }
        if (this.pulls < PULLS_IN_A_ROW) {
            owner.getCooldowns().removeCooldown(stack.getItem()); // once more, before they land
        } else if (!owner.getCooldowns().isOnCooldown(stack.getItem())) {
            // Thrown into the empty sky the hammer hits nothing, and could be thrown again at once: that would be a flight without end.
            owner.getCooldowns().addCooldown(stack.getItem(), DivineRelicsCommonConfig.MJOLNIR_THROW_COOLDOWN.get());
        }
    }

    /** Whoever was pulled has to rest after the landing as long as after a throw, no matter how often they threw the hammer in the air. */
    private void rest(ServerPlayer player) {
        if (this.pulls > 0) {
            int pause = DivineRelicsCommonConfig.MJOLNIR_THROW_COOLDOWN.get();
            RESTING.put(player, player.level.getGameTime() + pause);
            player.getCooldowns().addCooldown(DRItems.MJOLNIR.get(), pause);
        }
    }

    /** Whether the pause after a pull is still going on. */
    public static boolean isResting(Player player) {
        return RESTING.getOrDefault(player, 0L) > player.level.getGameTime();
    }

    // ---------------------------------------------------------------- questions

    /** Whether this thrown hammer pulls its owner along. */
    public static boolean isTowing(ThrownMjolnir hammer) {
        HammerFlight flight = hammer.getOwner() instanceof Player owner ? of(owner) : null;
        return flight != null && flight.kind == Kind.PULL && flight.hammerId == hammer.getId();
    }

    /** Right after the click that started it, letting go of the sneak key must not call the hammer back. */
    public static boolean hasJustBeenPulled(Player player) {
        HammerFlight flight = of(player);
        return flight != null && flight.kind == Kind.PULL && flight.age < 15;
    }

    @Nullable
    private ThrownMjolnir hammer(Player player) {
        return player.level.getEntity(this.hammerId) instanceof ThrownMjolnir hammer && hammer.isAlive() && !hammer.isReturning() ? hammer : null;
    }

    private static boolean holdsHammer(Player player) {
        return player.getMainHandItem().getItem() instanceof Mjolnir;
    }

    private static Vec3 centre(Player player) {
        return player.position().add(0.0D, player.getBbHeight() * 0.5D, 0.0D);
    }

    /** Servers that do not allow flying kick everybody who floats in the air for four seconds. */
    private static void forgetFloating(ServerPlayer player) {
        try {
            if (floatingTicks == null) {
                floatingTicks = ObfuscationReflectionHelper.findField(ServerGamePacketListenerImpl.class, "f_9737_");
            }
            if (player.connection != null) {
                floatingTicks.setInt(player.connection, 0);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
