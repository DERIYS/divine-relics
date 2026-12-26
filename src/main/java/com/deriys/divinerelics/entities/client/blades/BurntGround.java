package com.deriys.divinerelics.entities.client.blades;

import com.deriys.divinerelics.entities.entity.GroundSurface;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;

/**
 * Black ground with single glowing dots after an explosion of the fire wheel. It lies on the pixels of the blocks and follows them over steps: one quad for each block, worked
 * out once. The dots go out one by one, and in the end the soot crumbles away.
 */
@OnlyIn(Dist.CLIENT)
final class BurntGround {
    private static final int CRUMBLES = 16;
    /** Snow and ice around the explosion are gone a moment later: then it has to lie deeper. */
    private static final int[] LOOK_AGAIN = {3, 7, 14};

    /** Its pictures, the soot and the dots, and how wide they are in blocks. */
    enum Size {
        BIG_CHARGED(new FireRenderType.Tile(0.0F, 0.0F, 140.0F, 140.0F), 3.36D),
        BIG(new FireRenderType.Tile(280.0F, 0.0F, 94.0F, 94.0F), 2.24D),
        SMALL_CHARGED(new FireRenderType.Tile(0.0F, 140.0F, 60.0F, 60.0F), 1.42D),
        SMALL(new FireRenderType.Tile(240.0F, 140.0F, 44.0F, 44.0F), 1.05D);

        private final FireRenderType.Tile tile;
        private final double radius;

        Size(FireRenderType.Tile tile, double radius) {
            this.tile = tile;
            this.radius = radius;
        }
    }

    /** A part of it on one block. */
    private record Patch(double fromX, double toX, double fromZ, double toZ, double height, int light) {
    }

    private final Size size;
    private final Vec3 middle;
    private final double born;
    private final double life;
    private final double lift;
    private final boolean turned;
    private final List<Patch> patches = new ArrayList<>();

    BurntGround(Level level, Size size, Vec3 place, double born) {
        this.size = size;
        this.middle = new Vec3(Math.round(place.x * 16.0D) / 16.0D, place.y, Math.round(place.z * 16.0D) / 16.0D);
        this.born = born;
        this.life = 54.0D + 12.0D * size.radius;
        this.lift = 0.012D + 0.0008D * BladesFire.random().nextInt(8);
        this.turned = BladesFire.random().nextBoolean();
        this.lieDown(level);
    }

    boolean isOver(double now) {
        return now > this.born + this.life;
    }

    double end() {
        return this.born + this.life;
    }

    void tick(Level level, int now) {
        for (int age : LOOK_AGAIN) {
            if (now == (int) this.born + age) {
                this.lieDown(level);
            }
        }
    }

    private void lieDown(Level level) {
        this.patches.clear();
        double half = this.size.tile.width() / 32.0D;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = Mth.floor(this.middle.x - half); x < this.middle.x + half; x++) {
            for (int z = Mth.floor(this.middle.z - half); z < this.middle.z + half; z++) {
                double fromX = Math.max(x, this.middle.x - half);
                double toX = Math.min(x + 1.0D, this.middle.x + half);
                double fromZ = Math.max(z, this.middle.z - half);
                double toZ = Math.min(z + 1.0D, this.middle.z + half);
                double outside = Math.hypot(Math.max(0.0D, Math.max(fromX - this.middle.x, this.middle.x - toX)), Math.max(0.0D, Math.max(fromZ - this.middle.z, this.middle.z - toZ)));
                double height = GroundSurface.nearest(level, x + 0.5D, z + 0.5D, this.middle.y, 1, 2);
                if (outside > this.size.radius * 1.25D || Double.isInfinite(height)) {
                    continue;
                }
                pos.set(x, Mth.floor(height - 0.01D), z);
                if (level.getFluidState(pos).isEmpty()) {
                    this.patches.add(new Patch(fromX, toX, fromZ, toZ, height, LevelRenderer.getLightColor(level, pos.set(x, Mth.floor(height + 0.5D), z))));
                }
            }
        }
    }

    void render(BladesFire.View view, VertexConsumer buffer) {
        double age = view.now - this.born;
        if (age <= 0.0D || age >= this.life) {
            return;
        }
        float soot = (float) Mth.clamp((this.life - age) / CRUMBLES, 0.0D, 1.0D);
        double glow = Math.exp(-age / (9.0D + 9.0D * this.size.radius));
        int color = (int) Mth.lerp(glow, 90.0D, 255.0D) << 8 | (int) Mth.lerp(glow, 40.0D, 255.0D) | 0xFF0000; // the longer they glow, the redder
        for (int i = 0; i < this.patches.size(); i++) {
            Patch patch = this.patches.get(i);
            this.quad(view, buffer, patch, 0.0F, this.lift, 0xFFFFFF, soot, patch.light);
            float flicker = (float) (glow * (0.94D + 0.06D * Math.sin(view.now * 0.9D + i * 2.4D)));
            if (flicker > 0.1F) {
                this.quad(view, buffer, patch, this.size.tile.width(), this.lift + 0.003D, color, flicker, LightTexture.FULL_BRIGHT);
            }
        }
    }

    private void quad(BladesFire.View view, VertexConsumer buffer, Patch patch, float shift, double lift, int color, float alpha, int light) {
        double y = patch.height + lift;
        for (int corner = 0; corner < 4; corner++) {
            double x = corner < 2 ? patch.fromX : patch.toX;
            double z = corner == 0 || corner == 3 ? patch.fromZ : patch.toZ;
            float u = (float) (x - this.middle.x) * 16.0F;
            float v = (float) (z - this.middle.z) * 16.0F;
            float half = this.size.tile.width() / 2.0F;
            FireRenderType.vertex(buffer, view.pose, new Vec3(x, y, z).subtract(view.eye), this.size.tile.x() + shift + half + (this.turned ? -v : u), this.size.tile.y() + half + (this.turned ? u : v), color, alpha, light);
        }
    }
}
