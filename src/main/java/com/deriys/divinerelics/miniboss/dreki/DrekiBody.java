package com.deriys.divinerelics.miniboss.dreki;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.miniboss.BossBody;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

import java.util.List;

/**
 * Where head, throat and tail of the Dreki are at every moment of its movements. It is more than eight blocks long, so the middle of it says little about what
 * it bites or where one can hit it. See {@link BossBody} for where all this comes from.
 */
public final class DrekiBody {
    /** So far ahead its neck begins, and so much of its bend counts for everything before it. */
    private static final double NECK_ROOT = 1.1D;
    private static final double NECK_SHARE = 0.7D;

    private DrekiBody() {
    }

    /** A place on it: the bone it moves with, and where it is on the model as it stands at rest. More than 0 is its right, up, and behind. First those that its neck moves. */
    public enum Place implements BossBody.Place {
        MOUTH("mouth", 0, 14, -52),
        LIPS("mouth", 0, 14, -58),
        SNOUT("head", 0, 16, -52),
        HEAD("head", 0, 18, -39),
        THROAT("throat", 0, 11, -28),
        NECK("neck", 0, 22, -20),
        /** Low in front, between the forelegs. */
        BELLY("chest", 0, 10, -15),
        TAIL_ROOT("tail_2", 0, 19, 27),
        TAIL_MIDDLE("tail_4", 0, 19, 42),
        TAIL_END("tail_6", 0, 19, 56),
        FAN("tail_7", 0, 19, 70),
        TIP("tail_7", 0, 19, 80);

        private final String bone;
        private final Vec3 rest;

        Place(String bone, double x, double y, double z) {
            this.bone = bone;
            this.rest = BossBody.Place.onModel(x, y, z);
        }

        @Override
        public String bone() {
            return this.bone;
        }

        @Override
        public Vec3 rest() {
            return this.rest;
        }
    }

    /**
     * Where a place is, in blocks from between its feet.
     *
     * @param movement one of its animations, such as "tail_sweep"
     * @param tick     since that one began. Those that repeat begin again, the others stop at their end
     * @return x to its right, y up, z ahead
     */
    public static Vec3 at(Place place, String movement, double tick) {
        return Files.BODY.at(place, movement, tick);
    }

    /**
     * Where a place gets to when the neck looks aside, on top of the animation.
     *
     * @param degrees to the right
     */
    static Vec3 look(Place place, Vec3 at, float degrees) {
        if (place.ordinal() > Place.THROAT.ordinal() || degrees == 0.0F) {
            return at;
        }
        double angle = degrees * NECK_SHARE * Mth.DEG_TO_RAD; // its three pieces share it
        double ahead = at.z - NECK_ROOT;
        return new Vec3(at.x * Math.cos(angle) + ahead * Math.sin(angle), at.y, NECK_ROOT + ahead * Math.cos(angle) - at.x * Math.sin(angle));
    }

    /** Read once, when it is asked for the first time. */
    private static final class Files {
        private static final BossBody<Place> BODY = new BossBody<>("dreki", List.of(Place.values()));
    }

    /** Reads the files while the game starts, on another thread, and not when somebody meets the first Dreki. */
    @Mod.EventBusSubscriber(modid = DivineRelics.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class DrekiFilesLoading {
        private DrekiFilesLoading() {
        }

        @SubscribeEvent
        public static void onSetup(FMLCommonSetupEvent event) {
            at(Place.MOUTH, "idle", 0.0D);
        }
    }
}
