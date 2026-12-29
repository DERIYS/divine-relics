package com.deriys.divinerelics.entities.client.boss.hrolf;

import com.deriys.divinerelics.boss.hrolf.Hrolf;
import com.deriys.divinerelics.entities.client.boss.GreatBossShow;
import com.deriys.divinerelics.miniboss.BossMove;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** What one sees of King Hrolf Kraki besides the body. */
@OnlyIn(Dist.CLIENT)
class HrolfShow extends GreatBossShow<Hrolf> {
    HrolfShow(Hrolf boss) {
        super(boss);
    }

    @Override
    protected void show(BossMove move, int tick) {
    }
}
