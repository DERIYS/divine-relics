package com.deriys.divinerelics.entities.client.thor;

import com.deriys.divinerelics.entities.ai.thor.ThorAttackState;
import com.deriys.divinerelics.entities.client.TestModel;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import software.bernie.geckolib3.core.IAnimatable;
import software.bernie.geckolib3.core.PlayState;
import software.bernie.geckolib3.core.builder.AnimationBuilder;
import software.bernie.geckolib3.core.builder.ILoopType;
import software.bernie.geckolib3.core.controller.AnimationController;
import software.bernie.geckolib3.core.event.predicate.AnimationEvent;
import software.bernie.geckolib3.core.manager.AnimationData;
import software.bernie.geckolib3.core.manager.AnimationFactory;
import software.bernie.geckolib3.core.manager.InstancedAnimationFactory;
import software.bernie.geckolib3.geo.render.built.GeoBone;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** GS-14: the server pushes a shield to the side to which one sees Thor's hammer go in that moment. */
class HammerWayTest {
    private final AnimationController.ModelFetcher<Thor> fetcher = animatable -> animatable instanceof Thor thor ? thor.model : null;

    @BeforeEach
    void register() {
        AnimationController.addModelFetcher(this.fetcher);
    }

    @AfterEach
    void unregister() {
        AnimationController.removeModelFetcher(this.fetcher);
    }

    @ParameterizedTest
    @EnumSource(value = ThorAttackState.class, names = {"MELEE_ATTACK", "MELEE_ATTACK_LEFT", "MELEE_ATTACK_RIGHT"})
    void theHammerGoesWhereItPushesTheShield(ThorAttackState attack) throws Exception {
        Thor thor = new Thor(attack);
        GeoBone hammer = thor.model.geo.getBone("hammer").orElseThrow();
        Vec3 head = middle(hammer);
        List<Double> right = new ArrayList<>(); // how far its head is to his right, twice a tick, while he looks south
        for (int half = 0; half < 2 * attack.getDurationTicks(); half++) {
            thor.model.processor.tickAnimation(thor, 1, 0.5D * half, new AnimationEvent<>(thor, 0.0F, 0.0F, 0.0F, false, List.of()), thor.model.parser, true);
            right.add(-DefeatPose.place(hammer, head, 0.0F).x);
        }
        int blows = 0;
        for (int tick = 1; tick < attack.getDurationTicks() - 1; tick++) {
            if (attack.hitsAt(tick)) {
                double goes = right.get(2 * tick + 1) - right.get(2 * tick - 1);
                assertTrue(goes * attack.sideways(tick) > 0.5D, attack + " at tick " + tick + ": the hammer goes " + goes + " blocks to his right, but the shield " + attack.sideways(tick));
                blows++;
            }
        }
        assertTrue(blows > 0);
    }

    /** Of all corners of its boxes, in the model. */
    private static Vec3 middle(GeoBone bone) {
        List<Vec3> corners = bone.childCubes.stream().flatMap(cube -> Arrays.stream(cube.quads)).filter(Objects::nonNull).flatMap(quad -> Arrays.stream(quad.vertices))
                .map(vertex -> new Vec3(vertex.position)).toList();
        return corners.stream().reduce(Vec3.ZERO, Vec3::add).scale(1.0D / corners.size());
    }

    private static final class Thor implements IAnimatable {
        private final AnimationFactory factory = new InstancedAnimationFactory(this);
        private final TestModel<Thor> model = new TestModel<>("thor");
        private final ThorAttackState attack;

        private Thor(ThorAttackState attack) throws Exception {
            this.attack = attack;
        }

        @Override
        public void registerControllers(AnimationData data) {
            data.addAnimationController(new AnimationController<>(this, "controller", 0, event -> {
                event.getController().setAnimation(new AnimationBuilder().addAnimation(this.attack.getAnimationName(), ILoopType.EDefaultLoopTypes.PLAY_ONCE));
                return PlayState.CONTINUE;
            }));
        }

        @Override
        public AnimationFactory getFactory() {
            return this.factory;
        }
    }
}
