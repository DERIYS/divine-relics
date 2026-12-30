package com.deriys.divinerelics.entities.client.ice;

/**
 * How the ice around somebody is made.
 *
 * @param grid     size of its little blocks
 * @param thick    how many of them it is thick, and how many more at most in its lumps and at the feet
 * @param icicles  how often one hangs where something is free below
 * @param spikes   how large its spikes are, compared with the usual ones
 * @param back     how many spikes the blow drives out behind, how many stand around the axe, and how many around the feet
 * @param piece    how much ice there is in each of the pieces it breaks into, in blocks
 * @param top      no ice above this height
 */
record IceShape(double grid, double thick, double lumps, double feet, double icicles, double spikes, int back, int crown, int ring, double piece, double top, boolean onGround, int seed) {
    private static final double GRID = 1.0D / 16.0D;
    /** Whoever is smaller than this (width times height) gets finer ice. */
    private static final double SMALL = 0.45D;
    private static final double EVERYWHERE = 99.0D;

    static IceShape around(double wide, double tall, boolean onGround, int seed) {
        boolean small = wide * tall < SMALL;
        return new IceShape(small ? GRID * 0.75D : GRID, 1.0D, small ? 0.36D : 0.45D, 0.8D, 0.025D, 1.0D, 7, 5, onGround ? 6 : 0, small ? 0.0019D : 0.0085D, EVERYWHERE, onGround, seed);
    }

    /** Only up to the knees, with spikes all around. */
    static IceShape aroundLegs(int seed) {
        return new IceShape(GRID, 1.0D, 0.45D, 0.8D, 0.025D, 0.8D, 0, 0, 9, 0.0043D, 0.58D, true, seed);
    }
}
