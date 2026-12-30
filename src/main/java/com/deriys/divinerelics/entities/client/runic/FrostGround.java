package com.deriys.divinerelics.entities.client.runic;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.entities.client.blades.BladesFire;
import com.deriys.divinerelics.entities.client.blades.FireColors;
import com.deriys.divinerelics.entities.client.blades.FireRenderType;
import com.deriys.divinerelics.entities.client.blades.GroundPatches;
import com.deriys.divinerelics.runic.IceSheet;
import com.deriys.divinerelics.runic.LooseIce;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CompletableFuture;

/**
 * Frozen ground on the pixels of the blocks: it grows from the middle and melts away pixel by pixel. Its picture is painted once, in the background. The alpha of a pixel says
 * when it is there: a second number for the whole picture decides from frame to frame, so nothing has to be painted again.
 */
@OnlyIn(Dist.CLIENT)
public final class FrostGround {
    /** The part of it on one block. It falls when that is broken. */
    private static final class Piece {
        private final GroundPatches.Patch patch;
        private final LooseIce ice;
        private int light;

        private Piece(GroundPatches.Patch patch) {
            this.patch = patch;
            this.ice = new LooseIce(new Vec3((patch.fromX() + patch.toX()) / 2.0D, patch.height(), (patch.fromZ() + patch.toZ()) / 2.0D));
            this.light = patch.light();
        }

        /** @return whether there is nothing left of it: as everywhere, no ice lies on water */
        private boolean tick(ClientLevel level) {
            if (this.ice.tick(level)) {
                Vec3 place = this.ice.place();
                this.light = LevelRenderer.getLightColor(level, new BlockPos(place.x, place.y + 0.5D, place.z));
                return !level.getFluidState(new BlockPos(place.x, place.y - 0.01D, place.z)).isEmpty();
            }
            return this.ice.isGone();
        }
    }

    private static final double MELTS = 20.0D;
    /** Pixels with less alpha are not drawn. */
    private static final double LEAST = 0.1D;
    private static final int[] FROST = {0xF5FCFF, 0xCCEBFA, 0xA8D6F0, 0x8CC2E6};
    private static final int[] FROST_FROM = {62, 42, 26};
    private static final int MOST = 40;
    private static final List<FrostGround> ALL = new ArrayList<>();
    private static int number;

    private final double born;
    /** How long it lies there, in ticks. */
    private double life;
    private final IceSheet sheet;
    private final ClientLevel level;
    private final double lift;
    private final int size;
    private final Vec3 middle;
    private final List<Piece> pieces;
    /** Its picture, until the graphics card has it. */
    @Nullable
    private CompletableFuture<int[]> painted;
    @Nullable
    private ResourceLocation picture;
    @Nullable
    private RenderType type;

    private FrostGround(ClientLevel level, Vec3 place, IceSheet sheet, Vec3 ahead) {
        this.level = level;
        this.middle = new Vec3(Math.round(place.x * 16.0D) / 16.0D, place.y, Math.round(place.z * 16.0D) / 16.0D);
        this.born = BladesFire.now();
        this.sheet = sheet;
        this.life = sheet.life();
        this.lift = 0.012D + 0.0008D * Shapes.random().nextInt(8);
        this.size = Mth.ceil(sheet.radius() * 1.25D * 16.0D) * 2;
        this.pieces = new ArrayList<>(GroundPatches.around(level, this.middle, this.size / 32.0D, sheet.radius() * 1.25D).stream().map(Piece::new).toList());
        double seed = Shapes.some() * 50.0D;
        int pixels = this.size;
        this.painted = CompletableFuture.supplyAsync(() -> paint(pixels, seed, sheet, ahead), Util.backgroundExecutor());
    }

    /**
     * @param ahead where the slice goes, if it is no whole circle
     * @return {@code null} if there is too much of it already
     */
    @Nullable
    public static FrostGround freeze(Vec3 place, IceSheet sheet, Vec3 ahead) {
        ClientLevel level = RunicEffects.level();
        if (level == null || ALL.size() >= MOST) {
            return null;
        }
        FrostGround ground = new FrostGround(level, place, sheet, ahead);
        ALL.add(ground);
        return ground;
    }

    /** It is gone in so many ticks, earlier than it was said in the beginning. */
    public void melt(double ticks) {
        this.life = Math.min(this.life, BladesFire.now() - this.born + ticks);
    }

    // ---------------------------------------------------------------- the picture

    /** The alpha that lets a pixel appear as soon as the number for the whole picture is so high. */
    private static int alpha(double from) {
        return (int) Math.ceil(255.0D * LEAST / (LEAST + (1.0D - LEAST) * Mth.clamp(from, 0.0D, 1.0D)));
    }

    private static float shown(double now) {
        return (float) (LEAST + (1.0D - LEAST) * Mth.clamp(now, 0.0D, 1.0D));
    }

    /** Two pictures side by side: one for growing, one for melting. */
    private static int[] paint(int size, double seed, IceSheet sheet, Vec3 way) {
        double radius = sheet.radius();
        int[] pixels = new int[size * 2 * size];
        double ahead = Mth.atan2(way.x, way.z);
        Random random = new Random((long) (seed * 1000.0D));
        for (int row = 0; row < size; row++) {
            for (int column = 0; column < size; column++) {
                double x = (column + 0.5D - size / 2.0D) / 16.0D;
                double z = (row + 0.5D - size / 2.0D) / 16.0D;
                double pixel = random.nextDouble();
                double far = Math.sqrt(x * x + z * z);
                double noise = FireColors.noise(x * 2.3D + seed, z * 2.3D + seed) * 0.6D + FireColors.noise(x * 6.0D + seed * 3.0D, z * 6.0D + seed) * 0.4D;
                double appears = sheet.appears(far) + (noise - 0.5D) * 0.55D + pixel * 0.1D;
                if (sheet.isSlice()) {
                    double angle = Math.abs(Mth.wrapDegrees((Mth.atan2(x, z) - ahead) * Mth.RAD_TO_DEG)) * Mth.DEG_TO_RAD;
                    boolean outside = angle > sheet.half() * Mth.DEG_TO_RAD - (1.0D - noise) * 0.24D - pixel * 0.03D || far < 1.1D + noise * 0.7D || far > radius - noise * 1.5D
                            || noise * 0.6D + pixel * 0.55D < 0.30D + 0.10D * far / radius;
                    appears = outside ? 2.0D : sheet.appears(far);
                }
                if (appears > 1.0D) {
                    continue;
                }
                double bright = 100.0D * (noise * 0.75D + pixel * 0.30D - far / radius * 0.25D);
                int shade = 0;
                while (shade < FROST_FROM.length && bright <= FROST_FROM[shade]) {
                    shade++;
                }
                int color = FROST[shade];
                int turned = (color & 255) << 16 | color & 0xFF00 | color >> 16 & 255; // the game keeps its pictures the other way around
                pixels[row * size * 2 + column] = alpha(appears) << 24 | turned;
                pixels[row * size * 2 + size + column] = alpha(pixel) << 24 | turned;
            }
        }
        return pixels;
    }

    private boolean isReady() {
        if (this.painted != null && this.painted.isDone()) {
            int[] pixels = this.painted.join();
            this.painted = null;
            NativeImage image = new NativeImage(this.size * 2, this.size, false);
            for (int row = 0; row < this.size; row++) {
                for (int column = 0; column < this.size * 2; column++) {
                    image.setPixelRGBA(column, row, pixels[row * this.size * 2 + column]);
                }
            }
            this.picture = new ResourceLocation(DivineRelics.MODID, "frost_ground_" + number++);
            Minecraft.getInstance().getTextureManager().register(this.picture, handOver(image));
            this.type = FireRenderType.ground(this.picture);
        }
        return this.type != null;
    }

    /** Gives a picture to the graphics card. The game would keep its own copy as well, up to a megabyte, and never free it, not even when the picture is not needed any more. */
    static DynamicTexture handOver(NativeImage image) {
        DynamicTexture texture = new DynamicTexture(image);
        texture.setPixels(null);
        return texture;
    }

    private void close() {
        if (this.picture != null) {
            Minecraft.getInstance().getTextureManager().release(this.picture);
        }
    }

    // ---------------------------------------------------------------- every tick, every frame

    static void clear() {
        ALL.forEach(FrostGround::close);
        ALL.clear();
    }

    static void tick() {
        ALL.removeIf(ground -> {
            ground.pieces.removeIf(piece -> piece.tick(ground.level));
            boolean over = BladesFire.now() > ground.born + ground.life + 1.0D;
            if (over) {
                ground.close();
            }
            return over;
        });
    }

    static void render(Canvas canvas) {
        for (FrostGround ground : ALL) {
            if (ground.isReady()) {
                ground.draw(canvas);
            }
        }
    }

    private void draw(Canvas canvas) {
        double age = canvas.now() - this.born;
        if (age < 0.0D || age >= this.life) {
            return;
        }
        double melting = (this.life - age) / MELTS;
        boolean melts = melting < 1.0D;
        double grown = age / this.sheet.grows();
        float alpha = shown(melts ? melting : this.sheet.isSlice() ? grown : Mth.lerp(Curves.smooth(grown), 0.15D, 1.0D));
        VertexConsumer buffer = canvas.buffers().getBuffer(this.type);
        float shift = melts ? 0.5F : 0.0F;
        for (Piece piece : this.pieces) {
            GroundPatches.Patch patch = piece.patch;
            double y = piece.ice.place(canvas.partialTick).y + this.lift;
            for (int corner = 0; corner < 4; corner++) {
                double x = corner < 2 ? patch.fromX() : patch.toX();
                double z = corner == 0 || corner == 3 ? patch.fromZ() : patch.toZ();
                float u = (float) ((x - this.middle.x) * 16.0D + this.size / 2.0D) / (this.size * 2.0F) + shift;
                float v = (float) ((z - this.middle.z) * 16.0D + this.size / 2.0D) / this.size;
                Vec3 place = new Vec3(x, y, z).subtract(canvas.view.eye);
                buffer.vertex(canvas.view.pose, (float) place.x, (float) place.y, (float) place.z).uv(u, v).color(255, 255, 255, (int) Math.ceil(255.0F * alpha)).uv2(Canvas.icy(piece.light)).endVertex();
            }
        }
    }
}
