package com.deriys.divinerelics.miniboss.traveller;

import com.deriys.divinerelics.entities.ai.thor.ThorShieldKnockback.OnShield;
import com.deriys.divinerelics.miniboss.BossBlow;
import com.deriys.divinerelics.miniboss.BossColor;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossStats;
import com.deriys.divinerelics.miniboss.MiniBoss;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

import java.util.List;

/** A knight in heavy armour with a sword as long as himself: slow, unstoppable, and dangerous to whoever is impatient. */
public class Traveller extends MiniBoss {
    /** So many blocks a second its feet walk in the animation. */
    private static final double WALK = 1.34D;

    public Traveller(EntityType<? extends Monster> type, Level level) {
        super(type, level);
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

    /** He gives way to nothing: every blow goes the way of his sword. */
    @Override
    protected void strike(BossMove move, int hit) {
        if (move == TravellerMoves.SWEEP) { // a good half circle, level, from his left to his right
            BossBlow.of(this, TravellerSettings.SWEEP_DAMAGE.get()).red().throwing(2.6D, 3.0D, 0.5D).swing(3.1D, -100.0D, 100.0D);
        } else if (move == TravellerMoves.SPIN) { // all the way round, against the sweep
            BossBlow.of(this, TravellerSettings.SPIN_DAMAGE.get()).throwing(1.6D, -2.0D, 0.3D).swing(3.2D, -180.0D, 180.0D);
        } else if (move == TravellerMoves.SLAM) {
            BossBlow.of(this, TravellerSettings.SLAM_DAMAGE.get()).onShield(OnShield.DISABLES, 0.5D).throwing(2.8D, 0.0D, 0.6D).strip(0.0D, 3.4D, 0.9D);
        }
    }
}
