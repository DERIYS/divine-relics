package com.deriys.divinerelics.entities.client.boss.sigrun;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.blades.Curves;
import com.deriys.divinerelics.boss.sigrun.Sigrun;
import com.deriys.divinerelics.boss.sigrun.Sigrun.Blinded;
import com.deriys.divinerelics.entities.client.boss.sigrun.SigrunLight.Glow;
import com.deriys.divinerelics.entities.client.runic.Canvas;
import com.deriys.divinerelics.entities.client.runic.RunicEffects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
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

    /** Minecraft lets the blind see so far. */
    private static final double SEES = 5.0D;

    /** Whom the last question was about, at which game time, and the answer: it is asked several times for every picture. */
    private static int askedFor = -1;
    private static long askedAt = -1L;
    @Nullable
    private static Blinded answer;

    private final Sigrun sigrun;
    private List<Blinded> blinded = List.of();
    /** The whirl round the head of each of them: since which game time. */
    private final Map<Integer, Integer> whirls = new HashMap<>();

    SigrunBlindness(Sigrun sigrun) {
        this.sigrun = sigrun;
    }

    /** Something new has come from the server: the old answer must not be used for the rest of this tick, or everything would be black for a moment. */
    public static void askAnew() {
        askedFor = -1;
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

    /** Black and white feathers whirl round their head, and their own view goes white, as far as they are blind. */
    private void begins(Blinded one) {
        int id = one.whom();
        int since = one.since();
        double late = this.sigrun.level.getGameTime() - since; // whoever comes later sees the rest of it
        double lasts = one.ticks() - late;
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
            } else {
                whiteOut(canvas, turned, age, strength(one, victim, since + late + age), one.from() >= 100 ? 1.0D - 0.55D * part : 1.0D);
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

    /**
     * Right before the eyes, because everything farther away is lost in the fog.
     *
     * @param thins the white of her light gets a little thinner all the time, that of her feathers does not
     */
    private static void whiteOut(Canvas canvas, double turned, double age, double strong, double thins) {
        double white = Math.min(1.0D, 1.5D * strong * thins) * brightness();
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

    /** Minecraft lets whoever is blind sink into black fog, with everything that shines in it. Whoever is blinded by her sinks into white fog, and the less they see the whiter it is. */
    @SubscribeEvent
    public static void onFogColor(ViewportEvent.ComputeFogColor event) {
        FogType in = event.getCamera().getFluidInCamera();
        if (in != FogType.LAVA && in != FogType.POWDER_SNOW && event.getCamera().getEntity() instanceof LivingEntity victim) {
            float blind = (float) blindness(victim, event.getPartialTick());
            float white = (float) brightness();
            event.setRed(Mth.lerp(blind, event.getRed(), white));
            event.setGreen(Mth.lerp(blind, event.getGreen(), white));
            event.setBlue(Mth.lerp(blind, event.getBlue(), white * 0.96F));
        }
    }

    /** The fog closes in as fast as they go blind. Minecraft's own would be there all at once. */
    @SubscribeEvent
    public static void onFog(ViewportEvent.RenderFog event) {
        if (event.getType() != FogType.NONE || !(event.getCamera().getEntity() instanceof LivingEntity victim)) { // under water one does not see far anyway
            return;
        }
        double blind = blindness(victim, event.getPartialTick());
        boolean isMinecrafts = victim.hasEffect(MobEffects.BLINDNESS);
        if (blind <= 0.0D || isMinecrafts && answer != null && answer.step() < Blinded.FULLY) { // whoever is blind for another reason does not see better because of her
            return;
        }
        double clear = isMinecrafts ? Minecraft.getInstance().gameRenderer.getRenderDistance() : event.getFarPlaneDistance();
        double far = clear * Math.pow(SEES / clear, blind);
        double near = isMinecrafts || event.getMode() == FogRenderer.FogMode.FOG_SKY ? 0.0D : event.getNearPlaneDistance();
        event.setFarPlaneDistance((float) far);
        event.setNearPlaneDistance((float) Math.min(Mth.lerp(blind, near, 0.25D * far), 0.9D * far));
        event.setCanceled(true); // otherwise Forge does not use these
    }

    /** How blind somebody is by her, from 0 to 1. */
    private static double blindness(LivingEntity victim, double partialTick) {
        long now = victim.level.getGameTime();
        if (askedFor != victim.getId() || askedAt != now) {
            askedFor = victim.getId();
            askedAt = now;
            answer = victim.level.getEntitiesOfClass(Sigrun.class, victim.getBoundingBox().inflate(FAR)).stream().flatMap(sigrun -> sigrun.getBlinded().stream())
                    .filter(one -> one.whom() == victim.getId() && now <= one.since() + one.ticks()).max(Comparator.comparingInt(Blinded::since)).orElse(null);
        }
        return answer == null ? 0.0D : strength(answer, victim, now + partialTick);
    }

    /** Whoever sees nothing has Minecraft's blindness as well, and that may have been cured. */
    private static double strength(Blinded one, LivingEntity victim, double time) {
        return one.step() >= Blinded.FULLY && !victim.hasEffect(MobEffects.BLINDNESS) ? 0.0D : one.strength(time);
    }
}
