package com.deriys.divinerelics.entities.client.miniboss;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.entities.client.blades.FireColors;
import com.deriys.divinerelics.entities.client.render.WatchedPlaces;
import com.deriys.divinerelics.entities.client.runic.Canvas;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.deriys.divinerelics.entities.client.runic.Shapes;
import com.deriys.divinerelics.entities.client.sound.HeldSound;
import com.deriys.divinerelics.entities.client.sound.LoopTrack;
import com.deriys.divinerelics.entities.client.sound.Recordings;
import com.deriys.divinerelics.init.DRParticles;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossSounds;
import com.deriys.divinerelics.miniboss.MiniBoss;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib3.geo.render.built.GeoModel;

/**
 * What a client shows of a mini boss besides its model: sparks, dust and light, at the moment they belong to in the animation. The client knows which
 * move is on and since when, so the server does not have to send anything for them.
 */
@OnlyIn(Dist.CLIENT)
public abstract class BossShow<T extends MiniBoss> {
    /** When more ticks than this were missed at once, what belongs to them is not made up for. */
    private static final int LONGEST_GAP = 5;
    /** After so many ticks in one place it stands there. */
    private static final int STANDS = 8;
    /** One step, in blocks, of a boss that is not drawn. */
    private static final double UNSEEN_STEP = 1.3D;
    /** The sheet behind a blade is drawn in pieces of so many ticks. A fast one turns 100 degrees in a tick, so longer pieces would show corners. */
    private static final double PIECE = 0.08D;

    protected final T boss;
    private final WatchedPlaces places = new WatchedPlaces();
    /** The move whose effects are being shown, and up to which of its ticks they have been. */
    private int shownMove = Integer.MIN_VALUE;
    private int shownTick;
    private final LoopTrack loops = new LoopTrack();
    /** For how many ticks it has not gone anywhere. */
    private int still;
    /** In which of its ticks it was drawn last, and how far it has gone since its last step that nobody could see. */
    private int drawnAt = Integer.MIN_VALUE;
    private double unseenWay;

    protected BossShow(T boss) {
        this.boss = boss;
    }

    // ---------------------------------------------------------------- what each of them shows

    /** One tick of a move, on time with its animation. */
    protected abstract void show(BossMove move, int tick);

    /** One tick of a move: what warns of its blows. A red ring at the beginning of every red one, as with Thor: no shield helps. */
    protected void announce(BossMove move, int tick) {
        if (tick == 0 && move.isRed()) {
            this.boss.level.addParticle(DRParticles.THOR_WARNING.get(), true, this.boss.getX(), this.boss.getY() + this.boss.getBbHeight() * 0.7D, this.boss.getZ(), 0.0D, 0.0D, 0.0D);
        }
    }

    /** Every tick, whatever it does. */
    protected void always() {
    }

    // ---------------------------------------------------------------- sounds

    /** The loop that is heard of it now, or {@code null}. While it stands there, one hears it breathe. */
    @Nullable
    protected String loop() {
        return this.boss.getMove() == null && !this.boss.isAsleep() && this.boss.isAlive() && this.still >= STANDS ? "idle_loop" : null;
    }

    private void tickLoop() {
        double x = this.boss.getX() - this.boss.xo;
        double z = this.boss.getZ() - this.boss.zo;
        double way = Math.sqrt(x * x + z * z);
        this.still = way < 0.01D ? this.still + 1 : 0;
        this.unseenWay = this.isDrawn() || this.boss.getMove() != null ? 0.0D : this.unseenWay + way;
        if (this.unseenWay > UNSEEN_STEP) {
            this.unseenWay = 0.0D;
            Recordings.play(this.sound("step"), SoundSource.HOSTILE, this.boss.position(), 1.0D);
        }
        String loop = this.loop();
        this.loops.play(loop == null ? null : this.sound(loop), event -> HeldSound.loop(event, SoundSource.HOSTILE, () -> !this.boss.isRemoved())
                .at(() -> this.boss.position().add(0.0D, this.boss.getBbHeight() * 0.7D, 0.0D)));
    }

    @Nullable
    private SoundEvent sound(String event) {
        return BossSounds.of(this.boss.getBossName(), event);
    }

    /** Whether one knows where its feet are. Behind the player's back it is not drawn, and its steps are counted by the way it goes. */
    protected final boolean isDrawn() {
        return this.boss.tickCount - this.drawnAt <= 2 && this.drawnAt >= 0;
    }

    /** One of its feet comes down where one can see it. @return whether there is a recording of that */
    protected final boolean stepSounds(Vec3 ground) {
        return this.isDrawn() && Recordings.play(this.sound("step"), SoundSource.HOSTILE, ground, 1.0D);
    }

    // ---------------------------------------------------------------- places

    /**
     * Remembers from now on where a place of the model is.
     *
     * @param x    in the units of the model as it stands at rest: more than 0 is its right
     * @param y    up
     * @param z    less than 0 is ahead
     */
    protected final void watch(String name, String bone, double x, double y, double z) {
        this.places.watch(name, bone, x, y, z);
    }

    /** Where a watched place was when the boss was drawn last, or its middle if it has not been drawn. */
    protected final Vec3 at(String name) {
        Vec3 last = this.places.at(name);
        return last == null ? this.boss.position().add(0.0D, this.boss.getBbHeight() / 2.0D, 0.0D) : last;
    }

    /** Where a watched place was at an age of the boss, up to half a second ago. */
    protected final Vec3 when(String name, double age) {
        Vec3 then = this.places.when(name, age);
        return then == null ? this.at(name) : then;
    }

    /** Below a watched place, on the ground the boss stands on. */
    protected final Vec3 below(String name) {
        Vec3 place = this.at(name);
        return new Vec3(place.x, this.boss.getY() + 0.02D, place.z);
    }

    /** A glowing dash that flies, slows down and goes out. With fewer particles in the settings there are fewer of them. */
    protected static void spark(Vec3 place, Vec3 speed, int color, double life, double gravity, double drag, double length, double width) {
        if (Shapes.many(1.0D) > 0) {
            RunicEffects.dash(place, speed, color, life, 0.0D, drag, gravity, length, width);
        }
    }

    /** Which way it is facing in the picture that is being drawn. */
    protected final Vec3 ahead() {
        return Vec3.directionFromRotation(0.0F, this.boss.yBodyRot);
    }

    /**
     * Glowing and dark flakes that come off a watched place, rise and go out, while the boss dissolves.
     *
     * @param wide  how far around the place they begin
     * @param tone  the colour of the glowing ones
     * @param shred the block that the dark ones look like
     */
    protected final void flakes(String name, int count, double wide, Shapes.Tone tone, ResourceLocation shred) {
        Vec3 ahead = this.ahead();
        for (int i = 0; i < Shapes.many(count); i++) {
            Vec3 place = this.at(name).add(Shapes.any(wide)).add(0.0D, -0.15D, 0.0D);
            if (Shapes.some() < 0.5D) {
                Vec3 speed = new Vec3(0.025D * Shapes.both(), 0.02D + 0.04D * Shapes.some(), 0.025D * Shapes.both());
                spark(place, speed, tone.color(1 + (Shapes.some() < 0.4D ? 1 : 0)), 12.0D + 12.0D * Shapes.some(), -0.0006D, 0.96D, 0.8D, 0.016D);
            } else {
                Vec3 speed = ahead.scale(0.018D * Shapes.both()).add(0.012D + 0.018D * Shapes.some(), 0.008D + 0.022D * Shapes.some(), 0.0D);
                double size = 0.035D + 0.05D * Shapes.some();
                double seed = Shapes.some();
                RunicEffects.solid(16.0D + 16.0D * Shapes.some(), 0.0D, (canvas, age, over) -> // a dark shred that drifts away, turns and shrinks
                        Shapes.lump(canvas, place.add(speed.scale(age * (1.0D - 0.35D * over))), size * (1.0D - over * over), age * 0.35D, seed, shred));
            }
        }
    }

    /** Called when the boss has been drawn, so its bones are in the pose of this moment. */
    final void drawn(GeoModel model, float scale, float partialTick) {
        this.drawnAt = this.boss.tickCount;
        PoseStack pose = new PoseStack();
        pose.mulPose(Vector3f.YP.rotationDegrees(180.0F - Mth.rotLerp(partialTick, this.boss.yBodyRotO, this.boss.yBodyRot)));
        pose.scale(scale, scale, scale);
        this.places.drawn(model, pose, this.boss.tickCount + partialTick, this.boss.getPosition(partialTick));
    }

    /**
     * The bright sheet a blade leaves in the air, from one of its places to another. To be called once, when the blow begins.
     *
     * @param inner   a watched place in the middle of the blade
     * @param outer   and one at its tip, where the sheet is brightest
     * @param lasts   for how many ticks the blade cuts
     * @param life    how many ticks later nothing of it is left at a place
     * @param palette its colours
     */
    protected final void trail(String inner, String outer, double lasts, double life, FireColors.Palette palette) {
        double from = this.boss.tickCount;
        double seed = this.boss.getId() * 7.0D + from;
        RunicEffects.light(lasts + life, 0.0D, (canvas, age, part) -> {
            if (this.places.at(outer) == null) {
                return; // it was never drawn, so nobody knows where the blade is
            }
            double clock = this.boss.tickCount + Minecraft.getInstance().getPartialTick(); // the time its places are remembered with, or the sheet would lag behind the blade
            double end = Math.min(from + lasts, clock);
            int pieces = Math.max(1, (int) Math.ceil((end - Math.max(from, clock - life)) / PIECE));
            Canvas.Edge last = null;
            Vec3 tip = null;
            double along = 0.0D;
            for (int piece = pieces; piece >= 0; piece--) {
                double tick = Math.max(from, end - piece * PIECE);
                Vec3 a = this.places.when(inner, tick);
                Vec3 b = this.places.when(outer, tick);
                along += tip == null ? 0.0D : tip.distanceTo(b);
                double power = Curves.smooth((tick - from) / 1.5D + 0.15D) * (1.0D - (clock - tick) / life);
                Canvas.Edge edge = new Canvas.Edge(a, b, along, a.distanceTo(b), Math.max(0.0D, power));
                if (last != null) {
                    canvas.sheet(last, edge, seed, 1.0D, false, palette);
                }
                last = edge;
                tip = b;
            }
        });
    }

    // ---------------------------------------------------------------- time

    final void tick() {
        this.always();
        this.tickLoop();
        BossMove move = this.boss.getMove();
        if (move == null) {
            return;
        }
        int tick = (int) this.boss.getMoveTick(0.0F);
        if (this.shownMove != this.boss.getMoveStart() || tick - this.shownTick > LONGEST_GAP) {
            this.shownMove = this.boss.getMoveStart();
            this.shownTick = tick <= LONGEST_GAP ? -1 : tick - 1; // what happened before it could be seen is not made up for
        }
        // The clock of a client sometimes jumps by a tick; nothing may be left out or shown twice because of that.
        int last = move.getName().equals(BossMove.DEATH) ? this.boss.getDeathTime() : move.getDuration();
        SoundEvent whole = this.sound(this.boss.getRecording(move));
        boolean isRecorded = whole != null && Recordings.has(whole);
        while (this.shownTick < Math.min(tick, last)) {
            this.shownTick++;
            this.announce(move, this.shownTick);
            RunicEffects.quietly(isRecorded, () -> this.show(move, this.shownTick));
        }
    }
}
