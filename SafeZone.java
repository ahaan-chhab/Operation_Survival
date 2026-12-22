import java.awt.*;
import java.util.ArrayList;

/**
 * SafeZone class
 *
 * Defines the fenced-off military "safe zone" in the bottom-left corner of the
 * battlefield where the player spawns. The fence is modelled as a handful of
 * solid {@link Obstacle} segments (with fence = true). Because they are placed
 * in the SAME obstacle list the player, both enemies, and every bullet already
 * check, the existing collision code automatically keeps the player inside
 * (except through the gate), keeps enemies out, and stops bullets from passing
 * through the solid fence sections -- no changes to those classes are needed.
 *
 * All geometry is stored as fractions (0.0 - 1.0) of the panel so the zone
 * lines up with everything else if the window is resized.
 *
 * @author Purdue CS
 * @version April 10, 2026
 */

class SafeZone {

    // Outer bounds of the fenced area (fractions of the battlefield).
    private static final double LEFT = 0.02;
    private static final double RIGHT = 0.22;
    private static final double TOP = 0.74;
    private static final double BOTTOM = 0.97;

    // Thickness of one fence post/rail segment.
    private static final double THICK = 0.013;

    // Horizontal center of the gate (on the TOP wall, facing the battlefield)
    // and its half-width. The gate is a gap in the top fence so the player can
    // walk up and out, but enemies/bullets cannot pass through the solid parts.
    private static final double GATE_CENTER = 0.12;
    private static final double GATE_HALF = 0.05;

    /*
     * Builds the solid fence segments that enclose the safe zone, leaving a
     * gate opening in the middle of the top wall. The five segments are:
     * top-left wall, top-right wall, left wall, right wall, bottom wall.
     */
    public static ArrayList<Obstacle> buildFenceObstacles() {
        ArrayList<Obstacle> fence = new ArrayList<>();
        double gateStart = GATE_CENTER - GATE_HALF;
        double gateEnd = GATE_CENTER + GATE_HALF;

        // Top wall, split into two parts with the gate gap between them.
        fence.add(new Obstacle(LEFT, TOP, gateStart - LEFT, THICK, true, true));
        fence.add(new Obstacle(gateEnd, TOP, RIGHT - gateEnd, THICK, true, true));
        // Left wall (full height of the zone).
        fence.add(new Obstacle(LEFT, TOP, THICK, BOTTOM - TOP, true, true));
        // Right wall.
        fence.add(new Obstacle(RIGHT - THICK, TOP, THICK, BOTTOM - TOP, true, true));
        // Bottom wall.
        fence.add(new Obstacle(LEFT, BOTTOM - THICK, RIGHT - LEFT, THICK, true, true));
        return fence;
    }

    /*
     * A single segment that fills the gate gap. It is NOT part of the fence the
     * player sees/uses (so the player can still walk out), but it IS added to
     * every enemy's obstacle list so enemies (and their bullets) can never pass
     * through the gate into the safe zone.
     */
    public static Obstacle buildGateFiller() {
        double gateStart = GATE_CENTER - GATE_HALF;
        double gateEnd = GATE_CENTER + GATE_HALF;
        return new Obstacle(gateStart, TOP, gateEnd - gateStart, THICK, true, true);
    }

    /*
     * The full fence for ENEMIES: the same segments as the player's fence plus
     * the gate filler, so the enclosure is completely sealed for them.
     */
    public static ArrayList<Obstacle> buildEnemyFenceObstacles() {
        ArrayList<Obstacle> closed = buildFenceObstacles();
        closed.add(buildGateFiller());
        return closed;
    }

    // The empty interior of the zone (where the player is allowed to stand),
    // as a pixel Rectangle for a given panel size.
    public static Rectangle interiorPixels(int w, int h) {
        int x = (int) ((LEFT + THICK) * w);
        int y = (int) ((TOP + THICK) * h);
        int ww = (int) ((RIGHT - LEFT - 2 * THICK) * w);
        int hh = (int) ((BOTTOM - TOP - 2 * THICK) * h);
        return new Rectangle(x, y, ww, hh);
    }

    /*
     * The pixel point (center of the interior) the player should spawn on.
     * GamePanel subtracts half the player's size to get the top-left corner.
     */
    public static double[] spawnCenter(int w, int h) {
        Rectangle r = interiorPixels(w, h);
        return new double[] { r.x + r.width / 2.0, r.y + r.height / 2.0 };
    }

    // Is the given point (e.g. an enemy center) inside the safe zone interior?
    public static boolean isInside(double px, double py, int w, int h) {
        return interiorPixels(w, h).contains(px, py);
    }

    // Horizontal pixel span of the gate (used by tests + drawing).
    public static Rectangle gatePixels(int w, int h) {
        double gateStart = GATE_CENTER - GATE_HALF;
        double gateEnd = GATE_CENTER + GATE_HALF;
        return new Rectangle((int) (gateStart * w), (int) (TOP * h),
                (int) ((gateEnd - gateStart) * w), (int) (THICK * h));
    }
}
