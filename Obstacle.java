import java.awt.*;

/**
 * Obstacle class
 * A simple data holder for one solid object on the battlefield (a bunker, a
 * rock, a wall, sandbags, a barricade, a crate, a fence, or the final bunker).
 *
 * It supports two coordinate modes:
 *  - FRACTIONAL (legacy): position/size are stored as fractions (0.0 - 1.0) of
 *    the battlefield and resolved to pixels via toRectangle(w, h). This is the
 *    original behaviour and is unchanged so the existing rules/tests keep working.
 *  - ABSOLUTE (campaign levels): position/size are stored as real world pixels
 *    and toRectangle ignores the supplied battlefield size. This lets a single
 *    fixed world (larger than the viewport, scrolled by the camera) hold
 *    hand-authored, pixel-exact obstacle layouts.
 *
 * A Kind tag is also carried so the renderer can draw each obstacle with the
 * right military shape/colour. Collision is independent of Kind: drawing a
 * thing never decides its collision; both modes use the same rectangle.
 *
 * @author Purdue CS
 * @version April 10, 2026
 */

class Obstacle {

    /** Visual style of a solid obstacle (collision is identical for all kinds). */
    enum Kind {
        ROCK, BUNKER, WALL, SANDBAG, BARRICADE, CRATE, FENCE, OBJECTIVE
    }

    // Fractional bounding box: x, y, width, height (each 0.0 - 1.0). In ABSOLUTE
    // mode these same fields hold raw world pixels instead.
    private final double fx;
    private final double fy;
    private final double fw;
    private final double fh;

    // true = draw as a bunker, false = draw as a rock (legacy flag, kept so the
    // old drawing code keeps working untouched).
    private final boolean bunker;

    // true = this obstacle is a solid segment of the player safe-zone fence.
    private final boolean fence;

    // Rich visual kind (preferred by the new renderer).
    private final Kind kind;

    // true when fx..fh are absolute world pixels (not fractions).
    private final boolean absolute;

    // --- Legacy fractional constructors (unchanged public behaviour) ---------

    public Obstacle(double fx, double fy, double fw, double fh, boolean bunker) {
        this(fx, fy, fw, fh, bunker, false);
    }

    public Obstacle(double fx, double fy, double fw, double fh, boolean bunker,
            boolean fence) {
        this.fx = fx;
        this.fy = fy;
        this.fw = fw;
        this.fh = fh;
        this.bunker = bunker;
        this.fence = fence;
        this.absolute = false;
        this.kind = fence ? Kind.FENCE : (bunker ? Kind.BUNKER : Kind.ROCK);
    }

    // --- Absolute (campaign) constructor -------------------------------------

    /*
     * Build a solid obstacle from raw world pixels. The battlefield size passed
     * to toRectangle() is ignored in this mode.
     */
    public Obstacle(int x, int y, int w, int h, Kind kind) {
        this.fx = x;
        this.fy = y;
        this.fw = w;
        this.fh = h;
        this.kind = kind;
        this.absolute = true;
        // Map the kind onto the legacy flags so any old drawing/collision check
        // that only understands bunker/fence still classifies it sensibly.
        this.fence = (kind == Kind.FENCE);
        this.bunker = (kind != Kind.ROCK);
    }

    // Converts the stored box into a real Rectangle in pixels. For fractional
    // obstacles this scales by the battlefield size (legacy); for absolute ones
    // it simply returns the stored world-pixel rectangle.
    public Rectangle toRectangle(int panelW, int panelH) {
        if (absolute) {
            return new Rectangle((int) fx, (int) fy, (int) fw, (int) fh);
        }
        int x = (int) (fx * panelW);
        int y = (int) (fy * panelH);
        int w = (int) (fw * panelW);
        int h = (int) (fh * panelH);
        return new Rectangle(x, y, w, h);
    }

    public boolean isBunker() {
        return bunker;
    }

    public boolean isFence() {
        return fence;
    }

    public boolean isAbsolute() {
        return absolute;
    }

    public Kind kind() {
        return kind;
    }

    public double getFx() {
        return fx;
    }

    public double getFy() {
        return fy;
    }

    public double getFw() {
        return fw;
    }

    public double getFh() {
        return fh;
    }
}
