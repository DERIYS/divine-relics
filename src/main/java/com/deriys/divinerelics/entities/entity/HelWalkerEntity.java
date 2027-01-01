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

/** One of the walking dead out of the cold of Helheim: its blows freeze. */
public class HelWalkerEntity extends WalkingDead {
    private static final AttributeModifier FAST_SPEED_MODIFIER = new AttributeModifier("FastSpeed", DivineRelicsCommonConfig.HEL_WALKER_SPEED_MODIFIER.get(), AttributeModifier.Operation.MULTIPLY_BASE);
    public static final int FREEZING_TIME = DivineRelicsCommonConfig.HEL_WALKER_FREEZING_TIME.get();
    /** The same as for the Draugr, but shorter: a Hel Walker runs slower, so with more than 4 ticks, walking away begins to be enough. */
    private static final int STAND_STILL_TICKS = 4;
    private static final String[] ATTACKS = {
            "animation.hel_walker.attack_1",
            "animation.hel_walker.attack_2",
            "animation.hel_walker.attack_3"
    };

    private final SoundEvent[] attackSounds = {
            DRSounds.HEL_WALKER_ATTACK_1.get(),
            DRSounds.HEL_WALKER_ATTACK_2.get(),
            DRSounds.HEL_WALKER_ATTACK_3.get(),
    };

    private final SoundEvent[] ambientSounds = {
            DRSounds.HEL_WALKER_AMBIENT_1.get(),
            DRSounds.HEL_WALKER_AMBIENT_2.get(),
            DRSounds.HEL_WALKER_AMBIENT_3.get(),
            DRSounds.HEL_WALKER_AMBIENT_4.get(),
            DRSounds.HEL_WALKER_AMBIENT_5.get(),
            DRSounds.HEL_WALKER_AMBIENT_6.get(),
    };

    private final SoundEvent[] hitSounds = {
            DRSounds.HEL_WALKER_HIT_1.get(),
            DRSounds.HEL_WALKER_HIT_2.get(),
            DRSounds.HEL_WALKER_HIT_3.get(),
            DRSounds.HEL_WALKER_HIT_4.get(),
            DRSounds.HEL_WALKER_HIT_5.get()
    };

    public HelWalkerEntity(EntityType<? extends HelWalkerEntity> entityType, Level level) {
        super(entityType, level, "hel_walker", ATTACKS, FAST_SPEED_MODIFIER, STAND_STILL_TICKS);
    }

    @Override
    protected int chooseAttack() {
        return RAND.nextInt(ATTACKS.length);
    }

    @Override
    protected void afflict(LivingEntity victim) {
        victim.setTicksFrozen(victim.getTicksFrozen() + FREEZING_TIME);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.FOLLOW_RANGE, DivineRelicsCommonConfig.HEL_WALKER_FOLLOW_RANGE.get())
                .add(Attributes.MAX_HEALTH, DivineRelicsCommonConfig.HEL_WALKER_HP.get())
                .add(Attributes.KNOCKBACK_RESISTANCE, DivineRelicsCommonConfig.HEL_WALKER_KB_RESISTANCE.get())
                .add(Attributes.MOVEMENT_SPEED, 0.22F)
                .add(Attributes.ATTACK_DAMAGE, DivineRelicsCommonConfig.HEL_WALKER_DAMAGE.get())
                .add(Attributes.ARMOR, DivineRelicsCommonConfig.HEL_WALKER_ARMOR.get())
                .add(Attributes.SPAWN_REINFORCEMENTS_CHANCE);
    }

    @Override
    protected SoundEvent getAttackSound() {
        return this.attackSounds[RAND.nextInt(this.attackSounds.length)];
    }

    @Override
    protected SoundEvent getBlowSound() {
        return DRSounds.HEL_WALKER_BLOW.get();
    }

    @Override
    protected SoundEvent getArmorSound() {
        return DRSounds.HEL_WALKER_STEP.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource damageSource) {
        return this.hitSounds[RAND.nextInt(this.hitSounds.length)]; // was nextInt(0, 3): hit sounds 4 and 5 never played
    }

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return this.ambientSounds[RAND.nextInt(this.ambientSounds.length)];
    }

    @Override
    protected SoundEvent getDeathSound() {
        return DRSounds.HEL_WALKER_DEATH.get();
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource blow, int looting, boolean hitByPlayer) {
        super.dropCustomDeathLoot(blow, looting, hitByPlayer);
        if (RAND.nextFloat() > 0.5f) {
            this.spawnAtLocation(new ItemStack(DRItems.HACKSILVER.get(), RAND.nextInt(0, 3)));
        }

        if (RAND.nextFloat() < 0.02f) {
            this.spawnAtLocation(new ItemStack(DRItems.HARMONY_MUSIC_DISK.get()));
        }
    }
}
