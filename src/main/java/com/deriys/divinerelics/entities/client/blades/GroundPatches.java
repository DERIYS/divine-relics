package com.deriys.divinerelics.entities.client.blades;

import com.deriys.divinerelics.util.GroundSurface;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;

/** Finds the places on the blocks for a picture that lies on the ground and follows it over steps: one for each block. */
@OnlyIn(Dist.CLIENT)
public final class GroundPatches {
    /** A part of it on one block. */
    public record Patch(double fromX, double toX, double fromZ, double toZ, double height, int light) {
    }

    private GroundPatches() {
    }

    /**
     * @param half   half of the picture's width, in blocks
     * @param radius nothing is farther away from the middle than this
     */
    public static List<Patch> around(Level level, Vec3 middle, double half, double radius) {
        List<Patch> patches = new ArrayList<>();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = Mth.floor(middle.x - half); x < middle.x + half; x++) {
            for (int z = Mth.floor(middle.z - half); z < middle.z + half; z++) {
                double fromX = Math.max(x, middle.x - half);
                double toX = Math.min(x + 1.0D, middle.x + half);
                double fromZ = Math.max(z, middle.z - half);
                double toZ = Math.min(z + 1.0D, middle.z + half);
                double outside = Math.hypot(Math.max(0.0D, Math.max(fromX - middle.x, middle.x - toX)), Math.max(0.0D, Math.max(fromZ - middle.z, middle.z - toZ)));
                double height = GroundSurface.nearest(level, x + 0.5D, z + 0.5D, middle.y, 1, 2);
                if (outside > radius || Double.isInfinite(height)) {
                    continue;
                }
                pos.set(x, Mth.floor(height - 0.01D), z);
                if (level.getFluidState(pos).isEmpty()) {
                    patches.add(new Patch(fromX, toX, fromZ, toZ, height, LevelRenderer.getLightColor(level, pos.set(x, Mth.floor(height + 0.5D), z))));
                }
            }
        }
        return patches;
    }
}
