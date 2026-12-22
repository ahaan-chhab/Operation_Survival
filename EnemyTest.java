import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * EnemyTest class
 * JUnit 5 tests for the player health / damage-cooldown system.
 *
 * These are independent of the Swing GUI: no JFrame or GamePanel is created.
 * The player is driven through its headless step() seam so the real update +
 * cooldown logic runs without a window.
 *
 * (Enemy patrol, aiming, and shooting are covered in GameLogicTest.java, and
 * player movement / collision in GameLogicTest.java too, so they are not
 * duplicated here.)
 *
 * @author Purdue CS
 * @version April 10, 2026
 */

class EnemyTest {

    private static final int W = 800;
    private static final int H = 600;

    // A helper player with no obstacles (for health/cooldown tests)
    private static Player newPlayer(double x, double y) {
        Player p = new Player("soldier1_gun.png", x, y, null);
        p.setObstacles(new ArrayList<>());
        return p;
    }

    @Test
    @DisplayName("Player starts with 100 health")
    void testPlayerStartsAtFullHealth() {
        Player p = newPlayer(100, 100);
        assertEquals(Player.MAX_HEALTH, p.getHealth());
    }

    @Test
    @DisplayName("Player health decreases when damage is applied")
    void testHealthDecreasesOnDamage() {
        Player p = newPlayer(100, 100);
        int before = p.getHealth();
        boolean applied = p.takeDamage(20);
        assertTrue(applied, "First hit should register");
        assertEquals(before - 20, p.getHealth(),
                "Health should drop by the damage amount");
    }

    @Test
    @DisplayName("Player health cannot drop below zero")
    void testHealthCannotGoBelowZero() {
        Player p = newPlayer(100, 100);
        p.takeDamage(1000); // more than full health in a single hit
        assertEquals(0, p.getHealth(),
                "Health should clamp at 0 and never go negative");
    }

    @Test
    @DisplayName("Damage cooldown blocks repeated hits during cooldown")
    void testCooldownBlocksRepeatedDamage() {
        Player p = newPlayer(100, 100);
        assertTrue(p.takeDamage(10), "First hit should apply");
        int healthAfterFirst = p.getHealth();

        // Immediately try to hit again: should be blocked by the cooldown
        assertFalse(p.takeDamage(10),
                "Second hit during cooldown should be ignored");
        assertEquals(healthAfterFirst, p.getHealth(),
                "Health must not change while cooling down");
    }

    @Test
    @DisplayName("After the cooldown expires the player can be damaged again")
    void testDamageAgainAfterCooldown() {
        Player p = newPlayer(100, 100);
        p.takeDamage(10);

        // Step enough frames to fully expire the damage cooldown
        for (int i = 0; i <= Player.DAMAGE_COOLDOWN_FRAMES; i++) {
            p.step(W, H);
        }
        assertEquals(0, p.getDamageCooldown(),
                "Cooldown should be zero after enough frames");

        int before = p.getHealth();
        assertTrue(p.takeDamage(10),
                "Hit should register again once cooldown is over");
        assertEquals(before - 10, p.getHealth());
    }
}
