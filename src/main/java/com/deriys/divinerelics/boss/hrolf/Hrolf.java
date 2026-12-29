package com.deriys.divinerelics.boss.hrolf;

import com.deriys.divinerelics.boss.GreatBoss;
import com.deriys.divinerelics.miniboss.BossColor;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossStats;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

import java.util.List;

/** King Hrolf Kraki. */
public class Hrolf extends GreatBoss {
    /** So many blocks a second the feet walk in the animation. */
    private static final double WALK = 1.25D;

    public Hrolf(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.maxUpStep = 1.0F;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return HrolfSettings.STATS.attributes(WALK);
    }

    @Override
    public String getBossName() {
        return "hrolf";
    }

    @Override
    public List<BossMove> getMoves() {
        return HrolfMoves.ALL;
    }

    @Override
    protected BossStats getStats() {
        return HrolfSettings.STATS;
    }

    @Override
    public BossColor getColor() {
        return BossColor.PURPLE;
    }

    // ---------------------------------------------------------------- blows

    @Override
    protected void strike(BossMove move, int hit) {
    }
}
