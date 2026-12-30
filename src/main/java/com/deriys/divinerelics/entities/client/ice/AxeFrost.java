package com.deriys.divinerelics.entities.client.ice;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.entities.client.blades.BladesFire;
import com.deriys.divinerelics.entities.client.runic.FrostGround;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.deriys.divinerelics.leviathan.IceGrip;
import com.deriys.divinerelics.leviathan.ThrownLeviathanAxe;
import com.deriys.divinerelics.runic.IceSheet;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;

import static com.deriys.divinerelics.entities.client.runic.Shapes.*;

/** What the thrown axe has about it when it was charged: the cold behind it in the air, the frost where it lands, and how brightly the two circles at its handle burn. */
@OnlyIn(Dist.CLIENT)
public final class AxeFrost {
    private static final double WISPS_A_TICK = 11.0D;
    private static final int POINTS = 11;

    private final ThrownLeviathanAxe axe;
    /** When it hit something, and when the ice went, on the clock of the effects. */
    private double hitAt = Double.NaN;
    private double freeAt = Double.NaN;
    private boolean landed;
    /** Whether it has frozen somebody's legs. */
    private boolean legs;

    private AxeFrost(ThrownLeviathanAxe axe) {
        this.axe = axe;
    }

    /** Every tick of a thrown axe. @param frost what this has returned for it the last time */
    public static Object tick(ThrownLeviathanAxe axe, @Nullable Object frost) {
        AxeFrost ours = frost instanceof AxeFrost known ? known : new AxeFrost(axe);
        if (axe.isCharged()) {
            ours.tick();
        }
        return ours;
    }

    private void tick() {
        FrozenViews.follow(this.axe);
        IceGrip ice = this.axe.ice();
        if (!this.legs && this.axe.level.getEntity(ice.whoseLegs()) instanceof Player player) {
            this.legs = true;
            FrozenViews.freezeLegs(this.axe, player);
        }
        boolean flies = !this.axe.dealtDamage && !this.axe.isStuck() && !this.axe.isReturning() && !ice.isHolding();
        if (flies) {
            this.trail();
        } else if (Double.isNaN(this.hitAt)) {
            this.hitAt = BladesFire.now();
            if (!ice.isHolding() && RunicEffects.isNear(this.axe.position())) {
                flare(this.axe.position(), 1.1D, COLD, 6.0D, 0.8D);
                sparkBall(this.axe.position(), 1.5D, 30, Tone.FROST, Vec3.ZERO, 8.0D);
            }
        }
        if (Double.isNaN(this.freeAt) && ice.end() != null) {
            this.freeAt = BladesFire.now();
        }
        if (!this.landed && this.axe.isStuck() && !this.axe.isReturning()) {
            this.landed = true;
            Vec3 place = this.axe.position();
            iceBurst(place.add(0.0D, 0.2D, 0.0D), 0.8D, 5);
            flare(place.add(0.0D, 0.2D, 0.0D), 0.9D, COLD, 6.0D, 0.7D);
            FrostGround.freeze(place, IceSheet.round(1.1D, 100.0D), Vec3.ZERO);
        }
    }

    /** The charged throw tears the air open: wisps of frost of different lengths curl around its way, each for itself, spread, sink and fade. */
    private void trail() {
        Vec3 from = new Vec3(this.axe.xo, this.axe.yo, this.axe.zo);
        Vec3 way = this.axe.position().subtract(from);
        if (this.axe.tickCount < 2 || way.lengthSqr() < 0.1D) {
            return; // not right in front of the thrower's eyes
        }
        Vec3[] across = across(way.normalize());
        for (int i = 0; i < many(WISPS_A_TICK); i++) {
            this.wisp(from, way, across, (i + some()) / WISPS_A_TICK);
        }
        for (int i = 0; i < many(8.0D); i++) {
            double part = some();
            Vec3 place = from.add(way.scale(part)).add(any(0.12D));
            RunicEffects.after(1.0D, () -> FrozenBody.cold(place, way.normalize().scale(0.05D).add(any(0.012D)), 2.0D + 1.2D * some()));
            if (some() < 0.6D) {
                flake(place.add(any(0.25D)), way.normalize().scale(0.04D));
            }
        }
    }

    private void wisp(Vec3 from, Vec3 way, Vec3[] across, double begins) {
        double length = 0.22D + 0.53D * some();
        double angle = some() * Mth.TWO_PI;
        double twist = -(1.2D + 2.2D * some()) * way.length() * 0.6D;
        double radius = 0.07D + 0.23D * some();
        double wide = 0.012D + 0.018D * some();
        double sinks = 0.004D + 0.014D * some();
        boolean pale = some() < 0.4D;
        double seed = some() * 50.0D;
        RunicEffects.light(8.0D + 9.0D * some(), begins, (canvas, age, part) -> {
            Vec3[] points = new Vec3[POINTS];
            for (int i = 0; i < POINTS; i++) {
                double along = begins - length * i / (POINTS - 1.0D);
                double turned = angle + (along - begins) * twist + age * 0.045D;
                double far = radius * (0.8D + 1.1D * part) * (0.75D + 0.5D * Grain.hills(along * 4.0D, seed, 1.0D));
                points[i] = from.add(way.scale(along)).add(across[0].scale(Math.cos(turned) * far)).add(across[1].scale(Math.sin(turned) * far)).subtract(0.0D, sinks * age, 0.0D);
            }
            canvas.ribbon(points, wide * (1.0D + part), pale ? PURE : COLD, (pale ? 0.62D : 0.8D) * Math.pow(1.0D - part, 1.3D), false);
        });
    }

    // ---------------------------------------------------------------- the circles

    /** How brightly the circles burn: 1 is charged, and more than that while they flare up. */
    static double glow(ThrownLeviathanAxe axe) {
        if (!axe.isCharged() || !(axe.frost() instanceof AxeFrost frost)) {
            return axe.isCharged() ? 1.0D : 0.0D;
        }
        double now = BladesFire.now(Minecraft.getInstance().getPartialTick());
        if (axe.ice().isHolding()) {
            return 0.85D + 1.4D * Curves.smooth(Math.max(0.0D, axe.ice().sinceCall(Minecraft.getInstance().getPartialTick())) / IceGrip.BREAKS_AFTER);
        }
        if (!Double.isNaN(frost.freeAt)) {
            return Math.max(0.0D, 1.6D * (1.0D - (now - frost.freeAt) / 14.0D));
        }
        return Double.isNaN(frost.hitAt) ? 1.0D : Math.max(0.0D, 1.0D - (now - frost.hitAt) / 12.0D);
    }
}
