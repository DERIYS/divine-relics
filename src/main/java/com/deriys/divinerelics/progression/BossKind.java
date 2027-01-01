package com.deriys.divinerelics.progression;

import com.deriys.divinerelics.init.DREntityTypes;
import com.deriys.divinerelics.init.DRItems;
import com.deriys.divinerelics.runic.RunicAttack;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/** The four mini bosses, and what each of them carries. Their names are saved with players and worlds, and so is their order, in things that remember several of them. */
public enum BossKind {
    FROST_ANCIENT(DREntityTypes.FROST_ANCIENT, DRItems.FROZEN_FLAME_SHARD, DRItems.FROST_ANCIENT_CORE, RunicAttack.BREATH_OF_THAMUR, RunicAttack.IVALDIS_ANVIL, RunicAttack.WRATH_OF_THE_FROST_ANCIENT),
    HATEFUL(DREntityTypes.HATEFUL, DRItems.CHAOS_FLAME_EMBER, DRItems.HATEFUL_SKULL, RunicAttack.NEMEAN_CRUSH, RunicAttack.METEORIC_SLAM),
    TRAVELLER(DREntityTypes.TRAVELLER, DRItems.TRAVELLER_PLATE, DRItems.TRAVELLER_HELM, RunicAttack.ARTILLERY_OF_THE_ANCIENTS),
    DREKI(DREntityTypes.DREKI, DRItems.WORLD_TREE_SPLINTER, DRItems.DREKI_FANG, RunicAttack.FINGER_OF_RUIN);

    private final Supplier<? extends EntityType<?>> type;
    private final Supplier<Item> shard;
    private final Supplier<Item> trophy;
    private final List<RunicAttack> runes;

    BossKind(Supplier<? extends EntityType<?>> type, Supplier<Item> shard, Supplier<Item> trophy, RunicAttack... runes) {
        this.type = type;
        this.shard = shard;
        this.trophy = trophy;
        this.runes = List.of(runes);
    }

    /** Which of them this is, or null. */
    @Nullable
    public static BossKind of(@Nullable Entity entity) {
        if (entity != null) {
            for (BossKind kind : values()) {
                if (entity.getType() == kind.type.get()) {
                    return kind;
                }
            }
        }
        return null;
    }

    /** @return null if nothing is called that */
    @Nullable
    public static BossKind byId(String id) {
        for (BossKind kind : values()) {
            if (kind.id().equals(id)) {
                return kind;
            }
        }
        return null;
    }

    public String id() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    public EntityType<?> type() {
        return this.type.get();
    }

    /** A piece of the heart of its relic. */
    public Item shard() {
        return this.shard.get();
    }

    /** The proof that somebody has beaten it. Thor only drinks with those who have all four. */
    public Item trophy() {
        return this.trophy.get();
    }

    /** The runes that are on the stones it carries. */
    public List<RunicAttack> runes() {
        return this.runes;
    }
}
