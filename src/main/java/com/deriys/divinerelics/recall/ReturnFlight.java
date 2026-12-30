package com.deriys.divinerelics.recall;

import com.deriys.divinerelics.entities.entity.ThorEntity;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractChestBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.level.BlockEvent;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * What a thrown weapon (Mjölnir, Leviathan Axe) does while flying back to its owner. It follows a {@link ReturnPath} into the
 * hand. It has no physics then, so it passes through everything and AbstractArrow detects no hits: {@link #smashBlocks} breaks
 * the blocks it flies into and {@link #hitEntities} hits the entities on its path instead.
 * <p>
 * The server chooses the path and tells the clients. Each client then flies the weapon by itself, from where it is on that
 * screen to the hand as it is on that screen, so it moves smoothly, whatever the connection is like.
 */
public final class ReturnFlight {
    /**
     * The swings to choose from: how far to the owner's side, and how far up, as a part of {@link ReturnPath#width}. The nicest
     * ones come first.
     */
    private static final double[][] SWINGS = {{1.0D, 0.0D}, {1.0D, 0.35D}, {0.6D, 0.0D}, {0.6D, 0.35D}, {0.3D, 0.0D}, {0.3D, 0.3D}, {0.0D, 0.4D}, {-0.6D, 0.0D}, {0.0D, 0.0D}};
    /** Missing an enemy between owner and weapon is as bad as breaking this many blocks. */
    private static final double MISSED_ENEMY = 3.0D;
    /** If the owner gets this many blocks further in one tick (ender pearl, command), the weapon starts anew from where it is. */
    private static final double TELEPORT = 10.0D;
    /** Clients that hear of the flight later than this (in ticks) join in the middle of it. */
    private static final int LATE = 5;

    /** How long the server waits with the catch, in ticks, until the clients have shown the end of the flight. */
    private static final int CLIENT_DELAY = 2;

    private final AbstractArrow weapon;
    private final EntityDataAccessor<CompoundTag> syncedPath;
    @Nullable
    private ReturnPath path;
    private int age;
    private Vec3 lastHand = Vec3.ZERO;
    private float restYaw;
    private float restAngle = 90.0F;

    ReturnFlight(AbstractArrow weapon, EntityDataAccessor<CompoundTag> syncedPath) {
        this.weapon = weapon;
        this.syncedPath = syncedPath;
    }

    /** Whether the way back can begin. The server chooses the path when it does; a client has to wait until it has heard of it. */
    public boolean isReady() {
        return !this.weapon.level.isClientSide || this.path != null || this.joinIn();
    }

    /** The movement of the weapon in this tick. Only when it {@link #isReady}. */
    Vec3 step(LivingEntity owner, double speed) {
        Vec3 hand = hand(owner, 1.0F);
        if (!this.weapon.level.isClientSide && (this.path == null || this.lastHand.distanceToSqr(hand) > TELEPORT * TELEPORT)) {
            this.takeOff(owner, hand, speed);
        }
        this.lastHand = hand;
        this.age++;
        return this.path.position(this.age, hand).subtract(this.weapon.position());
    }

    private void takeOff(LivingEntity owner, Vec3 hand, double speed) {
        Vec3 start = this.weapon.position();
        double distance = start.distanceTo(hand);
        int duration = ReturnPath.duration(distance, speed);
        this.path = new ReturnPath(start, this.chooseSwing(owner, start, hand), this.momentum(start, duration), distance, duration);
        this.age = 0;
        CompoundTag tag = this.path.save();
        tag.putLong("Since", this.weapon.level.getGameTime());
        this.weapon.getEntityData().set(this.syncedPath, tag);
    }

    /** Leaves a few particles behind on the client, as soon as the weapon is on its way. */
    public void shed(ParticleOptions particle) {
        if (this.path == null || this.path.time(this.age) < 0.15D) {
            return;
        }
        Vec3 movement = this.weapon.getDeltaMovement();
        for (int i = 0; i < 2; i++) {
            Vec3 place = this.weapon.position().add(movement.scale(this.weapon.level.random.nextDouble()));
            this.weapon.level.addParticle(particle, place.x, place.y + 0.25D, place.z, movement.x * 0.05D, movement.y * 0.05D, movement.z * 0.05D);
        }
    }

    /** The client's part: takes over the path from the server. */
    private boolean joinIn() {
        CompoundTag tag = this.weapon.getEntityData().get(this.syncedPath);
        if (!tag.contains("Duration")) {
            return false;
        }
        int elapsed = (int) (this.weapon.level.getGameTime() - tag.getLong("Since"));
        boolean late = elapsed > LATE;
        this.path = ReturnPath.load(tag, late ? ReturnPath.get(tag, "Start") : this.weapon.position());
        this.age = late ? elapsed - 1 : 0;
        return true;
    }

    /** What is left of the throw, but not so much that the weapon would fly into the next wall before it turns. */
    private Vec3 momentum(Vec3 start, int duration) {
        Vec3 movement = this.weapon.getDeltaMovement();
        double drift = movement.length() * ReturnPath.longestDrift(duration);
        if (drift < 0.1D) {
            return Vec3.ZERO;
        }
        Vec3 turn = start.add(movement.normalize().scale(drift + 0.5D));
        BlockHitResult wall = this.weapon.level.clip(new ClipContext(start, turn, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.weapon));
        double free = wall.getType() == HitResult.Type.MISS ? drift : Math.max(0.0D, wall.getLocation().distanceTo(start) - 0.5D);
        return free == 0.0D ? Vec3.ZERO : movement.scale(Math.min(1.0D, free / drift));
    }

    /**
     * The widest swing that breaks no more blocks than necessary and still goes through the enemies between owner and weapon: players
     * aim the way back at them. Usually that is a wide curve on the side of the owner's main hand; in a tunnel it is a straight line.
     */
    private Vec3 chooseSwing(LivingEntity owner, Vec3 start, Vec3 hand) {
        Level level = this.weapon.level;
        Vec3 way = hand.subtract(start);
        double width = ReturnPath.width(way.length());
        Vec3 side = side(owner, way);
        List<AABB> enemies = new ArrayList<>();
        for (Entity entity : level.getEntities(this.weapon, new AABB(start, hand).inflate(1.0D), target -> isEnemy(owner, target))) {
            AABB hitBox = hitBox(entity);
            if (touches(hitBox, start, hand)) {
                enemies.add(hitBox);
            }
        }
        int steps = Mth.clamp((int) (way.length() * 1.5D), 8, 80);
        Vec3 best = Vec3.ZERO;
        double least = Double.MAX_VALUE;
        for (int i = 0; i < SWINGS.length; i++) {
            if (SWINGS[i][0] < 0.0D && owner instanceof ThorEntity) {
                continue; // never to his right, he smashes whatever is in the way
            }
            Vec3 bow = side.scale(SWINGS[i][0] * width).add(0.0D, SWINGS[i][1] * width, 0.0D);
            double cost = this.cost(start, hand, bow, enemies, steps) + i * 0.05D;
            if (cost < least) {
                least = cost;
                best = bow;
            }
        }
        return best;
    }

    /** What speaks against a swing: the blocks it breaks, and even more the enemies it misses. */
    private double cost(Vec3 start, Vec3 hand, Vec3 bow, List<AABB> enemies, int steps) {
        Level level = this.weapon.level;
        LongOpenHashSet blocks = new LongOpenHashSet();
        Set<AABB> missed = new HashSet<>(enemies);
        Vec3 from = start;
        for (int step = 1; step <= steps; step++) {
            Vec3 to = ReturnPath.point(start, hand, bow, (double) step / steps);
            Vec3 segmentStart = from;
            BlockGetter.traverseBlocks(from, to, null, (context, pos) -> {
                if (!blocks.contains(pos.asLong()) && level.isLoaded(pos) && level.getBlockState(pos).getCollisionShape(level, pos).clip(segmentStart, to, pos) != null) {
                    blocks.add(pos.asLong());
                }
                return null;
            }, context -> null);
            missed.removeIf(enemy -> touches(enemy, segmentStart, to));
            from = to;
        }
        return blocks.size() + missed.size() * MISSED_ENEMY;
    }

    /** Across the way of the weapon, on the side of the owner's main hand. */
    private static Vec3 side(LivingEntity owner, Vec3 way) {
        Vec3 right = right(owner, 1.0F);
        Vec3 across = new Vec3(-way.z, 0.0D, way.x);
        if (across.lengthSqr() < 0.01D) {
            return right; // the weapon is straight above or below
        }
        // If the weapon is right beside the owner, it comes past in front of them.
        Vec3 ahead = Vec3.directionFromRotation(0.0F, owner.getViewYRot(1.0F));
        return across.dot(right.add(ahead.scale(0.5D))) < 0.0D ? across.normalize().reverse() : across.normalize();
    }

    /** To the side of the main hand, one block long. */
    private static Vec3 right(LivingEntity owner, float partialTick) {
        float yaw = owner.getViewYRot(partialTick) * Mth.DEG_TO_RAD;
        double side = owner.getMainArm() == HumanoidArm.RIGHT ? 1.0D : -1.0D;
        return new Vec3(-Mth.cos(yaw) * side, 0.0D, -Mth.sin(yaw) * side);
    }

    /** Where the hand is that catches the weapon: a little in front of the owner, below the eyes and to the side. */
    public static Vec3 hand(LivingEntity owner, float partialTick) {
        if (owner instanceof ThorEntity thor) {
            return thor.catchingHand(partialTick);
        }
        double size = owner.getBbWidth() / 0.6D;
        return owner.getEyePosition(partialTick).add(owner.getViewVector(partialTick).scale(0.85D * size)).add(right(owner, partialTick).scale(0.5D * size))
                .add(0.0D, -0.5D * size, 0.0D);
    }

    private static boolean isEnemy(LivingEntity owner, Entity target) {
        if (target == owner || !target.isAlive() || owner.isAlliedTo(target)) {
            return false;
        }
        return target instanceof Enemy && !(owner instanceof Enemy) || owner instanceof Mob mob && mob.getTarget() == target
                || target instanceof Player victim && !victim.isSpectator() && owner instanceof Player player && player.canHarmPlayer(victim);
    }

    /** The weapon is not on its way back any more; the next call starts from the beginning. */
    void stop() {
        this.path = null;
        this.age = 0;
        if (!this.weapon.level.isClientSide) {
            this.weapon.getEntityData().set(this.syncedPath, new CompoundTag());
        }
    }

    /** The server has chosen another path, or none. */
    void onSyncedPathChanged() {
        if (this.weapon.level.isClientSide) {
            this.path = null;
        }
    }

    /** How the weapon is turned before it is called: its way back begins like that. */
    public void rest(float yaw, float angle) {
        this.restYaw = yaw;
        this.restAngle = angle;
    }

    public float restYaw() {
        return this.restYaw;
    }

    public float restAngle() {
        return this.restAngle;
    }

    /** {@code null} while the weapon is not flying back. */
    @Nullable
    public ReturnPath path() {
        return this.path;
    }

    /** Ticks since the weapon was called; between two ticks it is on its way from the last one to this one. */
    public int age() {
        return this.age;
    }

    /**
     * Whether the weapon is in the hand. The server says so later than the clients: they hear of the call one tick after it, but of the catch at
     * once, so a weapon that is caught right away would disappear from their screens before it gets there.
     */
    public boolean hasArrived() {
        return this.path != null && this.age >= this.path.duration() + (this.weapon.level.isClientSide ? 0 : CLIENT_DELAY);
    }

    /** Puts the weapon right into the empty main hand it was called with, or else wherever there is room. */
    static boolean putIntoHand(Player player, ItemStack weapon) {
        Inventory inventory = player.getInventory();
        return inventory.getSelected().isEmpty() ? inventory.add(inventory.selected, weapon) : inventory.add(weapon);
    }

    /**
     * Breaks every block the weapon flies straight into between {@code from} and {@code to}. Blocks it may not break
     * (unbreakable ones, chests, shulker boxes, protected areas) are left untouched and simply flown through.
     */
    static boolean smashBlocks(Entity weapon, LivingEntity owner, Vec3 from, Vec3 to) {
        Level level = weapon.level;
        if (owner instanceof Player player ? !player.mayBuild() : !ForgeEventFactory.getMobGriefingEvent(level, owner)) {
            return false;
        }
        boolean dropItems = !(owner instanceof Player player) || !player.getAbilities().instabuild;
        boolean[] smashed = {false};
        BlockGetter.traverseBlocks(from, to, null, (context, cursor) -> {
            BlockPos pos = cursor.immutable();
            BlockState state = level.getBlockState(pos);
            if (!state.isAir() && state.getCollisionShape(level, pos).clip(from, to, pos) != null
                    && canSmash(level, owner, pos, state)) {
                smashed[0] |= level.destroyBlock(pos, dropItems, weapon);
            }
            return null;
        }, context -> null);
        return smashed[0];
    }

    /** Not the unbreakable blocks, not the ones with somebody's belongings in them, and not where the owner may not break anything. */
    public static boolean canSmash(Level level, LivingEntity owner, BlockPos pos, BlockState state) {
        if (state.getDestroySpeed(level, pos) < 0.0F || isChestOrShulkerBox(state)) {
            return false;
        }
        if (owner instanceof Player player) {
            // Lets spawn protection and claim/protection mods veto it, as if the owner had broken the block.
            return level.mayInteract(player, pos)
                    && !MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, player));
        }
        return state.canEntityDestroy(level, pos, owner) && ForgeEventFactory.onEntityDestroyBlock(owner, pos, state);
    }

    public static boolean isChestOrShulkerBox(BlockState state) {
        return state.is(Tags.Blocks.CHESTS) || state.is(BlockTags.SHULKER_BOXES)
                || state.getBlock() instanceof AbstractChestBlock || state.getBlock() instanceof ShulkerBoxBlock;
    }

    private static AABB hitBox(Entity target) {
        return target.getBoundingBox().inflate(0.3D); // same leeway as vanilla projectile hit detection
    }

    private static boolean touches(AABB hitBox, Vec3 from, Vec3 to) {
        return hitBox.contains(from) || hitBox.clip(from, to).isPresent();
    }

    /**
     * Hits every entity between {@code from} and {@code to} that {@code canHit} accepts, except the owner and the ones
     * in {@code alreadyHit} (hit earlier on this return), which the newly hit ones are added to.
     */
    static void hitEntities(Projectile weapon, LivingEntity owner, Vec3 from, Vec3 to, IntSet alreadyHit,
                            Predicate<Entity> canHit, Consumer<EntityHitResult> onHit) {
        for (Entity target : weapon.level.getEntities(weapon, new AABB(from, to).inflate(1.0D), canHit)) {
            if (target == owner || owner.isPassengerOfSameVehicle(target) || alreadyHit.contains(target.getId())) {
                continue;
            }
            if (!touches(hitBox(target), from, to)) {
                continue;
            }
            if (owner instanceof Player player && target instanceof Player victim && !player.canHarmPlayer(victim)) {
                continue;
            }
            alreadyHit.add(target.getId());
            EntityHitResult hitResult = new EntityHitResult(target);
            if (!ForgeEventFactory.onProjectileImpact(weapon, hitResult)) {
                onHit.accept(hitResult);
            }
        }
    }
}
