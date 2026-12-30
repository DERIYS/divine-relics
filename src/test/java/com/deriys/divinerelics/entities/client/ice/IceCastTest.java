package com.deriys.divinerelics.entities.client.ice;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The ice around somebody, made out of nothing but the faces that are drawn of them. */
class IceCastTest {
    private static final double PIXEL = 1.0D / 16.0D;
    /** A body, a head and two legs, as large as those of a zombie. */
    private static final List<AABB> FIGURE = List.of(new AABB(-0.25, 0.75, -0.125, 0.25, 1.5, 0.125), new AABB(-0.25, 1.5, -0.25, 0.25, 2.0, 0.25), new AABB(-0.25, 0.0, -0.125, 0.0, 0.75, 0.125), new AABB(0.0, 0.0, -0.125, 0.25, 0.75, 0.125));
    private static final Vec3 WOUND = new Vec3(0.0, 1.2, -0.125);
    private static final Vec3 BLOW = new Vec3(0.0, 0.0, 1.0);
    private static IceCast cast;

    @BeforeAll
    static void freeze() {
        cast = new IceCast(skin(FIGURE), WOUND, BLOW, IceShape.around(0.6, 1.95, true, 3));
    }

    private static List<Skin> skin(List<AABB> boxes) {
        List<Skin> skin = new ArrayList<>();
        for (AABB box : boxes) {
            for (int side = 0; side < 6; side++) {
                Vec3[] corners = new Vec3[4];
                for (int i = 0; i < 4; i++) {
                    int[] corner = IceGrid.CORNERS[side][i];
                    corners[i] = new Vec3(corner[0] == 0 ? box.minX : box.maxX, corner[1] == 0 ? box.minY : box.maxY, corner[2] == 0 ? box.minZ : box.maxZ);
                }
                skin.add(new Skin(corners, IceCast.normal(side)));
            }
        }
        return skin;
    }

    private static double fromTheBody(Vec3 place) {
        double least = Double.MAX_VALUE;
        for (AABB box : FIGURE) {
            double x = Math.max(0.0, Math.max(box.minX - place.x, place.x - box.maxX));
            double y = Math.max(0.0, Math.max(box.minY - place.y, place.y - box.maxY));
            double z = Math.max(0.0, Math.max(box.minZ - place.z, place.z - box.maxZ));
            least = Math.min(least, Math.sqrt(x * x + y * y + z * z));
        }
        return least;
    }

    @Test
    void theIceIsThinAndCoversTheWholeBody() {
        assertTrue(cast.faces.size() > 600, "only " + cast.faces.size() + " faces");
        assertTrue(cast.faces.size() < 6000, cast.faces.size() + " faces are too many to draw");
        double thickest = 0.0;
        for (IceCast.Face face : cast.faces) {
            for (Vec3 corner : face.corners()) {
                if (corner.y > 0.6) { // icicles hang, and there is more of it at the feet
                    thickest = Math.max(thickest, fromTheBody(corner));
                }
            }
        }
        assertTrue(thickest >= PIXEL * 0.5 && thickest < PIXEL * 3.6, "the ice is " + thickest / PIXEL + " pixels thick");
        for (AABB box : FIGURE) { // every outer side has ice in front of it
            for (Vec3 place : List.of(new Vec3(box.minX, (box.minY + box.maxY) / 2, 0), new Vec3((box.minX + box.maxX) / 2, (box.minY + box.maxY) / 2, box.minZ), new Vec3((box.minX + box.maxX) / 2, (box.minY + box.maxY) / 2, box.maxZ))) {
                assertTrue(cast.faces.stream().anyMatch(face -> face.corners()[0].distanceTo(place) < 0.2), "no ice at " + place);
            }
        }
    }

    @Test
    void nothingOfItGoesIntoTheGround() {
        for (IceCast.Face face : cast.faces) {
            for (int i = 0; i < 4; i++) {
                assertTrue(face.corners()[i].y >= -1.0E-6, "ice below the ground at " + face.corners()[i]);
                assertTrue(face.corners()[i].add(face.inwards()[i]).y >= -PIXEL * 1.3, "it begins below the ground");
            }
        }
    }

    @Test
    void theColdStartsAtTheWoundAndGetsEverywhere() {
        double nearest = Double.MAX_VALUE;
        for (IceCast.Face face : cast.faces) {
            for (int i = 0; i < 4; i++) {
                assertTrue(face.away()[i] < 1.2, "the front of the cold ends at 1.25, but this is " + face.away()[i]);
                if (face.away()[i] < 0.12) {
                    nearest = Math.min(nearest, face.corners()[i].distanceTo(WOUND));
                }
            }
        }
        assertTrue(nearest < 0.25, "the cold should start at the wound, but starts " + nearest + " away from it");
    }

    /** Every block of ice is in exactly one piece, so together the pieces are as much ice as before, and none lies in another one. */
    @Test
    void itBreaksIntoPiecesThatFitTogether() {
        assertTrue(cast.pieces.size() >= 7 && cast.pieces.size() <= 46, cast.pieces.size() + " pieces");
        Set<String> outer = new HashSet<>();
        for (IceCast.Piece piece : cast.pieces) {
            for (IceCast.PieceFace face : piece.faces()) {
                outer.add(key(face.corners()[0].add(face.corners()[2]).scale(0.5).add(piece.middle()), face.side()));
            }
        }
        long missing = cast.faces.stream().filter(face -> !outer.contains(key(face.corners()[0].add(face.corners()[2]).scale(0.5), face.side()))).count();
        assertTrue(missing < cast.faces.size() * 0.01, missing + " of " + cast.faces.size() + " faces do not belong to any piece");
        double ice = volume(cast.pieces);
        double withBody = volume(cast.piecesWithBody);
        double body = FIGURE.stream().mapToDouble(box -> box.getXsize() * box.getYsize() * box.getZsize()).sum();
        assertEquals(body, withBody - ice, body * 0.35, "The pieces should be as much more with the body in them as the body is large");
    }

    private static double volume(List<IceCast.Piece> pieces) {
        return pieces.stream().mapToDouble(piece -> piece.size() * piece.size() * piece.size()).sum();
    }

    private static String key(Vec3 place, int side) {
        return Math.round(place.x * 64.0) + " " + Math.round(place.y * 64.0) + " " + Math.round(place.z * 64.0) + " " + side;
    }

    @Test
    void itCracksOnItsSurface() {
        assertFalse(cast.cracks.isEmpty());
        for (IceCast.Crack crack : cast.cracks) {
            assertEquals(cast.grid, crack.from().distanceTo(crack.to()), 1.0E-6);
            assertEquals(0.0, crack.to().subtract(crack.from()).dot(crack.normal()), 1.0E-6);
        }
    }

    @Test
    void theBlowDrivesSpikesOutBehind() {
        IceCast.Spike longest = cast.spikes.stream().filter(spike -> spike.lean().z > 0.6).max(java.util.Comparator.comparingDouble(IceCast.Spike::height)).orElseThrow();
        assertTrue(longest.foot().z > 0.0, "they should come out at the back, but one stands at " + longest.foot());
        assertEquals(6, cast.spikes.stream().filter(spike -> spike.foot().y == 0.0).count(), "spikes around the feet");
        for (IceCast.Spike spike : cast.spikes) {
            assertTrue(spike.foot().y >= 0.0 && spike.height() > 0.0);
        }
    }

    @Test
    void theSameThrowMakesTheSameIceOnEveryScreen() {
        IceCast again = new IceCast(skin(FIGURE), WOUND, BLOW, IceShape.around(0.6, 1.95, true, 3));
        assertEquals(cast.faces.size(), again.faces.size());
        assertEquals(cast.pieces.stream().map(IceCast.Piece::middle).toList(), again.pieces.stream().map(IceCast.Piece::middle).toList());
        assertEquals(cast.spikes, again.spikes);
    }

    @Test
    void nobodyMakesItFail() {
        for (AABB box : List.of(new AABB(-0.01, 0, -0.01, 0.01, 0.02, 0.01), new AABB(-0.1, 0, 0, 0.1, 0.3, 0), new AABB(-0.8, 0, -1.2, 0.8, 1.6, 1.2))) {
            IceCast ice = new IceCast(skin(List.of(box)), box.getCenter(), new Vec3(0, -1, 0), IceShape.around(box.getXsize(), box.getYsize(), false, 1));
            assertFalse(ice.faces.isEmpty());
            assertFalse(ice.pieces.isEmpty());
        }
    }

    /** In case somebody is larger than anybody should be: then there is only ice around a part of them. */
    @Test
    void nobodyIsTooLarge() {
        for (Vec3 far : List.of(new Vec3(0, 0, 14), new Vec3(0, 0, -14), new Vec3(14, 0, 0), new Vec3(0, 14, 0))) {
            AABB beam = new AABB(-0.1, 0.4, -0.1, 0.1, 0.6, 0.1).expandTowards(far);
            IceCast ice = new IceCast(skin(List.of(new AABB(-0.4, 0, -0.4, 0.4, 0.85, 0.4), beam)), new Vec3(0, 0.4, -0.4), BLOW, IceShape.around(0.85, 0.85, false, 5));
            assertFalse(ice.faces.isEmpty());
        }
    }

    /** One ray against the front of the body, one between the legs of somebody who stands wider. */
    @Test
    void theAxeSticksInTheSkin() {
        Vec3 way = new Vec3(0, 0, 1);
        assertEquals(new Vec3(0.1, 1.2, -0.125), FrozenBody.wound(skin(FIGURE), new Vec3(0.1, 1.2, -0.3), way));
        List<Skin> wide = skin(List.of(new AABB(-0.5, 0, -0.1, -0.2, 1, 0.1), new AABB(0.2, 0, -0.1, 0.5, 1, 0.1)));
        Vec3 wound = FrozenBody.wound(wide, new Vec3(0, 0.5, -0.3), way);
        assertTrue(Math.abs(wound.x) >= 0.19 && Math.abs(wound.x) <= 0.51, "It should stick in one of the legs, but is at " + wound);
    }
}
