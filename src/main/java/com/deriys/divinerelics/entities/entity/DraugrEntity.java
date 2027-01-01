package com.deriys.divinerelics.entities.entity;

import com.deriys.divinerelics.config.DivineRelicsCommonConfig;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.init.DRSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import static com.deriys.divinerelics.items.HeimdallGauntlet.RAND;

/** One of the walking dead with fire in it: its blows set on fire. */
public class DraugrEntity extends WalkingDead {
    private static final AttributeModifier FAST_SPEED_MODIFIER = new AttributeModifier("FastSpeed", DivineRelicsCommonConfig.DRAUGR_SPEED_MODIFIER.get(), AttributeModifier.Operation.MULTIPLY_BASE);

    public static final int BURNING_TIME = DivineRelicsCommonConfig.DRAUGR_BURNING_TIME.get();
    /**
     * For how long it stands still after its attack cry; then it runs after its victim again while it swings. Measured with 40 attacks each:
     * with 6 ticks, whoever sprints away from a Draugr that comes running always escapes, and whoever only walks away never does. With 4 it
     * catches almost everybody who sprints, and from 7 on, walking away begins to be enough.
     */
    private static final int STAND_STILL_TICKS = 6;
    /** A sweep, a backhand, and a leap with a slash from over the shoulder. The leap comes last: it is rarer than the others. */
    private static final String[] ATTACKS = {
            "animation.draugr.attack_2",
            "animation.draugr.attack_3",
            "animation.draugr.attack"
    };
    private static final int LEAP = ATTACKS.length - 1;
    private static final float LEAP_CHANCE = 0.2F;

    private final SoundEvent[] ambientSounds = {
            DRSounds.DRAUGR_AMBIENT_1.get(),
            DRSounds.DRAUGR_AMBIENT_2.get(),
            DRSounds.DRAUGR_AMBIENT_3.get(),
    };

    public DraugrEntity(EntityType<? extends DraugrEntity> entityType, Level level) {
        super(entityType, level, "draugr", ATTACKS, FAST_SPEED_MODIFIER, STAND_STILL_TICKS);
    }

    @Override
    protected int chooseAttack() {
        return RAND.nextFloat() < LEAP_CHANCE ? LEAP : RAND.nextInt(LEAP);
    }

    @Override
    protected void afflict(LivingEntity victim) {
        // Whoever is not burning can stand below zero (players at -20), which cut the burning short.
        victim.setRemainingFireTicks(Math.max(0, victim.getRemainingFireTicks()) + BURNING_TIME);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.FOLLOW_RANGE, DivineRelicsCommonConfig.DRAUGR_FOLLOW_RANGE.get())
                .add(Attributes.MAX_HEALTH, DivineRelicsCommonConfig.DRAUGR_HP.get())
                .add(Attributes.KNOCKBACK_RESISTANCE, DivineRelicsCommonConfig.DRAUGR_KB_RESISTANCE.get())
                .add(Attributes.MOVEMENT_SPEED, 0.22F)
                .add(Attributes.ATTACK_DAMAGE, DivineRelicsCommonConfig.DRAUGR_DAMAGE.get())
                .add(Attributes.ARMOR, DivineRelicsCommonConfig.DRAUGR_ARMOR.get())
                .add(Attributes.SPAWN_REINFORCEMENTS_CHANCE);
    }

    @Override
    protected SoundEvent getAttackSound() {
        return DRSounds.DRAUGR_ATTACK.get();
    }

    @Override
    protected SoundEvent getBlowSound() {
        return DRSounds.DRAUGR_BLOW.get();
    }

    @Override
    protected SoundEvent getArmorSound() {
        return DRSounds.DRAUGR_STEP.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return DRSounds.DRAUGR_HURT.get();
    }

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return this.ambientSounds[RAND.nextInt(0, 3)];
    }

    @Override
    protected SoundEvent getDeathSound() {
        return DRSounds.DRAUGR_DEATH.get();
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource blow, int looting, boolean hitByPlayer) {
        super.dropCustomDeathLoot(blow, looting, hitByPlayer);
        if (RAND.nextFloat() > 0.5f) {
            this.spawnAtLocation(new ItemStack(DRItems.HACKSILVER.get(), RAND.nextInt(0, 2)));
        }
        if (RAND.nextFloat() < 0.01f) {
            this.spawnAtLocation(new ItemStack(DRItems.SCAPE_THEME_MUSIC_DISK.get()));
        }
    }
}
