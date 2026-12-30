package com.deriys.divinerelics.entities.client.runic;

import com.deriys.divinerelics.entities.client.CameraView;
import com.deriys.divinerelics.entities.client.blades.BladesFire;
import com.deriys.divinerelics.runic.Wielder;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.event.TickEvent;
import org.mockito.MockedStatic;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

/** The real clock and the real list of the effects in a game that does not exist: a test lets the ticks go by itself and then looks at what is drawn. Shapes that are only pretty do nothing. */
public final class EffectsOnPaper implements AutoCloseable {
    private final Minecraft game = mock(Minecraft.class);
    private final MockedStatic<Minecraft> running = mockStatic(Minecraft.class);
    private final MockedStatic<Shapes> shapes = mockStatic(Shapes.class);
    private final MockedStatic<Canvas> pictures = mockStatic(Canvas.class);
    private final MockedStatic<Wielder> ground = mockStatic(Wielder.class, CALLS_REAL_METHODS);

    @SuppressWarnings("unchecked")
    public EffectsOnPaper() {
        this.running.when(Minecraft::getInstance).thenReturn(this.game);
        this.ground.when(() -> Wielder.onGround(any(), any())).thenAnswer(call -> call.getArgument(1));
        Options options = mock(Options.class);
        OptionInstance<ParticleStatus> particles = mock(OptionInstance.class);
        when(particles.get()).thenReturn(ParticleStatus.ALL);
        when(options.particles()).thenReturn(particles);
        GameRenderer renderer = mock(GameRenderer.class);
        when(renderer.getMainCamera()).thenReturn(new Camera());
        this.put("options", options);
        this.put("gameRenderer", renderer);
        this.game.level = mock(ClientLevel.class);
        when(this.game.level.getBlockState(any())).thenReturn(Blocks.AIR.defaultBlockState());
        when(this.game.level.getFluidState(any())).thenReturn(Fluids.EMPTY.defaultFluidState());
        this.tick(); // the effects notice that this is another world, and forget those of the last one
    }

    private void put(String field, Object value) {
        try {
            Field place = Minecraft.class.getDeclaredField(field);
            place.setAccessible(true);
            place.set(this.game, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    MockedStatic<Shapes> shapes() {
        return this.shapes;
    }

    /** The next tick. */
    public void tick() {
        TickEvent.ClientTickEvent event = new TickEvent.ClientTickEvent(TickEvent.Phase.END);
        BladesFire.onClientTick(event);
        RunicEffects.onClientTick(event);
    }

    /** What is solid in the middle of a tick, drawn onto a canvas that remembers what was asked of it. */
    Canvas draw() {
        double moment = BladesFire.now(0.5F);
        Canvas canvas = mock(Canvas.class, withSettings().useConstructor(new CameraView(new PoseStack(), new Camera(), moment), null, null, 0.5F, true));
        when(canvas.now()).thenReturn(moment);
        try {
            Field solid = RunicEffects.class.getDeclaredField("SOLID");
            solid.setAccessible(true);
            for (Object thing : List.copyOf((List<?>) solid.get(null))) {
                Method draw = thing.getClass().getDeclaredMethod("draw", Canvas.class);
                draw.setAccessible(true);
                draw.invoke(thing, canvas);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return canvas;
    }

    @Override
    public void close() {
        this.ground.close();
        this.pictures.close();
        this.shapes.close();
        this.running.close();
    }
}
