package com.deriys.divinerelics.sound;

import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Material;
import net.minecraft.world.phys.BlockHitResult;

/** What a thrown weapon has hit, as far as one can hear it. */
public enum Surface {
    GROUND, WALL, CEILING, WOOD;

    public static Surface of(BlockGetter level, BlockHitResult hit) {
        return of(level.getBlockState(hit.getBlockPos()), hit.getDirection());
    }

    /** @param face the side of the block that was hit */
    static Surface of(BlockState block, Direction face) {
        if (block.getMaterial() == Material.WOOD || block.getMaterial() == Material.NETHER_WOOD) {
            return WOOD;
        }
        return of(face);
    }

    /** The same for something so heavy that one does not hear what it hits. */
    public static Surface of(Direction face) {
        return face == Direction.UP ? GROUND : face == Direction.DOWN ? CEILING : WALL;
    }
}
