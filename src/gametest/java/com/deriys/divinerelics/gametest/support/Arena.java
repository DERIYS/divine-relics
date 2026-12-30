package com.deriys.divinerelics.gametest.support;

import com.deriys.divinerelics.entities.entity.ThorEntity;
import com.deriys.divinerelics.init.DREntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.entity.EntityTickList;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityStruckByLightningEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;

/**
 * One test arena: a stone floor surrounded by invisible (barrier) walls, open to the sky.
 * <p>
 * Coordinates are simple: (0, 0, 0) is the middle of the floor, y = 0 is where a mob stands, +x is east and +z is south.
 * Everything put into the arena is cleaned up when the test ends, so tests cannot disturb each other.
 */
@Mod.EventBusSubscriber(modid = "divinerelics")
public final class Arena {
    /** Inside the walls, x and z go from -6 to 6. */
    public static final String SMALL = "gametest/small";
    /** Inside the walls, x and z go from -19 to 19. For Thor, thrown weapons and wide shockwaves. */
    public static final String LARGE = "gametest/large";

    private static final List<Arena> ACTIVE = new ArrayList<>();
    /** How many arenas keep each piece of the world loaded: those next to each other share some. */
    private static final Map<Long, Integer> KEPT = new HashMap<>();

    private final GameTestHelper helper;
    private final GameTestInfo info;
    private final int centre;
    private final List<TestPlayer> players = new ArrayList<>();
    private final List<Entity> entities = new ArrayList<>();
    private final List<Task> tasks = new ArrayList<>();
    /** So often it looks whether the world is awake, for at most about a second. */
    private static final int LONGEST_WAKING = 5000;
    private final Set<Long> keeps = new HashSet<>();
    private final Map<LivingEntity, List<String>> wounds = new HashMap<>();
    private final Map<String, LivingEntity> watched = new HashMap<>();
    private int ticks;
    /** Whether mobs can move everywhere in the arena; the clock of the arena starts then. */
    private boolean awake;

    private record Task(int dueTick, BooleanSupplier condition, Runnable action, boolean repeat) {
    }

    private Arena(GameTestHelper helper) {
        this.helper = helper;
        this.info = Reflect.get(helper, GameTestHelper.class, "testInfo");
        this.centre = this.info.getStructureName().endsWith("large") ? 20 : 7;
    }

    /** Start every test with this. */
    public static Arena of(GameTestHelper helper) {
        Arena arena = new Arena(helper);
        arena.loadSurroundings();
        arena.wakeUp();
        ACTIVE.add(arena);
        // Runs after the whole world has been ticked, so tests always see the finished state of a tick. It has to happen inside
        // the game test's own tick: only then does Minecraft report the result and light the red or green beacon.
        helper.onEachTick(arena::tick);
        return arena;
    }

    // ---------------------------------------------------------------- places

    public ServerLevel level() {
        return this.helper.getLevel();
    }

    /** World position of an arena position. */
    public Vec3 at(double x, double y, double z) {
        return this.helper.absoluteVec(new Vec3(x + this.centre + 0.5D, y + 2.0D, z + this.centre + 0.5D));
    }

    /** World position of the block whose bottom centre is the arena position; y = -1 is the floor itself. */
    public BlockPos block(int x, int y, int z) {
        return this.helper.absolutePos(new BlockPos(x + this.centre, y + 2, z + this.centre));
    }

    /** Arena position of a world position. */
    public Vec3 relative(Vec3 world) {
        return world.subtract(this.at(0, 0, 0));
    }

    public void setBlock(int x, int y, int z, Block block) {
        this.setBlock(x, y, z, block.defaultBlockState());
    }

    public void setBlock(int x, int y, int z, BlockState state) {
        this.level().setBlockAndUpdate(this.block(x, y, z), state);
    }

    /** The whole arena, a bit larger than its walls. */
    public AABB bounds() {
        double r = this.centre + 2.0D;
        return new AABB(this.at(-r, -3, -r), this.at(r, 40, r));
    }

    // ---------------------------------------------------------------- mobs, items and players

    /** Spawns a normal, thinking mob (or any other entity). */
    public <E extends Entity> E spawn(EntityType<E> type, double x, double y, double z) {
        E entity = type.create(this.level());
        if (entity == null) {
            throw new GameTestAssertException("Could not create " + type);
        }
        Vec3 pos = this.at(x, y, z);
        entity.moveTo(pos.x, pos.y, pos.z, entity.getYRot(), entity.getXRot());
        if (entity instanceof Mob mob) {
            mob.setPersistenceRequired();
        }
        return this.add(entity);
    }

    /** Puts an entity made by the test into the world; it is removed when the test ends. */
    public <E extends Entity> E add(E entity) {
        this.entities.add(entity);
        this.level().addFreshEntity(entity);
        return entity;
    }

    /** A mob that does nothing by itself but can be hurt, knocked back and moved like any other. */
    public <M extends Mob> M passive(EntityType<M> type, double x, double y, double z) {
        M mob = this.spawn(type, x, y, z);
        mob.goalSelector.removeAllGoals();
        mob.targetSelector.removeAllGoals();
        return mob;
    }

    /**
     * A Thor who does nothing by himself. He is made without the scene of his arrival, which would bring a thunderstorm for the whole world and so put out the fires of other tests, music, and half a
     * minute of waiting.
     */
    public ThorEntity calmThor(double x, double y, double z) {
        ThorEntity thor = new ThorEntity(DREntityTypes.THOR.get(), this.level());
        thor.setSummoningComplete(true);
        thor.setPersistenceRequired();
        thor.goalSelector.removeAllGoals();
        thor.targetSelector.removeAllGoals();
        Vec3 pos = this.at(x, y, z);
        thor.moveTo(pos.x, pos.y, pos.z);
        return this.add(thor);
    }

    /** The standard victim: a passive husk (does not burn in daylight) with this much health and no armor. */
    public Husk dummy(double x, double y, double z, double health) {
        Husk husk = this.passive(EntityType.HUSK, x, y, z);
        husk.setBaby(false);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        husk.getAttribute(Attributes.ARMOR).setBaseValue(0.0D);
        husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.0D);
        husk.setHealth((float) health);
        return husk;
    }

    /** A survival player standing here and looking south (+z). See {@link TestPlayer} for what it can do. */
    public TestPlayer player(String name, double x, double y, double z) {
        return TestPlayer.join(this, this.level(), name, this.at(x, y, z));
    }

    void track(TestPlayer player) {
        this.players.add(player);
    }

    void untrack(TestPlayer player) {
        this.players.remove(player);
    }

    public <E extends Entity> List<E> find(Class<E> type) {
        return this.level().getEntitiesOfClass(type, this.bounds());
    }

    /** How many of an item lie on the ground in this arena. */
    public int itemsOnGround(Item item) {
        return this.find(ItemEntity.class).stream().map(ItemEntity::getItem).filter(stack -> stack.is(item)).mapToInt(stack -> stack.getCount()).sum();
    }

    /** Does something at once while the game rule "doMobLoot" is switched off. The rule holds for the whole world, so it is back before any other arena has its turn. */
    public void withoutMobLoot(Runnable what) {
        GameRules.BooleanValue rule = this.level().getGameRules().getRule(GameRules.RULE_DOMOBLOOT);
        boolean before = rule.get();
        rule.set(false, this.level().getServer());
        try {
            what.run();
        } finally {
            rule.set(before, this.level().getServer());
        }
    }

    // ---------------------------------------------------------------- time

    /** Ticks since the arena was ready. */
    public int time() {
        return this.ticks;
    }

    /** Runs {@code action} once, {@code delay} ticks (20 = one second) from now. May be called from other actions. */
    public void after(int delay, Runnable action) {
        this.tasks.add(new Task(this.ticks + Math.max(1, delay), null, action, false));
    }

    /** Runs {@code action} at the end of every tick from now on. */
    public void everyTick(Runnable action) {
        this.tasks.add(new Task(0, null, action, true));
    }

    /** Runs {@code action} once, as soon as {@code condition} is true. The test times out if that never happens. */
    public void when(BooleanSupplier condition, Runnable action) {
        this.tasks.add(new Task(0, condition, action, false));
    }

    // ---------------------------------------------------------------- results

    /** The heart of every test: what should be true, and what it means when it is not. */
    public void expect(boolean asIntended, String whatWentWrong) {
        if (!asIntended) {
            throw new GameTestAssertException(whatWentWrong);
        }
    }

    public void expectNear(double actual, double intended, double tolerance, String what) {
        this.expect(Math.abs(actual - intended) <= tolerance,
                what + " should be " + intended + " (give or take " + tolerance + ") but was " + String.format(java.util.Locale.ROOT, "%.3f", actual));
    }

    public void succeed() {
        this.helper.succeed();
    }

    // ---------------------------------------------------------------- driving it

    /** Tidies up arenas whose test has ended. */
    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && !ACTIVE.isEmpty()) {
            for (Arena arena : List.copyOf(ACTIVE)) {
                if (arena.info.isDone()) {
                    ACTIVE.remove(arena);
                    arena.cleanUp();
                }
            }
        }
    }

    /** Whether somebody from this arena called this lightning, also if they have left since then. */
    public boolean called(LightningBolt bolt) {
        return bolt.getCause() instanceof TestPlayer player && player.isFrom(this);
    }

    /** The random bolts around a thrown hammer can strike beyond the walls. They must not hurt anybody in the next arena, not even when their own test is over. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLightning(EntityStruckByLightningEvent event) {
        if (event.getLightning().getCause() instanceof TestPlayer player && !player.arena().bounds().contains(event.getEntity().position())) {
            event.setCanceled(true);
        }
    }

    /**
     * As long as a storm is on, and Thor brings one, the game lets lightning strike somewhere around every player and prefers creatures, with 5 damage. That would hurt somebody in any arena.
     * Bolts that a test or the mod itself wants are not meant.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onNaturalLightning(EntityJoinLevelEvent event) {
        if (event.getEntity().getClass() == LightningBolt.class && ACTIVE.stream().noneMatch(arena -> arena.entities.contains(event.getEntity()))) {
            event.setCanceled(true);
        }
    }

    /** Notes from now on who hurts this creature. {@link #whoHurt} tells it by the same name, for the message when that was not as intended. */
    public void watch(String name, LivingEntity victim) {
        this.wounds.put(victim, new ArrayList<>());
        this.watched.put(name, victim);
    }

    public String whoHurt(String name) {
        return String.join(", ", this.wounds.getOrDefault(this.watched.get(name), List.of()));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent event) {
        for (Arena arena : ACTIVE) {
            List<String> wounds = arena.wounds.get(event.getEntity());
            if (wounds != null) {
                Entity by = event.getSource().getDirectEntity();
                wounds.add(String.format(Locale.ROOT, "%.1f by %s%s at tick %d", event.getAmount(), event.getSource().getMsgId(), by == null ? "" : " of " + by.getName().getString(), arena.ticks));
            }
        }
    }

    /**
     * Mobs stand still where the world is not loaded yet, and the test server is so fast that thousands of ticks can pass before
     * it has loaded the outer parts of a large arena by itself. So everything up to two chunks (32 blocks) around the arena is
     * loaded right away and stays active: a thrown hammer may fly over the wall and has to find its way back.
     */
    private void loadSurroundings() {
        BlockPos from = this.block(-this.centre, 0, -this.centre);
        BlockPos to = this.block(this.centre, 0, this.centre);
        for (int x = (from.getX() >> 4) - 2; x <= (to.getX() >> 4) + 2; x++) {
            for (int z = (from.getZ() >> 4) - 2; z <= (to.getZ() >> 4) + 2; z++) {
                this.keepLoaded(x, z);
            }
        }
    }

    /**
     * Loads the world between two places outside of the arena and keeps it active. In the game it is loaded around every player; the test server is
     * so fast that a weapon would have to wait there until the world has been made.
     */
    public void loadWay(Vec3 from, Vec3 to) {
        int steps = Mth.ceil(from.distanceTo(to) / 8.0D);
        for (int step = 0; step <= steps; step++) {
            BlockPos place = new BlockPos(from.lerp(to, (double) step / steps));
            for (int x = (place.getX() >> 4) - 1; x <= (place.getX() >> 4) + 1; x++) {
                for (int z = (place.getZ() >> 4) - 1; z <= (place.getZ() >> 4) + 1; z++) {
                    this.keepLoaded(x, z);
                }
            }
        }
    }

    /**
     * Loading alone is not enough: before the world there is awake, nothing that falls to the ground can be found. Most tests wait for that with their first tick, but some do everything at
     * once.
     */
    private void wakeUp() {
        for (int i = 0; i < LONGEST_WAKING && !this.isAwake(); i++) {
            if (!this.level().getChunkSource().pollTask()) {
                LockSupport.parkNanos(100_000L);
            }
        }
    }

    private void keepLoaded(int x, int z) {
        if (this.keeps.add(ChunkPos.asLong(x, z)) && KEPT.merge(ChunkPos.asLong(x, z), 1, Integer::sum) == 1) {
            this.level().setChunkForced(x, z, true);
        }
        this.level().getChunk(x, z);
    }

    private boolean isAwake() {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                if (!this.level().isPositionEntityTicking(this.block(x * this.centre, 0, z * this.centre))) {
                    return false;
                }
            }
        }
        return true;
    }

    private void tick() {
        if (this.info.isDone() || !this.awake && !(this.awake = this.isAwake())) {
            return;
        }
        this.ticks++;
        try {
            for (TestPlayer player : List.copyOf(this.players)) {
                player.clientTick();
            }
            for (Task task : List.copyOf(this.tasks)) {
                if (this.info.isDone()) {
                    return;
                }
                if (task.repeat || (task.condition == null ? this.ticks >= task.dueTick : task.condition.getAsBoolean())) {
                    if (!task.repeat) {
                        this.tasks.remove(task);
                    }
                    task.action.run();
                }
            }
        } catch (Throwable problem) {
            this.info.fail(problem);
        }
    }

    /** Hundreds of arenas follow one another, and the game remembers every test to its end. So nothing of this one may stay behind, or the memory runs out. */
    private void cleanUp() {
        for (TestPlayer player : List.copyOf(this.players)) {
            player.leave();
            player.isForgotten();
        }
        this.entities.forEach(Entity::discard);
        this.find(Entity.class).stream().filter(entity -> !(entity instanceof net.minecraft.world.entity.player.Player)).forEach(Entity::discard);
        this.entities.clear();
        this.tasks.clear();
        for (long chunk : this.keeps) {
            if (KEPT.merge(chunk, -1, Integer::sum) == 0) {
                KEPT.remove(chunk);
                this.level().setChunkForced(ChunkPos.getX(chunk), ChunkPos.getZ(chunk), false);
            }
        }
        this.keeps.clear();
        this.wounds.clear();
        this.watched.clear();
    }

    /** For so many ticks the entity stands still like one that is too far away from every player to be simulated. It is still there and can be seen. */
    public void leavesSimulation(Entity entity, int ticks) {
        EntityTickList ticking = Reflect.get(this.level(), ServerLevel.class, "entityTickList");
        ticking.remove(entity);
        this.after(ticks, () -> ticking.add(entity));
    }

    /** Access to private Minecraft fields a test needs for its set-up. Do not use it on the mod: test what players notice. */
    static final class Reflect {
        private Reflect() {
        }

        @SuppressWarnings("unchecked")
        static <T> T get(Object owner, Class<?> type, String name) {
            try {
                return (T) field(type, name).get(owner);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        static void set(Object owner, Class<?> type, String name, Object value) {
            try {
                field(type, name).set(owner, value);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        private static Field field(Class<?> type, String name) throws NoSuchFieldException {
            Field field = type.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        }
    }
}
