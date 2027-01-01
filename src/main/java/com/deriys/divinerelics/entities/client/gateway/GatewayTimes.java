package com.deriys.divinerelics.entities.client.gateway;

import com.deriys.divinerelics.gateway.GatewayState;
import com.deriys.divinerelics.gateway.MysticGatewayEntity;
import com.google.gson.Gson;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * When what happens while a Mystic Gateway builds itself up and falls apart, in seconds. How its stones move is in its animation; the way each of them flies and where it lands is written down for light and dust in
 * {@code gateway/mystic_gateway.json}. Places are in units, 16 to a block: x to the left of somebody who stands in front of it, y up, z to the back.
 */
@OnlyIn(Dist.CLIENT)
final class GatewayTimes {
    static final double WHOLE = 3.2D;
    static final double WAKES = 0.12D;
    static final double RING = 1.95D;
    static final double RING_CLOSED = 2.3D;
    static final double BURNT = 2.45D;
    static final double COOLS = 2.6D;
    static final double COLD = 3.1D;
    private static final double LIGHT_RISES = 2.4D;
    private static final double LIGHT_IS_UP = 2.9D;
    private static final double RUNES = 2.5D;
    private static final double BETWEEN_RUNES = 0.08D;
    private static final double GOES_OUT = 0.05D;
    private static final double IS_OUT = 0.45D;
    private static final double MOSS_GROWS = 1.4D;
    private static final double[] CATCHES = {1.0D, 0.2D, 0.9D, 0.5D, 1.0D, 0.8D};
    /** How the rune of a closed realm tries to wake and dies, every tenth of a second. */
    private static final double[] REFUSED = {0.5D, 1.0D, 0.9D, 1.0D, 0.7D, 1.0D, 0.3D, 0.8D, 0.15D, 0.5D, 0.1D, 0.25D};
    /** How often per second the ways are written down. */
    private static final double RATE = 40.0D;

    static final GatewayTimes TIMES = read();

    /** What the file says of one piece. */
    static final class Piece {
        double[] at;
        double lift;
        double lock;
        /** When it breaks loose and when it lies still while the gate falls apart. */
        double breaks;
        double lands;
        /** Where it is on its way up, seen from its place in the whole gate. Only the stones that fly far have one. */
        @Nullable
        double[][] path;

        Vec3 place(double seconds) {
            double step = Mth.clamp((seconds - this.lift) * RATE, 0.0D, this.path.length - 1.0D);
            int before = Math.min((int) step, this.path.length - 2);
            return vec(this.at).add(vec(this.path[before]).lerp(vec(this.path[before + 1]), step - before));
        }
    }

    /** Something that throws dust or sparks, and where: the box of the piece at that moment. */
    static final class Event {
        double t;
        String kind;
        double force;
        double[] lo;
        double[] hi;
    }

    List<String> runes;
    Map<String, Piece> stones;
    List<Event> events;
    /** The same while it falls apart. */
    List<Event> falls;

    private static Vec3 vec(double[] place) {
        return new Vec3(place[0], place[1], place[2]);
    }

    private static GatewayTimes read() {
        String path = "/assets/divinerelics/gateway/mystic_gateway.json";
        try (InputStream stream = GatewayTimes.class.getResourceAsStream(path)) {
            if (stream == null) {
                throw new IOException("there is no such file");
            }
            return new Gson().fromJson(new InputStreamReader(stream, StandardCharsets.UTF_8), GatewayTimes.class);
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot read " + path, exception);
        }
    }

    // ---------------------------------------------------------------- what the light does

    /** Seconds since somebody touched the heap, or far beyond the end if it stands. */
    static double seconds(MysticGatewayEntity gateway, float partialTick) {
        if (gateway.getState() == GatewayState.ASSEMBLING) {
            return Math.min(gateway.getAge(partialTick) / 20.0D, WHOLE);
        }
        return gateway.getState().stands() ? 10.0D + (gateway.getLevel().getGameTime() % 72000L + partialTick) / 20.0D : 0.0D;
    }

    /** Seconds since it began to fall apart, or below 0 if it does not. */
    static double falling(MysticGatewayEntity gateway, float partialTick) {
        return gateway.getState() == GatewayState.FALLING ? gateway.getAge(partialTick) / 20.0D : -1.0D;
    }

    static double part(double t, double from, double to) {
        return Mth.clamp((t - from) / (to - from), 0.0D, 1.0D);
    }

    static double smooth(double u) {
        double v = Mth.clamp(u, 0.0D, 1.0D);
        return v * v * (3.0D - 2.0D * v);
    }

    /** How brightly a piece shines: first the stones wake, then blue light rises from below, and the white runes catch one after the other. */
    double glow(MysticGatewayEntity gateway, String piece, double t, float partialTick) {
        Piece stone = this.stones.get(piece);
        if (stone == null || t <= 0.0D) {
            return 0.0D;
        }
        if (piece.startsWith("disc")) {
            double since = gateway.getRefusedAge(partialTick) / 20.0D;
            boolean isRefused = gateway.getRefused() != null && piece.equals("disc_" + gateway.getRefused().getName()) && since >= 0.0D && since * 10.0D < REFUSED.length;
            return isRefused ? REFUSED[(int) (since * 10.0D)] : 0.0D;
        }
        double woken = 0.0D;
        if (piece.startsWith("stone")) {
            boolean flickers = t < WAKES + 0.25D && Math.sin(t * 90.0D + stone.at[1]) < -0.3D;
            woken = 0.8D * smooth((t - WAKES) / 0.2D) * (0.8D + 0.2D * Math.sin(t * 17.0D + stone.at[0] * 3.0D)) * (flickers ? 0.3D : 1.0D);
        }
        int rune = this.runes.indexOf(piece);
        if (rune < 0) {
            return Math.max(t < WHOLE ? woken : 0.0D, smooth(part(t, LIGHT_RISES, LIGHT_IS_UP)) * (0.9D + 0.1D * Math.sin(t * 1.7D)));
        }
        double age = t - RUNES - rune * BETWEEN_RUNES;
        return age < 0.0D ? woken : age < 0.3D ? CATCHES[(int) (age * 20.0D)] : 0.92D + 0.08D * Math.sin(t * 2.0D + rune);
    }

    /** The light goes out before the first stone falls, and the runes flicker. */
    double fading(String piece, double t) {
        Piece stone = this.stones.get(piece);
        double gone = 1.0D - smooth(part(t, GOES_OUT, IS_OUT));
        if (stone == null || piece.startsWith("disc")) {
            return 0.0D;
        }
        return this.runes.contains(piece) && Math.sin(t * 47.0D + stone.at[1]) < -0.2D ? gone * 0.2D : gone;
    }

    /** How clean a piece still is: the moss comes back once it lies there. */
    double stillClean(String piece, double t) {
        Piece stone = this.stones.get(piece);
        return stone == null || stone.lands <= 0.0D ? 1.0D - smooth(t / MOSS_GROWS) : 1.0D - smooth((t - stone.lands) / MOSS_GROWS);
    }

    /** How much of its moss and soil a piece has lost. */
    double cleaned(String piece, double t) {
        Piece stone = this.stones.get(piece);
        return stone == null ? 1.0D : Mth.clamp((t - stone.lift + 0.3D) / (stone.lock - stone.lift + 0.3D), 0.0D, 1.0D);
    }
}
