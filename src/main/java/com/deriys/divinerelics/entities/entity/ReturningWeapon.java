package com.deriys.divinerelics.entities.entity;

/** A thrown weapon that flies back into the hand of its owner when it is called. */
public interface ReturningWeapon {
    boolean isReturning();

    ReturnFlight returnFlight();

    /** How far it is turned in the plane of its flight, in degrees, while it is not on its way back. 180 is upright. */
    float restingAngle(float partialTick);
}
