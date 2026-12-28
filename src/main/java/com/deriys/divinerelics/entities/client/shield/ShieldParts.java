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
 * The parts of the Guardian Shield, and where they are while it opens. Folded, they are all pushed together: the two halves of the bar with their horns under the boss, and the plates of
 * the disc behind them in two stacks. Bar and stacks shoot out, then both stacks sweep round the same way, like the hands of a clock, and leave their plates behind where they belong.
 * <p>
 * The open and the folded model are made of the same parts, so nothing is exchanged on the way. Lengths are in units of the model, 16 to a block. The shield faces +x, and directions run
 * from its upper end towards +z.
 */
@OnlyIn(Dist.CLIENT)
final class ShieldParts {
    static final ResourceLocation OPEN = model("_blocking");
    /** So many plates lie side by side in the disc: a spoke and a field with scales in turn. */
    private static final int PLATES = 16;
    private static final double PLATE = 360.0D / PLATES;
    /** A plate lies about between these two depths. */
    private static final double BACK = 8.5D;
    private static final double FACE = 9.75D;
    /** In the folded shield the first plate of a stack is as thick as the whole stack, and hides the others. */
    private static final double FIRST_BACK = 8.5D;
    private static final double FIRST_FACE = 9.2D;
    private static final double OTHER_BACK = 8.824D;
    private static final double OTHER_FACE = 8.904D;
    /** For every place farther down in the stack a plate lies so much deeper (as long as the shield is folded, and once the plates are thick), and is so much narrower: faces in one plane flicker. */
    private static final double BEHIND_FOLDED = 0.024D;
    private static final double BEHIND = 0.05D;
    private static final double NARROWER = 0.025D;
    /** The two stacks overlap in the folded shield. The lower one lies so many places farther down. */
    private static final double LOWER_STACK = 0.5D;
    /** How far plates and bar are pushed in towards the middle of the folded shield. */
    private static final double PULLED = 4.0D;
    /** The folded shield is drawn smaller than the open one, but the arm in its strap is not. The strap grows from where it is fixed. */
    private static final double FOLDED_STRAP = 1.2D;
    private static final double STRAP_FIXED = 8.65D;

    /** Puts a part where it is, seen from the middle of the shield. */
    private interface Place {
        void put(PoseStack poseStack, double open);
    }

    record Part(ResourceLocation model, Place place) {
        void put(PoseStack poseStack, double open) {
            this.place.put(poseStack, open);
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
            parts.add(part("plate_" + i, (poseStack, open) -> plate(poseStack, open, direction)));
        }
        parts.add(part("bar_up", (poseStack, open) -> poseStack.translate(0.0D, -pushedIn(open) / 16.0D, 0.0D)));
        parts.add(part("bar_down", (poseStack, open) -> poseStack.translate(0.0D, pushedIn(open) / 16.0D, 0.0D)));
        parts.add(part("boss", (poseStack, open) -> {
        }));
        parts.add(part("strap", ShieldParts::strap));
        return List.copyOf(parts);
    }

    /**
     * Where a plate of the disc is.
     *
     * @param direction in which it lies now
     * @param thickness from 0, as thin as in the folded shield, to 1
     * @param place     how many plates of its stack lie on top of it; fades until it has arrived where it belongs
     */
    record Slice(double direction, double thickness, double place) {
        /** Compared with its width in the open shield. */
        double width() {
            return 1.0D - this.place * NARROWER;
        }
    }

    static Slice slice(double open, double direction) {
        double stack = direction >= 180.0D ? 180.0D : 0.0D;
        double way = direction - stack;
        double swept = 172.0D * Mth.lerp(0.35D, ease(open, 0.18D, 1.0D), (open - 0.18D) / 0.82D);
        double place = way / PLATE + (stack > 0.0D ? LOWER_STACK : 0.0D);
        return new Slice(stack + Math.min(way, Math.max(0.0D, swept)), ease(open, 0.02D, 0.34D), place * (1.0D - Mth.clamp(swept / Math.max(way, 1.0D), 0.0D, 1.0D)));
    }

    private static void plate(PoseStack poseStack, double open, double direction) {
        Slice slice = slice(open, direction);
        boolean first = direction % 180.0D == 0.0D;
        double behind = slice.place * Mth.lerp(slice.thickness, BEHIND_FOLDED, BEHIND);
        double back = Mth.lerp(slice.thickness, first ? FIRST_BACK : OTHER_BACK, BACK) - behind;
        double face = Mth.lerp(slice.thickness, first ? FIRST_FACE : OTHER_FACE, FACE) - behind;
        poseStack.translate((back - 8.0D) / 16.0D, 0.0D, 0.0D);
        poseStack.scale((float) ((face - back) / (FACE - BACK)), 1.0F, 1.0F);
        poseStack.translate((8.0D - BACK) / 16.0D, 0.0D, 0.0D);
        poseStack.mulPose(Vector3f.XP.rotationDegrees((float) slice.direction));
        poseStack.translate(0.0D, -pushedIn(open) / 16.0D, 0.0D);
        poseStack.scale(1.0F, 1.0F, (float) slice.width());
        poseStack.mulPose(Vector3f.XP.rotationDegrees((float) -direction));
    }

    private static void strap(PoseStack poseStack, double open) {
        float size = (float) Mth.lerp(ease(open, 0.0D, 0.7D), FOLDED_STRAP, 1.0D);
        poseStack.translate((STRAP_FIXED - 8.0D) / 16.0D, 0.0D, 0.0D);
        poseStack.scale(size, size, size);
        poseStack.translate((8.0D - STRAP_FIXED) / 16.0D, 0.0D, 0.0D);
    }

    /** How far bar and plates still are towards the middle. They shoot out and come to rest. */
    static double pushedIn(double open) {
        return PULLED * Math.pow(1.0D - Mth.clamp(open / 0.40D, 0.0D, 1.0D), 2.4D);
    }

    private static double ease(double open, double from, double to) {
        return Curves.smooth((open - from) / (to - from));
    }
}
