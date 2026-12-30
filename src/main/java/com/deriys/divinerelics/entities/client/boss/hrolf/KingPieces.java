package com.deriys.divinerelics.entities.client.boss.hrolf;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.client.CameraView;
import com.deriys.divinerelics.entities.client.blades.BladesFire;
import com.deriys.divinerelics.entities.client.render.UnshadedRenderType;
import com.deriys.divinerelics.entities.client.runic.Canvas;
import com.deriys.divinerelics.util.GroundSurface;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** The small pieces of King Hrolf's effects: sparks, and the smoke he is made of. Each knows when it began and works out from that where it is. The smoke is drawn last, over everything else. */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, value = Dist.CLIENT)
public final class KingPieces {
    private static final int MOST_SPARKS = 1200;
    private static final int MOST_PUFFS = 900;
    /** His smoke in the dark is still as bright as that. */
    private static final double IN_THE_DARK = 0.30D;
    private static final int[] SMOKE = {0x0A4F33, 0x127047, 0x062E1F, 0x21945C};
    private static final List<Spark> SPARKS = new ArrayList<>();
    private static final List<Puff> PUFFS = new ArrayList<>();
    @Nullable
    private static ClientLevel level;

    private KingPieces() {
    }

    private record Spark(double born, double life, Vec3 from, Vec3 speed, double drag, double gravity, double length, double width, double floor, int color) {
        private Vec3 at(double age) {
            double way = this.drag >= 1.0D ? age : (1.0D - Math.pow(this.drag, age)) / (1.0D - this.drag);
            return new Vec3(this.from.x + this.speed.x * way, Math.max(this.floor, this.from.y + this.speed.y * way - this.gravity * age * age * 0.5D), this.from.z + this.speed.z * way);
        }
    }

    /** @param to where it is drawn to, or nothing if it drifts */
    private record Puff(double born, double life, Vec3 from, Vec3 speed, @Nullable Vec3 to, double size, double dense, double seed, int color, double bright) {
        private Vec3 at(double age) {
            if (this.to != null) {
                double part = age / this.life;
                return this.from.lerp(this.to, 0.85D * part * part * (3.0D - 2.0D * part));
            }
            double way = age * (1.0D - 0.012D * age);
            return new Vec3(this.from.x + this.speed.x * way + 0.05D * Math.sin(age * 0.35D + this.seed * 9.0D), this.from.y + this.speed.y * age, this.from.z + this.speed.z * way);
        }
    }

    private record Seen(Puff puff, Vec3 place, double age, double far) {
    }

    // ---------------------------------------------------------------- adding some

    /** A spark that is drawn as a line along its way. */
    static void spark(Vec3 from, Vec3 speed, int color, double life, double late, double drag, double gravity, double length, double width) {
        ClientLevel world = Minecraft.getInstance().level;
        if (world != null && SPARKS.size() < MOST_SPARKS) {
            double ground = GroundSurface.nearest(world, from.x, from.z, from.y, 1, 4);
            SPARKS.add(new Spark(BladesFire.now() + late, life, from, speed, drag, gravity, length, width, Double.isInfinite(ground) ? from.y - 16.0D : ground + 0.03D, color));
        }
    }

    /** A soft piece of his smoke. */
    static void puff(Vec3 from, Vec3 speed, double size, double dense, double life, double late) {
        add(from, speed, null, size, dense, life, late);
    }

    /** A piece of smoke that is drawn to a place and gets smaller on its way. */
    static void drawn(Vec3 from, Vec3 to, double size, double dense, double life) {
        add(from, Vec3.ZERO, to, size, dense, life, 0.0D);
    }

    private static void add(Vec3 from, Vec3 speed, @Nullable Vec3 to, double size, double dense, double life, double late) {
        ClientLevel world = Minecraft.getInstance().level;
        if (world != null && PUFFS.size() < MOST_PUFFS) {
            int light = LevelRenderer.getLightColor(world, new BlockPos(from));
            double sky = LightTexture.sky(light) * world.getSkyDarken(1.0F);
            double bright = Mth.lerp(Math.max(LightTexture.block(light), sky) / 15.0D, IN_THE_DARK, 1.0D);
            double seed = BladesFire.random().nextDouble();
            PUFFS.add(new Puff(BladesFire.now() + late, life, from, speed, to, size, dense, seed, SMOKE[BladesFire.random().nextInt(SMOKE.length)], bright));
        }
    }

    // ---------------------------------------------------------------- every tick, every frame

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (Minecraft.getInstance().level != level) {
            level = Minecraft.getInstance().level;
            SPARKS.clear();
            PUFFS.clear();
        }
        KingBrush.forgetGround();
        double now = BladesFire.now() - 1.0D;
        SPARKS.removeIf(spark -> spark.born + spark.life < now);
        PUFFS.removeIf(puff -> puff.born + puff.life < now);
    }

    /** After everything that others have drawn into the same buffers in this step of the picture. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (level == null) {
            return;
        }
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS) {
            KingBrush.BUFFERS.endBatch(UnshadedRenderType.LIGHTNING); // his after-images, before anybody is drawn
        } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            CameraView view = new CameraView(event.getPoseStack(), event.getCamera(), BladesFire.now(event.getPartialTick()));
            KingBrush brush = new KingBrush(new Canvas(view, level, KingBrush.BUFFERS, event.getPartialTick(), false));
            for (Spark spark : SPARKS) {
                draw(brush, spark, view.now - spark.born);
            }
            KingBrush.BUFFERS.endBatch(KingBrush.Pictures.LIGHT);
            KingBrush.BUFFERS.endBatch(UnshadedRenderType.LIGHTNING);
            drawSmoke(brush, view);
            KingBrush.BUFFERS.endBatch(KingBrush.Pictures.ABOVE);
        }
    }

    private static void draw(KingBrush brush, Spark spark, double age) {
        double part = age / spark.life;
        if (age >= 0.0D && part < 1.0D) {
            brush.needle(spark.at(Math.max(0.0D, age - spark.length * (1.0D - 0.4D * part))), spark.at(age), spark.width * (1.0D - 0.5D * part), 1.0D - part * part, spark.color);
        }
    }

    /** The farthest first: it is half see-through. */
    private static void drawSmoke(KingBrush brush, CameraView view) {
        List<Seen> seen = new ArrayList<>();
        for (Puff puff : PUFFS) {
            double age = view.now - puff.born;
            if (age >= 0.0D && age < puff.life) {
                Vec3 place = puff.at(age);
                double far = place.subtract(view.eye).dot(view.ahead);
                if (far > 0.15D) {
                    seen.add(new Seen(puff, place, age, far));
                }
            }
        }
        seen.sort(Comparator.comparingDouble(one -> -one.far));
        for (Seen one : seen) {
            Puff puff = one.puff;
            double part = one.age / puff.life;
            double size = puff.size * (puff.to == null ? 0.65D + 0.75D * part : 1.0D - 0.5D * part);
            double dense = puff.dense * (puff.to == null ? Math.min(1.0D, 0.35D + part * 6.0D) * Math.pow(1.0D - part, 0.7D) : Math.min(1.0D, 0.4D + part * 5.0D));
            brush.puff(one.place, size, dense, puff.color, puff.seed, puff.bright);
        }
    }
}
