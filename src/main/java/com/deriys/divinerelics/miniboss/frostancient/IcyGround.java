package com.deriys.divinerelics.miniboss.frostancient;

import com.deriys.divinerelics.runic.Frozen;
import com.deriys.divinerelics.runic.IceSheet;
import com.deriys.divinerelics.util.GroundSurface;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The ice that his attacks leave on the ground, on the server: whoever stands on it gets cold and slow. It melts by itself and changes no block. The
 * clients lay the same ice at the same moments and draw it.
 */
public final class IcyGround {
    public static final IceSheet OF_BURST = IceSheet.round(4.0D, 90.0D);
    public static final IceSheet OF_SMASH = IceSheet.round(3.2D, 80.0D);
    public static final IceSheet OF_BEAM = IceSheet.round(1.3D, 120.0D);
    public static final IceSheet OF_MISSILE = IceSheet.round(1.7D, 80.0D);
    /** When he wakes and his core bursts open. */
    public static final IceSheet OF_RISING = IceSheet.round(5.0D, 90.0D);
    /** Cold that is farther above the ground than this leaves no ice on it. */
    private static final double CLOSE_TO_GROUND = 1.4D;
    private static final double LOW = 0.6D;
    /** How long somebody stays cold who has just left it, in ticks. */
    private static final int CHILLS = 30;

    private record Patch(Vec3 place, double radius, int until) {
    }

    private final FrostAncient ancient;
    private final List<Patch> patches = new ArrayList<>();

    IcyGround(FrostAncient ancient) {
        this.ancient = ancient;
    }

    /** Where the ice lies that something cold at this place leaves, or nothing if there is no ground close below it. The server and the clients ask the same. */
    @Nullable
    public static Vec3 below(Level level, Vec3 place) {
        double ground = GroundSurface.nearest(level, place.x, place.z, place.y, 1, 2);
        return Double.isInfinite(ground) || place.y - ground > CLOSE_TO_GROUND ? null : new Vec3(place.x, ground, place.z);
    }

    void lay(Vec3 place, IceSheet sheet) {
        Vec3 ground = below(this.ancient.level, place);
        if (ground != null) {
            this.patches.add(new Patch(ground, sheet.radius(), this.ancient.tickCount + (int) sheet.life()));
        }
    }

    void tick() {
        this.patches.removeIf(patch -> patch.until <= this.ancient.tickCount);
        for (Patch patch : this.patches) {
            AABB room = new AABB(patch.place, patch.place).inflate(patch.radius, LOW, patch.radius);
            for (LivingEntity victim : this.ancient.level.getEntitiesOfClass(LivingEntity.class, room, victim -> victim != this.ancient && victim.isOnGround()
                    && victim.position().subtract(patch.place).horizontalDistance() < patch.radius)) {
                Frozen.slow(victim, CHILLS);
            }
        }
    }
}
