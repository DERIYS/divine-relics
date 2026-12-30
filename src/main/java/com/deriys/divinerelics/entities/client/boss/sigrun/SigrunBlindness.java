package com.deriys.divinerelics.entities.client.boss.sigrun;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.boss.sigrun.Sigrun;
import com.deriys.divinerelics.boss.sigrun.Sigrun.Blinded;
import com.deriys.divinerelics.entities.client.boss.sigrun.SigrunLight.Glow;
import com.deriys.divinerelics.entities.client.runic.Canvas;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.deriys.divinerelics.entities.client.runic.Shapes.*;

/** Whoever Sigrun has blinded: what they see themselves, and what the others see of it. */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, value = Dist.CLIENT)
public final class SigrunBlindness {
    /** So many feathers whirl round their head. */
    private static final int WHIRL = 9;
    /** With flashes switched off in the settings one's own view gets only so white. */
    private static final double GENTLE = 0.35D;
    /** She is never farther away from somebody she blinds, even if both of them move on. */
    private static final double FAR = 64.0D;

    private final Sigrun sigrun;
    private List<Blinded> blinded = List.of();
    /** The whirl round the head of each of them: since which game time. */
    private final Map<Integer, Integer> whirls = new HashMap<>();

    SigrunBlindness(Sigrun sigrun) {
        this.sigrun = sigrun;
    }

    void tick() {
        List<Blinded> now = this.sigrun.getBlinded();
        for (Blinded one : now) {
            if (!this.blinded.contains(one)) {
                this.begins(one);
            }
        }
        this.blinded = now;
    }

    /** Black and white feathers whirl round their head, and in their own view everything goes white. */
    private void begins(Blinded one) {
        int id = one.whom();
        int since = one.since();
        double lasts = one.ticks() - (this.sigrun.level.getGameTime() - since); // whoever comes later sees the rest of it
        if (lasts <= 0.0D || !(this.sigrun.level.getEntity(id) instanceof LivingEntity victim)) {
            return;
        }
        boolean goesOn = this.whirls.put(id, since) != null; // blinded once more before it was over
        double turned = some() * Mth.TWO_PI;
        RunicEffects.light(lasts, 0.0D, (canvas, age, part) -> {
            double strong = (goesOn ? 1.0D : Curves.smooth(age / 3.0D)) * Curves.smooth((1.0D - part) * 4.0D);
            if (this.whirls.getOrDefault(id, since) != since || !victim.isAlive()) {
                return; // another whirl has taken its place
            }
            if (!canvas.view.isThrough(victim)) {
                whirl(canvas, victim.getEyePosition(canvas.partialTick), turned, age, strong);
            } else if (victim.hasEffect(MobEffects.BLINDNESS)) { // it may have been cured
                whiteOut(canvas, turned, age, part);
            }
        });
        RunicEffects.after(lasts, () -> this.whirls.remove(id, since));
    }

    private static void whirl(Canvas canvas, Vec3 head, double turned, double age, double strong) {
        SigrunLight.glimmer(canvas, head, 0.62D, 0.55D * strong, Glow.GLORY);
        for (int i = 0; i < WHIRL; i++) {
            double angle = turned + (double) i / WHIRL * Mth.TWO_PI + age * (0.20D + 0.05D * (i % 3));
            double radius = 0.42D + 0.10D * Math.sin(age * 0.2D + i);
            Vec3 out = around(angle);
            SigrunLight.quill(canvas, head.add(out.scale(radius)).add(0.0D, 0.16D * Math.sin(angle * 1.7D + i), 0.0D), new Vec3(-out.z, 0.25D * Math.sin(age * 0.3D + i), out.x), out.add(0.0D, 0.5D, 0.0D), 0.34D, strong, Glow.GLORY, i % 2 == 0);
        }
    }

    /** Right before the eyes, because everything farther away is lost in the fog. */
    private static void whiteOut(Canvas canvas, double turned, double age, double part) {
        double strong = Curves.smooth((1.0D - part) * 4.0D);
        double white = Math.min(1.0D, 1.5D * strong * (1.0D - part * 0.55D)) * brightness();
        Vec3 left = canvas.view.left.scale(0.4D);
        Vec3 up = canvas.view.up.scale(0.4D);
        Vec3 middle = canvas.view.eye.add(canvas.view.ahead.scale(0.12D));
        SigrunLight.quad(canvas, middle.add(left).add(up), middle.add(left).subtract(up), middle.subtract(left).subtract(up), middle.subtract(left).add(up), 0xFFFFF5, white, white, white, white);
        for (int i = 0; i < 7; i++) {
            double angle = turned + i * 0.9D + age * 0.11D * (i % 2 == 0 ? -1.0D : 1.0D);
            double radius = 0.34D + 0.016D * i;
            Vec3 place = canvas.view.eye.add(canvas.view.ahead.scale(1.0D)).add(canvas.view.left.scale(Math.cos(angle) * radius * 1.5D)).add(canvas.view.up.scale(Math.sin(angle) * radius));
            SigrunLight.feather(canvas, place, canvas.view.left.scale(-Math.sin(angle)).add(canvas.view.up.scale(Math.cos(angle))), canvas.view.ahead, 0.36D, strong * 0.85D, Glow.GLORY, i % 2 == 0);
        }
    }

    private static double brightness() {
        return Minecraft.getInstance().options.hideLightningFlash().get() ? GENTLE : 1.0D;
    }

    /** Minecraft lets whoever is blind sink into black fog, with everything that shines in it. Whoever is blinded by her light sinks into white fog. */
    @SubscribeEvent
    public static void onFogColor(ViewportEvent.ComputeFogColor event) {
        if (event.getCamera().getEntity() instanceof LivingEntity victim && victim.hasEffect(MobEffects.BLINDNESS) && isBlindedByHer(victim)) {
            float part = Math.min(1.0F, victim.getEffect(MobEffects.BLINDNESS).getDuration() / 20.0F); // in its last second Minecraft's fog clears as well
            float white = (float) brightness();
            event.setRed(Mth.lerp(part, event.getRed(), white));
            event.setGreen(Mth.lerp(part, event.getGreen(), white));
            event.setBlue(Mth.lerp(part, event.getBlue(), white * 0.96F));
        }
    }

    private static boolean isBlindedByHer(LivingEntity victim) {
        long now = victim.level.getGameTime();
        return !victim.level.getEntitiesOfClass(Sigrun.class, victim.getBoundingBox().inflate(FAR),
                sigrun -> sigrun.getBlinded().stream().anyMatch(one -> one.whom() == victim.getId() && now <= one.since() + one.ticks())).isEmpty();
    }
}
