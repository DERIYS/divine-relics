package com.deriys.divinerelics.entities.client.ice;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.bounce.WeaponPose;
import com.deriys.divinerelics.entities.client.CameraView;
import com.deriys.divinerelics.entities.client.blades.BladesFire;
import com.deriys.divinerelics.entities.client.blades.FireRenderType;
import com.deriys.divinerelics.entities.client.runic.Canvas;
import com.deriys.divinerelics.leviathan.ThrownLeviathanAxe;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexMultiConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.ComputeFovModifierEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** Everybody around who is in the ice of a charged axe, with their whole body or only their legs. */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = DivineRelics.MODID, value = Dist.CLIENT)
public final class FrozenViews {
    private static final List<FrozenBody> BODIES = new ArrayList<>();
    private static final List<FrozenLegs> LEGS = new ArrayList<>();
    /** Creatures that are drawn here, while the game draws everything else: without a size it leaves them out. */
    private static final Map<LivingEntity, AABB> LEFT_OUT = new IdentityHashMap<>();
    /** Buffers of our own: the game's would be sent to the graphics card whenever something else follows. */
    private static final MultiBufferSource.BufferSource BUFFERS = MultiBufferSource.immediateWithBuffers(Map.of(IceRenderType.DEPTH, new BufferBuilder(IceRenderType.DEPTH.bufferSize()), IceRenderType.COLOR,
            new BufferBuilder(IceRenderType.COLOR.bufferSize()), FireRenderType.SOFT, new BufferBuilder(4096), FireRenderType.LIGHT, new BufferBuilder(4096)), new BufferBuilder(256));
    /** Whether the bodies in the ice are being drawn right now, for which their own renderers are needed after all. */
    private static boolean drawing;
    @Nullable
    private static ClientLevel level;

    private FrozenViews() {
    }

    /** Every tick of a charged axe: whom it holds is seen here. */
    static void follow(ThrownLeviathanAxe axe) {
        if (axe.level == level && axe.ice().isHolding() && BODIES.stream().noneMatch(body -> body.isOf(axe))) {
            BODIES.add(new FrozenBody(axe, axe.ice().victim()));
        }
    }

    /** It has frozen the legs of a player. That happens only once for each throw. */
    static void freezeLegs(ThrownLeviathanAxe axe, Player player) {
        if (axe.level == level) {
            LEGS.add(new FrozenLegs(axe, player, axe.ice().legsFrozenFor()));
        }
    }

    /** Whether this axe is drawn together with whom it sticks in. */
    public static boolean draws(ThrownLeviathanAxe axe) {
        return axe.ice().isHolding() && axe.returnFlight().path() == null && BODIES.stream().anyMatch(body -> body.isOf(axe));
    }

    /** How it sticks in somebody in this picture, or {@code null} if it does not. */
    @Nullable
    public static WeaponPose pose(ThrownLeviathanAxe axe, float partialTick) {
        return draws(axe) ? BODIES.stream().filter(body -> body.isOf(axe)).findFirst().map(body -> body.axePose(partialTick)).orElse(null) : null;
    }

    /** Whether somebody is in the ice of an axe. Then no other ice is drawn on them. */
    public static boolean isFrozen(LivingEntity somebody) {
        return BODIES.stream().anyMatch(body -> body.hides(somebody));
    }

    /** Whether the ice holds the legs of this player, as far as this game knows. */
    public static boolean holdsLegs(Player player) {
        return LEGS.stream().anyMatch(legs -> legs.holds(player));
    }

    // ---------------------------------------------------------------- every tick

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.isPaused()) {
            return;
        }
        if (mc.level != level) {
            level = mc.level;
            BODIES.clear();
            LEGS.clear();
            CapturedBody.forgetPictures();
        }
        if (level != null) {
            BODIES.removeIf(body -> !body.tick(level));
            LEGS.removeIf(legs -> !legs.tick(level));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onInput(MovementInputUpdateEvent event) {
        for (FrozenLegs legs : LEGS) {
            if (legs.holds(event.getEntity())) {
                legs.hold(event.getInput());
            }
        }
    }

    /** The game looks closer at things when one is slow. Whoever stands in the ice still wants to see around them. */
    @SubscribeEvent
    public static void onFov(ComputeFovModifierEvent event) {
        if (holdsLegs(event.getPlayer())) {
            event.setNewFovModifier(1.0F);
        }
    }

    // ---------------------------------------------------------------- every picture

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            LEFT_OUT.forEach(LivingEntity::setBoundingBox);
            LEFT_OUT.clear();
        } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS && level != null && !(BODIES.isEmpty() && LEGS.isEmpty())) {
            draw(event);
        }
    }

    /** Leashed creatures are drawn even without a size, as long as one sees who holds the leash. */
    @SubscribeEvent
    public static void onRenderCreature(RenderLivingEvent.Pre<?, ?> event) {
        if (!drawing && LEFT_OUT.containsKey(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    /** Right before the creatures: first the bodies, then the ice around them, through which one sees them. */
    private static void draw(RenderLevelStageEvent event) {
        IceRenderType.paint();
        if (level.effects().constantAmbientLight()) {
            Lighting.setupNetherLevel(event.getPoseStack().last().pose());
        } else {
            Lighting.setupLevel(event.getPoseStack().last().pose());
        }
        CameraView view = new CameraView(event.getPoseStack(), event.getCamera(), BladesFire.now(event.getPartialTick()));
        MultiBufferSource.BufferSource game = Minecraft.getInstance().renderBuffers().bufferSource();
        IceBrush brush = new IceBrush(VertexMultiConsumer.create(BUFFERS.getBuffer(IceRenderType.DEPTH), BUFFERS.getBuffer(IceRenderType.COLOR)), view.pose, view.eye);
        IceFrame frame = new IceFrame(view, level, event.getPartialTick(), game, BUFFERS, brush, new Canvas(view, level, BUFFERS, event.getPartialTick(), false));
        drawing = true;
        List<FrozenBody> seen = BODIES.stream().filter(body -> event.getFrustum().isVisible(body.box())).toList();
        for (FrozenBody body : seen) {
            body.drawBody(frame);
        }
        drawing = false;
        game.endBatch();
        for (FrozenBody body : seen) {
            body.drawIce(frame);
        }
        for (FrozenLegs legs : LEGS) {
            if (event.getFrustum().isVisible(legs.box())) {
                legs.draw(frame);
            }
        }
        for (RenderType type : List.of(IceRenderType.DEPTH, IceRenderType.COLOR, FireRenderType.SOFT, FireRenderType.LIGHT)) {
            BUFFERS.endBatch(type);
        }
        for (FrozenBody body : BODIES) {
            LivingEntity creature = body.creature();
            if (body.hides(creature)) {
                LEFT_OUT.put(creature, creature.getBoundingBox());
                creature.setBoundingBox(new AABB(creature.position(), creature.position()));
            }
        }
    }
}
