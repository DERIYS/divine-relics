package com.deriys.divinerelics.entities.entity;

import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.entities.ai.TimedAttack;
import com.deriys.divinerelics.entities.client.SyncedAnimationController;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.LookAtTradingPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib3.core.IAnimatable;
import software.bernie.geckolib3.core.PlayState;
import software.bernie.geckolib3.core.builder.AnimationBuilder;
import software.bernie.geckolib3.core.builder.ILoopType;
import software.bernie.geckolib3.core.event.predicate.AnimationEvent;
import software.bernie.geckolib3.core.manager.AnimationData;
import software.bernie.geckolib3.core.manager.AnimationFactory;
import software.bernie.geckolib3.util.GeckoLibUtil;

import java.util.List;

/**
 * Brok and Sindri: merchants and nothing else.
 * <p>
 * They are built on {@link AbstractVillager}, the merchant base shared with the wandering trader, not on
 * {@code Villager}. So they have no profession, brain, job site, bed or gossip, never breed, take no part in raids and
 * are never turned into zombie villagers or witches. What they keep is the trading: materials that unlock level by level
 * as they gain trading experience, and their own restock timer. What they join to relics they do for everybody from the
 * beginning, as often as somebody brings them the parts.
 */
public abstract class DwarfMerchantEntity extends AbstractVillager implements IAnimatable {
    private static final int RESTOCK_INTERVAL = DivineRelicsCommonConfig.BROK_AND_SINDRI_RESTOCK_TIME.get();
    /** Ticks after a level-up trade until the new offers appear, as for villagers (and only once trading ended). */
    private static final int LEVEL_UP_DELAY = 40;
    private static final byte HAPPY_PARTICLES_EVENT = 14;

    /** An attack lasts as long as its animation and hits when the hammer comes down, or when Sindri's hands arrive. */
    public static final int ATTACK_DURATION = 20;
    public static final int ATTACK_IMPACT_TICK = 8;
    /** Extra reach of the blow itself, so that whoever was close enough when it began cannot simply lean out of it. */
    private static final float ATTACK_RANGE = 1.0F;
    private static final EntityDataAccessor<Boolean> ATTACKING =
            SynchedEntityData.defineId(DwarfMerchantEntity.class, EntityDataSerializers.BOOLEAN);
    /** Game time at which the current attack started on the server: clients play its animation from there. */
    private static final EntityDataAccessor<Integer> ATTACK_START_TIME =
            SynchedEntityData.defineId(DwarfMerchantEntity.class, EntityDataSerializers.INT);
    /** Server: the current attack's progress (see {@link #startAttack}). */
    private final TimedAttack attack = new TimedAttack();

    private final AnimationFactory factory = GeckoLibUtil.createFactory(this);
    private final String walkAnimation;
    private final String idleAnimation;
    private final String attackAnimation;

    private int tradeLevel = 1;
    private int tradeXp;
    private int levelUpTimer;
    private boolean tradedRecently;
    private long lastRestockTime = 0;
    private boolean waitsForGoods;

    protected DwarfMerchantEntity(EntityType<? extends DwarfMerchantEntity> entityType, Level level, String walkAnimation, String idleAnimation, String attackAnimation) {
        super(entityType, level);
        this.walkAnimation = walkAnimation;
        this.idleAnimation = idleAnimation;
        this.attackAnimation = attackAnimation;
    }

    /** This dwarf's trades: for each level, from 1 on, the offers it unlocks. */
    protected abstract Int2ObjectMap<VillagerTrades.ItemListing[]> getTradesByLevel();

    /** What this dwarf makes of the parts somebody brings. It never sells out. */
    protected abstract List<MerchantOffer> getJoinings();

    /** What he only has for this customer, or only for now. */
    protected List<MerchantOffer> getSpecials(@Nullable Player customer) {
        return List.of();
    }

    /** New goods have arrived. */
    protected void whenRestocked() {
    }

    private int getLastLevel() {
        return this.getTradesByLevel().size();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MOVEMENT_SPEED, 0D)
                .add(Attributes.FOLLOW_RANGE, 5.0D)
                .add(Attributes.MAX_HEALTH, 1000D)
                .add(Attributes.ATTACK_DAMAGE, 10D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new StrikeGoal(this));
        this.goalSelector.addGoal(2, new LookAtTradingPlayerGoal(this));
        this.goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 1.0D));
        this.goalSelector.addGoal(4, new FloatGoal(this));
        this.targetSelector.addGoal(1, new DefendEachOtherGoal(this).setAlertOthers());
    }

    /** Strikes as often and from as far as with Minecraft's own goal, but the blow lands during the attack animation and not before it. */
    private static final class StrikeGoal extends MeleeAttackGoal {
        private final DwarfMerchantEntity dwarf;

        private StrikeGoal(DwarfMerchantEntity dwarf) {
            super(dwarf, 1.0D, false);
            this.dwarf = dwarf;
        }

        @Override
        protected void checkAndPerformAttack(LivingEntity target, double distanceSqr) {
            if (distanceSqr <= this.getAttackReachSqr(target) && this.isTimeToAttack() && !this.dwarf.attack.isRunning()) {
                this.resetAttackCooldown();
                this.dwarf.startAttack(target);
            }
        }
    }

    /** Brok and Sindri stand by each other. Minecraft's own goal only calls mobs of exactly the same kind, so Brok never called Sindri. */
    private static final class DefendEachOtherGoal extends HurtByTargetGoal {
        private DefendEachOtherGoal(DwarfMerchantEntity dwarf) {
            super(dwarf);
        }

        @Override
        protected void alertOthers() {
            LivingEntity attacker = this.mob.getLastHurtByMob();
            double range = this.getFollowDistance();
            for (DwarfMerchantEntity brother : this.mob.level.getEntitiesOfClass(DwarfMerchantEntity.class, this.mob.getBoundingBox().inflate(range))) {
                if (attacker != null && brother != this.mob && brother != attacker && brother.getTarget() == null) {
                    this.alertOther(brother, attacker);
                }
            }
        }
    }

    // ---------------------------------------------------------------- fighting

    /** Starts a blow at {@code target}. It plays out to the end on its own (see {@link #tick}), so animation and hit always stay together. */
    public void startAttack(@Nullable LivingEntity target) {
        this.entityData.set(ATTACKING, true);
        this.entityData.set(ATTACK_START_TIME, (int) this.level.getGameTime());
        this.attack.start(target);
    }

    public boolean isAttacking() {
        return this.entityData.get(ATTACKING);
    }

    private void performAttackImpact() {
        this.swing(InteractionHand.MAIN_HAND);
        LivingEntity target = this.attack.getTarget();
        if (target != null && this.attack.targetInReach(this, TimedAttack.meleeRangeSqr(this, target, ATTACK_RANGE)) && this.hasLineOfSight(target)) {
            this.doHurtTarget(target);
        }
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(ATTACKING, false);
        this.entityData.define(ATTACK_START_TIME, 0);
    }

    // ---------------------------------------------------------------- trading

    @Override
    public int getVillagerXp() {
        return this.tradeXp;
    }

    @Override
    public boolean canRestock() {
        return true; // they restock on their own timer, see tick()
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.is(Items.VILLAGER_SPAWN_EGG) || !this.isAlive() || this.isTrading() || player.isSecondaryUseActive()) {
            return super.mobInteract(player, hand);
        }
        if (hand == InteractionHand.MAIN_HAND) {
            player.awardStat(Stats.TALKED_TO_VILLAGER);
        }
        if (!this.level.isClientSide && !this.getOffers().isEmpty()) {
            this.updateTrades(player);
            this.setTradingPlayer(player);
            this.openTradingScreen(player, this.getDisplayName(), this.tradeLevel);
        }
        return InteractionResult.sidedSuccess(this.level.isClientSide);
    }

    @Override
    protected void updateTrades() {
        this.updateTrades(null);
    }

    private void updateTrades(@Nullable Player customer) {
        MerchantOffers before = this.offers == null ? new MerchantOffers() : this.offers;
        MerchantOffers now = new MerchantOffers();
        for (int level = 1; level <= this.tradeLevel; level++) {
            for (VillagerTrades.ItemListing listing : this.getTradesByLevel().get(level)) {
                now.add(listing.getOffer(this, this.random));
            }
        }
        now.addAll(this.getSpecials(customer));
        for (MerchantOffer offer : now) {
            before.stream().filter(old -> isSameTrade(old, offer)).findFirst().ifPresent(old -> sell(offer, old.getUses()));
        }
        now.addAll(this.getJoinings());
        this.offers = now;
    }

    private static boolean isSameTrade(MerchantOffer one, MerchantOffer other) {
        return one.getMaxUses() == other.getMaxUses() && ItemStack.matches(one.getBaseCostA(), other.getBaseCostA()) && ItemStack.matches(one.getCostB(), other.getCostB())
                && ItemStack.matches(one.getResult(), other.getResult());
    }

    private static void sell(MerchantOffer offer, int times) {
        for (int i = 0; i < times; i++) {
            offer.increaseUses();
        }
    }

    @Override
    protected void rewardTradeXp(MerchantOffer offer) {
        int playerXp = 3 + this.random.nextInt(4);
        this.tradeXp += offer.getXp();
        this.tradedRecently = true;
        if (this.tradeLevel < this.getLastLevel() && this.tradeXp >= VillagerData.getMaxXpPerLevel(this.tradeLevel)) {
            this.levelUpTimer = LEVEL_UP_DELAY;
            playerXp += 5;
        }
        if (offer.shouldRewardExp()) {
            this.level.addFreshEntity(new ExperienceOrb(this.level, this.getX(), this.getY() + 0.5D, this.getZ(), playerXp));
        }
    }

    @Override
    protected void customServerAiStep() {
        if (!this.isTrading() && this.levelUpTimer > 0 && --this.levelUpTimer <= 0) {
            this.tradeLevel++;
            this.updateTrades();
            this.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 0));
        }
        if (this.tradedRecently) {
            this.tradedRecently = false;
            this.level.broadcastEntityEvent(this, HAPPY_PARTICLES_EVENT);
        }
        super.customServerAiStep();
    }

    @Override
    public void handleEntityEvent(byte event) {
        if (event == HAPPY_PARTICLES_EVENT) {
            this.addParticlesAroundSelf(ParticleTypes.HAPPY_VILLAGER);
        } else {
            super.handleEntityEvent(event);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level.isClientSide) {
            if (this.isAlive() && this.attack.tick(this, ATTACK_IMPACT_TICK, ATTACK_DURATION, this::performAttackImpact)) {
                this.entityData.set(ATTACKING, false);
            }
            long currentTime = this.level.getGameTime();
            if (!this.isTrading() && this.isSoldOut(currentTime) && currentTime - this.lastRestockTime >= RESTOCK_INTERVAL) {
                this.restockTrades();
                this.lastRestockTime = currentTime;
            }
        }
    }

    private void restockTrades() {
        if (this.offers != null) {
            for (MerchantOffer offer : this.offers) {
                offer.resetUses();
            }
            this.whenRestocked();
            this.updateTrades();
        }
    }

    /** Whether something is sold out. New goods take their time from the moment at which this is first noticed. */
    private boolean isSoldOut(long now) {
        if (this.offers != null) {
            for (MerchantOffer offer : this.offers) {
                if (offer.isOutOfStock()) {
                    if (!this.waitsForGoods) {
                        this.lastRestockTime = now;
                        this.waitsForGoods = true;
                    }
                    return true;
                }
            }
        }
        this.waitsForGoods = false;
        return false;
    }

    // ---------------------------------------------------------------- saving

    @Override
    public void addAdditionalSaveData(CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        compound.putInt("TradeLevel", this.tradeLevel);
        compound.putInt("Xp", this.tradeXp);
        compound.putLong("LastRestockTime", this.lastRestockTime);
        compound.putBoolean("NeedsRestock", this.waitsForGoods);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        if (compound.contains("TradeLevel")) {
            this.tradeLevel = compound.getInt("TradeLevel");
        } else if (compound.contains("VillagerData", Tag.TAG_COMPOUND)) {
            // Saved while they were still villagers (older versions and the shop structure itself).
            this.tradeLevel = compound.getCompound("VillagerData").getInt("level");
        }
        this.tradeLevel = Math.max(1, Math.min(this.tradeLevel, this.getLastLevel()));
        this.tradeXp = compound.getInt("Xp");
        if (compound.contains("LastRestockTime")) {
            this.lastRestockTime = compound.getLong("LastRestockTime");
        }
        // Says that the restock timer is already running. It was not saved, so the timer started over every time the shop
        // was reloaded, and players who came and went (or restarted the game) could wait for a restock forever.
        this.waitsForGoods = compound.getBoolean("NeedsRestock");
        if (this.offers != null) {
            this.updateTrades(); // what was saved may come from an older version, with other trades, or from before somebody changed the settings
        }
    }

    // ---------------------------------------------------------------- everything else a villager would do

    /** They stay at their shop: villagers never despawn, and neither do they now that they are no villagers. */
    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Nullable
    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob otherParent) {
        return null;
    }

    /** Players cannot hurt them; everything else can (and gets hit back). */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof Player) {
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    public void thunderHit(ServerLevel level, LightningBolt lightning) {
    }

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource damageSource) {
        return SoundEvents.GENERIC_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.GENERIC_DEATH;
    }

    @Override
    public SoundEvent getNotifyTradeSound() {
        return null;
    }

    @Override
    protected SoundEvent getTradeUpdatedSound(boolean tradeAvailable) {
        return null;
    }

    // ---------------------------------------------------------------- animation

    private <E extends IAnimatable> PlayState predicate(AnimationEvent<E> event) {
        if (this.isAttacking() && SyncedAnimationController.playAttack(event, this.level, this.attackAnimation, this.entityData.get(ATTACK_START_TIME), ATTACK_DURATION)) {
            return PlayState.CONTINUE;
        }
        String animation = event.isMoving() ? this.walkAnimation : this.idleAnimation;
        event.getController().setAnimation(new AnimationBuilder().addAnimation(animation, ILoopType.EDefaultLoopTypes.LOOP));
        return PlayState.CONTINUE;
    }

    @Override
    public void registerControllers(AnimationData animationData) {
        animationData.addAnimationController(new SyncedAnimationController<>(this, "controller",
                0, this::predicate).withBlending());
    }

    @Override
    public AnimationFactory getFactory() {
        return this.factory;
    }
}
