package com.deriys.divinerelics.miniboss.traveller;

import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback.OnShield;
import com.deriys.divinerelics.miniboss.BossBlow;
import com.deriys.divinerelics.miniboss.BossColor;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossStats;
import com.deriys.divinerelics.miniboss.BossStreak;
import com.deriys.divinerelics.miniboss.MiniBoss;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A knight in heavy armour with a sword as long as himself: slow, unstoppable, and dangerous to whoever is impatient. His armour breaks off him in two
 * steps, from behind it is weak from the beginning, and while his sword is planted in the ground he can neither move nor defend himself.
 */
public class Traveller extends MiniBoss {
    /** How many pieces of his armour have broken off: 0, 1 or 2. */
    private static final EntityDataAccessor<Byte> BROKEN = SynchedEntityData.defineId(Traveller.class, EntityDataSerializers.BYTE);
    /** So many blocks a second his feet walk in the animation. */
    private static final double WALK = 1.34D;
    /** How far ahead of his feet the sword comes down in the slam. */
    private static final double SLAM_POINT = 2.8D;
    /** The ticks of the charge at which he can strike somebody. */
    private static final int CHARGE_FROM = 15;
    private static final int CHARGE_TO = 33;
    /** From one tick to the other his sword is in the ground. */
    private static final int SWORD_IN = 22;
    private static final int SWORD_OUT = 69;

    private final PlantedSword plantedSword = new PlantedSword(this);
    /** Whom the current movement has struck already. */
    private final Set<Integer> struck = new HashSet<>();
    private int slamsLeft;
    /** How much of its full way he leaps in this slam. */
    private double leap = 1.0D;

    public Traveller(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.maxUpStep = 1.0F; // he does not hop
    }

    public static AttributeSupplier.Builder createAttributes() {
        return TravellerSettings.STATS.attributes(WALK);
    }

    @Override
    public String getBossName() {
        return "traveller";
    }

    @Override
    public List<BossMove> getMoves() {
        return TravellerMoves.ALL;
    }

    @Override
    protected BossStats getStats() {
        return TravellerSettings.STATS;
    }

    @Override
    public BossColor getColor() {
        return BossColor.GREEN;
    }

    // ---------------------------------------------------------------- which attack

    /** The spin is his answer to somebody beside or behind him, everything else is for those he sees. */
    @Override
    protected boolean canBegin(BossMove move, LivingEntity target) {
        if (move == TravellerMoves.SPIN) {
            LivingEntity attacker = this.getLastHurtByMob();
            boolean isSurrounded = this.getFoes().all().stream().anyMatch(foe -> !this.isBefore(foe) && this.distanceBetweenBodies(foe) <= move.getFarthest());
            return isSurrounded || !this.isBefore(target) || attacker != null && attacker.isAlive() && !this.isBefore(attacker) && this.distanceBetweenBodies(attacker) <= move.getFarthest();
        }
        return this.isBefore(target);
    }

    @Override
    public List<BossStreak> getStreaks() {
        return TravellerMoves.STREAKS;
    }

    /** In the middle of a streak he turns to wherever the last blow has thrown them. A spin may begin one against everybody, everything else only against those he sees. */
    @Override
    protected boolean canFollow(BossMove move, LivingEntity target) {
        return this.getStreak().next() != null || move == TravellerMoves.SPIN || this.isBefore(target);
    }

    /** Whether somebody is in front of him, up to 70 degrees aside. */
    private boolean isBefore(LivingEntity other) {
        return this.ahead(other.position()) > 0.34D;
    }

    /** 1 for a place straight ahead of him, 0 beside him, -1 right behind him. */
    private double ahead(Vec3 place) {
        return place.subtract(this.position()).multiply(1.0D, 0.0D, 1.0D).normalize().dot(this.forward());
    }

    // ---------------------------------------------------------------- his attacks

    @Override
    protected void during(BossMove move, int tick) {
        if (tick == 0) { // not for a slam that follows another one, see there
            this.struck.clear();
            this.slamsLeft = move == TravellerMoves.SLAM && this.getHealth() < this.getMaxHealth() * TravellerSettings.SLAMS_IN_A_ROW_BELOW.get() ? TravellerSettings.SLAMS_IN_A_ROW.get() - 1 : 0;
        }
        if (move == TravellerMoves.CHARGE && tick >= CHARGE_FROM && tick <= CHARGE_TO) {
            this.charge(tick);
        } else if (move == TravellerMoves.PLANTED) {
            this.plantedSword.tick(tick);
        } else if (move == TravellerMoves.SLAM) {
            this.slam(tick);
        }
    }

    /** Whoever gets in the way of the charge is carried along: thrown so far that he does not run through them. */
    private void charge(int tick) {
        BossMove charge = TravellerMoves.CHARGE;
        double left = charge.ahead(charge.getDuration()) - charge.ahead(tick);
        BossBlow.of(this, TravellerSettings.CHARGE_DAMAGE.get()).red().throwing(Math.max(4.4D, left + 3.5D), 0.0D, 0.7D).whom(this::strikesFirst).strip(-0.4D, 3.3D, 0.9D);
    }

    private void slam(int tick) {
        LivingEntity target = this.getMoveTarget();
        if (tick == TravellerMoves.SLAM.getHit(0) - 11) { // before he takes off: the sword is to come down on his enemy, not behind them
            double far = target == null ? Double.MAX_VALUE : target.position().subtract(this.position()).horizontalDistance();
            this.leap = Mth.clamp((far - SLAM_POINT) / TravellerMoves.SLAM.ahead(TravellerMoves.SLAM.getDuration()), 0.0D, 1.0D);
        }
        if (tick == TravellerMoves.SLAM.getFreeFrom() && this.slamsLeft > 0 && target != null && target.isAlive()
                && this.distanceBetweenBodies(target) <= TravellerMoves.SLAM.getFarthest() && this.canReach(target)) {
            this.slamsLeft--;
            this.struck.clear();
            this.begin(TravellerMoves.SLAM, target); // its first tick is over with this one
        }
    }

    @Override
    protected boolean repeats(BossMove move) {
        return move == TravellerMoves.SLAM && this.slamsLeft > 0;
    }

    @Override
    protected double stride(BossMove move) {
        return move == TravellerMoves.SLAM ? this.leap : 1.0D;
    }

    /** He gives way to nothing: every blow goes the way of his sword. */
    @Override
    protected void strike(BossMove move, int hit) {
        if (move == TravellerMoves.SWEEP) { // a good half circle, level, from his left to his right
            BossBlow.of(this, TravellerSettings.SWEEP_DAMAGE.get()).from(BossBlow.From.LEFT).red().throwing(2.6D, 3.0D, 0.5D).swing(3.1D, -100.0D, 100.0D);
        } else if (move == TravellerMoves.SPIN) { // all the way round, against the sweep, and far enough away that he can charge after them
            BossBlow.of(this, TravellerSettings.SPIN_DAMAGE.get()).from(BossBlow.From.RIGHT).round().throwing(3.0D, -2.0D, 0.35D).swing(3.2D, -180.0D, 180.0D);
        } else if (move == TravellerMoves.SLAM) {
            BossBlow.of(this, TravellerSettings.SLAM_DAMAGE.get()).from(BossBlow.From.ABOVE).onShield(OnShield.DISABLES, 0.5D).throwing(2.8D, 0.0D, 0.6D).whom(this::strikesFirst).strip(0.0D, 3.4D, 0.9D);
            BossBlow.of(this, TravellerSettings.SPLINTER_DAMAGE.get()).onShield(OnShield.HOLDS, 0.5D).throwing(1.2D, 0.0D, 0.3D).whom(this::strikesFirst)
                    .burst(this.place(SLAM_POINT, 0.0D, 0.0D), 2.0D);
        }
    }

    private boolean strikesFirst(LivingEntity victim) {
        return this.struck.add(victim.getId());
    }

    // ---------------------------------------------------------------- nothing moves him

    private boolean isBoundToSword() {
        return this.getMove() == TravellerMoves.PLANTED && this.getMoveTick() >= SWORD_IN && this.getMoveTick() < SWORD_OUT;
    }

    @Override
    public void move(@NotNull MoverType type, @NotNull Vec3 way) {
        super.move(type, this.isBoundToSword() ? new Vec3(0.0D, way.y, 0.0D) : way);
    }

    // ---------------------------------------------------------------- his armour

    @Override
    protected double[] getStaggers() {
        return TravellerArmor.breaksAt();
    }

    /** How many pieces of his armour have broken off. */
    public int getBroken() {
        return this.entityData.get(BROKEN);
    }

    @Override
    public boolean hurt(@NotNull DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        double[] breaksAt = this.getStaggers();
        int broken = this.getBroken();
        if (hurt && this.isAlive() && broken < breaksAt.length && this.getHealth() <= this.getMaxHealth() * breaksAt[broken]) {
            this.entityData.set(BROKEN, (byte) (broken + 1)); // together with the stagger that this blow has begun
        }
        return hurt;
    }

    @Override
    public int getArmorValue() {
        return TravellerArmor.left(super.getArmorValue(), this.getBroken());
    }

    /** The planted sword counts last: armour holds off less of a large blow, so a doubled one would do more than twice the damage. */
    @Override
    protected float getDamageAfterArmorAbsorb(@NotNull DamageSource source, float amount) {
        float left = this.isFromBehind(source) && !source.isBypassArmor()
                ? CombatRules.getDamageAfterAbsorb(amount, Math.min(this.getArmorValue(), TravellerSettings.ARMOR_FROM_BEHIND.get().floatValue()), (float) this.getAttributeValue(Attributes.ARMOR_TOUGHNESS))
                : super.getDamageAfterArmorAbsorb(source, amount);
        return this.isBoundToSword() ? left * TravellerSettings.PLANTED_WEAKNESS.get().floatValue() : left;
    }

    /** Whether it comes out of the third of a circle behind his back. */
    private boolean isFromBehind(DamageSource source) {
        Vec3 from = source.getSourcePosition();
        return from != null && this.ahead(from) <= -0.5D;
    }

    // ---------------------------------------------------------------- saving

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(BROKEN, (byte) 0);
    }

    @Override
    public void addAdditionalSaveData(@NotNull CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("BrokenArmor", (byte) this.getBroken());
    }

    @Override
    public void readAdditionalSaveData(@NotNull CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(BROKEN, tag.getByte("BrokenArmor"));
    }
}
