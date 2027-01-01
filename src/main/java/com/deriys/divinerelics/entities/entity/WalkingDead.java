package com.deriys.divinerelics.entities.entity;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.ai.Pace;
import com.deriys.divinerelics.entities.ai.TimedAttack;
import com.deriys.divinerelics.entities.ai.WalkingDeadAttackGoal;
import com.deriys.divinerelics.entities.client.SyncedAnimationController;
import com.deriys.divinerelics.items.DraupnirSpear;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib3.core.IAnimatable;
import software.bernie.geckolib3.core.PlayState;
import software.bernie.geckolib3.core.builder.AnimationBuilder;
import software.bernie.geckolib3.core.builder.ILoopType;
import software.bernie.geckolib3.core.event.predicate.AnimationEvent;
import software.bernie.geckolib3.core.manager.AnimationData;
import software.bernie.geckolib3.core.manager.AnimationFactory;
import software.bernie.geckolib3.util.GeckoLibUtil;

import static com.deriys.divinerelics.items.HeimdallGauntlet.RAND;

/** What Draugr and Hel Walkers have in common: they shout, run after their victim while they swing, and appear in the same places. */
public abstract class WalkingDead extends Monster implements IAnimatable {
    private static final AttributeModifier SLOW_SPEED_MODIFIER = new AttributeModifier("SlowSpeed", -0.3, AttributeModifier.Operation.MULTIPLY_BASE);

    /** An attack lasts as long as its animations and hits halfway through them. */
    public static final int ATTACK_DURATION = 30;
    public static final int ATTACK_IMPACT_TICK = 15;
    /** Extra reach of the attack on top of the usual melee reach. */
    public static final float ATTACK_RANGE = 2.8F;
    /** In caves they only appear once for every this many times the game wants them to. */
    private static final int CAVE_RARITY = 3;
    private static final ResourceKey<Structure> DWARVEN_MINES = ResourceKey.create(Registry.STRUCTURE_REGISTRY, new ResourceLocation(DivineRelics.MODID, "dwarven_mines"));
    private static final ResourceKey<Structure> ASGARDIAN_CRATER = ResourceKey.create(Registry.STRUCTURE_REGISTRY, new ResourceLocation(DivineRelics.MODID, "asgardian_crater"));

    private static final EntityDataAccessor<Boolean> ATTACKING =
            SynchedEntityData.defineId(WalkingDead.class, EntityDataSerializers.BOOLEAN);
    /** Game time at which the current attack started on the server: clients play its animation from there. */
    private static final EntityDataAccessor<Integer> ATTACK_START_TIME =
            SynchedEntityData.defineId(WalkingDead.class, EntityDataSerializers.INT);
    /** Which of its attacks it plays, picked by the server so every client sees the same. */
    private static final EntityDataAccessor<Byte> ATTACK_ANIMATION =
            SynchedEntityData.defineId(WalkingDead.class, EntityDataSerializers.BYTE);

    private final AnimationFactory factory = GeckoLibUtil.createFactory(this);
    /** Server: the current attack's progress (see {@link #startAttack}). */
    private final TimedAttack attack = new TimedAttack();
    private final String name;
    private final String[] attacks;
    private final AttributeModifier fastSpeed;
    private final int standsStill;

    /**
     * @param name        as its animations are called
     * @param attacks     the animations of its attacks
     * @param fastSpeed   how it hurries after its victim
     * @param standsStill for how many ticks it stands still after its attack cry, before it runs after its victim again
     */
    protected WalkingDead(EntityType<? extends WalkingDead> entityType, Level level, String name, String[] attacks, AttributeModifier fastSpeed, int standsStill) {
        super(entityType, level);
        this.name = name;
        this.attacks = attacks;
        this.fastSpeed = fastSpeed;
        this.standsStill = standsStill;
    }

    /** Which of its attacks comes now. */
    protected abstract int chooseAttack();

    protected abstract SoundEvent getAttackSound();

    /** Its blade when it hits somebody. */
    protected abstract SoundEvent getBlowSound();

    /** What one hears of its armor at every step, besides the ground. */
    protected abstract SoundEvent getArmorSound();

    /** What a hit does to its victim besides the damage. */
    protected abstract void afflict(LivingEntity victim);

    // ---------------------------------------------------------------- attacks

    public void setAttacking(boolean attacking) {
        this.entityData.set(ATTACKING, attacking);
    }

    public boolean isAttacking() {
        return this.entityData.get(ATTACKING);
    }

    /**
     * Starts an attack on {@code target}. It plays out to the end on its own (see {@link #tick}), whether or not it
     * still has a target by then: its animation and its hit always stay together.
     */
    public void startAttack(@Nullable LivingEntity target) {
        this.setAttacking(true);
        this.entityData.set(ATTACK_START_TIME, (int) this.level.getGameTime());
        this.entityData.set(ATTACK_ANIMATION, (byte) this.chooseAttack());
        this.attack.start(target);
        this.level.playSound(null, this.getOnPos(), this.getAttackSound(), SoundSource.HOSTILE, 1.0f, RAND.nextFloat() * 0.1F + 0.95F);
    }

    private void performAttackImpact() {
        this.swing(InteractionHand.MAIN_HAND);
        // The swing always happens; it only lands on a target that is still alive, within reach and not behind a wall.
        LivingEntity target = this.attack.getTarget();
        if (target != null && this.attack.targetInReach(this, TimedAttack.meleeRangeSqr(this, target, ATTACK_RANGE))
                && this.hasLineOfSight(target) && this.doHurtTarget(target)) {
            this.level.playSound(null, target.getX(), target.getY(0.5D), target.getZ(), this.getBlowSound(), SoundSource.HOSTILE, 1.0F, this.getVoicePitch());
            if (target.isAlive() && !(target instanceof Player player && player.getAbilities().instabuild)) {
                this.afflict(target);
            }
        }
    }

    @Override
    public void tick() {
        super.tick();

        if (!this.level.isClientSide && this.isAlive()) {
            if (this.attack.tick(this, ATTACK_IMPACT_TICK, ATTACK_DURATION, this::performAttackImpact)) {
                this.setAttacking(false);
            }
            Pace.standStill(this, this.attack.hasJustStarted(this.standsStill));
        }

        LivingEntity target = this.getTarget();
        Pace.setChasing(this, this.fastSpeed, SLOW_SPEED_MODIFIER, target != null && target.isAlive());
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(ATTACKING, false);
        this.entityData.define(ATTACK_START_TIME, 0);
        this.entityData.define(ATTACK_ANIMATION, (byte) 0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.goalSelector.addGoal(1, new WalkingDeadAttackGoal(this));
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 1.0D));
        // Calls its kind nearby for help. The brackets have to stay empty: they are for mobs that should NOT be called.
        this.targetSelector.addGoal(1, (new HurtByTargetGoal(this)).setAlertOthers());
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Villager.class, true));
        this.goalSelector.addGoal(4, new FloatGoal(this));
    }

    @Override
    protected void playStepSound(@NotNull BlockPos pos, @NotNull BlockState state) {
        super.playStepSound(pos, state);
        this.playSound(this.getArmorSound(), 1.0F, this.getVoicePitch());
    }

    @Override
    public float getVoicePitch() {
        return DraupnirSpear.getRandomPitch();
    }

    // ---------------------------------------------------------------- animations

    private <E extends IAnimatable> PlayState predicate(AnimationEvent<E> event) {
        int variant = Mth.clamp(this.entityData.get(ATTACK_ANIMATION), 0, this.attacks.length - 1);
        if (this.isAttacking() && SyncedAnimationController.playAttack(event, this.level, this.attacks[variant], this.entityData.get(ATTACK_START_TIME), ATTACK_DURATION)) {
            return PlayState.CONTINUE;
        }
        String animation = "animation." + this.name + (event.isMoving() ? ".walk" : ".idle");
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

    // ---------------------------------------------------------------- where they appear

    public static boolean canSpawn(EntityType<? extends WalkingDead> entityType, ServerLevelAccessor accessor, MobSpawnType spawnType, BlockPos pos, RandomSource random) {
        return checkMobSpawnRules(entityType, accessor, spawnType, pos, random) && accessor.getDifficulty() != Difficulty.PEACEFUL
                && mayAppearHere(accessor, spawnType, pos);
    }

    /** They belong to the surface and to the mod's own ruins. In ordinary caves they are a rare surprise. */
    private static boolean mayAppearHere(ServerLevelAccessor accessor, MobSpawnType spawnType, BlockPos pos) {
        ServerLevel level = accessor.getLevel();
        if (spawnType != MobSpawnType.NATURAL || pos.getY() >= accessor.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ())
                || isInRuin(level, pos)) {
            return true;
        }
        // The same answer for all positions close by in the same tick, so that a group comes as a whole or not at all.
        long group = Mth.getSeed(pos.getX() >> 5, 0, pos.getZ() >> 5) ^ level.getGameTime();
        return RandomSource.create(group).nextInt(CAVE_RARITY) == 0;
    }

    private static boolean isInRuin(ServerLevel level, BlockPos pos) {
        StructureManager structures = level.structureManager();
        return structures.hasAnyStructureAt(pos) && (structures.getStructureWithPieceAt(pos, DWARVEN_MINES).isValid()
                || structures.getStructureWithPieceAt(pos, ASGARDIAN_CRATER).isValid());
    }
}
