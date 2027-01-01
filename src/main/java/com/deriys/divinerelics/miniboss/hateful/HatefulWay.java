package com.deriys.divinerelics.miniboss.hateful;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;

/**
 * How she finds her way. She walks over burning ground, but not through it: Minecraft calls a block of magma dangerous and not solid, so for somebody who
 * does not fear fire a wall of it would be an open door.
 */
class HatefulWay extends GroundPathNavigation {
    HatefulWay(Hateful hateful, Level level) {
        super(hateful, level);
    }

    @Override
    protected PathFinder createPathFinder(int maxVisitedNodes) {
        this.nodeEvaluator = new WalkNodeEvaluator() {
            @Override
            public BlockPathTypes getBlockPathType(BlockGetter level, int x, int y, int z) {
                BlockState there = level.getBlockState(new BlockPos(x, y, z));
                return there.is(Blocks.MAGMA_BLOCK) || there.is(Blocks.LAVA_CAULDRON) ? BlockPathTypes.BLOCKED : super.getBlockPathType(level, x, y, z);
            }
        };
        this.nodeEvaluator.setCanPassDoors(true);
        return new PathFinder(this.nodeEvaluator, maxVisitedNodes);
    }
}
