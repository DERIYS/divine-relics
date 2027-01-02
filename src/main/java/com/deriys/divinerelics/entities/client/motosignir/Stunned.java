package com.deriys.divinerelics.entities.client.motosignir;

import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.entities.client.blades.BladesFire;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import com.deriys.divinerelics.motosignir.Stagger;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Map;

/** Everybody whose head still rings: two trembling rings of sound around it, and their whole body trembles for a moment. Players stagger: the rings fade bit by bit, and they sway meanwhile. */
@OnlyIn(Dist.CLIENT)
final class Stunned {
    private static final int CORNERS = 64;
    /** The effects were made for somebody as wide as a player. */
    private static final double PLAYERS_WIDTH = 0.6D;
    /** How far a staggering player leans over, in degrees. */
    private static final double LEANS = 4.5D;
    private static final Map<Integer, Stunned> ALL = new HashMap<>();

    private final WeakReference<LivingEntity> who;
    private final double since = BladesFire.now();
    private final double lasts;

    private Stunned(LivingEntity who, double lasts) {
        this.who = new WeakReference<>(who);
        this.lasts = lasts;
    }

    static void start(LivingEntity who, int ticks) {
        Stunned stunned = new Stunned(who, ticks);
        int id = who.getId();
        ALL.put(id, stunned);
        RunicEffects.light(ticks, 0.0D, (canvas, age, part) -> {
            LivingEntity head = stunned.who.get();
            if (ALL.get(id) == stunned && head != null && head.isAlive() && !head.isInvisible() && !canvas.view.isThrough(head)) {
                stunned.draw(GoldBrush.of(canvas), head.getPosition(canvas.partialTick), head, age);
            }
        });
    }

    static void tick() {
        ALL.values().removeIf(stunned -> stunned.who.get() == null || BladesFire.now() > stunned.since + stunned.lasts);
    }

    /** How far somebody trembles aside in this picture. */
    static Vec3 trembles(LivingEntity entity, float partialTick) {
        Stunned stunned = ALL.get(entity.getId());
        if (stunned == null || stunned.who.get() != entity) {
            return Vec3.ZERO;
        }
        double now = BladesFire.now(partialTick);
        double strong = 0.030D * Math.exp(-Math.max(0.0D, now - stunned.since) / 14.0D);
        return new Vec3(strong * Math.sin(now * 9.1D + entity.getId()), 0.0D, strong * Math.sin(now * 7.7D + 2.0D * entity.getId()));
    }

    /** Lets a staggering player sway on their feet in this picture. @param back takes that away again */
    static void lean(LivingEntity entity, float partialTick, PoseStack poseStack, boolean back) {
        Stunned stunned = entity instanceof Player && !ALL.isEmpty() ? ALL.get(entity.getId()) : null;
        if (stunned == null || stunned.who.get() != entity) {
            return;
        }
        double now = BladesFire.now(partialTick);
        double strong = LEANS * Curves.smooth((now - stunned.since) / 4.0D) * Stagger.left(now - stunned.since, stunned.lasts);
        float south = (float) (strong * Math.sin(now * 0.19D + entity.getId()));
        float east = (float) (strong * Math.sin(now * 0.145D + 2.0D * entity.getId()));
        if (back) {
            poseStack.mulPose(Vector3f.ZP.rotationDegrees(-east));
            poseStack.mulPose(Vector3f.XP.rotationDegrees(-south));
        } else {
            poseStack.mulPose(Vector3f.XP.rotationDegrees(south));
            poseStack.mulPose(Vector3f.ZP.rotationDegrees(east));
        }
    }

    private void draw(GoldBrush brush, Vec3 feet, LivingEntity entity, double age) {
        double strong = Curves.smooth(age / 2.0D) * (entity instanceof Player ? Stagger.left(age, this.lasts) : Curves.smooth((this.lasts - age) / 5.0D));
        if (strong < GoldBrush.LEAST) {
            return;
        }
        double size = Mth.clamp(entity.getBbWidth() / PLAYERS_WIDTH, 0.6D, 3.0D);
        for (int i = 0; i < 2; i++) {
            double radius = (0.40D + 0.12D * i + 0.05D * Math.sin(age * (0.9D + 0.3D * i))) * size;
            double tilt = 0.16D * Math.sin(age * 0.5D + i * 2.4D);
            double beat = Math.cos(age * (2.4D + i * 0.7D));
            Vec3[] ring = new Vec3[CORNERS];
            for (int j = 0; j < CORNERS; j++) {
                double angle = Mth.TWO_PI * j / CORNERS;
                double far = radius + 0.030D * size * Math.sin(angle * (5 + 2 * i) + i) * beat;
                ring[j] = feet.add(Math.cos(angle) * far, entity.getBbHeight() * (0.86D + 0.10D * i) + Math.sin(angle + i) * far * tilt, Math.sin(angle) * far);
            }
            brush.gilded(ring, 0.017D * size, strong * (i == 0 ? 1.0D : 0.75D));
        }
    }
}
