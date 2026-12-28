package com.deriys.divinerelics.entities.client.miniboss.traveller;

import com.deriys.divinerelics.entities.client.blades.FireColors;
import com.deriys.divinerelics.entities.client.miniboss.BossShow;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.traveller.Traveller;
import com.deriys.divinerelics.miniboss.traveller.TravellerMoves;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** What one sees of the Traveller's blows besides his body. */
@OnlyIn(Dist.CLIENT)
class TravellerShow extends BossShow<Traveller> {
    /** The light of the runes on his blade. */
    private static final FireColors.Palette SEIDR = new FireColors.Palette(new int[]{0xF0FFFF, 0x9CF7F4, 0x54E4E4, 0x1BB5C0, 0x0B7F8C}, new double[]{0.80D, 0.56D, 0.36D, 0.20D}, 0.55D);

    TravellerShow(Traveller boss) {
        super(boss);
        this.watch("tip", "sword", 12.5D, 29.0D, -46.0D);
        this.watch("blade", "sword", 12.5D, 29.0D, -26.0D);
    }

    @Override
    protected void show(BossMove move, int tick) {
        if (tick == cutsFrom(move)) {
            this.trail("blade", "tip", move == TravellerMoves.SLAM ? 3.0D : move == TravellerMoves.SPIN ? 8.0D : 6.0D, 5.0D, SEIDR);
        }
    }

    /** From when on his blade cuts through the air. */
    private static int cutsFrom(BossMove move) {
        return move == TravellerMoves.SWEEP ? 27 : move == TravellerMoves.SPIN ? 22 : move == TravellerMoves.SLAM ? 25 : -1;
    }
}
