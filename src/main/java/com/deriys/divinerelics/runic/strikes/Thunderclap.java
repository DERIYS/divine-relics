package com.deriys.divinerelics.runic.strikes;

import com.deriys.divinerelics.runic.Lasting;
import com.deriys.divinerelics.runic.RunicEvent;
import com.deriys.divinerelics.runic.RunicSettings;
import com.deriys.divinerelics.runic.Strike;
import com.deriys.divinerelics.runic.Wave;
import com.deriys.divinerelics.runic.Wielder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Hammer and fist are banged together, and everybody in front is full of lightning and can not move. A moment later it jumps out of them again. */
public final class Thunderclap extends Strike {
    public static final int CLAPS = 15;
    public static final Wave.Shape WAVE = new Wave.Shape(1.0D, 8.2D, 1.5D, 52.0D, 3.0D);
    private static final int HOLDS = 50;
    private static final int ECHOES = 18;
    private static final int BURNS = 30;

    @Override
    public void tick(int time) {
        if (time == CLAPS) {
            Wave.start(this.wielder, this.feet(), this.ahead(), WAVE, (target, away) -> {
                if (this.wielder.hit(target, RunicSettings.CLAP.get(), Wielder.Element.LIGHTNING, away.scale(0.26D).add(0.0D, 0.16D, 0.0D))) {
                    this.wielder.zap(target, HOLDS, 0);
                    this.wielder.tell(RunicEvent.Kind.CLAP_HITS, target, away, 0);
                    Lasting.after(this.wielder, ECHOES, () -> this.echo(target));
                }
            });
        }
    }

    private void echo(LivingEntity target) {
        if (this.wielder.canHit(target) && this.wielder.hit(target, RunicSettings.CLAP_ECHO.get(), Wielder.Element.LIGHTNING, new Vec3(0.0D, 0.30D, 0.0D))) {
            this.wielder.zap(target, 0, BURNS);
            this.wielder.tell(RunicEvent.Kind.CLAP_ECHOES, target, Vec3.ZERO, 0);
        }
    }
}
