package com.deriys.divinerelics.entities.client.miniboss;

import com.deriys.divinerelics.miniboss.MiniBoss;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/** What the clients show of every mini boss they know. */
@OnlyIn(Dist.CLIENT)
public final class BossViews {
    private static final Map<EntityType<?>, Function<MiniBoss, BossShow<?>>> KINDS = new HashMap<>();

    private BossViews() {
    }

    @SuppressWarnings("unchecked")
    static <T extends MiniBoss> void register(EntityType<T> type, Function<T, BossShow<T>> show) {
        KINDS.put(type, boss -> show.apply((T) boss));
    }

    @Nullable
    static BossShow<?> of(MiniBoss boss) {
        if (boss.getShow() == null && KINDS.containsKey(boss.getType())) {
            boss.setShow(KINDS.get(boss.getType()).apply(boss));
        }
        return (BossShow<?>) boss.getShow();
    }

    /** Every tick of a mini boss on the client. */
    public static void tick(MiniBoss boss) {
        BossMusic.tick(boss);
        BossShow<?> show = of(boss);
        if (show != null) {
            show.tick();
        }
    }
}
