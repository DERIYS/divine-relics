package com.deriys.divinerelics.miniboss.dreki;

import com.deriys.divinerelics.miniboss.BossColor;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossStats;
import com.deriys.divinerelics.miniboss.MiniBoss;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

import java.util.List;

/** A crocodile as long as a house with a crest of red quills and lightning in its belly: bites, whips its tail, and leaps. */
public class Dreki extends MiniBoss {
    /** So many blocks a second its feet walk in the animation. */
    private static final double WALK = 1.99D;

    public Dreki(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return DrekiSettings.STATS.attributes(WALK);
    }

    @Override
    public String getBossName() {
        return "dreki";
    }

    @Override
    public List<BossMove> getMoves() {
        return DrekiMoves.ALL;
    }

    @Override
    protected BossStats getStats() {
        return DrekiSettings.STATS;
    }

    @Override
    public BossColor getColor() {
        return BossColor.YELLOW;
    }

    @Override
    protected void strike(BossMove move, int hit) {
    }
}
