package com.deriys.divinerelics.miniboss.frostancient;

import com.deriys.divinerelics.miniboss.BossColor;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossStats;
import com.deriys.divinerelics.miniboss.MiniBoss;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

import java.util.List;

/** A mountain of ice and dark stone around a cold core: he hardly walks, but reaches far. Only his open core can really be hurt. */
public class FrostAncient extends MiniBoss {
    /** So many blocks a second its feet walk in the animation. */
    private static final double WALK = 1.12D;

    public FrostAncient(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return FrostAncientSettings.STATS.attributes(WALK);
    }

    @Override
    public String getBossName() {
        return "frost_ancient";
    }

    @Override
    public List<BossMove> getMoves() {
        return FrostAncientMoves.ALL;
    }

    @Override
    protected BossStats getStats() {
        return FrostAncientSettings.STATS;
    }

    @Override
    public BossColor getColor() {
        return BossColor.BLUE;
    }

    @Override
    protected void strike(BossMove move, int hit) {
    }
}
