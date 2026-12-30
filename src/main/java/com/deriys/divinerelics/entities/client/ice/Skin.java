package com.deriys.divinerelics.entities.client.ice;

import net.minecraft.world.phys.Vec3;

/**
 * One face of a body as it is drawn, seen from between its feet.
 *
 * @param corners four of them, one after the other around it
 */
record Skin(Vec3[] corners, Vec3 normal) {
    /** Where a straight way meets it: how far that is, in lengths of {@code way}, or -1 if it does not. Only from outside. */
    double meets(Vec3 from, Vec3 way) {
        double against = way.dot(this.normal);
        if (against > -1.0E-6D) {
            return -1.0D;
        }
        double far = this.corners[0].subtract(from).dot(this.normal) / against;
        Vec3 place = from.add(way.scale(far));
        int side = 0;
        for (int i = 0; i < 4; i++) {
            Vec3 edge = this.corners[(i + 1) % 4].subtract(this.corners[i]);
            double which = edge.cross(place.subtract(this.corners[i])).dot(this.normal);
            if (Math.abs(which) > 1.0E-9D) {
                if (side != 0 && side != (which > 0.0D ? 1 : -1)) {
                    return -1.0D;
                }
                side = which > 0.0D ? 1 : -1;
            }
        }
        return far;
    }

    Vec3 middle() {
        return this.corners[0].add(this.corners[2]).scale(0.5D);
    }
}
