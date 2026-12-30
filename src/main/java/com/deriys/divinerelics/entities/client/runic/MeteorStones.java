package com.deriys.divinerelics.entities.client.runic;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.blades.Turn;
import com.deriys.divinerelics.entities.client.blades.BladesFire;
import com.deriys.divinerelics.entities.client.blades.FireColors;
import com.deriys.divinerelics.entities.client.blades.FireWheelEffects;
import com.deriys.divinerelics.runic.RunicEvent;
import com.deriys.divinerelics.runic.strikes.MeteoricSlam;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

import static com.deriys.divinerelics.entities.client.runic.Shapes.*;

/** The stones that the Meteoric Slam tears out of the ground, and that fall as fire. */
@OnlyIn(Dist.CLIENT)
final class MeteorStones {
    /** A stone that hangs in the air until it falls. */
    private static final class Stone {
        private final Vec3 from;
        private final double high;
        private final double size;
        private final double late;
        private final double seed = some();
        private Vec3 to;
        private double falls = Double.MAX_VALUE;

        private Stone(Vec3 from, double high, double size, double late) {
            this.from = from;
            this.high = high;
            this.size = size;
            this.late = late;
        }

        private Vec3 hanging(double age, double now) {
            return this.from.add(0.0D, -0.3D + this.high * Curves.smooth((age - this.late) / 23.0D) + 0.12D * Math.sin(now * 0.18D + this.seed * 13.0D), 0.0D);
        }

        /** On its way down: faster and faster, a little aslant. */
        private Vec3 falling(double part) {
            return this.from.add(0.0D, this.high - 0.3D, 0.0D).lerp(this.to.add(0.0D, 0.2D, 0.0D), part * (0.35D + 0.65D * part));
        }
    }

    /** By their numbers. Those of the next slam take the places of these: of somebody else's slam one hears a little before or after one sees it, so its movement can not say when it begins. */
    private final Map<Player, Map<Integer, Stone>> stones = new WeakHashMap<>();

    /** A stone comes out of the ground, rises, hangs in the air and begins to glow. */
    void rise(Player player, RunicEvent event) {
        Stone stone = new Stone(event.place(), event.way().x, event.way().y, event.way().z);
        this.stones.computeIfAbsent(player, key -> new HashMap<>()).put(event.number(), stone);
        ResourceLocation earth = earthAt(event.place());
        RunicEffects.after(stone.late, () -> {
            stones(stone.from, 6, 0.13D);
            crown(stone.from.add(0.0D, 0.04D, 0.0D), Tone.FIRE, 12, 1.1D, 0.5D, 0.15D, 0.026D, 0.5D, 7.0D);
        });
        double seed = some() * 60.0D;
        double longest = 90.0D;
        RunicEffects.solid(longest, 0.0D, (canvas, age, part) -> {
            double now = canvas.now();
            if (age < stone.late) {
                return;
            }
            if (now < stone.falls) {
                draw(canvas, stone, stone.hanging(age, now), stone.size, stone.seed * 360.0D + age * 4.0D, Curves.smooth((age - 13.0D) / 17.0D) * 0.85D, earth);
                return;
            }
            double since = now - stone.falls;
            double way = since / MeteoricSlam.FALLS;
            double fades = Curves.smooth((MeteoricSlam.FALLS + 8.0D - since) / 7.0D);
            if (fades <= 0.0D) {
                return;
            }
            Vec3 place = stone.falling(Math.min(1.0D, way));
            Vec3 top = stone.falling(0.0D).add(0.0D, 3.4D, 0.0D);
            Vec3[] column = new Vec3[9]; // of fire, which it leaves behind
            for (int i = 0; i < column.length; i++) {
                column[i] = place.lerp(top, i / 8.0D);
            }
            canvas.band(column, u -> stone.size * (0.62D + 0.35D * u) * (way < 1.0D ? 1.0D : 0.6D + 0.4D * fades), u -> (1.0D - 0.55D * u) * fades, seed, FireColors.FIRE, -14.0D);
            if (way < 1.0D) {
                draw(canvas, stone, place, stone.size * 1.1D, stone.seed * 360.0D + age * 14.0D, 1.0D, earth);
                for (int i = 0; i < 5; i++) {
                    double before = way - i * 0.06D;
                    if (before > 0.0D) {
                        canvas.fireBall(stone.falling(before), stone.size * (1.1D - i * 0.14D), age + i * 0.7D, true);
                    }
                }
            }
        });
        RunicEffects.light(longest, 0.0D, (canvas, age, part) -> {
            double now = canvas.now();
            if (now < stone.falls) {
                canvas.glow(stone.hanging(age, now), stone.size * 2.6D, FIRE, 0.65D * Curves.smooth((age - 13.0D) / 17.0D));
            } else if (now - stone.falls < MeteoricSlam.FALLS) {
                canvas.glow(stone.falling((now - stone.falls) / MeteoricSlam.FALLS), stone.size * 4.6D, FIRE, 1.0D);
            }
        });
    }

    /** A block with hot layers that glow through. */
    private static void draw(Canvas canvas, Stone stone, Vec3 place, double size, double turned, double hot, ResourceLocation earth) {
        Turn turn = Turn.y(turned).times(Turn.x(turned * 0.6D));
        int red = (int) Mth.lerp(hot, 255.0D, 190.0D);
        int other = (int) Mth.lerp(hot, 255.0D, 110.0D);
        int light = canvas.lightAt(place);
        canvas.box(place, turn, new Vec3(size, size * 0.8D, size * 0.9D), Canvas.sprite(hot > 0.35D ? BladesEffects.BURNT : earth), red << 16 | other << 8 | other, light, stone.seed);
        double[][] layers = {{0.62D, 0.62D, 0.72D, 0.30D, 0.28D, 0.12D, 0.55D}, {0.7D, 0.5D, 0.62D, -0.22D, -0.26D, -0.18D, 0.8D}, {0.42D, 0.4D, 0.44D, -0.30D, 0.32D, 0.22D, 1.0D}};
        for (double[] layer : layers) {
            Vec3 middle = place.add(turn.apply(layer[3] * size, layer[4] * size, layer[5] * size));
            Vec3 large = new Vec3(layer[0], layer[1], layer[2]).scale(size);
            if (hot > 0.35D) {
                canvas.glowingBox(middle, turn, large, FireColors.ember(0.18D + 0.8D * hot * layer[6]));
            } else {
                canvas.box(middle, turn, large, Canvas.sprite(earth), red << 16 | other << 8 | other, light, stone.seed + layer[0]);
            }
        }
    }

    /** And falls down onto a place. */
    void fall(Player player, RunicEvent event) {
        Stone stone = this.stones.getOrDefault(player, Map.of()).get(event.number());
        if (stone != null) {
            stone.to = event.place();
            stone.falls = BladesFire.now();
        }
        Vec3 place = event.place();
        RunicEffects.after(MeteoricSlam.FALLS, () -> {
            inferno(player, place, 1.45D, 0.75D, 1.0D, UP);
            FireWheelEffects.burn(RunicEffects.level(), place, true);
            lumps(place, 4, 0.24D, 0.34D, 0.13D, 0.6D, BladesEffects.BURNT);
            for (int i = 0; i < 3; i++) {
                flame(RunicEffects.onGround(place.add(both() * 0.6D, 0.0D, both() * 0.6D)), 26.0D + 14.0D * some(), 0.8D + 0.5D * some(), 0.6D);
            }
            RunicEffects.shake(place, 0.5D);
            RunicEffects.sound(place, SoundEvents.GENERIC_EXPLODE, 1.0D, 0.9D);
        });
    }
}
