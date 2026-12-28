package com.deriys.divinerelics.miniboss.hateful;

import com.deriys.divinerelics.miniboss.BossColor;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossStats;
import com.deriys.divinerelics.miniboss.MiniBoss;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

import java.util.List;

/** A furious draugr with two burning axes: fast, close, and never still for long. */
public class Hateful extends MiniBoss {
    /** So many blocks a second its feet walk in the animation. */
    private static final double WALK = 2.5D;

    public Hateful(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return HatefulSettings.STATS.attributes(WALK);
    }

    @Override
    public String getBossName() {
        return "hateful";
    }

    @Override
    public List<BossMove> getMoves() {
        return HatefulMoves.ALL;
    }

    @Override
    protected BossStats getStats() {
        return HatefulSettings.STATS;
    }

    @Override
    public BossColor getColor() {
        return BossColor.RED;
    }

    @Override
    protected void strike(BossMove move, int hit) {
    }
}
