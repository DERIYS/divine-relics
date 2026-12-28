package com.deriys.divinerelics.entities.client.miniboss.frostancient;

import com.deriys.divinerelics.entities.client.miniboss.BossShow;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.frostancient.FrostAncient;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** What one sees of the Frost Ancient's blows besides his body. */
@OnlyIn(Dist.CLIENT)
class FrostAncientShow extends BossShow<FrostAncient> {
    FrostAncientShow(FrostAncient boss) {
        super(boss);
    }

    @Override
    protected void show(BossMove move, int tick) {
    }
}
