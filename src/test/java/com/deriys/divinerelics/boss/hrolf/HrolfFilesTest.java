package com.deriys.divinerelics.boss.hrolf;

import com.deriys.divinerelics.boss.hrolf.grave.GraveState;
import com.deriys.divinerelics.miniboss.BossMove;
import com.deriys.divinerelics.miniboss.BossStreak;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** King Hrolf's movements and his grave fit the files of their models. */
class HrolfFilesTest {
    private static InputStream open(String file) {
        return Objects.requireNonNull(HrolfFilesTest.class.getResourceAsStream("/assets/divinerelics/" + file), file);
    }

    private static JsonObject json(String file) throws Exception {
        try (InputStreamReader reader = new InputStreamReader(open(file), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private static double seconds(JsonObject animations, String name) {
        assertTrue(animations.has(name), "there is no animation " + name);
        return animations.getAsJsonObject(name).get("animation_length").getAsDouble();
    }

    /** MB-4 */
    @Test
    void everyMovementLastsAsLongAsItsAnimation() throws Exception {
        JsonObject animations = json("animations/hrolf.animation.json").getAsJsonObject("animations");
        for (BossMove move : HrolfMoves.ALL) {
            assertEquals(seconds(animations, "animation.hrolf." + move.getName()) * 20.0D, move.getDuration(), 0.51D, move.getName());
            for (int hit = 0; hit < move.getHits(); hit++) {
                assertTrue(move.getHit(hit) < move.getDuration(), move + " hits after its end");
            }
        }
        for (String name : List.of("idle", "walk")) {
            assertTrue(seconds(animations, "animation.hrolf." + name) > 0.0D);
        }
    }

    /** KH-19 */
    @Test
    void theGraveWakesAndBurstsAsLongAsItsAnimations() throws Exception {
        JsonObject animations = json("animations/hrolf_grave.animation.json").getAsJsonObject("animations");
        for (GraveState state : GraveState.values()) {
            double seconds = seconds(animations, "animation.grave." + state.getSerializedName());
            assertTrue(state.getTicks() == 0 || Math.abs(seconds * 20.0D - state.getTicks()) < 0.51D, state + " lasts " + state.getTicks() + " ticks, but its animation " + seconds + " seconds");
        }
    }

    /** KH-13: without these bones he would silently look the same after his wrath, and they are easily lost when the model is exported again. */
    @Test
    void whatChangesInHisWrathHangsOnBonesOfItsOwn() throws Exception {
        Set<String> bones = new HashSet<>();
        json("geo/hrolf.geo.json").getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones").forEach(bone -> bones.add(bone.getAsJsonObject().get("name").getAsString()));
        assertTrue(bones.containsAll(HrolfLooks.ONLY_EARLY), "the model lacks one of " + HrolfLooks.ONLY_EARLY);
        assertTrue(bones.containsAll(HrolfLooks.ONLY_LATE), "the model lacks one of " + HrolfLooks.ONLY_LATE);
        assertTrue(HrolfLooks.ONLY_EARLY.stream().noneMatch(HrolfLooks.ONLY_LATE::contains), "a bone belongs to both of them alone");
    }

    /** KH-17: in his death as he looks after his wrath, every pixel has its moment. */
    @Test
    void everyPixelDissolves() throws Exception {
        BufferedImage late = ImageIO.read(open("textures/entity/hrolf_late.png"));
        BufferedImage when = ImageIO.read(open("textures/entity/hrolf_dissolve.png"));
        assertEquals(late.getWidth(), when.getWidth());
        assertEquals(late.getHeight(), when.getHeight());
        int forgotten = 0;
        for (int x = 0; x < late.getWidth(); x++) {
            for (int y = 0; y < late.getHeight(); y++) {
                forgotten += late.getRGB(x, y) >>> 24 > 25 && when.getRGB(x, y) >>> 24 == 0 ? 1 : 0;
            }
        }
        assertEquals(0, forgotten, "so many painted pixels have no moment at which they go");
    }

    /** KH-16: an attack of a streak can only follow from a distance from where he may begin it at all. */
    @Test
    void everyStreakKnowsFromWhereItGoesOn() {
        for (BossStreak streak : HrolfMoves.STREAKS) {
            assertTrue(HrolfMoves.ALL.containsAll(streak.moves()), streak + " has a movement he does not know");
            streak.moves().forEach(move -> assertTrue(move.getFarthest() > 0.0D, move + " has no range"));
        }
    }

    /** KH-2: he is smoke while his animation makes him vanish, and nobody can hurt him then. In every other movement he is himself. */
    @Test
    void heIsSmokeWhileHeCannotBeSeen() throws Exception {
        JsonObject animations = json("animations/hrolf.animation.json").getAsJsonObject("animations");
        for (BossMove move : HrolfMoves.ALL) {
            JsonObject bone = animations.getAsJsonObject("animation.hrolf." + move.getName()).getAsJsonObject("bones").getAsJsonObject("hrolf");
            JsonObject scale = bone == null || !bone.has("scale") ? new JsonObject() : bone.getAsJsonObject("scale");
            for (int tick = 0; tick < move.getDuration(); tick++) {
                boolean isGone = size(scale, (tick + 0.5D) / 20.0D) < 0.5D;
                boolean changesNow = size(scale, (tick - 0.5D) / 20.0D) < 0.5D != isGone || size(scale, (tick + 1.5D) / 20.0D) < 0.5D != isGone;
                boolean isSmoke = HrolfMoves.isSmoke(move, tick);
                assertTrue(isGone == isSmoke || changesNow, "at tick " + tick + " of " + move + " he is " + (isSmoke ? "" : "no ") + "smoke, but one " + (isGone ? "does not see" : "sees") + " him");
            }
        }
    }

    private static double size(JsonObject scale, double seconds) {
        double size = 1.0D;
        for (String key : scale.keySet()) {
            if (key.equals("vector")) {
                return scale.getAsJsonArray(key).get(1).getAsDouble();
            }
            if (Double.parseDouble(key) <= seconds) {
                size = scale.getAsJsonObject(key).getAsJsonArray("vector").get(1).getAsDouble();
            }
        }
        return size;
    }
}
