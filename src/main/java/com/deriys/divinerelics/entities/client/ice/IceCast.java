package com.deriys.divinerelics.entities.client.ice;

import com.deriys.divinerelics.blades.Curves;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * The ice around somebody, a cast of their own body: its outer faces, the lines along which it cracks, its spikes, and the pieces it breaks into. Those are the same as between the
 * cracks, so it breaks where it cracked. Everything has a number that says how far it is from the wound, from 0 to about 1: a second number for the whole decides from picture to
 * picture how far the cold or a crack has got. Nothing in here draws, and it is made once, in the background.
 */
final class IceCast {
    /**
     * A side of a little block that one sees.
     *
     * @param corners where it is when the ice is as thick as it gets
     * @param inwards the way from each corner back to the skin, where the ice begins to grow
     * @param round   the direction in which the body faces at each corner, all little steps left out
     * @param away    how far each corner is from the wound
     * @param lit     how much of the light that comes out of the wound gets there
     * @param chance  its own number from 0 to 1, so that not everything grows at the same moment
     * @param edges   how many of its four sides stick out
     * @param snow    how white it is on top
     */
    record Face(Vec3[] corners, Vec3[] inwards, Vec3[] round, float[] away, float[] lit, float chance, int side, int edges, float light, float snow) {
    }

    record Crack(Vec3 from, Vec3 to, Vec3 normal, double away) {
    }

    /** A spike of three blocks, one on the other. @param late how much later than the ice around it it grows */
    record Spike(Vec3 foot, Vec3 lean, double height, double width, double late, double seed, double away) {
    }

    /** @param faces seen from the middle of the piece */
    record Piece(Vec3 middle, double away, double size, List<PieceFace> faces) {
    }

    record PieceFace(Vec3[] corners, int side, float light, float snow) {
    }

    private static final double DETOURS = 0.13D;
    private static final double CROOKED = 0.30D;
    private static final int FEWEST_PIECES = 7;
    private static final int MOST_PIECES = 46;
    /** The ice comes out of the skin from so many blocks of the grid below its surface. */
    private static final double DEEP = 1.25D;

    final Vec3 low;
    final Vec3 high;
    final double grid;
    final List<Face> faces = new ArrayList<>();
    final List<Crack> cracks = new ArrayList<>();
    final List<Spike> spikes = new ArrayList<>();
    /** What it breaks into when the creature comes out of it, and what both go into together. */
    final List<Piece> pieces;
    final List<Piece> piecesWithBody;

    private final IceGrid blocks;
    private final IceShape shape;
    private final Vec3 wound;
    private final double farthest;
    private final Random random;
    /** To which piece each block belongs. */
    private final int[] belongs;

    /**
     * @param wound where the axe has hit, seen from between the feet
     * @param blow  where the blow went
     */
    IceCast(List<Skin> skin, Vec3 wound, Vec3 blow, IceShape shape) {
        this.random = new Random(shape.seed() * 31L + 7L);
        this.shape = shape;
        this.wound = wound;
        this.blocks = new IceGrid(skin, shape, this.random);
        this.low = this.blocks.low;
        this.high = this.blocks.high;
        this.grid = shape.grid();
        double far = 0.01D;
        for (int block : this.blocks.all) {
            far = Math.max(far, this.blocks.middle(block).distanceTo(wound));
        }
        this.farthest = far;
        this.belongs = new int[this.blocks.ice.length];
        Arrays.fill(this.belongs, -1);
        List<Vec3> middles = this.divide();
        this.findFaces();
        this.growSpikes(blow);
        this.pieces = this.cut(middles, false);
        this.piecesWithBody = this.cut(middles, true);
    }

    private double between(double from, double to) {
        return from + (to - from) * this.random.nextDouble();
    }

    private double both() {
        return this.random.nextDouble() * 2.0D - 1.0D;
    }

    /** How far something is from the wound. The cold takes a little detour here and there. */
    private double away(Vec3 place) {
        return place.distanceTo(this.wound) / this.farthest + (Grain.hills(place.x * 5.0D + 3.0D, place.y * 5.0D, place.z * 5.0D + 9.0D) - 0.5D) * DETOURS;
    }

    // ---------------------------------------------------------------- pieces

    /** Every block belongs to the piece whose middle is nearest, by a crooked measure. The middles are chosen far apart from each other. */
    private List<Vec3> divide() {
        int[] all = this.blocks.all;
        List<Vec3> middles = new ArrayList<>();
        if (all.length == 0) {
            return middles;
        }
        int count = Mth.clamp((int) Math.round(all.length * this.grid * this.grid * this.grid / this.shape.piece()), FEWEST_PIECES, MOST_PIECES);
        double[] nearest = new double[all.length];
        Arrays.fill(nearest, Double.MAX_VALUE);
        middles.add(this.blocks.middle(all[this.random.nextInt(all.length)]));
        while (middles.size() < count) {
            Vec3 last = middles.get(middles.size() - 1);
            double best = -1.0D;
            int chosen = 0;
            for (int i = 0; i < all.length; i++) {
                nearest[i] = Math.min(nearest[i], this.blocks.middle(all[i]).distanceTo(last));
                double value = nearest[i] * (0.45D + 0.55D * Grain.at(all[i], middles.size(), 0));
                if (value > best) {
                    best = value;
                    chosen = all[i];
                }
            }
            middles.add(this.blocks.middle(chosen));
        }
        for (int block : all) {
            this.belongs[block] = nearest(middles, bent(this.blocks.middle(block)));
        }
        return middles;
    }

    private static Vec3 bent(Vec3 place) {
        double x = place.x * 7.0D;
        double y = place.y * 7.0D;
        double z = place.z * 7.0D;
        return place.add((Grain.hills(x, y, z) - 0.5D) * CROOKED, (Grain.hills(x + 40.0D, y, z) - 0.5D) * CROOKED, (Grain.hills(x, y + 40.0D, z) - 0.5D) * CROOKED);
    }

    private static int nearest(List<Vec3> middles, Vec3 place) {
        int best = 0;
        for (int i = 1; i < middles.size(); i++) {
            if (middles.get(i).distanceToSqr(place) < middles.get(best).distanceToSqr(place)) {
                best = i;
            }
        }
        return best;
    }

    /** @param withBody the body is frozen through: every piece takes its share of it along */
    private List<Piece> cut(List<Vec3> middles, boolean withBody) {
        int[] belongs = this.belongs.clone();
        if (withBody) {
            for (int block = 0; block < belongs.length; block++) {
                if (this.blocks.body[block] && !middles.isEmpty()) {
                    belongs[block] = nearest(middles, this.blocks.middle(block));
                }
            }
        }
        Map<Integer, List<Integer>> parts = new HashMap<>();
        for (int block = 0; block < belongs.length; block++) {
            if (belongs[block] >= 0) {
                parts.computeIfAbsent(belongs[block], key -> new ArrayList<>()).add(block);
            }
        }
        List<Piece> pieces = new ArrayList<>();
        parts.forEach((number, part) -> {
            if (part.size() > 1) {
                pieces.add(this.piece(belongs, number, part));
            }
        });
        return pieces;
    }

    private Piece piece(int[] belongs, int number, List<Integer> part) {
        Vec3 middle = Vec3.ZERO;
        for (int block : part) {
            middle = middle.add(this.blocks.middle(block).scale(1.0D / part.size()));
        }
        List<PieceFace> faces = new ArrayList<>();
        for (int block : part) {
            for (int side = 0; side < 6; side++) {
                if (belongs[block + this.blocks.steps[side]] != number) {
                    Vec3[] corners = new Vec3[4];
                    for (int i = 0; i < 4; i++) {
                        corners[i] = this.blocks.corner(block, IceGrid.CORNERS[side][i]).subtract(middle);
                    }
                    boolean isIce = this.blocks.ice[block];
                    faces.add(new PieceFace(corners, side, isIce ? 0.97F + 0.08F * (float) Grain.at(block, 5, 0) : 0.90F, side == IceGrid.UP && isIce ? 0.45F : 0.0F));
                }
            }
        }
        return new Piece(middle, this.away(middle), Math.cbrt(part.size()) * this.grid, faces);
    }

    // ---------------------------------------------------------------- the outside

    private void findFaces() {
        Map<Integer, Vec3> known = new HashMap<>();
        for (int block : this.blocks.all) {
            for (int side = 0; side < 6; side++) {
                int beside = block + this.blocks.steps[side];
                if (this.blocks.isSolid(beside) || this.blocks.onGround && side == IceGrid.DOWN && this.blocks.middle(block).y < this.grid) {
                    continue;
                }
                this.faces.add(this.face(block, side, known));
                this.findCracks(block, side);
            }
        }
    }

    private Face face(int block, int side, Map<Integer, Vec3> known) {
        Vec3 normal = normal(side);
        Vec3[] corners = new Vec3[4];
        Vec3[] inwards = new Vec3[4];
        Vec3[] round = new Vec3[4];
        float[] away = new float[4];
        float[] lit = new float[4];
        double up = 0.0D;
        for (int i = 0; i < 4; i++) {
            int[] corner = IceGrid.CORNERS[side][i];
            corners[i] = this.blocks.corner(block, corner);
            Vec3 deeper = known.computeIfAbsent(this.blocks.cornerNumber(block, corner), key -> this.towardsTheBody(block, corner));
            inwards[i] = this.blocks.isOnGround(block, corner) ? new Vec3(deeper.x, 0.0D, deeper.z) : deeper;
            round[i] = inwards[i].lengthSqr() < 1.0E-9D ? normal : inwards[i].normalize().reverse();
            away[i] = (float) this.away(corners[i]);
            lit[i] = lit(away[i]);
            up -= inwards[i].y / 4.0D;
        }
        // Snow lies where the ice is really flat on top, and not on every little step.
        double flat = side == IceGrid.UP ? up / (this.grid * DEEP) : 0.0D;
        float snow = (float) (Curves.smooth((flat - 0.45D) / 0.4D) * (0.5D + 0.4D * Grain.at(block, 11, 0)));
        return new Face(corners, inwards, round, away, lit, (float) Grain.at(block, side, 7), side, this.edges(block, side), 0.97F + 0.06F * (float) Grain.at(block, 5, 0), side == IceGrid.UP ? snow : 0.0F);
    }

    static float lit(double away) {
        return (float) Math.exp(-3.4D * away);
    }

    static Vec3 normal(int side) {
        return new Vec3(IceGrid.SIDES[side][0], IceGrid.SIDES[side][1], IceGrid.SIDES[side][2]);
    }

    /** From a corner to where most of the body is. */
    private Vec3 towardsTheBody(int block, int[] corner) {
        int here = this.blocks.cornerNumber(block, corner);
        double x = 0.0D;
        double y = 0.0D;
        double z = 0.0D;
        for (int a = -3; a < 3; a++) {
            for (int b = -3; b < 3; b++) {
                for (int c = -3; c < 3; c++) {
                    if (this.blocks.body[here + a * this.blocks.steps[0] + b * this.blocks.steps[2] + c * this.blocks.steps[4]]) {
                        double far = Math.sqrt((a + 0.5D) * (a + 0.5D) + (b + 0.5D) * (b + 0.5D) + (c + 0.5D) * (c + 0.5D));
                        double weight = 1.0D / (far * far * far);
                        x += (a + 0.5D) * weight;
                        y += (b + 0.5D) * weight;
                        z += (c + 0.5D) * weight;
                    }
                }
            }
        }
        Vec3 way = new Vec3(x, y, z);
        return way.lengthSqr() < 1.0E-6D ? Vec3.ZERO : way.normalize().scale(this.grid * DEEP);
    }

    private static boolean isAcross(int side, int other) {
        return side / 2 != other / 2;
    }

    private int edges(int block, int side) {
        int edges = 0;
        for (int other = 0; other < 6; other++) {
            int beside = block + this.blocks.steps[other];
            if (isAcross(side, other) && !this.blocks.isSolid(beside) && !this.blocks.isSolid(beside + this.blocks.steps[side])) {
                edges++;
            }
        }
        return edges;
    }

    /** Where the block beside this one, in the same plane, belongs to another piece. */
    private void findCracks(int block, int side) {
        for (int other = 0; other < 6; other += 2) {
            int beside = block + this.blocks.steps[other];
            if (isAcross(side, other) && this.blocks.ice[beside] && !this.blocks.isSolid(beside + this.blocks.steps[side]) && this.belongs[beside] != this.belongs[block]) {
                Vec3[] ends = new Vec3[2];
                int found = 0;
                for (int[] corner : IceGrid.CORNERS[side]) {
                    if (corner[other / 2] == 1) {
                        ends[found++] = this.blocks.corner(block, corner);
                    }
                }
                this.cracks.add(new Crack(ends[0], ends[1], normal(side), this.away(ends[0])));
            }
        }
    }

    // ---------------------------------------------------------------- spikes

    /** The last place in the ice on this way. */
    private Vec3 surface(Vec3 from, Vec3 way) {
        Vec3 last = from;
        for (int i = 1; i <= 90; i++) {
            Vec3 place = from.add(way.scale(i * this.grid * 0.5D));
            int block = this.blocks.blockAt(place);
            if (block < 0) {
                break;
            }
            if (this.blocks.isSolid(block)) {
                last = place;
            }
        }
        return last;
    }

    /** Behind, where the force of the blow has driven them out, a small crown around the axe, and a few around the feet. */
    private void growSpikes(Vec3 blow) {
        double size = Mth.clamp((this.high.y - this.low.y) / 1.7D, 0.42D, 1.25D) * this.shape.spikes();
        Vec3 level = new Vec3(blow.x, 0.0D, blow.z).lengthSqr() < 1.0E-6D ? new Vec3(0.0D, 0.0D, 1.0D) : new Vec3(blow.x, 0.0D, blow.z).normalize();
        Vec3 side = new Vec3(level.z, 0.0D, -level.x);
        Vec3 behind = this.wound.add(level.scale(0.12D));
        for (int i = 0; i < this.shape.back(); i++) {
            Vec3 way = level.add(side.scale(this.both() * 0.62D)).add(0.0D, this.between(-0.22D, 0.62D), 0.0D).normalize();
            Vec3 from = behind.add(side.scale(this.both() * 0.13D * size)).add(0.0D, this.both() * 0.22D * size, 0.0D);
            double height = this.between(0.34D, 0.72D) * size * (i == 0 ? 1.25D : 1.0D);
            this.grow(this.surface(from, way).subtract(way.scale(0.07D)), way, height, height * this.between(0.23D, 0.29D), this.between(0.0D, 0.10D));
        }
        for (int i = 0; i < this.shape.crown(); i++) {
            double angle = (i + this.random.nextDouble() * 0.7D) / this.shape.crown() * Mth.TWO_PI;
            Vec3 way = level.scale(-this.between(0.55D, 0.9D)).add(side.scale(Math.cos(angle))).add(0.0D, Math.sin(angle) * 0.9D, 0.0D).normalize();
            Vec3 from = this.wound.add(side.scale(Math.cos(angle) * 0.10D * size)).add(0.0D, Math.sin(angle) * 0.13D * size, 0.0D);
            double height = this.between(0.13D, 0.27D) * size;
            this.grow(this.surface(from, level.reverse()).subtract(way.scale(0.04D)), way, height, height * 0.34D, 0.0D);
        }
        for (int i = 0; i < this.shape.ring(); i++) {
            double angle = (i + this.random.nextDouble() * 0.75D) / this.shape.ring() * Mth.TWO_PI;
            Vec3 way = new Vec3(Math.sin(angle), 0.0D, Math.cos(angle));
            Vec3 edge = this.surface(new Vec3((this.low.x + this.high.x) / 2.0D, 0.05D, (this.low.z + this.high.z) / 2.0D), way);
            double height = this.between(0.20D, 0.44D) * size;
            this.grow(new Vec3(edge.x - way.x * 0.06D, 0.0D, edge.z - way.z * 0.06D), way.scale(this.between(0.35D, 0.8D)).add(0.0D, 1.0D, 0.0D), height, height * this.between(0.30D, 0.38D), this.between(0.05D, 0.2D));
        }
    }

    private void grow(Vec3 foot, Vec3 lean, double height, double width, double late) {
        this.spikes.add(new Spike(foot, lean.normalize(), height, width, late, this.random.nextDouble(), this.away(foot)));
    }
}
