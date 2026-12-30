package com.deriys.divinerelics.entities.ai.thor;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;

import java.util.EnumSet;

/** Finds ways through fire as if it were not there. */
public class FireIgnoringWalkNodeEvaluator extends WalkNodeEvaluator {
    @Override
    public BlockPathTypes getBlockPathType(BlockGetter level, int x, int y, int z) {
        return ignoringFire(super.getBlockPathType(level, x, y, z));
    }

    @Override
    public BlockPathTypes getBlockPathType(BlockGetter level, int x, int y, int z, Mob mob, int width, int height, int depth, boolean canOpenDoors, boolean canPassDoors) {
        return ignoringFire(super.getBlockPathType(level, x, y, z, mob, width, height, depth, canOpenDoors, canPassDoors));
    }

    @Override
    public BlockPathTypes getBlockPathTypes(BlockGetter level, int x, int y, int z, int width, int height, int depth, boolean canOpenDoors, boolean canPassDoors, EnumSet<BlockPathTypes> types,
                                            BlockPathTypes type, BlockPos mobPos) {
        return ignoringFire(super.getBlockPathTypes(level, x, y, z, width, height, depth, canOpenDoors, canPassDoors, types, type, mobPos));
    }

    private static BlockPathTypes ignoringFire(BlockPathTypes type) {
        return type == BlockPathTypes.DAMAGE_FIRE || type == BlockPathTypes.DANGER_FIRE ? BlockPathTypes.WALKABLE : type;
    }
}
