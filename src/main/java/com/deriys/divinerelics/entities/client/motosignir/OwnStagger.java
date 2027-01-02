package com.deriys.divinerelics.entities.client.motosignir;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.entities.client.blades.BladesFire;
import com.deriys.divinerelics.motosignir.Stagger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.ComputeFovModifierEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;

/**
 * The player at this computer staggers, because the wave of Motosignir has reached them: what they see, hear and cannot do meanwhile. How slow they are comes from the server, see {@link Stagger}. Only the
 * picture sways, not where they aim. With Minecraft's setting "Distortion Effects" at 0 it neither sways nor doubles.
 */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, value = Dist.CLIENT)
public final class OwnStagger {
    @Nullable
    private static OwnStagger now;

    private final LocalPlayer who;
    private final double since = BladesFire.now();
    private final double lasts;
    /** How much of an earlier one was left, and when the first of them began: the picture sways on from there. */
    private final double before;
    private final double sways;
    private final DazedPicture picture;

    private OwnStagger(LocalPlayer who, double lasts, @Nullable OwnStagger last) {
        this.who = who;
        this.lasts = lasts;
        this.before = last == null ? 0.0D : last.strength(1.0F);
        this.sways = last == null ? this.since : last.sways;
        this.picture = last == null ? new DazedPicture() : last.picture;
    }

    static void start(LocalPlayer who, int ticks) {
        OwnStagger stagger = new OwnStagger(who, ticks, now != null && now.isTrue() ? now : null);
        if (now != null && now.picture != stagger.picture) {
            now.picture.close();
        }
        now = stagger;
        RingingEars.ring(() -> now == stagger, () -> stagger.strength(1.0F));
    }

    /** Whether it is still about the player at this computer. After dying, and in another world, there is a new one. */
    private boolean isTrue() {
        return this.who == Minecraft.getInstance().player && this.who.isAlive();
    }

    private double strength(float partialTick) {
        return this.isTrue() ? StaggerLook.strength(BladesFire.now(partialTick) - this.since, this.lasts, this.before) : 0.0D;
    }

    private double time(float partialTick) {
        return Math.max(0.0D, BladesFire.now(partialTick) - this.sways);
    }

    private static double allowed() {
        return Minecraft.getInstance().options.screenEffectScale().get();
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        NoSprint.letGo();
        if (now == null) {
            return;
        }
        if (!now.isTrue() || BladesFire.now() >= now.since + now.lasts) {
            now.picture.close();
            now = null;
            RingingEars.dull(0.0D);
        } else {
            RingingEars.dull(now.strength(1.0F));
        }
    }

    // ---------------------------------------------------------------- what they cannot do

    /** The keys have been read, and the game is about to move the player by them. */
    @SubscribeEvent
    public static void onMovementInput(MovementInputUpdateEvent event) {
        Player player = event.getEntity();
        player.flyingSpeed = Stagger.inTheAir(player.flyingSpeed, Stagger.share(player)); // the game sets it anew in every tick
        OwnStagger stagger = now;
        if (stagger != null && stagger.who == player && Stagger.isTooMuchToSprint(BladesFire.now() - stagger.since, stagger.lasts)) {
            NoSprint.hold(stagger.who);
        }
    }

    // ---------------------------------------------------------------- what they see

    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        if (now == null) {
            return;
        }
        float partialTick = (float) event.getPartialTick();
        double strong = now.strength(partialTick) * allowed();
        if (strong > 0.0D) {
            double time = now.time(partialTick);
            event.setRoll(event.getRoll() + (float) (strong * StaggerLook.roll(time)));
            event.setPitch(event.getPitch() + (float) (strong * StaggerLook.pitch(time)));
            event.setYaw(event.getYaw() + (float) (strong * StaggerLook.yaw(time)));
        }
    }

    /** The game looks closer at things when one is slow. Here the picture has enough to do already, so only this part of it is taken back. */
    @SubscribeEvent
    public static void onFov(ComputeFovModifierEvent event) {
        Player player = event.getPlayer();
        float share = Stagger.share(player);
        if (share < 1.0F) {
            double wider = StaggerLook.wider(player.getAttributeValue(Attributes.MOVEMENT_SPEED), player.getAbilities().getWalkingSpeed(), share);
            double allowed = Minecraft.getInstance().options.fovEffectScale().get();
            double closer = event.getFovModifier();
            event.setNewFovModifier((float) (event.getNewFovModifier() * Mth.lerp(allowed, 1.0D, closer * wider) / Mth.lerp(allowed, 1.0D, closer)));
        }
    }

    /** Before anything is written on the picture. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void beforeHud(RenderGuiEvent.Pre event) {
        draw(event.getPartialTick());
    }

    /** With the HUD hidden Minecraft does not get as far as that. */
    @SubscribeEvent
    public static void onPictureDone(TickEvent.RenderTickEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (now != null && event.phase == TickEvent.Phase.END && minecraft.options.hideGui && minecraft.screen == null) {
            draw(event.renderTickTime);
        }
    }

    private static void draw(float partialTick) {
        double strong = now == null ? 0.0D : now.strength(partialTick);
        if (strong > 0.0D) {
            now.picture.draw(strong, strong * allowed(), now.time(partialTick));
        }
    }
}
