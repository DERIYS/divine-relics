package com.deriys.divinerelics.boss.sigrun;

import com.deriys.divinerelics.DivineRelics;
import com.deriys.divinerelics.miniboss.BossBody;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossSweep;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

import java.util.List;

/** Where her wings, her hands and her scythe are at every moment of her movements. */
public final class SigrunBody {
    /** Her files have 20 units for a block, and Minecraft counts 16. */
    public static final float SCALE = 0.8F;

    private SigrunBody() {
    }

    /** Places as in {@code sigrun.bbmodel}. The blades of the wings lie flat there, before their bones turn them. */
    enum Place implements BossBody.Place {
        RIGHT_WRIST("right_wing_hand", 27.5D, 43.0D, 5.0D),
        /** The ends of two blades in the middle of the wing, a long one and a short one: what a blow really goes through somebody with. */
        RIGHT_LONG("right_prim_2", 76.0D, 43.0D, 5.0D),
        RIGHT_SHORT("right_seco_5", 60.0D, 43.0D, 5.0D),
        LEFT_WRIST("left_wing_hand", -27.5D, 43.0D, 5.0D),
        LEFT_LONG("left_prim_2", -76.0D, 43.0D, 5.0D),
        LEFT_SHORT("left_seco_5", -60.0D, 43.0D, 5.0D),
        RIGHT_FINGERS("right_fingers", 5.5D, 22.5D, 0.0D),
        LEFT_FINGERS("left_fingers", -5.5D, 22.5D, 0.0D),
        /** Where the blade of the scythe begins, at the haft, and its point. */
        SCYTHE_HEEL("scythe", 7.0D, 16.0D, -37.0D),
        SCYTHE_POINT("scythe", 7.0D, -7.0D, -23.0D);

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

    /** The space between two places of her has gone through in the tick that is just over, see {@link BossSweep}. */
    static BossSweep sweep(Sigrun sigrun, BossMove move, int tick, double radius, Place from, Place to) {
        return BossSweep.of(sigrun, Files.BODY, move, tick, radius, from, to);
    }

    /** Where a place is in the world at a tick of a move. */
    static Vec3 at(Sigrun sigrun, Place place, BossMove move, int tick) {
        Vec3 at = Files.BODY.at(place, move.getName(), tick);
        return sigrun.place(at.z, at.x, at.y);
    }

    /** Read once, when it is asked for the first time. */
    private static final class Files {
        private static final BossBody<Place> BODY = new BossBody<>("sigrun", List.of(Place.values()), SCALE);
    }

    /** Reads the files while the game starts, on another thread, and not when somebody meets her for the first time. */
    @Mod.EventBusSubscriber(modid = DivineRelics.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class SigrunFilesLoading {
        private SigrunFilesLoading() {
        }

        @SubscribeEvent
        public static void onSetup(FMLCommonSetupEvent event) {
            Files.BODY.at(Place.RIGHT_WRIST, "idle", 0.0D);
        }
    }
}
