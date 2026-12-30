package com.deriys.divinerelics.entities.client.runic;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.blades.Turn;
import com.deriys.divinerelics.entities.client.blades.BladesFire;
import com.deriys.divinerelics.entities.client.ice.FrozenViews;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.Map;
import java.util.WeakHashMap;

import static com.deriys.divinerelics.entities.client.runic.Shapes.*;

/** The lumps of ice on whoever is frozen, no matter by what. */
@OnlyIn(Dist.CLIENT)
final class IceCrusts {
    /** Where the lumps of a crust are: aside, up (in halves of the body), ahead, and how large they are. */
    private static final double[][] CRUST = {{-0.30D, 0.0D, 0.16D, 0.34D}, {0.26D, 0.0D, -0.22D, 0.40D}, {0.10D, 0.0D, 0.30D, 0.30D}, {-0.18D, 0.0D, -0.30D, 0.32D}, {0.30D, 0.42D, 0.05D, 0.24D},
            {-0.28D, 0.62D, -0.06D, 0.22D}, {0.06D, 1.05D, -0.20D, 0.22D}, {-0.10D, 1.45D, 0.14D, 0.18D}};

    /** Somebody in a crust of ice, between two moments on the clock of the effects. */
    private record Crust(double since, double until) {
    }

    private final Map<LivingEntity, Crust> crusts = new WeakHashMap<>();

    /** Lumps of ice around the feet and on the body, for as long as somebody is frozen. The newest message counts: with it the ice they already wear breaks later, or earlier. */
    void freeze(LivingEntity target, int ticks) {
        Crust before = this.crusts.get(target);
        double now = BladesFire.now();
        boolean isFresh = before == null || before.until <= now;
        Crust crust = new Crust(isFresh ? now : before.since, now + ticks);
        this.crusts.remove(target); // the old one may belong to somebody who only looks like this one, and would be forgotten together with them
        this.crusts.put(target, crust);
        if (isFresh) {
            RunicEffects.sound(target.position(), SoundEvents.PLAYER_HURT_FREEZE, 0.8D, 0.9D);
        }
        RunicEffects.solid(ticks, 0.0D, (canvas, age, part) -> {
            if (this.crusts.get(target) == crust && target.isAlive() && !canvas.view.isThrough(target) && !FrozenViews.isFrozen(target)) {
                drawCrust(canvas, target, Curves.smooth((canvas.now() - crust.since) / 2.0D) * Math.min(1.0D, 0.4D + (crust.until - canvas.now()) / 3.0D));
            }
        });
        RunicEffects.after(ticks, () -> {
            if (this.crusts.get(target) == crust && target.isAlive()) {
                iceBurst(middle(target), 0.6D, 2);
                RunicEffects.sound(target.position(), SoundEvents.GLASS_BREAK, 0.6D, 1.3D);
            }
        });
    }

    private static void drawCrust(Canvas canvas, LivingEntity target, double grown) {
        Vec3 feet = target.getPosition(canvas.partialTick);
        Turn turn = Turn.y(-Mth.rotLerp(canvas.partialTick, target.yBodyRotO, target.yBodyRot));
        double wide = target.getBbWidth() / 0.72D;
        TextureAtlasSprite ice = Canvas.sprite(Canvas.ICE);
        int light = Canvas.icy(canvas.lightAt(feet.add(0.0D, 0.5D, 0.0D)));
        for (int i = 0; i < CRUST.length; i++) {
            double[] lump = CRUST[i];
            double size = lump[3] * wide * grown;
            Turn own = Turn.y(target.getId() * 50.0D + i * 71.0D).times(Turn.x(i % 3 * 14.0D - 14.0D));
            Vec3 place = feet.add(turn.apply(lump[0] * wide, lump[1] * target.getBbHeight() / 2.2D + (lump[1] == 0.0D ? size * 0.55D : 0.0D), lump[2] * wide));
            canvas.box(place, own, new Vec3(size, lump[1] == 0.0D ? size * 1.35D : size, size), ice, 0xF0F6FF, light, i * 0.13D);
        }
    }
}
