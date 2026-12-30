package com.deriys.divinerelics.entities.client.miniboss.frostancient;

import com.deriys.divinerelics.entities.client.blades.FireColors;
import com.deriys.divinerelics.entities.client.runic.Canvas;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.deriys.divinerelics.entities.client.sound.Recordings;
import com.deriys.divinerelics.miniboss.BossSounds;
import com.deriys.divinerelics.miniboss.frostancient.IceMissile;
import com.deriys.divinerelics.miniboss.frostancient.IcyGround;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.Map;
import java.util.WeakHashMap;

import static com.deriys.divinerelics.entities.client.miniboss.frostancient.FrostEffects.*;
import static com.deriys.divinerelics.entities.client.runic.Shapes.*;

/** What one sees of a lump of ice that the Frost Ancient has thrown: the ice itself, the frost behind it, and how it bursts. */
@OnlyIn(Dist.CLIENT)
public final class IceMissileView {
    private static final double SIZE = 0.55D;
    private static final double LONGEST = 100.0D;
    /** The frost behind it, in blocks. */
    private static final double TAIL = 2.6D;
    private static final int TAIL_POINTS = 9;

    /** Every lump that is drawn, and whether it has burst. */
    private static final Map<IceMissile, Boolean> SEEN = new WeakHashMap<>();

    private IceMissileView() {
    }

    /** Every tick of one of them on the client. */
    public static void tick(IceMissile missile) {
        Vec3 middle = missile.middle(1.0F);
        Boolean burst = SEEN.get(missile);
        if (burst == null) {
            burst = false;
            SEEN.put(missile, burst);
            fly(missile);
        }
        if (missile.hasBurst()) {
            if (!burst) {
                SEEN.put(missile, true);
                boolean isRecorded = Recordings.has(BossSounds.of("frost_ancient", "missile_hit")) && Recordings.has(BossSounds.of("frost_ancient", "missile_wall"));
                RunicEffects.quietly(isRecorded, () -> coldBurst(missile.position(), missile.getBbHeight() / 2.0D, 0.75D, IcyGround.OF_MISSILE, 3, 1.1D));
                puffs(middle, 7, 0.13D);
                pieces(middle, onGround(middle).y, 5, 0.13D, 0.05D, 0.05D, 0.5D, SNOW);
            }
            return;
        }
        for (int i = 0; i < many(2.0D); i++) {
            dash(middle.add(any(0.15D)), any(0.05D).add(0.0D, 0.03D, 0.0D), Tone.FROST.color(missile.tickCount + i), 9.0D, 0.01D, 1.2D);
        }
    }

    private static void fly(IceMissile missile) {
        double seed = some();
        RunicEffects.solid(LONGEST, 0.0D, (canvas, age, part) -> {
            if (flies(missile)) {
                lump(canvas, missile.middle(canvas.partialTick), SIZE, age * 1.4D, seed, Canvas.ICE);
            }
        });
        Vec3 start = missile.middle(1.0F);
        RunicEffects.light(LONGEST, 0.0D, (canvas, age, part) -> {
            if (!flies(missile)) {
                return;
            }
            Vec3 now = missile.middle(canvas.partialTick);
            Vec3 back = missile.getDeltaMovement().normalize().scale(-Math.min(TAIL, now.distanceTo(start)));
            Vec3[] points = new Vec3[TAIL_POINTS];
            for (int i = 0; i < TAIL_POINTS; i++) {
                points[i] = now.add(back.scale((double) i / (TAIL_POINTS - 1)));
            }
            if (back.lengthSqr() > 0.01D) {
                canvas.band(points, along -> SIZE * 0.55D * (1.0D - along * 0.8D), along -> 1.0D - along * 0.7D, seed * 50.0D, FireColors.FROST, 6.0D);
            }
            canvas.glow(now, SIZE * 1.9D, COLD, 0.45D);
        });
    }

    private static boolean flies(IceMissile missile) {
        return !missile.isRemoved() && !missile.hasBurst();
    }
}
