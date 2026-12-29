package com.deriys.divinerelics.entities.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector4f;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import software.bernie.geckolib3.geo.render.built.GeoModel;
import software.bernie.geckolib3.util.RenderUtils;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** Places on the model of a creature, and where in the world they were when it was drawn: its sparks and its lightning come from there. */
@OnlyIn(Dist.CLIENT)
public final class WatchedPlaces {
    /** For so many ticks the places of a weapon are remembered for its trail, and no more often than this. */
    private static final double REMEMBERED = 10.0D;
    private static final double APART = 0.25D;

    private final Map<String, Point> points = new HashMap<>();
    /** The bones of this model that lead to the watched places, from its root on. */
    @Nullable
    private GeoModel model;
    private List<Limb> limbs = List.of();

    /** A place on the model, and where it was lately. */
    private static final class Point {
        private final String bone;
        private final Vec3 place;
        private final Deque<Seen> seen = new ArrayDeque<>();

        private Point(String bone, Vec3 place) {
            this.bone = bone;
            this.place = place;
        }

        private void remember(Seen now) {
            Seen last = this.seen.pollLast();
            Seen before = this.seen.peekLast();
            if (last != null && last.tick < now.tick && (before == null || last.tick - before.tick >= APART)) {
                this.seen.addLast(last);
            }
            this.seen.addLast(now);
            while (now.tick - this.seen.getFirst().tick > REMEMBERED) {
                this.seen.removeFirst();
            }
        }

        /** Where it was at that time. Between two moments it was seen it goes on in a curve, or a fast blade would leave corners. */
        private Vec3 when(double tick) {
            Seen older = null;
            Seen before = null;
            for (Iterator<Seen> all = this.seen.iterator(); all.hasNext(); ) {
                Seen seen = all.next();
                if (seen.tick >= tick) {
                    return before == null ? seen.place : curve(older, before, seen, all.hasNext() ? all.next() : null, tick);
                }
                older = before;
                before = seen;
            }
            return before == null ? null : before.place;
        }
    }

    /** A bone with watched places on it or farther out. Most of them share the bones near the root, and each is only turned once in a picture. */
    private record Limb(GeoBone bone, List<Point> points, List<Limb> limbs) {
        private Limb(GeoBone bone) {
            this(bone, new ArrayList<>(), new ArrayList<>());
        }
    }

    public record Seen(double tick, Vec3 place) {
    }

    /**
     * A curve through all the places where something was seen.
     *
     * @param a     where it was seen last before that time, and {@code older} before that, if at all
     * @param b     where it was seen first after it, and {@code newer} after that, if at all
     */
    public static Vec3 curve(@Nullable Seen older, Seen a, Seen b, @Nullable Seen newer, double tick) {
        double gap = b.tick - a.tick;
        double part = (tick - a.tick) / gap;
        Vec3 way = b.place.subtract(a.place);
        Vec3 out = older == null ? null : b.place.subtract(older.place).scale(gap / (b.tick - older.tick)); // how it goes on from a, and how it comes to b
        Vec3 in = newer == null ? null : newer.place.subtract(a.place).scale(gap / (newer.tick - a.tick));
        out = out != null ? out : in == null ? way : way.scale(2.0D).subtract(in);
        in = in != null ? in : way.scale(2.0D).subtract(out);
        double p2 = part * part;
        double p3 = p2 * part;
        return a.place.scale(2.0D * p3 - 3.0D * p2 + 1.0D).add(out.scale(p3 - 2.0D * p2 + part)).add(b.place.scale(3.0D * p2 - 2.0D * p3)).add(in.scale(p3 - p2));
    }

    /**
     * Remembers from now on where a place of the model is.
     *
     * @param x    in the units of the model as it stands at rest: more than 0 is its right
     * @param y    up
     * @param z    less than 0 is ahead
     */
    public void watch(String name, String bone, double x, double y, double z) {
        this.points.put(name, new Point(bone, new Vec3(x / 16.0D, y / 16.0D, z / 16.0D)));
        this.model = null; // its bone is looked up with the next picture
    }

    /** Where a watched place was when it was drawn last, or {@code null} if it has not been drawn. */
    @Nullable
    public Vec3 at(String name) {
        Seen last = this.points.get(name).seen.peekLast();
        return last == null ? null : last.place;
    }

    /** Where it was at that time, a moment ago. */
    @Nullable
    public Vec3 when(String name, double tick) {
        return this.points.get(name).when(tick);
    }

    /**
     * To be called when the creature has been drawn, so its bones are in the pose of this moment.
     *
     * @param pose turned and scaled like the creature, around its feet
     * @param tick the age of the creature
     */
    public void drawn(GeoModel model, PoseStack pose, double tick, Vec3 feet) {
        if (this.model != model) { // GeckoLib makes a new one when resources are reloaded
            this.model = model;
            this.limbs = new ArrayList<>();
            for (Point point : this.points.values()) {
                this.limb(model.getBone(point.bone).orElseGet(GeoBone::new)).points.add(point); // a model of somebody else may not have it
            }
        }
        look(this.limbs, pose, tick, feet);
    }

    private Limb limb(GeoBone bone) {
        List<Limb> beside = bone.parent == null ? this.limbs : this.limb(bone.parent).limbs;
        return beside.stream().filter(limb -> limb.bone == bone).findFirst().orElseGet(() -> {
            Limb limb = new Limb(bone);
            beside.add(limb);
            return limb;
        });
    }

    private static void look(List<Limb> limbs, PoseStack pose, double tick, Vec3 feet) {
        for (Limb limb : limbs) {
            pose.pushPose();
            RenderUtils.prepMatrixForBone(pose, limb.bone);
            for (Point point : limb.points) {
                Vector4f place = new Vector4f((float) point.place.x, (float) point.place.y, (float) point.place.z, 1.0F);
                place.transform(pose.last().pose());
                point.remember(new Seen(tick, feet.add(place.x(), place.y(), place.z())));
            }
            look(limb.limbs, pose, tick, feet);
            pose.popPose();
        }
    }
}
