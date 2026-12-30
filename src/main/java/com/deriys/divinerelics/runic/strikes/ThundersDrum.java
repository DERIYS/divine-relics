package com.deriys.divinerelics.runic.strikes;

import com.deriys.divinerelics.runic.Lasting;
import com.deriys.divinerelics.runic.RunicEvent;
import com.deriys.divinerelics.runic.RunicSettings;
import com.deriys.divinerelics.runic.Strike;
import com.deriys.divinerelics.runic.Wielder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.List;

/** Three blows on the ground: left, right, and the hardest one in the middle. Each calls lightning down on the enemies in front, on the nearest one first. */
public final class ThundersDrum extends Strike {
    public static final int[] BLOWS = {12, 23, 37};
    /** How many enemies the lightning of one blow strikes. */
    private static final int MOST = 4;
    private static final double REACH = 11.0D;
    private static final double IN_FRONT = 52.0D;
    /** Where each blow hits the ground: by how many degrees to the right, and how far ahead. */
    private static final double[][] PLACES = {{-16.0D, 1.5D}, {26.0D, 1.5D}, {-2.0D, 1.6D}};
    /** Where lightning strikes if there is nobody for it, in the same way. */
    private static final double[][] FREE = {{14.0D, 3.2D}, {-16.0D, 5.6D}, {4.0D, 8.0D}, {26.0D, 6.8D}};

    /** Which blow comes in this tick, or a number below 0. */
    public static int blow(int time) {
        return Arrays.binarySearch(BLOWS, time);
    }

    /** Where the hammer hits the ground. */
    public static Vec3 place(Player player, float yaw, int blow) {
        return aside(player, yaw, PLACES[blow]);
    }

    private static Vec3 aside(Player player, float yaw, double[] place) {
        return groundAhead(player, Wielder.ahead(yaw + (float) place[0]), place[1]);
    }

    @Override
    public void tick(int time) {
        int blow = blow(time);
        if (blow < 0) {
            return;
        }
        boolean last = blow == BLOWS.length - 1;
        List<LivingEntity> targets = this.inFront(REACH, IN_FRONT, MOST);
        for (int i = 0; i < targets.size(); i++) {
            LivingEntity target = targets.get(i);
            Lasting.after(this.wielder, 1 + 2 * i, () -> this.wielder.callDown(target, last ? RunicSettings.DRUM_LAST.get() : RunicSettings.DRUM_BOLT.get(), last ? 34 : 14, last ? 100 : 62));
        }
        for (int i = targets.size(); i < (last ? MOST : 1); i++) {
            Vec3 place = aside(this.player, this.act.yaw(), FREE[last ? i : blow]);
            Lasting.after(this.wielder, 1 + 2 * i, () -> this.wielder.tell(RunicEvent.Kind.BOLT_STRIKES, place, Vec3.ZERO, last ? 80 : 60));
        }
    }
}
