import java.awt.*;
import java.util.ArrayList;

/**
 * Bullet class
 * A small projectile fired by either the player or an enemy. It moves in a
 * straight line each frame and "dies" when it leaves the battlefield, travels
 * past its maximum range, or hits a solid obstacle. Hitting a player or enemy
 * is detected by the GamePanel so this class stays simple.
 *
 * @author Purdue CS
 * @version April 10, 2026
 */

class Bullet {

    // How much damage an ENEMY bullet does to the player
    public static final int BULLET_DAMAGE = 5;

    // Bullet size (a small dot)
    private final int size = 8;

    // Position (top-left corner) and velocity (pixels per frame)
    private double x;
    private double y;
    private final double vx;
    private final double vy;

    // How far the bullet has traveled so far (for range limits)
    private double traveled = 0;

    // Maximum distance before the bullet disappears
    // (player bullets use 300px; enemy bullets use effectively unlimited)
    private final double maxRange;

    // How much damage this bullet does when it hits its target
    private final int damage;

    // True if fired by an enemy (used to decide who it can hurt)
    private final boolean fromEnemy;

    // False once the bullet hits something or runs out of range / screen
    private boolean alive = true;

    // Obstacles the bullet is blocked by
    private final ArrayList<Obstacle> obstacles;

    // True for an RPG rocket: it is drawn larger and detonates on impact
    // (area damage is applied by GameSession). Player bullets default false.
    private final boolean rocket;

    /*
     * Full constructor.
     * vx / vy are the per-frame velocity components (already aimed by the
     * shooter). maxRange limits travel distance; damage is applied on a hit.
     */
    public Bullet(double x, double y, double vx, double vy,
            ArrayList<Obstacle> obstacles, boolean fromEnemy,
            double maxRange, int damage) {
        this(x, y, vx, vy, obstacles, fromEnemy, maxRange, damage, false);
    }

    /*
     * Constructor with the rocket flag. A rocket travels like a bullet but is
     * rendered distinctly and triggers an explosion when GameSession removes it.
     */
    public Bullet(double x, double y, double vx, double vy,
            ArrayList<Obstacle> obstacles, boolean fromEnemy,
            double maxRange, int damage, boolean rocket) {
        this.x = x;
        this.y = y;
        this.vx = vx;
        this.vy = vy;
        this.obstacles = obstacles;
        this.fromEnemy = fromEnemy;
        this.maxRange = maxRange;
        this.damage = damage;
        this.rocket = rocket;
    }

    /*
     * Enemy-bullet convenience constructor: unlimited range, enemy damage,
     * marked as coming from an enemy.
     */
    public Bullet(double x, double y, double vx, double vy,
            ArrayList<Obstacle> obstacles) {
        this(x, y, vx, vy, obstacles, true, Double.POSITIVE_INFINITY,
                BULLET_DAMAGE);
    }

    /*
     * Advance the bullet one frame. Marks it dead if it flies off the
     * battlefield, exceeds its range, or overlaps a solid obstacle.
     */
    public void step(int frameW, int frameH) {
        x += vx;
        y += vy;
        traveled += Math.sqrt(vx * vx + vy * vy);

        // Used up its range?
        if (traveled > maxRange) {
            alive = false;
            return;
        }

        // Off the edge of the battlefield?
        if (x < 0 || y < 0 || x > frameW || y > frameH) {
            alive = false;
            return;
        }

        // Hit a solid obstacle?
        for (Obstacle o : obstacles) {
            if (getBounds().intersects(o.toRectangle(frameW, frameH))) {
                alive = false;
                return;
            }
        }
    }

    // Draws the projectile. Rockets are rendered as a distinct elongated shape;
    // ordinary bullets are dots (enemy = yellow, player = light tan).
    public void draw(Graphics2D g) {
        if (rocket) {
            // Rocket body: a dark olive tube with a red warhead and a flame tail.
            double ang = Math.atan2(vy, vx);
            Graphics2D rg = (Graphics2D) g.create();
            rg.rotate(ang, x + size / 2.0, y + size / 2.0);
            rg.setColor(new Color(70, 80, 50));
            rg.fillRect((int) x - 6, (int) y + 1, 18, 6);
            rg.setColor(new Color(200, 60, 40));
            rg.fillPolygon(new int[] { (int) x + 12, (int) x + 20, (int) x + 12 },
                    new int[] { (int) y, (int) y + 4, (int) y + 8 }, 3);
            rg.setColor(new Color(255, 170, 60));
            rg.fillOval((int) x - 10, (int) y + 1, 6, 6);
            rg.dispose();
            return;
        }
        if (fromEnemy) {
            g.setColor(new Color(255, 230, 120));
        } else {
            g.setColor(new Color(250, 245, 210));
        }
        g.fillOval((int) x, (int) y, size, size);
        g.setColor(new Color(120, 100, 40));
        g.drawOval((int) x, (int) y, size, size);
    }

    public Rectangle getBounds() {
        return new Rectangle((int) x, (int) y, size, size);
    }

    public boolean isFromEnemy() {
        return fromEnemy;
    }

    // True when this projectile is an RPG rocket (detonates on impact).
    public boolean isRocket() {
        return rocket;
    }

    // Current position (for explosion placement).
    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    public int getDamage() {
        return damage;
    }

    public double getTraveled() {
        return traveled;
    }

    public boolean isAlive() {
        return alive;
    }

    public void kill() {
        alive = false;
    }
}
