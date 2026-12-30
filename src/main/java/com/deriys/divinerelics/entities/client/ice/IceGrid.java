package com.deriys.divinerelics.entities.client.ice;

import com.deriys.divinerelics.blades.Curves;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * A body in small blocks, and the ice around it. Everything that is drawn of the body leaves its blocks behind, so the ice fits any shape, also one from another mod. Belts, gaps
 * and spikes of armour would make it restless: the ice fills what is narrower than about five blocks.
 */
final class IceGrid {
    static final int[][] SIDES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
    static final int UP = 2;
    static final int DOWN = 3;
    /** The four corners of each side of a block, against the clock from outside. */
    static final int[][][] CORNERS = {{{1, 0, 0}, {1, 1, 0}, {1, 1, 1}, {1, 0, 1}}, {{0, 0, 1}, {0, 1, 1}, {0, 1, 0}, {0, 0, 0}}, {{0, 1, 0}, {0, 1, 1}, {1, 1, 1}, {1, 1, 0}},
            {{0, 0, 1}, {0, 0, 0}, {1, 0, 0}, {1, 0, 1}}, {{1, 0, 1}, {1, 1, 1}, {0, 1, 1}, {0, 0, 1}}, {{0, 0, 0}, {0, 1, 0}, {1, 1, 0}, {1, 0, 0}}};
    /** The faces are looked for a little under the skin, or their blocks would stick out of it. */
    private static final double UNDER_THE_SKIN = 0.45D;
    private static final double FILLS = 1.5D;
    private static final double LUMPS_FROM = 0.38D;
    /** More room than any creature that fits into the ice needs, in blocks of this grid along one side. */
    private static final int LARGEST = 160;

    final double size;
    final boolean onGround;
    final boolean[] body;
    final boolean[] ice;
    /** All blocks of ice. */
    final int[] all;
    final int[] steps;
    /** The box around everything that is drawn. */
    final Vec3 low;
    final Vec3 high;
    private final int[] from = new int[3];
    private final int[] count = new int[3];
    /** So many blocks along every side stay empty, so that everything has neighbours. */
    private final int margin;

    IceGrid(List<Skin> skin, IceShape shape, Random random) {
        this.size = shape.grid();
        this.onGround = shape.onGround();
        double[] least = {Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE};
        double[] most = {-Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        for (Skin face : skin) {
            for (Vec3 corner : face.corners()) {
                double[] place = {corner.x, corner.y, corner.z};
                for (int axis = 0; axis < 3; axis++) {
                    least[axis] = Math.min(least[axis], place[axis]);
                    most[axis] = Math.max(most[axis], place[axis]);
                }
            }
        }
        this.low = new Vec3(least[0], least[1], least[2]);
        this.high = new Vec3(most[0], most[1], most[2]);
        int reach = Mth.ceil(shape.thick() + shape.lumps() + shape.feet() + FILLS) + 1;
        this.margin = reach + Mth.ceil(FILLS) + 5;
        for (int axis = 0; axis < 3; axis++) {
            this.from[axis] = Mth.floor(least[axis] / this.size) - this.margin;
            this.count[axis] = Math.min(LARGEST, Mth.ceil(most[axis] / this.size) + this.margin - this.from[axis]);
        }
        int blocks = this.count[0] * this.count[1] * this.count[2];
        int row = this.count[0];
        int layer = this.count[0] * this.count[1];
        this.steps = new int[]{1, -1, row, -row, layer, -layer};
        this.body = new boolean[blocks];
        this.ice = new boolean[blocks];
        for (Skin face : skin) {
            this.leave(face);
        }
        this.fillBody();
        this.freeze(shape, reach);
        this.hangIcicles(shape, random);
        List<Integer> found = new ArrayList<>();
        for (int block = 0; block < blocks; block++) {
            if (this.ice[block]) {
                found.add(block);
            }
        }
        this.all = found.stream().mapToInt(Integer::intValue).toArray();
    }

    // ---------------------------------------------------------------- places

    int index(int x, int y, int z) {
        return x + this.count[0] * (y + this.count[1] * z);
    }

    private int part(int block, int axis) {
        return axis == 0 ? block % this.count[0] : axis == 1 ? block / this.count[0] % this.count[1] : block / this.steps[4];
    }

    /** The block around a place, or -1. */
    int blockAt(Vec3 place) {
        int x = Mth.floor(place.x / this.size) - this.from[0];
        int y = Mth.floor(place.y / this.size) - this.from[1];
        int z = Mth.floor(place.z / this.size) - this.from[2];
        return x < 0 || y < 0 || z < 0 || x >= this.count[0] || y >= this.count[1] || z >= this.count[2] ? -1 : this.index(x, y, z);
    }

    Vec3 middle(int block) {
        return this.corner(block, 0.5D, 0.5D, 0.5D);
    }

    Vec3 corner(int block, int[] corner) {
        return this.corner(block, corner[0], corner[1], corner[2]);
    }

    private Vec3 corner(int block, double x, double y, double z) {
        return new Vec3((this.part(block, 0) + this.from[0] + x) * this.size, (this.part(block, 1) + this.from[1] + y) * this.size, (this.part(block, 2) + this.from[2] + z) * this.size);
    }

    /** The same corner has the same number, whichever block it is asked for. */
    int cornerNumber(int block, int[] corner) {
        return this.index(this.part(block, 0) + corner[0], this.part(block, 1) + corner[1], this.part(block, 2) + corner[2]);
    }

    /** Whether there is ground at this corner. */
    boolean isOnGround(int block, int[] corner) {
        return this.onGround && this.part(block, 1) + corner[1] + this.from[1] <= 0;
    }

    boolean isSolid(int block) {
        return this.ice[block] || this.body[block];
    }

    // ---------------------------------------------------------------- the body

    /** A face leaves its blocks behind. */
    private void leave(Skin face) {
        Vec3 a = face.corners()[0];
        Vec3 along = face.corners()[1].subtract(a);
        Vec3 across = face.corners()[3].subtract(a);
        Vec3 deeper = face.normal().scale(-UNDER_THE_SKIN * this.size);
        int rows = Math.max(1, Mth.ceil(along.length() / this.size * 2.2D));
        int columns = Math.max(1, Mth.ceil(across.length() / this.size * 2.2D));
        for (int i = 0; i <= rows; i++) {
            for (int j = 0; j <= columns; j++) {
                int block = this.blockAt(a.add(along.scale((double) i / rows)).add(across.scale((double) j / columns)).add(deeper));
                if (block >= 0 && this.hasRoom(block)) {
                    this.body[block] = true;
                }
            }
        }
    }

    /** Not in somebody so large that the grid has been cut off. */
    private boolean hasRoom(int block) {
        for (int axis = 0; axis < 3; axis++) {
            int part = this.part(block, axis);
            if (part < this.margin - 1 || part > this.count[axis] - this.margin) {
                return false;
            }
        }
        return true;
    }

    /** Whatever cannot be reached from outside belongs to the body as well. */
    private void fillBody() {
        boolean[] outside = new boolean[this.body.length];
        int[] open = new int[this.body.length];
        int waiting = 1;
        outside[0] = true;
        while (waiting > 0) {
            int block = open[--waiting];
            for (int side = 0; side < 6; side++) {
                int axis = side / 2;
                int part = this.part(block, axis);
                if (side % 2 == 0 ? part < this.count[axis] - 1 : part > 0) {
                    int next = block + this.steps[side];
                    if (!outside[next] && !this.body[next]) {
                        outside[next] = true;
                        open[waiting++] = next;
                    }
                }
            }
        }
        for (int block = 0; block < outside.length; block++) {
            this.body[block] |= !outside[block];
        }
    }

    // ---------------------------------------------------------------- the ice

    /** A step to another block, and how far that is. */
    private record Step(int by, double far) {
    }

    private List<Step> ball(double radius, int reach) {
        List<Step> steps = new ArrayList<>();
        for (int x = -reach; x <= reach; x++) {
            for (int y = -reach; y <= reach; y++) {
                for (int z = -reach; z <= reach; z++) {
                    double far = Math.sqrt(x * x + y * y + z * z);
                    if (far <= radius) {
                        steps.add(new Step(x * this.steps[0] + y * this.steps[2] + z * this.steps[4], far));
                    }
                }
            }
        }
        steps.sort(Comparator.comparingDouble(Step::far));
        return steps;
    }

    /** First much too thick, then the same amount is taken away again: that closes the gaps. A little thicker at the feet, with soft lumps. */
    private void freeze(IceShape shape, int reach) {
        Step[] wide = this.ball(FILLS + shape.thick() + shape.lumps() * 1.2D + shape.feet(), reach).toArray(Step[]::new);
        Step[] taken = this.ball(FILLS, reach).toArray(Step[]::new);
        boolean[] full = new boolean[this.body.length];
        double tall = this.high.y - this.low.y;
        double seed = shape.seed() * 7.3D;
        for (int z = reach; z < this.count[2] - reach; z++) {
            for (int y = reach; y < this.count[1] - reach; y++) {
                for (int x = reach; x < this.count[0] - reach; x++) {
                    int block = this.index(x, y, z);
                    if (this.body[block]) {
                        full[block] = true;
                        continue;
                    }
                    double thick = Double.NaN;
                    for (Step step : wide) {
                        if (this.body[block + step.by]) {
                            if (Double.isNaN(thick)) {
                                Vec3 place = this.middle(block);
                                double low = this.onGround ? Curves.smooth(1.0D - place.y / Math.min(0.42D, tall * 0.3D)) : 0.0D;
                                thick = FILLS + shape.thick() + shape.lumps() * Math.max(0.0D, Grain.hills(place.x / 0.34D + seed, place.y / 0.34D, place.z / 0.34D + seed) - LUMPS_FROM) * 1.9D + low * shape.feet();
                            }
                            full[block] = step.far <= thick;
                            break; // the nearest one comes first
                        }
                    }
                }
            }
        }
        for (int z = reach; z < this.count[2] - reach; z++) {
            for (int y = reach; y < this.count[1] - reach; y++) {
                for (int x = reach; x < this.count[0] - reach; x++) {
                    int block = this.index(x, y, z);
                    if (!full[block] || this.body[block]) {
                        continue;
                    }
                    Vec3 place = this.middle(block);
                    if (this.onGround && place.y < 0.0D || place.y > shape.top() + (Grain.hills(place.x * 6.0D, 3.0D, place.z * 6.0D) - 0.5D) * 0.22D) {
                        continue;
                    }
                    boolean inside = true;
                    for (int i = 0; inside && i < taken.length; i++) {
                        inside = full[block + taken[i].by];
                    }
                    this.ice[block] = inside;
                }
            }
        }
    }

    /** Where something hangs free. */
    private void hangIcicles(IceShape shape, Random random) {
        double tall = this.high.y - this.low.y;
        double ground = this.onGround ? 0.0D : this.low.y - 9.0D;
        int row = this.steps[2];
        for (int block = row * 6; block < this.ice.length; block++) {
            if (!this.ice[block] || this.isSolid(block - row) || this.middle(block).y - ground < 0.34D * Math.min(1.0D, tall) || random.nextDouble() >= shape.icicles()) {
                continue;
            }
            int length = 1 + (int) (random.nextDouble() * random.nextDouble() * 4.2D);
            for (int i = 1; i <= length && !this.body[block - row * i] && this.middle(block - row * i).y >= ground; i++) {
                this.ice[block - row * i] = true;
            }
        }
    }
}
