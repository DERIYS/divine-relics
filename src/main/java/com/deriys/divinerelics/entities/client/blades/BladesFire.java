package com.deriys.divinerelics.entities.client.blades;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.blades.Curves;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix4f;
import com.mojang.math.Vector3f;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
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

/**
 * Everything of the Blades of Chaos that burns in the world: sparks, explosions, burnt ground. A piece knows where and when it starts and works out its place from that,
 * so nothing has to be moved from tick to tick, and all pieces together are drawn in three batches.
 */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, value = Dist.CLIENT)
public final class BladesFire {
    private static final RandomSource RANDOM = RandomSource.create();
    /** Sparks that belong to no explosion, and all the explosions. */
    private static final Group LOOSE = new Group(null, null);
    private static final List<Group> GROUPS = new ArrayList<>();
    private static final int MOST_LOOSE = 600;
    private static int ticks;
    @Nullable
    private static Level level;

    private BladesFire() {
    }

    // ---------------------------------------------------------------- the pieces

    enum Kind {
        /** A small square that glows out. */
        SPARK,
        /** A ball of fire that turns to soot. */
        BALL,
        /** Thrown up and falling back, with a tail. */
        FLAMING,
        /** A little block of the ground that lies where it lands. */
        EARTH
    }

    /** @param drag how much of its speed is left after a tick; 1 for pieces that only gravity slows down */
    record Piece(Kind kind, double born, double life, Vec3 from, Vec3 speed, double drag, double gravity, double size, double seed, double floor) {
        /** Where it is so long after it was born. */
        private Vec3 at(double age) {
            double way = this.drag >= 1.0D ? age : (1.0D - Math.pow(this.drag, age)) / (1.0D - this.drag);
            return new Vec3(this.from.x + this.speed.x * way, Math.max(this.floor + 0.02D, this.from.y + this.speed.y * way - this.gravity * age * age * 0.5D), this.from.z + this.speed.z * way);
        }

        /** For pieces without drag: when they are back on the ground. */
        private double lands() {
            return (this.speed.y + Math.sqrt(this.speed.y * this.speed.y + 2.0D * this.gravity * Math.max(0.0D, this.from.y - this.floor))) / this.gravity;
        }
    }

    /** A flash in the first moment, a ring that runs along the ground, a light on the ground. */
    record Flash(double born, Vec3 place, double size) {
    }

    record Ring(double born, double life, Vec3 place, double radius, float[] heights) {
    }

    record Light(double born, double life, Vec3 place, double radius, float[] heights) {
    }

    /** What belongs together: one explosion. If it is out of sight, none of it is drawn. */
    static final class Group {
        /** Who set it off: in their own view it must not hide everything. */
        @Nullable
        final Entity owner;
        @Nullable
        private final AABB room;
        final List<Piece> pieces = new ArrayList<>();
        final List<Flash> flashes = new ArrayList<>();
        final List<Ring> rings = new ArrayList<>();
        final List<Light> lights = new ArrayList<>();
        final List<BurntGround> burnt = new ArrayList<>();
        /** What the ground around it looks like, for the blocks that fly. */
        @Nullable
        TextureAtlasSprite ground;
        private double last;

        Group(@Nullable Entity owner, @Nullable AABB room) {
            this.owner = owner;
            this.room = room;
        }

        void add(Piece piece) {
            this.pieces.add(piece);
            this.lasts(piece.born + piece.life);
        }

        void lasts(double until) {
            this.last = Math.max(this.last, until);
        }

        private void tidyUp() {
            this.pieces.removeIf(piece -> piece.born + piece.life < ticks);
            this.flashes.removeIf(flash -> flash.born + 4.0D < ticks);
            this.rings.removeIf(ring -> ring.born + ring.life < ticks);
            this.lights.removeIf(light -> light.born + light.life < ticks);
            this.burnt.removeIf(ground -> ground.isOver(ticks));
        }
    }

    /** The clock that everything here goes by, in ticks. It stands still while the game is paused. */
    public static double now() {
        return ticks;
    }

    public static double now(float partialTick) {
        return ticks - 1.0D + partialTick;
    }

    public static RandomSource random() {
        return RANDOM;
    }

    /** Between -1 and 1. */
    public static double both() {
        return RANDOM.nextDouble() * 2.0D - 1.0D;
    }

    public static Vec3 anyDirection(double up) {
        return new Vec3(both(), both() + up, both()).normalize();
    }

    /** How much of it players want to see. */
    public static double amount() {
        ParticleStatus status = Minecraft.getInstance().options.particles().get();
        return status == ParticleStatus.ALL ? 1.0D : status == ParticleStatus.DECREASED ? 0.6D : 0.35D;
    }

    static void add(Group group) {
        GROUPS.add(group);
    }

    // ---------------------------------------------------------------- sparks

    public static void spark(double born, Vec3 place, Vec3 speed, double life, double gravity, double size) {
        if (LOOSE.pieces.size() < MOST_LOOSE) {
            LOOSE.add(new Piece(Kind.SPARK, born, life, place, speed, 0.9D, gravity, size, RANDOM.nextDouble(), Double.NEGATIVE_INFINITY));
        }
    }

    /** Sparks that fly where a blow goes. */
    public static void sparks(Vec3 place, Vec3 way, int count) {
        for (int i = 0; i < count * amount(); i++) {
            Vec3 speed = anyDirection(0.3D).scale(0.14D + 0.12D * RANDOM.nextDouble()).add(way.scale(0.12D + 0.12D * RANDOM.nextDouble()));
            spark(ticks + RANDOM.nextDouble() * 0.4D, place, speed, 5.0D + 7.0D * RANDOM.nextDouble(), 0.02D, 0.03D + 0.035D * RANDOM.nextDouble());
        }
    }

    /** A burst of fire where a heavy blow lands. */
    public static void burst(Vec3 place, double big) {
        double count = 20.0D * big * amount();
        LOOSE.flashes.add(new Flash(ticks, place, 0.55D * big));
        for (int i = 0; i < count; i++) {
            Vec3 way = anyDirection(0.35D);
            spark(ticks + RANDOM.nextDouble() * 0.6D, place.add(way.scale(0.1D)), way.scale((0.10D + 0.22D * RANDOM.nextDouble()) * Math.sqrt(big)), 7.0D + 11.0D * RANDOM.nextDouble(), 0.012D, 0.04D + 0.045D * RANDOM.nextDouble());
        }
        for (int i = 0; i < count * 0.45D; i++) {
            Vec3 way = anyDirection(0.2D);
            LOOSE.add(new Piece(Kind.BALL, ticks + RANDOM.nextDouble() * 0.8D, 6.0D + 6.0D * RANDOM.nextDouble(), place.add(way.scale(0.12D * big)), way.scale((0.05D + 0.17D * RANDOM.nextDouble()) * Math.sqrt(big)), 0.82D, -0.010D,
                    (0.12D + 0.15D * RANDOM.nextDouble()) * Math.min(1.45D, Math.sqrt(big)) * 1.3D, RANDOM.nextDouble(), Double.NEGATIVE_INFINITY));
        }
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
            GROUPS.clear();
            LOOSE.pieces.clear();
            LOOSE.flashes.clear();
        }
        ticks++;
        if (mc.level != null && ticks % 10 == 0) {
            LOOSE.tidyUp();
            GROUPS.forEach(Group::tidyUp);
        }
        GROUPS.removeIf(group -> group.last < ticks);
        GROUPS.forEach(group -> group.burnt.forEach(ground -> ground.tick(mc.level, ticks)));
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        boolean solid = event.getStage() == RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS;
        if (!solid && event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        float partialTick = event.getPartialTick();
        View view = new View(event.getPoseStack(), event.getCamera(), now(partialTick));
        if (solid) {
            BladesClient.renderInWorld(view, buffers, partialTick);
        }
        if (!GROUPS.isEmpty() || !LOOSE.pieces.isEmpty() || !LOOSE.flashes.isEmpty()) {
            render(view, buffers, event.getFrustum(), solid);
        }
        if (solid) {
            buffers.endBatch(FireRenderType.GROUND);
            buffers.endBatch(FireRenderType.FIRE);
            buffers.endBatch(Sheets.cutoutBlockSheet());
        } else {
            buffers.endBatch(FireRenderType.SOFT);
        }
    }

    private static void render(View view, MultiBufferSource buffers, Frustum frustum, boolean solid) {
        List<Group> seen = new ArrayList<>();
        for (Group group : GROUPS) {
            if (group.room == null || frustum.isVisible(group.room)) {
                seen.add(group);
            }
        }
        if (!solid) {
            VertexConsumer soft = buffers.getBuffer(FireRenderType.SOFT);
            seen.forEach(group -> group.lights.forEach(light -> light(view, soft, light)));
            return;
        }
        VertexConsumer ground = buffers.getBuffer(FireRenderType.GROUND);
        for (Group group : seen) {
            group.burnt.forEach(burnt -> burnt.render(view, ground));
        }
        VertexConsumer fire = buffers.getBuffer(FireRenderType.FIRE);
        seen.add(LOOSE);
        for (Group group : seen) {
            boolean own = view.isThrough(group.owner);
            for (Piece piece : group.pieces) {
                if (piece.kind != Kind.EARTH) {
                    piece(view, fire, piece, own);
                }
            }
            group.flashes.forEach(flash -> flash(view, fire, flash));
            group.rings.forEach(ring -> ring(view, fire, ring));
        }
        for (Group group : seen) {
            if (group.ground != null) {
                VertexConsumer blocks = buffers.getBuffer(Sheets.cutoutBlockSheet());
                group.pieces.forEach(piece -> earth(view, blocks, piece, group.ground));
            }
        }
    }

    /** From where everything is looked at in one frame. */
    public static final class View {
        public final PoseStack poseStack;
        public final Matrix4f pose;
        public final Camera camera;
        public final Vec3 eye;
        public final Vec3 left;
        public final Vec3 up;
        public final Vec3 ahead;
        public final double now;
        public final boolean firstPerson;

        public View(PoseStack poseStack, Camera camera, double now) {
            this.poseStack = poseStack;
            this.pose = poseStack.last().pose();
            this.camera = camera;
            this.eye = camera.getPosition();
            this.left = vector(camera.getLeftVector());
            this.up = vector(camera.getUpVector());
            this.ahead = vector(camera.getLookVector());
            this.now = now;
            this.firstPerson = !camera.isDetached();
        }

        private static Vec3 vector(Vector3f v) {
            return new Vec3(v.x(), v.y(), v.z());
        }

        public boolean isThrough(@Nullable Entity entity) {
            return this.firstPerson && entity != null && this.camera.getEntity() == entity;
        }

        /** Near things in front of the own eyes are drawn smaller: 0 right there, 1 a little farther away. */
        public double near(Vec3 fromEye, double from, double over) {
            return this.firstPerson ? Curves.smooth((fromEye.length() - from) / over) : 1.0D;
        }
    }

    // ---------------------------------------------------------------- drawing the pieces

    private static void square(View view, VertexConsumer buffer, Vec3 middle, double half, int color) {
        Vec3 a = view.left.scale(half);
        Vec3 b = view.up.scale(half);
        FireRenderType.plain(buffer, view.pose, middle.add(a).add(b), middle.add(a).subtract(b), middle.subtract(a).subtract(b), middle.subtract(a).add(b), color);
    }

    private static void piece(View view, VertexConsumer buffer, Piece piece, boolean own) {
        double age = view.now - piece.born;
        double part = age / piece.life;
        if (age < 0.0D || part >= 1.0D) {
            return;
        }
        if (piece.kind == Kind.FLAMING) {
            flaming(view, buffer, piece, age, part);
            return;
        }
        Vec3 place = piece.at(age).subtract(view.eye);
        if (piece.kind == Kind.SPARK) {
            double near = view.near(place, 0.55D, 2.2D);
            if (near > 0.05D) {
                square(view, buffer, place, piece.size * 0.5D * near * (part > 0.7D ? 0.4D + 2.0D * (1.0D - part) : 1.0D), FireColors.flame(0.12D + part * 0.75D));
            }
            return;
        }
        double size = piece.size * (0.55D + 0.75D * Curves.smooth(part * 4.0D) + 0.35D * part);
        if (own) { // the own explosion stays under the crosshair and is gone sooner; everybody else sees all of it
            double distance = place.horizontalDistance();
            double open = Curves.smooth((distance - 4.2D) / 3.0D);
            part *= Mth.lerp(open, 1.75D, 1.0D);
            if (part >= 1.0D || distance < 0.7D) {
                return;
            }
            size *= Mth.lerp(Curves.smooth((distance - 1.0D) / 3.2D), 0.62D, 1.0D);
            double highest = Mth.lerp(open, -0.34D - 0.16D * distance - size * 0.75D, 99.0D);
            place = new Vec3(place.x, Math.max(piece.floor + 0.05D - view.eye.y, Math.min(place.y, highest)), place.z);
        } else {
            double near = view.near(place, 0.55D, 2.2D);
            if (near < 0.05D) {
                return;
            }
            size *= 0.3D + 0.7D * near;
        }
        FireRenderType.Tile tile = FireRenderType.BALLS[size < 0.36D ? 0 : size < 0.63D ? 1 : 2]
                .cell(Math.min(FireRenderType.BALL_STEPS - 1, (int) (part * FireRenderType.BALL_STEPS)), (int) (piece.seed * FireRenderType.BALL_KINDS));
        Vec3 a = view.left.scale(size);
        Vec3 b = view.up.scale(size);
        FireRenderType.picture(buffer, view.pose, tile, place.add(a).add(b), place.add(a).subtract(b), place.subtract(a).subtract(b), place.subtract(a).add(b), 0xFFFFFF, 1.0F, LightTexture.FULL_BRIGHT);
    }

    private static void flaming(View view, VertexConsumer buffer, Piece piece, double age, double part) {
        double lands = piece.lands();
        double left = age > lands ? Math.max(0.0D, 1.0D - (age - lands) / 5.0D) : 1.0D;
        for (int i = 0; i < 6 && left > 0.0D; i++) {
            double then = Math.min(age - i * 0.55D, lands);
            if (then <= 0.0D) {
                return;
            }
            Vec3 place = piece.at(then).subtract(view.eye);
            double near = view.near(place, 1.0D, 2.4D);
            if (near > 0.06D) {
                square(view, buffer, place, piece.size * (1.0D - i * 0.14D) * left * (0.4D + 0.6D * near), FireColors.flame(0.02D + i * 0.15D + part * 0.25D));
            }
        }
    }

    private static void earth(View view, VertexConsumer buffer, Piece piece, TextureAtlasSprite picture) {
        double age = view.now - piece.born;
        double part = age / piece.life;
        if (piece.kind != Kind.EARTH || age < 0.0D || part >= 1.0D) {
            return;
        }
        double flown = Math.min(age, piece.lands());
        Vec3 place = piece.at(flown).subtract(view.eye);
        double near = view.near(place, 1.0D, 2.4D);
        if (near < 0.06D) {
            return;
        }
        float size = (float) (piece.size * (part > 0.82D ? (1.0D - part) / 0.18D : 1.0D) * (0.35D + 0.65D * near));
        float turned = (float) (flown * (18.0D + 24.0D * piece.seed));
        PoseStack poseStack = view.poseStack;
        poseStack.pushPose();
        poseStack.translate(place.x, place.y + size * 0.5D, place.z);
        poseStack.mulPose(Vector3f.YP.rotationDegrees((float) (piece.seed * 360.0D) + turned * 0.7F));
        poseStack.mulPose(Vector3f.XP.rotationDegrees(turned));
        poseStack.scale(size, size, size);
        int light = level == null ? LightTexture.FULL_BRIGHT : LevelRenderer.getLightColor(level, new BlockPos(piece.at(flown).add(0.0D, 0.3D, 0.0D)));
        float u = 4.0F + (float) (piece.seed * 97.0D % 1.0D) * 8.0F;
        float v = 4.0F + (float) (piece.seed * 53.0D % 1.0D) * 8.0F;
        PoseStack.Pose pose = poseStack.last();
        for (Direction side : Direction.values()) {
            Vec3 n = Vec3.atLowerCornerOf(side.getNormal());
            Vec3 b = side.getAxis().isVertical() ? new Vec3(0.0D, 0.0D, 1.0D) : new Vec3(0.0D, 1.0D, 0.0D);
            Vec3 a = b.cross(n);
            for (int corner = 0; corner < 4; corner++) {
                double x = corner < 2 ? -0.5D : 0.5D;
                double y = corner == 0 || corner == 3 ? 0.5D : -0.5D;
                Vec3 p = n.scale(0.5D).add(a.scale(x)).add(b.scale(y));
                buffer.vertex(pose.pose(), (float) p.x, (float) p.y, (float) p.z).color(255, 255, 255, 255).uv(picture.getU(u + (float) (x * 4.0D)), picture.getV(v - (float) (y * 4.0D)))
                        .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(pose.normal(), (float) n.x, (float) n.y, (float) n.z).endVertex();
            }
        }
        poseStack.popPose();
    }

    private static void flash(View view, VertexConsumer buffer, Flash flash) {
        double part = (view.now - flash.born) / 2.6D;
        if (part < 0.0D || part >= 1.0D) {
            return;
        }
        Vec3 place = flash.place.subtract(view.eye);
        double size = flash.size * (0.6D + 0.5D * part) * (1.0D - 0.5D * part) * (view.firstPerson ? 0.55D * view.near(place, 0.5D, 2.4D) : 1.0D);
        square(view, buffer, place, size * 0.34D, FireColors.FLAME[0]);
        for (int i = 0; i < 2; i++) {
            Vec3 a = view.left.scale(size * (i == 0 ? 0.8D : 0.16D));
            Vec3 b = view.up.scale(size * (i == 0 ? 0.16D : 0.8D));
            FireRenderType.plain(buffer, view.pose, place.add(a).add(b), place.add(a).subtract(b), place.subtract(a).subtract(b), place.subtract(a).add(b), FireColors.FLAME[i]);
        }
    }

    private static void ring(View view, VertexConsumer buffer, Ring ring) {
        double part = (view.now - ring.born) / ring.life;
        if (part < 0.0D || part >= 1.0D) {
            return;
        }
        double outer = Math.pow(part, 0.55D);
        double inner = Math.max(0.0D, outer - 0.30D * (1.0D - part) / ring.radius);
        int color = 255 << 16 | (int) (255.0D * (0.70D - 0.35D * part)) << 8 | (int) (255.0D * (0.22D - 0.15D * part));
        Vec3 middle = ring.place.subtract(view.eye).add(0.0D, 0.05D, 0.0D);
        int corners = ring.heights.length;
        for (int i = 0; i < corners; i++) {
            int next = (i + 1) % corners;
            FireRenderType.plain(buffer, view.pose, rim(middle, ring, i, inner), rim(middle, ring, i, outer), rim(middle, ring, next, outer), rim(middle, ring, next, inner), color);
        }
    }

    private static Vec3 rim(Vec3 middle, Ring ring, int corner, double part) {
        double angle = Mth.TWO_PI * corner / ring.heights.length;
        return middle.add(Math.cos(angle) * ring.radius * part, ring.heights[corner] * part, Math.sin(angle) * ring.radius * part);
    }

    private static void light(View view, VertexConsumer buffer, Light light) {
        double part = (view.now - light.born) / light.life;
        if (part <= 0.0D || part >= 1.0D) {
            return;
        }
        float alpha = (float) (0.62D * Math.pow(1.0D - part, 1.4D));
        Vec3 middle = light.place.subtract(view.eye).add(0.0D, 0.03D, 0.0D);
        FireRenderType.Tile tile = FireRenderType.GLOW;
        float u = tile.x() + 16.0F;
        float v = tile.y() + 16.0F;
        int corners = light.heights.length;
        for (int i = 0; i < corners; i += 2) { // two slices of the disc in each quad
            FireRenderType.vertex(buffer, view.pose, middle, u, v, 0xFF9E33, alpha, LightTexture.FULL_BRIGHT);
            for (int j = i; j <= i + 2; j++) {
                int corner = j % corners;
                double angle = Mth.TWO_PI * corner / corners;
                Vec3 place = middle.add(Math.cos(angle) * light.radius, light.heights[corner], Math.sin(angle) * light.radius);
                FireRenderType.vertex(buffer, view.pose, place, u + 15.0F * (float) Math.cos(angle), v + 15.0F * (float) Math.sin(angle), 0xFF5C0D, alpha, LightTexture.FULL_BRIGHT);
            }
        }
    }

    /**
     * A flame that licks up, always turned to whoever looks.
     *
     * @param power from 0 for a small one to 1
     */
    public static void flame(VertexConsumer buffer, Matrix4f pose, Vec3 foot, Vec3 left, Vec3 up, double width, double height, double power, int shift) {
        FireRenderType.Tile tile = FireRenderType.FLAME.cell(Math.floorMod(ticks + shift, FireRenderType.FLAME_STEPS), Mth.clamp((int) (power * FireRenderType.FLAME_POWERS), 0, FireRenderType.FLAME_POWERS - 1));
        Vec3 a = left.scale(width / 2.0D);
        Vec3 b = up.scale(height);
        FireRenderType.picture(buffer, pose, tile, foot.add(a).add(b), foot.add(a), foot.subtract(a), foot.subtract(a).add(b), 0xFFFFFF, 1.0F, LightTexture.FULL_BRIGHT);
    }
}
