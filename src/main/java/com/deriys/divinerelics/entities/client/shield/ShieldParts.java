package com.deriys.divinerelics.entities.client.shield;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.blades.Curves;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;

/**
 * The parts of the Guardian Shield, and where they are while it opens. The folded shield shoots out into a bar, and the disc in two stacks with it. Both stacks sweep
 * round the same way, like the hands of a clock, and leave their plates behind where they belong. The folded shield sinks into the disc meanwhile.
 * <p>
 * The parts are cut out of the two models of the shield, so the open and the folded one look exactly like those. Lengths are in units of the model, 16 to a block. The shield
 * faces +x, and directions run from its upper end towards +z.
 */
@OnlyIn(Dist.CLIENT)
final class ShieldParts {
    static final ResourceLocation OPEN = model("_blocking");
    /** So many plates lie side by side in the disc. */
    private static final int PLATES = 16;
    private static final double PLATE = 360.0D / PLATES;
    /** Everything of the disc lies between these two. The stacks are so much thinner that they fit into the folded shield. */
    private static final double BACK = 8.75D;
    private static final double FACE = 9.75D;
    private static final double BACK_IN_CASE = 8.86D;
    private static final double FACE_IN_CASE = 9.14D;
    /** How far the plates of the folded shield are pushed in towards its middle. */
    private static final double PULLED = 3.9D;
    /** The golden arcs on the rim are pushed in so much farther, behind their plates. */
    private static final double ARC = 2.4D;

    /** Puts a part where it is, seen from the middle of the shield. */
    private interface Place {
        /** @return whether the part can be seen */
        boolean put(PoseStack poseStack, double open);
    }

    record Part(ResourceLocation model, Place place) {
        boolean put(PoseStack poseStack, double open) {
            return this.place.put(poseStack, open);
        }
    }

    static final List<Part> ALL = all();

    private ShieldParts() {
    }

    private static ResourceLocation model(String name) {
        return new ResourceLocation(DivineRelics.MODID, "item/guardian_shield" + name);
    }

    private static Part part(String name, Place place) {
        return new Part(model("/" + name), place);
    }

    private static List<Part> all() {
        List<Part> parts = new ArrayList<>();
        for (int i = 0; i < PLATES; i++) {
            double direction = i * PLATE;
            parts.add(part("spoke_" + i, (poseStack, open) -> ofDisc(poseStack, open, direction, false, 0.0D)));
        }
        for (int i : new int[]{15, 0, 1, 7, 8, 9}) {
            double direction = i * PLATE;
            parts.add(part("rim_" + i, (poseStack, open) -> ofDisc(poseStack, open, direction, false, ARC * (1.0D - ease(open, 0.58D, 0.88D)))));
        }
        parts.add(part("bar_up", (poseStack, open) -> ofDisc(poseStack, open, 0.0D, true, 0.0D)));
        parts.add(part("bar_down", (poseStack, open) -> ofDisc(poseStack, open, 180.0D, true, 0.0D)));
        parts.add(part("folded_case", (poseStack, open) -> pressed(poseStack, 8.75D, 9.25D, 9.05D, 9.45D, ease(open, 0.35D, 0.8D))));
        parts.add(part("folded_disc", (poseStack, open) -> pressed(poseStack, 9.25D, 9.8125D, 9.1D, 9.38D, ease(open, 0.22D, 0.58D))));
        // The large horns go out with the bar, sink in again and give way to the small ones.
        parts.add(part("folded_ears_up", (poseStack, open) -> ears(poseStack, open, 1.0D, 2.8D)));
        parts.add(part("folded_ears_down", (poseStack, open) -> ears(poseStack, open, -1.0D, 2.5D)));
        parts.add(part("horns_up", (poseStack, open) -> horns(poseStack, open, 1.0D)));
        parts.add(part("horns_down", (poseStack, open) -> horns(poseStack, open, -1.0D)));
        parts.add(part("boss", (poseStack, open) -> open > 0.2D && pressed(poseStack, 9.5D, 10.0D, 9.05D, 9.2D, 1.0D - ease(open, 0.24D, 0.62D))));
        parts.add(part("grip", ShieldParts::grip));
        return List.copyOf(parts);
    }

    /**
     * Where a piece of the disc is.
     *
     * @param direction in which it lies now
     * @param pushedIn  how far it still is towards the middle
     * @param thickness from 0, as thin as in the folded shield, to 1
     * @param behind    how far it lies behind the others of its stack
     */
    record Slice(double direction, double pushedIn, double thickness, double behind) {
    }

    /** @param bar the middle bar lies on top of the stacks */
    static Slice slice(double open, double direction, boolean bar) {
        double stack = direction >= 180.0D ? 180.0D : 0.0D;
        double way = direction - stack;
        double swept = 172.0D * Mth.lerp(0.35D, ease(open, 0.18D, 1.0D), (open - 0.18D) / 0.82D);
        double behind = bar ? 0.0D : (0.03D + way / PLATE * 0.035D) * (1.0D - Mth.clamp(swept / Math.max(way, 1.0D), 0.0D, 1.0D));
        return new Slice(stack + Math.min(way, Math.max(0.0D, swept)), PULLED * (1.0D - out(open, 0.40D)), ease(open, 0.02D, 0.34D), behind);
    }

    private static boolean ofDisc(PoseStack poseStack, double open, double direction, boolean bar, double tucked) {
        Slice slice = slice(open, direction, bar);
        poseStack.translate(-slice.behind / 16.0D, 0.0D, 0.0D);
        press(poseStack, BACK, FACE, Mth.lerp(slice.thickness, BACK_IN_CASE, BACK), Mth.lerp(slice.thickness, FACE_IN_CASE, FACE));
        poseStack.mulPose(Vector3f.XP.rotationDegrees((float) slice.direction));
        poseStack.translate(0.0D, -(slice.pushedIn + tucked) / 16.0D, 0.0D);
        poseStack.mulPose(Vector3f.XP.rotationDegrees((float) -direction));
        return true;
    }

    private static boolean ears(PoseStack poseStack, double open, double up, double length) {
        double back = ease(open, 0.48D, 0.72D);
        poseStack.translate(0.25D * back / 16.0D, up * (PULLED * out(open, 0.42D) - length * back) / 16.0D, 0.0D);
        return true;
    }

    private static boolean horns(PoseStack poseStack, double open, double up) {
        poseStack.translate(0.0D, -up * 2.1D * (1.0D - ease(open, 0.70D, 0.93D)) / 16.0D, 0.0D);
        return open > 0.5D;
    }

    /** The strap of the open shield also serves the folded one, where it is a little larger. */
    private static boolean grip(PoseStack poseStack, double open) {
        double folded = 1.0D - ease(open, 0.0D, 0.7D);
        poseStack.translate(-0.02D * folded / 16.0D, 0.0D, 0.0D);
        poseStack.scale(1.0F, (float) (1.0D + 0.2D * folded), (float) (1.0D + 0.2D * folded));
        return true;
    }

    /** What lies between two depths moves to between two others, with share 1 all the way. */
    private static boolean pressed(PoseStack poseStack, double from, double to, double newFrom, double newTo, double share) {
        press(poseStack, from, to, Mth.lerp(share, from, newFrom), Mth.lerp(share, to, newTo));
        return true;
    }

    private static void press(PoseStack poseStack, double from, double to, double newFrom, double newTo) {
        poseStack.translate((newFrom - 8.0D) / 16.0D, 0.0D, 0.0D);
        poseStack.scale((float) ((newTo - newFrom) / (to - from)), 1.0F, 1.0F);
        poseStack.translate((8.0D - from) / 16.0D, 0.0D, 0.0D);
    }

    private static double ease(double open, double from, double to) {
        return Curves.smooth((open - from) / (to - from));
    }

    /** Shoots out and comes to rest. */
    private static double out(double open, double until) {
        return 1.0D - Math.pow(1.0D - Mth.clamp(open / until, 0.0D, 1.0D), 2.4D);
    }
}
