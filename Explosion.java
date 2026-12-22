import java.awt.*;

/**
 * Explosion class
 *
 * A short-lived, purely-visual blast spawned where an RPG rocket detonates. It
 * expands and fades over a fixed number of frames and is drawn entirely with
 * {@link Graphics2D} (concentric orange/yellow rings + a flash), in WORLD
 * coordinates so it scrolls correctly with the camera. The actual area damage is
 * applied once by {@link GameSession} at the moment of detonation; this object
 * only renders the effect and ages itself out.
 *
 * @author Purdue CS
 * @version April 10, 2026
 */

class Explosion {

    // How many frames the blast is visible.
    public static final int LIFETIME_FRAMES = 24;

    // Blast center (world pixels) and full blast radius (world pixels).
    private final double centerX;
    private final double centerY;
    private final int radius;

    // Frames already elapsed (drives the expansion + fade).
    private int age = 0;

    Explosion(double centerX, double centerY, int radius) {
        this.centerX = centerX;
        this.centerY = centerY;
        this.radius = Math.max(1, radius);
    }

    // Advance one frame. Returns true once the blast has fully faded.
    boolean step() {
        age++;
        return age >= LIFETIME_FRAMES;
    }

    boolean isFinished() {
        return age >= LIFETIME_FRAMES;
    }

    double getCenterX() {
        return centerX;
    }

    double getCenterY() {
        return centerY;
    }

    int getRadius() {
        return radius;
    }

    /*
     * Draw the blast in world coordinates. The visible circle grows from a small
     * core to the full radius while the colors fade from white to orange to dark.
     */
    void draw(Graphics2D g2) {
        double t = Math.min(1.0, age / (double) LIFETIME_FRAMES);
        double curR = radius * (0.35 + 0.65 * t);
        int alpha = (int) Math.round(230 * (1.0 - t));
        if (alpha <= 0) {
            return;
        }
        int d = (int) Math.round(curR * 2);
        int x = (int) Math.round(centerX - curR);
        int y = (int) Math.round(centerY - curR);

        // Outer orange ring
        g2.setColor(new Color(255, 140, 40, alpha));
        g2.fillOval(x, y, d, d);
        // Inner yellow core
        int id = (int) Math.round(curR);
        int ix = (int) Math.round(centerX - id / 2.0);
        int iy = (int) Math.round(centerY - id / 2.0);
        g2.setColor(new Color(255, 230, 120, Math.min(255, alpha + 20)));
        g2.fillOval(ix, iy, id, id);
        // White flash early in the blast
        if (t < 0.4) {
            int fd = (int) Math.round(curR * 0.5);
            g2.setColor(new Color(255, 255, 255, (int) (255 * (0.4 - t) / 0.4)));
            g2.fillOval((int) (centerX - fd / 2.0), (int) (centerY - fd / 2.0),
                    fd, fd);
        }
        // Shockwave edge
        g2.setColor(new Color(120, 40, 20, alpha));
        g2.setStroke(new BasicStroke(2f));
        g2.drawOval(x, y, d, d);
        g2.setStroke(new BasicStroke(1f));
    }
}
