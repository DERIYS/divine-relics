package com.deriys.divinerelics.entities.client.miniboss.dreki;

import com.deriys.divinerelics.entities.client.miniboss.BossShow;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.dreki.Dreki;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** What one sees of the Dreki's blows besides its body. */
@OnlyIn(Dist.CLIENT)
class DrekiShow extends BossShow<Dreki> {
    DrekiShow(Dreki boss) {
        super(boss);
    }

    @Override
    protected void show(BossMove move, int tick) {
    }
}
