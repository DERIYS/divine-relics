package com.deriys.divinerelics.entities.client.shield;

import com.deriys.divinerelics.DivineRelics;
import com.mojang.math.Vector3f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * A small chip of the Guardian Shield: a box with a few pixels of its own picture on every side, as large as they are on the shield. Lengths are in units of the model, 16 to a block,
 * and places in the picture as in an item model.
 */
@OnlyIn(Dist.CLIENT)
final class ShieldChip {
    private static final ResourceLocation PICTURE = new ResourceLocation(DivineRelics.MODID, "item/guardian_shield");
    /** The shield has two pixels per unit, and its picture four per step of 1. */
    private static final double PIXEL = 0.25D;
    private static final double PIXELS_PER_UNIT = 2.0D;
    /** How long and wide a chip can be, in pixels. Larger ones look as if the shield itself was broken. */
    private static final int[][] SIZES = {{1, 1}, {2, 1}, {2, 1}, {2, 2}};

    /** What the shield is made of: where its picture is on the face and on the back, how large it is in pixels, and how thick the part is. */
    private enum Material {
        SCALES(8.0D, 9.5D, 0.0D, 6, 10, 0.5D),
        SPOKE(5.0D, 6.5D, 0.0D, 6, 10, 0.5D),
        RIM(5.0D, 6.5D, 4.25D, 6, 2, 0.75D);

        private final double face;
        private final double back;
        private final double top;
        private final int wide;
        private final int high;
        private final double thick;

        Material(double face, double back, double top, int wide, int high, double thick) {
            this.face = face;
            this.back = back;
            this.top = top;
            this.wide = wide;
            this.high = high;
            this.thick = thick;
        }
    }

    /** A corner of the chip, as the game wants to have it. */
    interface Corner {
        void put(float x, float y, float z, float u, float v, Vector3f normal);
    }

    /** The corners of each side, against the clock as seen from outside. */
    private static final int[][][] SIDES = {
            {{1, 1, 1}, {1, -1, 1}, {1, -1, -1}, {1, 1, -1}}, {{-1, 1, -1}, {-1, -1, -1}, {-1, -1, 1}, {-1, 1, 1}},
            {{-1, 1, -1}, {-1, 1, 1}, {1, 1, 1}, {1, 1, -1}}, {{-1, -1, 1}, {-1, -1, -1}, {1, -1, -1}, {1, -1, 1}},
            {{-1, 1, 1}, {-1, -1, 1}, {1, -1, 1}, {1, 1, 1}}, {{1, 1, -1}, {1, -1, -1}, {-1, -1, -1}, {-1, 1, -1}}};

    private final double[] half;
    /** The upper left corner of its picture on the face and on the back. */
    private final double face;
    private final double back;
    private final double top;

    private ShieldChip(double thick, double high, double wide, double face, double back, double top) {
        this.half = new double[]{thick / 2.0D, high / 2.0D, wide / 2.0D};
        this.face = face;
        this.back = back;
        this.top = top;
    }

    /** @param atTheRim whether it comes from the outer end of the disc */
    static ShieldChip random(RandomSource random, boolean atTheRim) {
        Material material = atTheRim ? Material.RIM : random.nextBoolean() ? Material.SCALES : Material.SPOKE;
        int[] size = SIZES[random.nextInt(SIZES.length)];
        int high = Math.min(size[0], material.high);
        int wide = size[1];
        double aside = PIXEL * random.nextInt(material.wide - wide + 1);
        double top = material.top + PIXEL * random.nextInt(material.high - high + 1);
        return new ShieldChip(material.thick, high / PIXELS_PER_UNIT, wide / PIXELS_PER_UNIT, material.face + aside, material.back + aside, top);
    }

    /** How long its longest edge is. */
    double size() {
        return 2.0D * Math.max(this.half[0], Math.max(this.half[1], this.half[2]));
    }

    /** Its corners, side by side, seen from its middle in blocks. */
    void draw(Corner corner) {
        TextureAtlasSprite picture = Minecraft.getInstance().getModelManager().getAtlas(InventoryMenu.BLOCK_ATLAS).getSprite(PICTURE);
        for (int side = 0; side < SIDES.length; side++) {
            int axis = side / 2;
            Vector3f normal = new Vector3f(axis == 0 ? SIDES[side][0][0] : 0.0F, axis == 1 ? SIDES[side][0][1] : 0.0F, axis == 2 ? SIDES[side][0][2] : 0.0F);
            double left = side == 1 ? this.back : this.face;
            for (int i = 0; i < 4; i++) {
                int[] at = SIDES[side][i];
                // From top to bottom and from left to right. The narrow sides show the first pixels of the face.
                double right = i < 2 ? 0.0D : 1.0D;
                double down = i == 0 || i == 3 ? 0.0D : 1.0D;
                double wide = PIXEL * PIXELS_PER_UNIT * 2.0D * this.half[axis == 0 ? 2 : 0];
                double high = PIXEL * PIXELS_PER_UNIT * 2.0D * this.half[axis == 1 ? 2 : 1];
                corner.put((float) (at[0] * this.half[0] / 16.0D), (float) (at[1] * this.half[1] / 16.0D), (float) (at[2] * this.half[2] / 16.0D),
                        picture.getU(left + inside(right) * wide), picture.getV(this.top + inside(down) * high), normal.copy());
            }
        }
    }

    /** A hair away from the edge, or the pixels beside it would show. */
    private static double inside(double share) {
        return Mth.lerp(share, 0.02D, 0.98D);
    }
}
