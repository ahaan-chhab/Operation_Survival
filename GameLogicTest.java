import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * GameLogicTest class
 * JUnit 5 tests for Player movement and obstacle collision.
 *
 * These tests are independent of the Swing GUI: no JFrame or GamePanel is
 * created. A Player is built with a null input component and driven through
 * the headless test seams (setMovement + step) that call the SAME
 * updatePosition / collides logic the real game uses.
 *
 * @author Purdue CS
 * @version April 10, 2026
 */

class GameLogicTest {

    // Battlefield size used by the tests (matches the game window roughly)
    private static final int W = 800;
    private static final int H = 600;

    // Player speed in Player.java
    private static final double SPEED = 4.0;

    // Real soldier image size (so the test bounding box matches Player.java)
    private static int imageWidth() throws Exception {
        BufferedImage img = ImageIO.read(new File("soldier1_gun.png"));
        return img.getWidth();
    }

    private static int imageHeight() throws Exception {
        BufferedImage img = ImageIO.read(new File("soldier1_gun.png"));
        return img.getHeight();
    }

    // Builds a headless player (null component -> no key bindings) with no
    // obstacles, at the given start position.
    private static Player newPlayer(double x, double y) {
        Player p = new Player("soldier1_gun.png", x, y, null);
        p.setObstacles(new ArrayList<>());
        return p;
    }

    // ------------------------------------------------------------------
    // Basic movement (up / down / left / right)
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Player moves up when W is held")
    void testMoveUp() {
        Player p = newPlayer(100, 100);
        p.setMovement(true, false, false, false);
        double before = p.getY();
        p.step(W, H);
        assertTrue(p.getY() < before, "Y should decrease when moving up");
    }

    @Test
    @DisplayName("Player moves down when S is held")
    void testMoveDown() {
        Player p = newPlayer(100, 100);
        p.setMovement(false, true, false, false);
        double before = p.getY();
        p.step(W, H);
        assertTrue(p.getY() > before, "Y should increase when moving down");
    }

    @Test
    @DisplayName("Player moves left when A is held")
    void testMoveLeft() {
        Player p = newPlayer(100, 100);
        p.setMovement(false, false, true, false);
        double before = p.getX();
        p.step(W, H);
        assertTrue(p.getX() < before, "X should decrease when moving left");
    }

    @Test
    @DisplayName("Player moves right when D is held")
    void testMoveRight() {
        Player p = newPlayer(100, 100);
        p.setMovement(false, false, false, true);
        double before = p.getX();
        p.step(W, H);
        assertTrue(p.getX() > before, "X should increase when moving right");
    }

    @Test
    @DisplayName("A single straight step moves exactly SPEED pixels")
    void testStraightStepDistance() {
        Player p = newPlayer(100, 100);
        p.setMovement(false, false, false, true);
        p.step(W, H);
        assertEquals(100 + SPEED, p.getX(), 0.001,
                "One straight step should move exactly the speed");
    }

    // ------------------------------------------------------------------
    // Diagonal normalization
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Diagonal speed is not faster than straight speed")
    void testDiagonalNotFaster() {
        Player p = newPlayer(100, 100);
        // Up + Right diagonal
        p.setMovement(true, false, false, true);
        p.step(W, H);
        double dx = p.getX() - 100;
        double dy = p.getY() - 100;
        double distance = Math.sqrt(dx * dx + dy * dy);
        // Diagonal total distance must equal SPEED (normalized), not SPEED*sqrt(2)
        assertEquals(SPEED, distance, 0.001,
                "Diagonal total speed must be normalized to SPEED");
    }

    // ------------------------------------------------------------------
    // Battlefield boundaries
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Player cannot walk off the top-left of the battlefield")
    void testTopLeftBoundary() {
        Player p = newPlayer(5, 5);
        p.setMovement(true, false, true, false); // up + left
        for (int i = 0; i < 50; i++) {
            p.step(W, H);
        }
        assertTrue(p.getX() >= 0, "X must stay within the left boundary");
        assertTrue(p.getY() >= 0, "Y must stay within the top boundary");
    }

    @Test
    @DisplayName("Player cannot walk off the bottom-right of the battlefield")
    void testBottomRightBoundary() {
        Player p = newPlayer(W - 20, H - 20);
        p.setMovement(false, true, false, true); // down + right
        for (int i = 0; i < 200; i++) {
            p.step(W, H);
        }
        assertTrue(p.getX() <= W, "X must stay within the right boundary");
        assertTrue(p.getY() <= H, "Y must stay within the bottom boundary");
    }

    // ------------------------------------------------------------------
    // Obstacle collision
    // ------------------------------------------------------------------

    // Helper: build a player that has one solid obstacle placed in the field.
    private static Player playerWithObstacle(double startX, double startY,
            Obstacle o) {
        Player p = newPlayer(startX, startY);
        ArrayList<Obstacle> list = new ArrayList<>();
        list.add(o);
        p.setObstacles(list);
        return p;
    }

    // Recompute the player's collision box exactly like Player.java does and
    // check whether it overlaps the given obstacle rectangle.
    private static boolean playerOverlapsObstacle(Player p, Obstacle o)
            throws Exception {
        int iw = imageWidth();
        int ih = imageHeight();
        java.awt.Rectangle playerBox = new java.awt.Rectangle(
                (int) p.getX() + 1, (int) p.getY() + 1,
                Math.max(1, iw - 2), Math.max(1, ih - 2));
        return playerBox.intersects(o.toRectangle(W, H));
    }

    @Test
    @DisplayName("Player cannot move horizontally through a wall")
    void testBlockedByObstacleHorizontal() throws Exception {
        // Vertical wall covering the full height, just right of the player.
        Obstacle wall = new Obstacle(0.5, 0.0, 0.05, 1.0, true);
        Player p = playerWithObstacle(W * 0.4, H * 0.5, wall);
        p.setMovement(false, false, false, true); // keep moving right
        for (int i = 0; i < 100; i++) {
            p.step(W, H);
            assertFalse(playerOverlapsObstacle(p, wall),
                    "Player must never overlap the wall");
        }
        // It must have stopped to the left of the wall's left edge.
        assertTrue(p.getX() < 0.5 * W,
                "Player should be blocked before passing the wall");
    }

    @Test
    @DisplayName("Player cannot move vertically through a floor")
    void testBlockedByObstacleVertical() throws Exception {
        // Horizontal wall covering the full width, below the player.
        Obstacle floor = new Obstacle(0.0, 0.6, 1.0, 0.05, true);
        Player p = playerWithObstacle(W * 0.5, H * 0.4, floor);
        p.setMovement(false, true, false, false); // keep moving down
        for (int i = 0; i < 100; i++) {
            p.step(W, H);
            assertFalse(playerOverlapsObstacle(p, floor),
                    "Player must never overlap the floor");
        }
        assertTrue(p.getY() < 0.6 * H,
                "Player should be blocked above the floor");
    }

    @Test
    @DisplayName("Collision works approaching an obstacle from all 4 sides")
    void testApproachFromAllDirections() throws Exception {
        // Central block
        Obstacle block = new Obstacle(0.45, 0.45, 0.1, 0.1, true);

        // From the left, moving right
        Player fromLeft = playerWithObstacle(W * 0.2, H * 0.5, block);
        driveAndCheck(fromLeft, block, false, false, false, true);

        // From the right, moving left
        Player fromRight = playerWithObstacle(W * 0.8, H * 0.5, block);
        driveAndCheck(fromRight, block, false, false, true, false);

        // From above, moving down
        Player fromTop = playerWithObstacle(W * 0.5, H * 0.2, block);
        driveAndCheck(fromTop, block, false, true, false, false);

        // From below, moving up
        Player fromBottom = playerWithObstacle(W * 0.5, H * 0.8, block);
        driveAndCheck(fromBottom, block, true, false, false, false);
    }

    // Helper: hold a direction, step many times, assert no overlap each frame
    private static void driveAndCheck(Player p, Obstacle o,
            boolean up, boolean down, boolean left, boolean right)
            throws Exception {
        p.setMovement(up, down, left, right);
        for (int i = 0; i < 100; i++) {
            p.step(W, H);
            assertFalse(playerOverlapsObstacle(p, o),
                    "Player must never overlap the obstacle");
        }
    }

    @Test
    @DisplayName("Diagonal approach is blocked but the player can slide")
    void testDiagonalCollisionSliding() throws Exception {
        // Vertical wall on the right half, full height (so the player can only
        // slide up/down along it, not go around within the test duration).
        Obstacle wall = new Obstacle(0.5, 0.0, 0.05, 1.0, true);
        Player p = playerWithObstacle(W * 0.4, H * 0.5, wall);
        double startX = p.getX();
        double startY = p.getY();

        // Move right + down: right gets blocked by the wall, down should still
        // let the player slide vertically along it.
        p.setMovement(false, true, false, true);
        for (int i = 0; i < 100; i++) {
            p.step(W, H);
            assertFalse(playerOverlapsObstacle(p, wall),
                    "Player must never overlap the wall, even diagonally");
        }

        // The X axis was effectively stopped (never crossed the wall)...
        assertTrue(p.getX() < 0.5 * W,
                "Player must not pass through the wall on the X axis");
        // ...while the Y axis kept moving (sliding along the wall).
        assertTrue(p.getY() > startY,
                "Player should slide along the wall on the unblocked axis");
        // And it clearly made vertical progress while staying left of the wall.
        assertTrue(p.getY() - startY > (0.5 * W - startX),
                "Vertical sliding distance should dominate when X is blocked");
    }

    // ==================================================================
    // Combat tests: player aiming/shooting and the Patrol Soldier enemy
    // ==================================================================

    private static final double EPS = 0.01;

    // Places an enemy (vertical patrol) and runs one step so it has real pixels.
    private static Enemy placedEnemy(java.util.ArrayList<Obstacle> obs) {
        Enemy e = new Enemy(0.6, 0.5, 0.3, 0.8, 2.0);
        e.setObstacles(obs == null ? new java.util.ArrayList<>() : obs);
        e.step(W, H);
        return e;
    }

    // --- Player aiming ---

    @Test
    @DisplayName("Player aim faces the cursor to the right (angle ~ 0)")
    void testPlayerAimDirection() {
        Player p = newPlayer(100, 100);
        double cx = p.getCenterX();
        double cy = p.getCenterY();
        p.setAimTarget(cx + 200, cy); // point directly to the right
        assertTrue(Math.abs(p.getAimAngle()) < EPS,
                "Aiming right should give an angle near 0 radians");
    }

    @Test
    @DisplayName("Player bullet travels toward the cursor")
    void testPlayerBulletTravelsToCursor() {
        Player p = newPlayer(100, 100);
        double cx = p.getCenterX();
        double cy = p.getCenterY();
        p.setAimTarget(cx + 200, cy); // aim straight right
        Bullet b = p.tryFire(new java.util.ArrayList<>());
        assertTrue(b != null, "Firing should produce a bullet");
        assertTrue(b.getBounds().getX() >= 0, "Bullet starts on the field");
        // After a few steps it should have moved to the right, not up/down.
        double startX = b.getBounds().getX();
        for (int i = 0; i < 5; i++) {
            b.step(W, H);
        }
        assertTrue(b.getBounds().getX() > startX, "Bullet should move right");
    }

    @Test
    @DisplayName("Player bullet disappears at its 300px range")
    void testPlayerBulletRangeLimit() {
        Player p = newPlayer(100, 100);
        p.setAimTarget(p.getCenterX() + 500, p.getCenterY()); // far right
        Bullet b = p.tryFire(new java.util.ArrayList<>());
        // Walk it until it dies; the field is 800 wide so it cannot reach the
        // edge, meaning it must die because of the 300px range.
        int steps = 0;
        while (b.isAlive() && steps < 1000) {
            b.step(W, H);
            steps++;
        }
        assertFalse(b.isAlive(), "Bullet should expire after its range");
        assertTrue(b.getTraveled() >= Player.SHOOTING_RANGE,
                "Bullet should travel about 300px before expiring");
        assertTrue(b.getBounds().getX() < W,
                "Bullet expired from range, not by leaving the field");
    }

    @Test
    @DisplayName("Player firing cooldown blocks an immediate second shot")
    void testPlayerFireCooldown() {
        Player p = newPlayer(100, 100);
        p.setAimTarget(p.getCenterX() + 100, p.getCenterY());
        assertTrue(p.tryFire(new java.util.ArrayList<>()) != null,
                "First shot should fire");
        assertTrue(p.getFireCooldown() > 0, "Firing should start a cooldown");
        assertTrue(p.tryFire(new java.util.ArrayList<>()) == null,
                "Second shot during cooldown must be blocked");
    }

    // --- Enemy vertical patrol ---

    @Test
    @DisplayName("Enemy moves vertically while patrolling")
    void testEnemyMovesVertically() {
        Enemy e = placedEnemy(null);
        double startY = e.getY();
        e.step(W, H);
        assertTrue(Math.abs(e.getY() - startY) > 0.0001,
                "Enemy Y should change during a vertical patrol");
    }

    @Test
    @DisplayName("Enemy reverses direction at its vertical patrol boundaries")
    void testEnemyReversesAtVerticalEdges() {
        Enemy e = placedEnemy(null);
        double prevY = -1;
        int prevDir = 0;
        boolean sawChange = false;
        for (int i = 0; i < 600; i++) {
            e.step(W, H);
            double curY = e.getY();
            if (prevY >= 0) {
                int dir = Double.compare(curY, prevY);
                if (dir != 0) {
                    if (prevDir != 0 && dir != prevDir) {
                        sawChange = true;
                    }
                    prevDir = dir;
                }
            }
            prevY = curY;
        }
        assertTrue(sawChange, "Enemy should bounce up and down");
    }

    @Test
    @DisplayName("Enemy reverses when it runs into an obstacle")
    void testEnemyBouncesOffObstacle() {
        // A horizontal floor across the patrol column near the top
        Obstacle floor = new Obstacle(0.0, 0.4, 1.0, 0.03, true);
        Enemy e = placedEnemy(new java.util.ArrayList<>(java.util.List.of(floor)));

        Rectangle floorRect = floor.toRectangle(W, H);

        // Track vertical direction changes to prove it bounced off the floor.
        boolean reversed = false;
        double prevY = -1;
        int prevDir = 0;
        for (int i = 0; i < 400; i++) {
            e.step(W, H);
            assertFalse(e.getBounds().intersects(floorRect),
                    "Enemy must never overlap the obstacle");
            if (prevY >= 0) {
                double delta = e.getY() - prevY;
                if (Math.abs(delta) > 0.0001) {
                    int dir = delta > 0 ? 1 : -1;
                    if (prevDir != 0 && dir != prevDir) {
                        reversed = true;
                    }
                    prevDir = dir;
                }
            }
            prevY = e.getY();
        }

        // It started below the floor and moved up into it, so a bounce means it
        // reversed direction without ever overlapping the obstacle.
        assertTrue(reversed, "Enemy should reverse (bounce) off the obstacle");
        assertTrue(e.getBounds().getY() >= floorRect.getMaxY(),
                "Enemy should remain on its starting side of the floor");
    }

    @Test
    @DisplayName("Enemy uses the real game layout, patrols, and never freezes")
    void testEnemyGameLayoutMovesAndBounces() {
        // Mirror GamePanel.buildObstacles() and the FIXED enemy spawn (0.68,0.18,
        // patrol 0.10-0.70). The original bug spawned the enemy INSIDE the bunker
        // at x 0.62-0.76 / y 0.55-0.67, which froze it. This test reproduces the
        // real configuration and checks the soldier actually moves and bounces.
        java.util.ArrayList<Obstacle> obs = new java.util.ArrayList<>();
        obs.add(new Obstacle(0.35, 0.30, 0.12, 0.16, true));
        obs.add(new Obstacle(0.62, 0.55, 0.14, 0.12, true));
        obs.add(new Obstacle(0.20, 0.62, 0.07, 0.10, false));
        obs.add(new Obstacle(0.74, 0.22, 0.06, 0.09, false));
        obs.add(new Obstacle(0.45, 0.72, 0.06, 0.08, false));

        Enemy e = new Enemy(0.68, 0.18, 0.10, 0.70, 2.0);
        e.setObstacles(obs);
        e.step(W, H); // place it

        double spawnY = e.getY();
        double top = e.getY();
        double bottom = e.getY();
        double prevY = e.getY();
        boolean reversed = false;
        int prevDir = 0;

        for (int i = 0; i < 400; i++) {
            e.step(W, H);
            // It must never overlap any solid obstacle.
            for (Obstacle o : obs) {
                assertFalse(e.getBounds().intersects(o.toRectangle(W, H)),
                        "Enemy must never overlap an obstacle");
            }
            double d = e.getY() - prevY;
            if (Math.abs(d) > 0.0001) {
                int dir = d > 0 ? 1 : -1;
                if (prevDir != 0 && dir != prevDir) {
                    reversed = true;
                }
                prevDir = dir;
            }
            top = Math.min(top, e.getY());
            bottom = Math.max(bottom, e.getY());
            prevY = e.getY();
        }

        // It must actually have moved (the frozen bug left Y stuck at spawnY).
        assertTrue(bottom - top > 40.0,
                "Enemy must patrol a real vertical distance, not freeze");
        assertTrue(reversed, "Enemy must reverse direction (bounce) while patrolling");
    }

    @Test
    @DisplayName("Enemy never moves through obstacles")
    void testEnemyNeverPassesObstacles() {
        // A horizontal obstacle ABOVE the enemy's start (start y = 0.5*H = 300),
        // so the enemy approaches it cleanly from below while patrolling up.
        Obstacle wall = new Obstacle(0.0, 0.42, 1.0, 0.03, true);
        Enemy e = placedEnemy(new java.util.ArrayList<>(java.util.List.of(wall)));
        Rectangle wallRect = wall.toRectangle(W, H);
        for (int i = 0; i < 400; i++) {
            e.step(W, H);
            assertFalse(e.getBounds().intersects(wallRect),
                    "Enemy box must never intersect the obstacle");
        }
    }

    // --- Enemy aiming / shooting ---

    @Test
    @DisplayName("Enemy turns to face the player when aiming")
    void testEnemyFacesPlayer() {
        Enemy e = placedEnemy(null);
        double ecx = e.getCenterX();
        double ecy = e.getCenterY();
        e.setAimTarget(ecx + 100, ecy); // player is to the right, in range
        assertTrue(Math.abs(e.getAimAngle()) < EPS,
                "Enemy should face right (angle ~ 0) toward the player");
    }

    @Test
    @DisplayName("Enemy only shoots when the player is within 180px")
    void testEnemyShootsOnlyInRange() {
        assertEquals(180, Enemy.SHOOTING_RANGE,
                "Patrol shooting range widened from 150 to 180");
        Enemy e = placedEnemy(null);
        double ecx = e.getCenterX();
        double ecy = e.getCenterY();
        // Out of range: 400px away
        assertTrue(e.tryFire(ecx + 400, ecy) == null,
                "No shot when the player is out of range");
        // In range: 100px away
        assertTrue(e.tryFire(ecx, ecy + 100) != null,
                "Should fire when the player is within range");
        // The widened 180 boundary: 170 is inside, 190 is just outside.
        assertTrue(e.inRange(ecx + 170, ecy),
                "170px is inside the 180 range");
        assertFalse(e.inRange(ecx + 190, ecy),
                "190px is outside the 180 range");
    }

    // --- Player bullets damage the enemy / enemy health ---

    @Test
    @DisplayName("A player bullet damages the enemy by 1 HP")
    void testPlayerBulletDamagesEnemy() {
        Enemy e = placedEnemy(null);
        int before = e.getHealth();
        e.takeDamage(Player.PLAYER_BULLET_DAMAGE);
        assertEquals(before - 1, e.getHealth(),
                "One player bullet should remove exactly one health point");
    }

    @Test
    @DisplayName("Enemy survives four hits")
    void testEnemySurvivesFourHits() {
        Enemy e = placedEnemy(null);
        for (int i = 0; i < 4; i++) {
            e.takeDamage(1);
        }
        assertEquals(1, e.getHealth(), "Health should be 1 after four hits");
        assertFalse(e.isDead(), "Enemy should still be alive after four hits");
    }

    @Test
    @DisplayName("Enemy is defeated after five hits")
    void testEnemyDefeatedAfterFiveHits() {
        Enemy e = placedEnemy(null);
        for (int i = 0; i < 5; i++) {
            e.takeDamage(1);
        }
        assertEquals(0, e.getHealth(), "Health should reach 0 after five hits");
        assertTrue(e.isDead(), "Enemy should be dead after five hits");
    }

    @Test
    @DisplayName("Bullets disappear after hitting a solid obstacle")
    void testBulletStopsAtObstacle() {
        Obstacle wall = new Obstacle(0.5, 0.0, 0.03, 1.0, true);
        java.util.ArrayList<Obstacle> obs =
                new java.util.ArrayList<>(java.util.List.of(wall));
        // Fire a player bullet from the left toward the wall
        Player p = newPlayer(W * 0.1, H * 0.5);
        p.setAimTarget(W * 0.6, p.getCenterY());
        Bullet b = p.tryFire(obs);
        int steps = 0;
        while (b.isAlive() && steps < 500) {
            b.step(W, H);
            steps++;
        }
        assertFalse(b.isAlive(), "Bullet should be consumed by the obstacle");
    }

    // ------------------------------------------------------------------
    // Heavy Chasing Soldier (HeavyChasingEnemy) behaviour
    // ------------------------------------------------------------------

    // Builds a headless heavy robot at a fractional spawn with no obstacles.
    private static HeavyChasingEnemy newHeavy(double fx, double fy) {
        HeavyChasingEnemy e = new HeavyChasingEnemy(fx, fy);
        e.setObstacles(new java.util.ArrayList<>());
        return e;
    }

    @Test
    @DisplayName("Heavy robot stays idle outside its detection range")
    void testHeavyDoesNotChaseOutsideDetection() {
        HeavyChasingEnemy e = newHeavy(0.5, 0.5);
        // Player far away (beyond 450px from the robot's center).
        e.step(790, 5, W, H); // first step places the robot
        double sx = e.getX();
        double sy = e.getY();
        assertEquals(HeavyChasingEnemy.STATE_IDLE, e.getState(),
                "Robot must be idle when the player is out of detection range");
        for (int i = 0; i < 30; i++) {
            e.step(790, 5, W, H);
        }
        assertEquals(sx, e.getX(), 0.0001, "Idle robot must not move horizontally");
        assertEquals(sy, e.getY(), 0.0001, "Idle robot must not move vertically");
    }

    @Test
    @DisplayName("Heavy robot begins chasing inside its detection range")
    void testHeavyBeginsChasingInsideDetection() {
        HeavyChasingEnemy e = newHeavy(0.5, 0.5);
        e.step(9000, 9000, W, H); // place while idle
        // Player placed within (350, 450] of the robot center -> should chase.
        double pcx = e.getCenterX() + 400; // 400px away, past shooting range
        double pcy = e.getCenterY();
        e.step(pcx, pcy, W, H);
        assertEquals(HeavyChasingEnemy.STATE_CHASE, e.getState(),
                "Robot should chase when detected but out of firing range");
    }

    @Test
    @DisplayName("Heavy robot moves toward the player while chasing")
    void testHeavyMovesTowardPlayer() {
        HeavyChasingEnemy e = newHeavy(0.5, 0.5);
        e.step(9000, 9000, W, H); // place while idle
        double pcx = e.getCenterX() + 400;
        double pcy = e.getCenterY();
        e.step(pcx, pcy, W, H); // enters chase
        double before = e.getCenterX();
        e.step(pcx, pcy, W, H);
        double after = e.getCenterX();
        assertTrue(after > before,
                "Robot should close the horizontal gap toward the player");
    }

    @Test
    @DisplayName("Heavy robot diagonal movement is normalized (not faster)")
    void testHeavyDiagonalIsNormalized() {
        double spd = HeavyChasingEnemy.DEFAULT_SPEED;

        // Straight-line chase (player directly to the right).
        HeavyChasingEnemy straight = newHeavy(0.4, 0.5);
        straight.step(9000, 9000, W, H); // place while idle
        double spx = straight.getCenterX() + 380;
        double spy = straight.getCenterY();
        straight.step(spx, spy, W, H); // enter chase
        double sx0 = straight.getX();
        double sy0 = straight.getY();
        straight.step(spx, spy, W, H);
        double straightMove = Math.hypot(straight.getX() - sx0,
                straight.getY() - sy0);

        // Diagonal chase (player up and to the right).
        HeavyChasingEnemy diag = newHeavy(0.4, 0.6);
        diag.step(9000, 9000, W, H); // place while idle
        double dpx = diag.getCenterX() + 300;
        double dpy = diag.getCenterY() - 240;
        diag.step(dpx, dpy, W, H); // enter chase
        double dx0 = diag.getX();
        double dy0 = diag.getY();
        diag.step(dpx, dpy, W, H);
        double diagMove = Math.hypot(diag.getX() - dx0, diag.getY() - dy0);

        assertTrue(diagMove <= spd + 0.001,
                "Diagonal step must not exceed the movement speed");
        assertTrue(Math.abs(diagMove - straightMove) < 0.001,
                "Diagonal and straight steps should cover the same distance");
    }

    @Test
    @DisplayName("Heavy robot cannot move through a solid obstacle")
    void testHeavyCannotPassObstacle() {
        // A tall vertical wall at x = 0.5 spanning the whole height.
        Obstacle wall = new Obstacle(0.5, 0.0, 0.04, 1.0, true);
        java.util.ArrayList<Obstacle> obs =
                new java.util.ArrayList<>(java.util.List.of(wall));
        // Robot to the left of the wall (clear of it); player on the far right.
        HeavyChasingEnemy e = new HeavyChasingEnemy(0.20, 0.5);
        e.setObstacles(obs);
        e.step(9000, 9000, W, H); // place while idle
        Rectangle wallRect = wall.toRectangle(W, H);
        assertFalse(e.getBounds().intersects(wallRect),
                "Robot must start clear of the wall");
        for (int i = 0; i < 300; i++) {
            e.step(W * 0.6, e.getCenterY(), W, H);
            assertFalse(e.getBounds().intersects(wallRect),
                    "Heavy robot must never overlap a solid obstacle");
        }
        // It must still be stuck on the left side of the wall (never crossed).
        assertTrue(e.getCenterX() < wallRect.x,
                "Robot must remain on its original side of the wall");
    }

    @Test
    @DisplayName("Heavy robot stops and shoots within its shooting range")
    void testHeavyStopsAndShootsInShootingRange() {
        HeavyChasingEnemy e = newHeavy(0.5, 0.5);
        e.step(9000, 9000, W, H); // place while idle
        double pcx = e.getCenterX() + 200; // well inside 350px
        double pcy = e.getCenterY();
        e.step(pcx, pcy, W, H); // enter attack
        assertEquals(HeavyChasingEnemy.STATE_ATTACK, e.getState(),
                "Robot should be in attack state inside shooting range");
        double sx = e.getX();
        double sy = e.getY();
        e.step(pcx, pcy, W, H);
        assertEquals(sx, e.getX(), 0.0001, "Robot should stop moving to shoot");
        assertEquals(sy, e.getY(), 0.0001, "Robot should stop moving to shoot");
        Bullet b = e.tryFire(pcx, pcy); // cooldown is 0 on the first shot
        assertNotNull(b, "Robot should fire when the player is in shooting range");
    }

    @Test
    @DisplayName("Heavy robot resumes chasing when the player leaves shooting range")
    void testHeavyResumesChasing() {
        HeavyChasingEnemy e = newHeavy(0.5, 0.5);
        e.step(9000, 9000, W, H); // place while idle
        // First: in shooting range -> attack.
        e.step(e.getCenterX() + 200, e.getCenterY(), W, H);
        assertEquals(HeavyChasingEnemy.STATE_ATTACK, e.getState());
        // Then: player slips out of shooting range but is still detected.
        e.step(e.getCenterX() + 400, e.getCenterY(), W, H);
        assertEquals(HeavyChasingEnemy.STATE_CHASE, e.getState(),
                "Robot should resume chasing within detection but outside firing range");
    }

    @Test
    @DisplayName("Heavy robot bullets deal 15 damage")
    void testHeavyBulletDealsFifteenDamage() {
        HeavyChasingEnemy e = newHeavy(0.5, 0.5);
        e.step(9000, 9000, W, H); // place while idle
        double pcx = e.getCenterX() + 200;
        double pcy = e.getCenterY();
        e.step(pcx, pcy, W, H);
        Bullet b = e.tryFire(pcx, pcy);
        assertNotNull(b);
        assertTrue(b.isFromEnemy(), "Robot bullet is an enemy bullet");
        assertEquals(15, b.getDamage(), "Robot bullet must deal 15 damage");

        // And it actually reduces player health by 15 (100 -> 85).
        Player p = newPlayer(50, 50);
        p.takeDamage(b.getDamage());
        assertEquals(85, p.getHealth(), "Player should lose 15 HP to a robot bullet");
    }

    @Test
    @DisplayName("Heavy robot loses health when hit by player bullets")
    void testHeavyLosesHealthOnPlayerBullet() {
        HeavyChasingEnemy e = newHeavy(0.5, 0.5);
        e.step(790, 5, W, H); // place, stays idle
        int start = e.getHealth();
        // A player bullet deals 1 damage (Player.PLAYER_BULLET_DAMAGE).
        Player p = newPlayer(50, 50);
        p.setAimTarget(e.getCenterX(), e.getCenterY());
        Bullet pb = p.tryFire(new java.util.ArrayList<>());
        assertNotNull(pb);
        assertFalse(pb.isFromEnemy(), "Player bullet is not an enemy bullet");
        e.takeDamage(pb.getDamage());
        assertEquals(start - pb.getDamage(), e.getHealth(),
                "Robot health should drop by the bullet's damage");
    }

    @Test
    @DisplayName("Heavy robot is dead once its health reaches zero")
    void testHeavyRemovedAtZeroHealth() {
        HeavyChasingEnemy e = newHeavy(0.5, 0.5);
        e.step(790, 5, W, H); // place
        assertFalse(e.isDead(), "Robot starts alive");
        e.takeDamage(e.getMaxHealth()); // exactly its full HP
        assertTrue(e.isDead(), "Robot must be dead at 0 HP so the game removes it");
        // Health never goes negative.
        e.takeDamage(50);
        assertEquals(0, e.getHealth(), "Health must clamp at zero");
    }

    // ------------------------------------------------------------------
    // Feature 1: Enemy health-bar percentages
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Patrol soldier health percent starts full and drops with damage")
    void testPatrolHealthPercentUpdates() {
        Enemy e = placedEnemy(new java.util.ArrayList<>());
        assertEquals(1.0, e.getHealthPercent(), 0.0001,
                "A fresh enemy is at 100% health");
        e.takeDamage(1); // one of five hits
        assertEquals(0.8, e.getHealthPercent(), 0.0001,
                "Health percent updates immediately when damage is taken");
        e.takeDamage(4); // total five hits -> dead
        assertEquals(0.0, e.getHealthPercent(), 0.0001,
                "Health percent reaches 0 when the enemy is defeated");
    }

    @Test
    @DisplayName("Heavy robot health percent reflects its 15 HP maximum")
    void testHeavyHealthPercentUpdates() {
        HeavyChasingEnemy e = newHeavy(0.5, 0.5);
        assertEquals(15, e.getMaxHealth(), "Robot max health is 15");
        assertEquals(15, e.getHealth(), "Robot starts at full 15 HP");
        assertEquals(1.0, e.getHealthPercent(), 0.0001, "Fresh robot is 100%");
        e.takeDamage(5); // 15 -> 10 HP
        assertEquals(10, e.getHealth(), "Robot health is 10 after 5 damage");
        assertEquals(10 / 15.0, e.getHealthPercent(), 0.0001,
                "Health percent is computed against the 15 HP maximum");
    }

    // ------------------------------------------------------------------
    // Feature 2: Heavy robot chasing speed (increased, but still slower
    // than the Patrol Soldier, and normalized + obstacle-safe).
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Heavy robot speed increased but still slower than patrol soldier")
    void testHeavySpeedIncreasedButSlowerThanPatrol() {
        double spd = HeavyChasingEnemy.DEFAULT_SPEED;
        assertTrue(spd > 1.2, "Heavy robot speed was raised above its old 1.2");
        assertTrue(spd < 2.0,
                "Heavy robot must stay slower than the Patrol Soldier (2.0)");
    }

    @Test
    @DisplayName("Heavy robot closes more ground per chase step than before")
    void testHeavyClosesGroundAtRaisedSpeed() {
        HeavyChasingEnemy e = newHeavy(0.5, 0.5);
        e.step(9000, 9000, W, H); // place idle
        double pcx = e.getCenterX() + 400;
        double pcy = e.getCenterY();
        e.step(pcx, pcy, W, H); // enter chase
        double x0 = e.getX();
        e.step(pcx, pcy, W, H);
        double moved = Math.abs(e.getX() - x0);
        assertEquals(HeavyChasingEnemy.DEFAULT_SPEED, moved, 0.0001,
                "One straight chase step moves exactly the (raised) speed");
    }

    // ------------------------------------------------------------------
    // Feature 3: Player safe zone (spawn inside, blocked by fence, gate
    // exit, enemies kept out). Pixel numbers come from SafeZone helpers.
    // ------------------------------------------------------------------

    // Player with the OPEN fence installed (same list GamePanel gives it).
    private static Player fencedPlayer() {
        Player p = newPlayer(0, 0);
        java.util.ArrayList<Obstacle> fence = SafeZone.buildFenceObstacles();
        p.setObstacles(fence);
        return p;
    }

    @Test
    @DisplayName("Player spawns fully inside the safe zone")
    void testPlayerSpawnsInsideSafeZone() {
        Player p = fencedPlayer();
        double[] sc = SafeZone.spawnCenter(W, H);
        p.setPositionCenter(sc[0], sc[1]);
        Rectangle interior = SafeZone.interiorPixels(W, H);
        assertTrue(interior.contains(p.getBounds()),
                "Player bounding box must be inside the safe-zone interior");
    }

    @Test
    @DisplayName("Player cannot walk through the solid fence sections")
    void testPlayerBlockedByFence() {
        Player p = fencedPlayer();
        double[] sc = SafeZone.spawnCenter(W, H);
        p.setPositionCenter(sc[0], sc[1]);
        Rectangle interior = SafeZone.interiorPixels(W, H);

        // Push down, left, and right hard: the player must stay inside.
        drive(p, false, true, false, false, 200);   // down
        assertTrue(p.getCenterY() < interior.y + interior.height,
                "Player must not pass the bottom fence");
        drive(p, false, false, true, false, 200);   // left
        assertTrue(p.getCenterX() > interior.x,
                "Player must not pass the left fence");
        drive(p, false, false, false, true, 200);   // right
        assertTrue(p.getCenterX() < interior.x + interior.width,
                "Player must not pass the right fence");
    }

    @Test
    @DisplayName("Player can exit the safe zone through the gate")
    void testPlayerExitsThroughGate() {
        Player p = fencedPlayer();
        double[] sc = SafeZone.spawnCenter(W, H);
        p.setPositionCenter(sc[0], sc[1]);
        Rectangle interior = SafeZone.interiorPixels(W, H);

        // Walk straight up: the gate is centered above the spawn, so the player
        // should climb out past the top fence line within a reasonable time.
        boolean escaped = false;
        for (int i = 0; i < 200 && !escaped; i++) {
            drive(p, true, false, false, false, 1);
            if (p.getCenterY() < interior.y) {
                escaped = true;
            }
        }
        assertTrue(escaped,
                "Player must be able to leave the safe zone through the gate");
    }

    @Test
    @DisplayName("Enemies do not spawn inside the safe zone")
    void testEnemiesSpawnOutsideSafeZone() {
        Enemy patrol = new Enemy(0.68, 0.18, 0.10, 0.70, 2.0);
        patrol.step(W, H); // place
        assertFalse(SafeZone.isInside(patrol.getCenterX(), patrol.getCenterY(), W, H),
                "Patrol soldier must not spawn inside the safe zone");

        HeavyChasingEnemy heavy = new HeavyChasingEnemy(0.10, 0.20);
        heavy.step(9000, 9000, W, H); // place
        assertFalse(SafeZone.isInside(heavy.getCenterX(), heavy.getCenterY(), W, H),
                "Heavy robot must not spawn inside the safe zone");
    }

    @Test
    @DisplayName("Heavy robot cannot enter the safe zone even through the gate")
    void testHeavyCannotEnterSafeZone() {
        // Enemies use the CLOSED fence (fence + gate filler).
        java.util.ArrayList<Obstacle> closed =
                SafeZone.buildEnemyFenceObstacles();
        HeavyChasingEnemy e = new HeavyChasingEnemy(0.5, 0.55);
        e.setObstacles(closed);
        e.step(9000, 9000, W, H); // place idle
        Rectangle interior = SafeZone.interiorPixels(W, H);

        // Player sits deep inside the safe zone -> robot should chase toward it
        // but never cross the fence into the interior.
        double[] target = SafeZone.spawnCenter(W, H);
        for (int i = 0; i < 400; i++) {
            e.step(target[0], target[1], W, H);
            assertFalse(SafeZone.isInside(e.getCenterX(), e.getCenterY(), W, H),
                    "Enemy must never enter the safe-zone interior");
            assertFalse(e.getBounds().intersects(interior),
                    "Enemy box must not overlap the safe-zone interior");
        }
    }

    // ------------------------------------------------------------------
    // Feature: Pistol ammunition + reload + safe-zone firing restriction
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Firing decreases the magazine by one round")
    void testShootingDecreasesMagazine() {
        Player p = newPlayer(50, 50); // no safe-zone bounds -> can fire
        int before = p.getMagazine();
        assertNotNull(p.tryFire(new ArrayList<>()), "First shot should fire");
        assertEquals(before - 1, p.getMagazine(),
                "A successful shot consumes exactly one round");
    }

    @Test
    @DisplayName("Shooting is blocked (and ammo is kept) inside the safe zone")
    void testShootingBlockedInsideSafeZone() {
        Player p = newPlayer(0, 0);
        p.setObstacles(SafeZone.buildFenceObstacles());
        double[] sc = SafeZone.spawnCenter(W, H);
        p.setPositionCenter(sc[0], sc[1]);
        p.setSafeZoneBounds(SafeZone.interiorPixels(W, H));
        int before = p.getMagazine();
        assertNull(p.tryFire(new ArrayList<>()),
                "Player must not be able to fire inside the safe zone");
        assertEquals(before, p.getMagazine(),
                "Blocked shots must not consume ammunition");
        assertFalse(p.getMessage().isEmpty(),
                "A 'cannot fire' message should be shown");
    }

    @Test
    @DisplayName("Shooting works once the player is outside the safe zone")
    void testShootingWorksOutsideSafeZone() {
        Player p = newPlayer(0, 0);
        p.setObstacles(SafeZone.buildFenceObstacles());
        // Deep inside the battlefield, far from the safe-zone interior.
        p.setPositionCenter(W * 0.7, H * 0.3);
        p.setSafeZoneBounds(SafeZone.interiorPixels(W, H));
        assertNotNull(p.tryFire(new ArrayList<>()),
                "Player can fire again once outside the safe zone");
    }

    @Test
    @DisplayName("Firing the last round starts an automatic reload")
    void testEmptyMagazineTriggersAutoReload() {
        Player p = newPlayer(50, 50);
        p.setAmmoForTest(1, 48);
        assertNotNull(p.tryFire(new ArrayList<>()), "Last round fires");
        assertEquals(0, p.getMagazine(), "Magazine is empty after the last shot");
        assertTrue(p.isReloading(), "Empty magazine triggers automatic reload");
    }

    @Test
    @DisplayName("Pressing R (manual reload) starts reloading")
    void testManualReloadStarts() {
        Player p = newPlayer(50, 50);
        p.setAmmoForTest(5, 48); // not full -> a reload is possible
        p.reload(); // R key binding calls exactly this
        assertTrue(p.isReloading(), "Manual reload begins");
    }

    @Test
    @DisplayName("A completed reload transfers the right number of rounds")
    void testReloadTransfersCorrectAmmo() {
        Player p = newPlayer(50, 50);
        p.setAmmoForTest(0, 48);
        p.reload();
        for (int i = 0; i < Player.RELOAD_FRAMES; i++) {
            p.step(W, H);
        }
        assertFalse(p.isReloading(), "Reload finished");
        assertEquals(Player.MAGAZINE_CAPACITY, p.getMagazine(),
                "Magazine refilled to capacity");
        assertEquals(48 - Player.MAGAZINE_CAPACITY, p.getReserve(),
                "Reserve reduced by exactly what was loaded");
    }

    @Test
    @DisplayName("Partial reserve loads only what remains")
    void testPartialReserveReload() {
        Player p = newPlayer(50, 50);
        p.setAmmoForTest(0, 5); // fewer reserve than capacity
        p.reload();
        for (int i = 0; i < Player.RELOAD_FRAMES; i++) {
            p.step(W, H);
        }
        assertEquals(5, p.getMagazine(), "Only the 5 remaining rounds are loaded");
        assertEquals(0, p.getReserve(), "Reserve is emptied");
    }

    @Test
    @DisplayName("Reloading can never exceed the magazine capacity")
    void testReloadCannotExceedCapacity() {
        Player p = newPlayer(50, 50);
        p.setAmmoForTest(2, 100); // lots of reserve, partial magazine
        p.reload();
        for (int i = 0; i < Player.RELOAD_FRAMES; i++) {
            p.step(W, H);
        }
        assertEquals(Player.MAGAZINE_CAPACITY, p.getMagazine(),
                "Magazine stops at its capacity");
    }

    @Test
    @DisplayName("Shooting is blocked while reloading")
    void testShootingBlockedDuringReload() {
        Player p = newPlayer(50, 50);
        p.setAmmoForTest(5, 48);
        p.reload();
        assertTrue(p.isReloading());
        assertNull(p.tryFire(new ArrayList<>()),
                "No shot while reloading");
        assertEquals(5, p.getMagazine(), "Magazine unchanged while blocked");
    }

    @Test
    @DisplayName("Reloading is impossible with zero reserve")
    void testReloadWithZeroReserve() {
        Player p = newPlayer(50, 50);
        p.setAmmoForTest(0, 0);
        p.reload();
        assertFalse(p.isReloading(), "Cannot reload with no reserve ammo");
        assertEquals(0, p.getMagazine(), "Magazine stays empty");
    }

    @Test
    @DisplayName("Ammunition never becomes negative")
    void testAmmoNeverNegative() {
        Player p = newPlayer(50, 50);
        p.setAmmoForTest(0, 3);
        p.reload();
        for (int i = 0; i < Player.RELOAD_FRAMES; i++) {
            p.step(W, H);
        }
        // 3 rounds loaded; fire them all (cooldown aside, force via steps).
        for (int i = 0; i < 20; i++) {
            p.tryFire(new ArrayList<>());
            p.step(W, H); // tick cooldown/reload
        }
        assertTrue(p.getMagazine() >= 0, "Magazine never negative");
        assertTrue(p.getReserve() >= 0, "Reserve never negative");
    }

    // ------------------------------------------------------------------
    // Feature: Heavy Robot stats (75 HP, 250px+ detection behaviour)
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Heavy robot has a 15 HP maximum")
    void testHeavyRobotHas15Health() {
        HeavyChasingEnemy e = newHeavy(0.5, 0.5);
        assertEquals(15, e.getMaxHealth(), "Heavy robot max HP is 15");
        assertEquals(15, e.getHealth(), "Heavy robot starts at full 15 HP");
    }

    @Test
    @DisplayName("Heavy robot detects the player within 250 pixels")
    void testHeavyDetectsWithin250Pixels() {
        HeavyChasingEnemy e = newHeavy(0.5, 0.5);
        e.step(9000, 9000, W, H); // place while idle
        // Player 250px to the right: inside the detection radius -> activated.
        e.step(e.getCenterX() + 250, e.getCenterY(), W, H);
        assertTrue(e.getState() != HeavyChasingEnemy.STATE_IDLE,
                "Robot must activate when the player is within 250px");
    }

    @Test
    @DisplayName("Heavy robot does not activate outside its detection range")
    void testHeavyIdleOutsideDetection() {
        HeavyChasingEnemy e = newHeavy(0.5, 0.5);
        e.step(9000, 9000, W, H); // place while idle
        // Player well beyond the detection radius -> stays idle.
        e.step(e.getCenterX() + HeavyChasingEnemy.DETECTION_RANGE + 100,
                e.getCenterY(), W, H);
        assertEquals(HeavyChasingEnemy.STATE_IDLE, e.getState(),
                "Robot stays idle beyond detection range");
    }

    // Helper: hold the given directions for the given number of frames.
    private static void drive(Player p, boolean up, boolean down,
            boolean left, boolean right, int frames) {
        p.setMovement(up, down, left, right);
        for (int i = 0; i < frames; i++) {
            p.step(W, H);
        }
        p.setMovement(false, false, false, false);
    }
}
