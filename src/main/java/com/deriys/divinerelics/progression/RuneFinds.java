package com.deriys.divinerelics.progression;

import com.deriys.divinerelics.runic.RuneStone;
import com.deriys.divinerelics.runic.RunicAttack;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Puts a light rune into some chests in the mod's own places, whatever else is in them. One that the finder does not have yet comes first. */
public class RuneFinds extends LootModifier {
    public static final Codec<RuneFinds> CODEC = RecordCodecBuilder.create(instance -> codecStart(instance)
            .and(ResourceLocation.CODEC.listOf().fieldOf("structures").forGetter(finds -> finds.structures)).apply(instance, RuneFinds::new));
    /** What lies in chests and is sold by Brok. All others come from bosses, or are in the weapons from the beginning. */
    public static final List<RunicAttack> LIGHT = List.of(RunicAttack.THRUST_OF_A_THOUSAND_SOLDIERS, RunicAttack.HELIOS_FLARE, RunicAttack.HUNT_OF_MJOLNIR, RunicAttack.THUNDERCLAP);

    private final List<ResourceLocation> structures;

    public RuneFinds(LootItemCondition[] conditions, List<ResourceLocation> structures) {
        super(conditions);
        this.structures = structures;
    }

    @Override
    protected @NotNull ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        if (context.getQueriedLootTableId().getPath().startsWith("chests/") && context.hasParam(LootContextParams.ORIGIN) && context.getRandom().nextDouble() < ProgressionSettings.RUNE_CHANCE.get()
                && this.isInOneOfThem(context, new BlockPos(context.getParam(LootContextParams.ORIGIN)))) {
            loot.add(RuneStone.of(draw(LIGHT, context.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof Player player ? player : null, context.getRandom())));
        }
        return loot;
    }

    private boolean isInOneOfThem(LootContext context, BlockPos place) {
        for (ResourceLocation id : this.structures) {
            Structure structure = context.getLevel().registryAccess().registryOrThrow(Registry.STRUCTURE_REGISTRY).get(id);
            if (structure != null && context.getLevel().structureManager().getStructureWithPieceAt(place, structure).isValid()) {
                return true;
            }
        }
        return false;
    }

    /** Draws one of these, and only one that this player has already if they have all. */
    public static RunicAttack draw(List<RunicAttack> attacks, @Nullable Player player, RandomSource random) {
        List<RunicAttack> lacking = player == null ? attacks : attacks.stream().filter(attack -> RuneStone.lacks(player, attack)).toList();
        List<RunicAttack> some = lacking.isEmpty() ? attacks : lacking;
        return some.get(random.nextInt(some.size()));
    }

    /** Whether the dwarves would give this rune to that player: what a boss carries only if they have beaten it. */
    static boolean isOpenTo(Player player, RunicAttack attack) {
        for (BossKind kind : BossKind.values()) {
            if (kind.runes().contains(attack)) {
                return Deeds.isVeteran(player, kind);
            }
        }
        return attack.weapon != RunicAttack.Weapon.MJOLNIR || !attack.heavy || Deeds.beaten(player, Deeds.THOR) > 0;
    }

    @Override
    public Codec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
