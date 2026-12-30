package com.deriys.divinerelics.miniboss.hateful;

import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback;
import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback.OnShield;
import com.deriys.divinerelics.entities.client.miniboss.hateful.HatefulFireView;
import com.deriys.divinerelics.entities.client.sound.ShotSounds;
import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.miniboss.BossSounds;
import com.deriys.divinerelics.thor.RedAttackDamage;
import com.deriys.divinerelics.util.GroundRun;
import com.deriys.divinerelics.util.GroundSurface;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.IndirectEntityDamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * A line of fire that runs straight on over the ground, up and down over the terrain, and burns on for a moment where it has been. It goes out at walls, cliffs and water and
 * sets no block on fire.
 * <p>
 * Like Thor's shockwave, the server and every client move it by the same rules over the same blocks. It knows when it began, so whoever comes into sight later sees it where it is.
 */
public class HatefulFire extends Entity {
    /** Blocks per tick. */
    public static final double SPEED = 1.25D;
    /** It looks at the ground this often in every tick, so it never skips a block. */
    public static final int STEPS = 3;
    /** From her feet to where the axes hit the ground: the blades have been there already, so nothing burns yet, but nobody is safe. */
    public static final double FIRST = 1.7D;
    public static final double HALF_WIDTH = 0.6D;
    /** How high it reaches while it runs, and where it only burns on. */
    private static final double HEIGHT = 1.35D;
    private static final double LOW = 0.8D;
    /** Ticks between two times it hurts somebody who stays in it. */
    private static final int AGAIN = 10;

    private static final EntityDataAccessor<Integer> BORN = SynchedEntityData.defineId(HatefulFire.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> RANGE = SynchedEntityData.defineId(HatefulFire.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> LASTS = SynchedEntityData.defineId(HatefulFire.class, EntityDataSerializers.INT);

    /**
     * A place on its way.
     *
     * @param since in which tick of its life the fire got there
     * @param burns whether it burns on there. Not so close to her, and not in the air: it is too fast to fall into a ditch
     */
    public record Place(Vec3 ground, int since, boolean burns) {
    }

    /**
     * What it does to those it reaches while it runs. Everybody is struck once, however many lines belong to one attack.
     *
     * @param last whether it is the last blow of her attack
     */
    record Blow(double damage, double seconds, double push, double lift, boolean red, boolean last, Set<Integer> struck) {
    }

    @Nullable
    private Hateful owner;
    @Nullable
    private Blow blow;
    private Vec3 direction = new Vec3(0.0D, 0.0D, 1.0D);
    private final GroundRun run = new GroundRun();
    private final List<Place> way = new ArrayList<>();
    private boolean stopped;
    /** Up to which tick of its life it has run. */
    private int ran;

    public HatefulFire(EntityType<? extends HatefulFire> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    /** @param lasts how many ticks the ground burns behind it; 0 for a fire that leaves nothing behind that hurts */
    static void launch(Hateful owner, Vec3 feet, float yaw, double range, int lasts, Blow blow) {
        HatefulFire fire = new HatefulFire(DREntityTypes.HATEFUL_FIRE.get(), owner.level);
        fire.owner = owner;
        fire.blow = blow;
        double y = GroundSurface.nearest(owner.level, feet.x, feet.z, feet.y, 1, 2);
        fire.moveTo(feet.x, Double.isInfinite(y) ? feet.y : y, feet.z, yaw, 0.0F);
        fire.direction = Vec3.directionFromRotation(0.0F, yaw);
        fire.entityData.set(BORN, (int) owner.level.getGameTime());
        fire.entityData.set(RANGE, (float) (FIRST + range));
        fire.entityData.set(LASTS, lasts);
        owner.level.addFreshEntity(fire);
    }

    /** Where it runs, one block long. */
    public Vec3 heading() {
        return this.direction;
    }

    /** For how many ticks it burns on at every place and hurts whoever steps in. */
    public int getLasting() {
        return this.entityData.get(LASTS);
    }

    /** Whether it still runs on. Otherwise the ground at most burns where it has been. */
    public boolean isRunning() {
        return !this.stopped && !this.way.isEmpty();
    }

    /** Where it is now, or where it has gone out. */
    public Vec3 front() {
        return this.way.isEmpty() ? this.position() : this.way.get(this.way.size() - 1).ground;
    }

    /** The place on its way that still burns and is closest to somebody, or {@code null} if it burns nowhere any more. */
    @Nullable
    public Vec3 burningNear(Vec3 somebody) {
        int age = this.getAge();
        return this.way.stream().filter(place -> place.burns && age > place.since && age <= place.since + this.getLasting()).map(Place::ground)
                .min(Comparator.comparingDouble(place -> place.distanceToSqr(somebody))).orElse(null);
    }

    public int getAge() {
        return (int) this.level.getGameTime() - this.entityData.get(BORN);
    }

    @Override
    public void tick() {
        // Nothing of what other entities do each tick (fire, water, portals) concerns it, so super.tick() is left out.
        if (this.entityData.get(RANGE) <= 0.0F) {
            return; // a client that has not been told yet how far it runs
        }
        int age = this.getAge();
        boolean ran = !this.stopped;
        while (this.ran < age && !this.stopped) {
            int from = this.way.size();
            this.ran++;
            this.advance();
            List<Place> passed = this.way.subList(Math.max(0, from - 1), this.way.size());
            if (this.level.isClientSide) {
                HatefulFireView.runs(this, List.copyOf(this.way.subList(from, this.way.size())), from, age - this.ran);
            } else {
                this.strike(passed);
            }
        }
        if (this.level.isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ShotSounds.tick(this));
        } else {
            if (ran && this.stopped) {
                BossSounds.play(this.level, this.front(), "hateful", "flames_end", 2.5F);
            }
            if (age % AGAIN == 0) {
                this.burn(age);
            }
            if (this.stopped && age > this.ran + this.getLasting()) {
                this.discard();
            }
        }
    }

    /** One tick of its way. */
    private void advance() {
        double step = SPEED / STEPS;
        Vec3 from = this.way.isEmpty() ? this.position() : this.way.get(this.way.size() - 1).ground;
        for (double way = step * (this.way.size() + 1); way < FIRST + SPEED * this.ran + step - 1.0E-6D; way += step) {
            Vec3 next = way > this.entityData.get(RANGE) + 1.0E-6D ? null : this.run.step(this.level, from, this.direction.scale(step));
            if (next == null || !this.level.getFluidState(new BlockPos(next.x, next.y - 0.05D, next.z)).isEmpty()) {
                this.stopped = true;
                return;
            }
            this.way.add(new Place(next, this.ran, way >= FIRST && Math.abs(GroundSurface.at(this.level, next.x, next.z, next.y, 0.0D, 1) - next.y) < 0.01D));
            from = next;
        }
    }

    // ---------------------------------------------------------------- what it does to others

    /** Everybody between the place where it was a tick ago and the one where it is now. */
    private void strike(List<Place> passed) {
        if (this.blow == null || passed.isEmpty()) {
            return;
        }
        for (LivingEntity victim : this.near(passed)) {
            if (this.canReach(passed, victim, HEIGHT) && this.blow.struck.add(victim.getId())) {
                if (ThorShieldKnockback.hurtAndThrow(victim, this.direction.scale(this.blow.push), this.blow.lift, 0.5D, OnShield.LOWERS,
                        () -> this.strike(victim)).hurt()) {
                    victim.setSecondsOnFire((int) Math.round(this.blow.seconds));
                    BossSounds.play(this.level, victim.position(), "hateful", "flames_hit", 2.5F);
                }
            }
        }
    }

    private boolean strike(LivingEntity victim) {
        float damage = (float) this.blow.damage;
        return this.owner == null ? victim.hurt(this.damageSource(), damage) : this.owner.strikeFromAfar(this.blow.last, () -> victim.hurt(this.damageSource(), damage));
    }

    /** Whoever steps into it later is only burnt, as in any fire. */
    private void burn(int age) {
        List<Place> burning = this.way.stream().filter(place -> place.burns && age > place.since && age <= place.since + this.getLasting()).toList();
        if (burning.isEmpty()) {
            return;
        }
        for (LivingEntity victim : this.near(burning)) {
            if (this.canReach(burning, victim, LOW) && victim.hurt(DamageSource.IN_FIRE, HatefulSettings.GROUND_DAMAGE.get().floatValue())) {
                victim.setSecondsOnFire((int) Math.round(HatefulSettings.GROUND_CATCHES.get()));
            }
        }
    }

    /** Everybody close to one of these places. */
    private List<LivingEntity> near(List<Place> places) {
        AABB room = new AABB(places.get(0).ground, places.get(places.size() - 1).ground);
        for (Place place : places) { // hills and valleys in between
            room = room.minmax(new AABB(place.ground, place.ground));
        }
        return this.level.getEntitiesOfClass(LivingEntity.class, room.inflate(HALF_WIDTH, 0.4D, HALF_WIDTH).expandTowards(0.0D, HEIGHT, 0.0D),
                victim -> victim != this.owner && victim.isAlive() && !victim.isSpectator());
    }

    /** Whether their body touches the fire, which is so high, at one of these places, and there is no wall in between. */
    private boolean canReach(List<Place> places, LivingEntity victim, double height) {
        AABB body = victim.getBoundingBox();
        for (Place place : places) {
            Vec3 ground = place.ground;
            double x = ground.x - Mth.clamp(ground.x, body.minX, body.maxX);
            double z = ground.z - Mth.clamp(ground.z, body.minZ, body.maxZ);
            if (x * x + z * z <= HALF_WIDTH * HALF_WIDTH && body.minY <= ground.y + height && body.maxY >= ground.y - 0.4D && this.isOpen(ground.add(0.0D, 0.5D, 0.0D), body)) {
                return true;
            }
        }
        return false;
    }

    private boolean isOpen(Vec3 from, AABB body) {
        Vec3 to = new Vec3(body.getCenter().x, Mth.clamp(from.y, body.minY, body.maxY), body.getCenter().z);
        return this.level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    /** It comes from the fire, not from her: a parry far away must not hurt her. */
    private DamageSource damageSource() {
        Entity attacker = this.owner == null ? this : this.owner;
        return this.blow != null && this.blow.red ? new RedAttackDamage(this, attacker) : new IndirectEntityDamageSource("mob", this, attacker);
    }

    // ---------------------------------------------------------------- what every entity needs

    @Override
    protected void defineSynchedData() {
        this.entityData.define(BORN, 0);
        this.entityData.define(RANGE, 0.0F);
        this.entityData.define(LASTS, 0);
    }

    @Override
    public @NotNull Packet<?> getAddEntityPacket() {
        // The usual direction in this message is rounded to more than a degree, far too coarse for a long way.
        return new ClientboundAddEntityPacket(this, Float.floatToRawIntBits(this.getYRot()));
    }

    @Override
    public void recreateFromPacket(@NotNull ClientboundAddEntityPacket packet) {
        super.recreateFromPacket(packet);
        float yaw = Float.intBitsToFloat(packet.getData());
        this.setYRot(yaw);
        this.direction = Vec3.directionFromRotation(0.0F, yaw);
    }

    @Override
    protected void readAdditionalSaveData(@NotNull CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(@NotNull CompoundTag tag) {
    }
}
