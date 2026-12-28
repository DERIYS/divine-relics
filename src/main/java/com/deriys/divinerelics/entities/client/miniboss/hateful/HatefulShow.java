package com.deriys.divinerelics.entities.client.miniboss.hateful;

import com.deriys.divinerelics.entities.client.miniboss.BossShow;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.hateful.Hateful;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** What one sees of the Hateful's blows besides her body. */
@OnlyIn(Dist.CLIENT)
class HatefulShow extends BossShow<Hateful> {
    HatefulShow(Hateful boss) {
        super(boss);
    }

    @Override
    protected void show(BossMove move, int tick) {
    }
}
