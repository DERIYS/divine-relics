package com.deriys.divinerelics.entities.client.boss.sigrun;

import com.deriys.divinerelics.boss.sigrun.Sigrun;
import com.deriys.divinerelics.entities.client.boss.GreatBossShow;
import com.deriys.divinerelics.miniboss.BossMove;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** What one sees of Sigrun besides the body. */
@OnlyIn(Dist.CLIENT)
class SigrunShow extends GreatBossShow<Sigrun> {
    SigrunShow(Sigrun boss) {
        super(boss);
    }

    @Override
    protected void show(BossMove move, int tick) {
    }
}
