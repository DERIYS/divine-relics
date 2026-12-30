package com.deriys.divinerelics.entities.client.runic;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.client.CameraShake;
import com.deriys.divinerelics.entities.client.CameraView;
import com.deriys.divinerelics.entities.client.blades.BladesFire;
import com.deriys.divinerelics.entities.client.blades.FireRenderType;
import com.deriys.divinerelics.entities.client.blades.FireWheelEffects;
import com.deriys.divinerelics.entities.client.render.UnshadedRenderType;
import com.deriys.divinerelics.runic.RunicAttack;
import com.deriys.divinerelics.runic.Wielder;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;

/**
 * Everything of the runic attacks, and of the sound of Motosignir, that hangs in the air, flies or lies on the ground. Every piece knows when it began and works out from that what it looks like, so nothing has
 * to be moved from tick to tick, and all of it is drawn in a few batches.
 */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, value = Dist.CLIENT)
public final class RunicEffects {
    private static final int MOST_DASHES = 900;
    private static final double TOO_FAR_AWAY = 96.0D;
    private static final List<Thing> SOLID = new ArrayList<>();
    private static final List<Thing> LIGHT = new ArrayList<>();
    private static final List<Dash> DASHES = new ArrayList<>();
    private static final List<Later> LATER = new ArrayList<>();
    /** Whether what is being shown right now belongs to a movement with a recording of its own. */
    private static boolean quiet;
    /** Buffers of our own: the game's would be sent to the graphics card whenever something else follows. */
    private static final MultiBufferSource.BufferSource BUFFERS = MultiBufferSource.immediateWithBuffers(Map.of(FireRenderType.FIRE, new BufferBuilder(FireRenderType.FIRE.bufferSize()),
            FireRenderType.SOFT, new BufferBuilder(FireRenderType.SOFT.bufferSize()), FireRenderType.LIGHT, new BufferBuilder(FireRenderType.LIGHT.bufferSize())), new BufferBuilder(256));
    @Nullable
    private static ClientLevel level;

    private RunicEffects() {
    }

    /** What something looks like at a moment. */
    @FunctionalInterface
    public interface Look {
        /**
         * @param age  in ticks
         * @param part how much of its life is over, from 0 to 1
         */
        void draw(Canvas canvas, double age, double part);
    }

    private record Thing(double born, double life, Look look) {
        private void draw(Canvas canvas) {
            double age = canvas.now() - this.born;
            if (age >= 0.0D && age < this.life) {
                this.look.draw(canvas, age, age / this.life);
            }
        }
    }

    /** A spark that is drawn as a line along its way. */
    private record Dash(double born, double life, Vec3 from, Vec3 speed, double drag, double gravity, double length, double width, int color) {
        private Vec3 at(double age) {
            double way = this.drag >= 1.0D ? age : (1.0D - Math.pow(this.drag, age)) / (1.0D - this.drag);
            return new Vec3(this.from.x + this.speed.x * way, this.from.y + this.speed.y * way - this.gravity * age * age * 0.5D, this.from.z + this.speed.z * way);
        }
    }

    private static final class Later {
        private int left;
        private final Runnable what;

        private final boolean quiet = RunicEffects.quiet;

        private Later(int left, Runnable what) {
            this.left = left;
            this.what = what;
        }
    }

    // ---------------------------------------------------------------- adding something

    /** Whether something there is close enough to be seen at all. */
    public static boolean isNear(Vec3 place) {
        return Minecraft.getInstance().level != null && Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(place) < TOO_FAR_AWAY;
    }

    /** Something solid, or a sheet of frost, fire or wind. */
    public static void solid(double life, double late, Look look) {
        SOLID.add(new Thing(BladesFire.now() + late, life, look));
    }

    /** Light, and thin lines of air. */
    public static void light(double life, double late, Look look) {
        LIGHT.add(new Thing(BladesFire.now() + late, life, look));
    }

    public static void dash(Vec3 from, Vec3 speed, int color, double life, double late, double drag, double gravity, double length, double width) {
        if (DASHES.size() < MOST_DASHES) {
            DASHES.add(new Dash(BladesFire.now() + late, life, from, speed, drag, gravity, length, width, color));
        }
    }

    /** Does something in so many ticks. */
    public static void after(double ticks, Runnable what) {
        LATER.add(new Later(Math.max(1, (int) Math.round(ticks)), what));
    }

    /** Does something in every tick, from the next one on, for so long. It is told how many ticks ago it began. */
    public static void every(int ticks, IntConsumer what) {
        for (int i = 1; i <= ticks; i++) {
            int age = i;
            after(i, () -> what.accept(age));
        }
    }

    @Nullable
    static ClientLevel level() {
        return Minecraft.getInstance().level;
    }

    static Vec3 onGround(Vec3 place) {
        ClientLevel world = level();
        return world == null ? place : Wielder.onGround(world, place);
    }

    /** How high the ground is around a place, compared with it. */
    static float[] heights(Vec3 place, double radius) {
        ClientLevel world = level();
        return world == null ? Canvas.FLAT : FireWheelEffects.heights(world, place, radius);
    }

    /**
     * Shows something of a movement, now and whatever comes later of it.
     *
     * @param quiet whether the movement has a recording of its own, from its beginning to its end: then its effects make no sounds
     */
    public static void quietly(boolean quiet, Runnable what) {
        boolean before = RunicEffects.quiet;
        RunicEffects.quiet = quiet;
        try {
            what.run();
        } finally {
            RunicEffects.quiet = before;
        }
    }

    public static void sound(Vec3 place, SoundEvent sound, double volume, double pitch) {
        ClientLevel world = level();
        if (world != null && !quiet) {
            FireWheelEffects.sound(world, place, sound, (float) volume, (float) (pitch * (0.95D + 0.1D * BladesFire.random().nextDouble())));
        }
    }

    public static void shake(Vec3 place, double strength) {
        CameraShake.start(place, (float) strength);
    }

    // ---------------------------------------------------------------- every tick, every frame

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.isPaused()) {
            return;
        }
        if (mc.level != level) {
            level = mc.level;
            SOLID.clear();
            LIGHT.clear();
            DASHES.clear();
            LATER.clear();
            FrostGround.clear();
            for (RunicAttack.Weapon weapon : RunicAttack.Weapon.values()) {
                AttackEffects.of(weapon).forget();
            }
        }
        if (!LATER.isEmpty()) {
            List<Later> due = new ArrayList<>();
            LATER.removeIf(later -> --later.left <= 0 && due.add(later));
            due.forEach(later -> quietly(later.quiet, later.what)); // they may add new ones
        }
        double now = BladesFire.now() - 1.0D;
        SOLID.removeIf(thing -> thing.born + thing.life < now);
        LIGHT.removeIf(thing -> thing.born + thing.life < now);
        DASHES.removeIf(dash -> dash.born + dash.life < now);
        FrostGround.tick();
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        boolean solid = event.getStage() == RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS;
        if (level == null || !solid && event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        PoseStack poseStack = event.getPoseStack();
        CameraView view = new CameraView(poseStack, event.getCamera(), BladesFire.now(event.getPartialTick()));
        MultiBufferSource.BufferSource game = Minecraft.getInstance().renderBuffers().bufferSource();
        MultiBufferSource buffers = type -> type == FireRenderType.FIRE || type == FireRenderType.SOFT || type == FireRenderType.LIGHT ? BUFFERS.getBuffer(type) : game.getBuffer(type);
        Canvas canvas = new Canvas(view, level, buffers, event.getPartialTick(), solid);
        if (solid) {
            FrostGround.render(canvas);
        }
        for (Thing thing : solid ? SOLID : LIGHT) {
            thing.draw(canvas);
        }
        RunicClient.renderInWorld(canvas);
        if (solid) {
            game.endBatch(); // boxes, spears, hammers
            BUFFERS.endBatch(FireRenderType.FIRE);
        } else {
            for (Dash dash : DASHES) {
                draw(canvas, dash);
            }
            game.endBatch(UnshadedRenderType.LIGHTNING);
            BUFFERS.endBatch(FireRenderType.FIRE); // a sheet that follows a figure drawn in this frame, or it would only be seen in the next one
            BUFFERS.endBatch(FireRenderType.SOFT);
            BUFFERS.endBatch(FireRenderType.LIGHT);
        }
    }

    private static void draw(Canvas canvas, Dash dash) {
        double age = canvas.now() - dash.born;
        if (age < 0.0D || age >= dash.life) {
            return;
        }
        double part = age / dash.life;
        canvas.dart(dash.at(Math.max(0.0D, age - dash.length * (1.0D - 0.4D * part))), dash.at(age), dash.width, dash.color, 1.0D - part * part);
    }
}
