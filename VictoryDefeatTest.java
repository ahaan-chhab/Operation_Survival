import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Rectangle;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * VictoryDefeatTest class
 * JUnit 5 tests for the game-ending and restart logic.
 *
 * These are independent of the Swing GUI: no JFrame or GamePanel is created. A
 * headless {@link GameSession} is driven directly (tick + the entity accessors)
 * so the real victory / defeat / restart rules run without a window. A small
 * counting {@link GameResultListener} lets us verify the end callbacks fire the
 * correct number of times.
 *
 * @author Purdue CS
 * @version April 10, 2026
 */

class VictoryDefeatTest {

    // Battlefield size used by the tests (roughly matches the game window).
    private static final int W = 960;
    private static final int H = 640;

    // Records how many times each end-of-game callback fired.
    private static final class CountingListener implements GameResultListener {
        int victories = 0;
        int gameOvers = 0;
        int lastVictoryScore = -1;
        int lastGameOverScore = -1;

        @Override
        public void onVictory(int score) {
            victories++;
            lastVictoryScore = score;
        }

        @Override
        public void onGameOver(int score) {
            gameOvers++;
            lastGameOverScore = score;
        }
    }

    // Fresh session placed on the field (one tick to put entities at real pixels).
    private static GameSession newSession(CountingListener l) {
        GameSession s = new GameSession(W, H, l);
        s.tick(W, H); // place player + both enemies
        return s;
    }

    private static GameSession newSession() {
        return newSession(new CountingListener());
    }

    // Kill the patrol soldier (without triggering its removal) by damaging it.
    private static void damagePatrol(GameSession s, int dmg) {
        assertNotNull(s.getPatrol(), "patrol should still be present");
        s.getPatrol().takeDamage(dmg);
    }

    private static void damageHeavy(GameSession s, int dmg) {
        assertNotNull(s.getHeavy(), "heavy should still be present");
        s.getHeavy().takeDamage(dmg);
    }

    // ------------------------------------------------------------------
    // Victory
    // ------------------------------------------------------------------

    @Test
    @DisplayName("No victory while both enemies are alive")
    void testNoVictoryWhileBothAlive() {
        CountingListener l = new CountingListener();
        GameSession s = newSession(l);
        for (int i = 0; i < 20; i++) {
            s.tick(W, H);
        }
        assertEquals(GameState.PLAYING, s.getState());
        assertEquals(0, l.victories, "victory must not fire with enemies alive");
    }

    @Test
    @DisplayName("No victory when only the Patrol Soldier is defeated")
    void testNoVictoryOnlyPatrolDead() {
        CountingListener l = new CountingListener();
        GameSession s = newSession(l);
        damagePatrol(s, Integer.MAX_VALUE);
        s.tick(W, H); // removes the dead patrol, checks victory
        assertNull(s.getPatrol(), "patrol should be removed once dead");
        assertNotNull(s.getHeavy(), "heavy should still be alive");
        assertEquals(GameState.PLAYING, s.getState());
        assertEquals(0, l.victories,
                "killing only the patrol must NOT trigger victory");
    }

    @Test
    @DisplayName("No victory when only the Heavy Chasing Soldier is defeated")
    void testNoVictoryOnlyHeavyDead() {
        CountingListener l = new CountingListener();
        GameSession s = newSession(l);
        damageHeavy(s, Integer.MAX_VALUE);
        s.tick(W, H);
        assertNull(s.getHeavy(), "heavy should be removed once dead");
        assertNotNull(s.getPatrol(), "patrol should still be alive");
        assertEquals(GameState.PLAYING, s.getState());
        assertEquals(0, l.victories,
                "killing only the heavy robot must NOT trigger victory");
    }

    @Test
    @DisplayName("Victory triggers once both enemies are defeated")
    void testVictoryWhenBothDefeated() {
        CountingListener l = new CountingListener();
        GameSession s = newSession(l);
        damagePatrol(s, Integer.MAX_VALUE);
        s.tick(W, H);
        damageHeavy(s, Integer.MAX_VALUE);
        s.tick(W, H);
        assertEquals(GameState.VICTORY, s.getState());
        assertEquals(1, l.victories, "victory should fire exactly once");
        assertTrue(l.lastVictoryScore > 0,
                "final score should be positive after both kills");
    }

    @Test
    @DisplayName("Victory cannot trigger more than once")
    void testVictoryOnceOnly() {
        CountingListener l = new CountingListener();
        GameSession s = newSession(l);
        damagePatrol(s, Integer.MAX_VALUE);
        damageHeavy(s, Integer.MAX_VALUE);
        s.tick(W, H); // both dead -> victory
        for (int i = 0; i < 30; i++) {
            s.tick(W, H); // further frames must not re-fire victory
        }
        assertEquals(1, l.victories, "victory callback must fire only once");
        assertEquals(GameState.VICTORY, s.getState());
    }

    @Test
    @DisplayName("Gameplay updates stop after victory (enemies cannot act)")
    void testNoUpdatesAfterVictory() {
        GameSession s = newSession();
        damagePatrol(s, Integer.MAX_VALUE);
        damageHeavy(s, Integer.MAX_VALUE);
        s.tick(W, H); // -> victory
        int scoreAfterWin = s.getScore();
        // Even a huge burst of damage to the (now removed) player is ignored
        // because tick() short-circuits outside PLAYING.
        s.tick(W, H);
        s.tick(W, H);
        assertEquals(GameState.VICTORY, s.getState());
        assertEquals(scoreAfterWin, s.getScore(), "score is frozen after victory");
    }

    // ------------------------------------------------------------------
    // Defeat
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Defeat triggers when player health reaches zero")
    void testDefeatAtZeroHealth() {
        CountingListener l = new CountingListener();
        GameSession s = newSession(l);
        s.getPlayer().takeDamage(Player.MAX_HEALTH); // exactly to 0
        s.tick(W, H);
        assertEquals(0, s.getPlayer().getHealth());
        assertEquals(GameState.GAME_OVER, s.getState());
        assertEquals(1, l.gameOvers, "defeat should fire once");
    }

    @Test
    @DisplayName("Overkill clamps health to zero and still triggers defeat")
    void testDefeatBelowZeroClamps() {
        CountingListener l = new CountingListener();
        GameSession s = newSession(l);
        s.getPlayer().takeDamage(Player.MAX_HEALTH + 500); // way past zero
        s.tick(W, H);
        assertEquals(0, s.getPlayer().getHealth(),
                "health must never go negative, even on overkill");
        assertEquals(GameState.GAME_OVER, s.getState());
        assertEquals(1, l.gameOvers);
    }

    @Test
    @DisplayName("Defeat blocks further gameplay actions")
    void testDefeatBlocksActions() {
        GameSession s = newSession();
        s.getPlayer().takeDamage(Player.MAX_HEALTH);
        s.tick(W, H); // -> game over
        // tryFire and reload must be no-ops now that we are not PLAYING.
        assertNull(s.tryFire(), "cannot fire after defeat");
        s.reload();
        assertFalse(s.getPlayer().isReloading(),
                "cannot reload after defeat");
    }

    @Test
    @DisplayName("Defeat cannot trigger more than once")
    void testDefeatOnceOnly() {
        CountingListener l = new CountingListener();
        GameSession s = newSession(l);
        s.getPlayer().takeDamage(Player.MAX_HEALTH);
        s.tick(W, H); // -> game over
        for (int i = 0; i < 30; i++) {
            s.tick(W, H);
        }
        assertEquals(1, l.gameOvers, "defeat callback must fire only once");
        assertEquals(GameState.GAME_OVER, s.getState());
    }

    // ------------------------------------------------------------------
    // Restart
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Restart restores the player's starting health")
    void testRestartHealth() {
        GameSession s = newSession();
        s.getPlayer().takeDamage(60);
        assertTrue(s.getPlayer().getHealth() < Player.MAX_HEALTH);
        s.restart();
        s.tick(W, H);
        assertEquals(Player.MAX_HEALTH, s.getPlayer().getHealth());
    }

    @Test
    @DisplayName("Restart re-spawns the player inside the safe zone")
    void testRestartPosition() {
        GameSession s = newSession();
        // Move the player far from spawn first.
        s.setMovement(false, false, false, true);
        for (int i = 0; i < 40; i++) {
            s.tick(W, H);
        }
        s.setMovement(false, false, false, false);
        s.restart();
        s.tick(W, H);
        assertTrue(s.isPlayerPlaced(),
                "player should be re-placed after one tick");
        Rectangle interior = SafeZone.interiorPixels(W, H);
        assertTrue(interior.contains(s.getPlayer().getBounds()),
                "after restart the player sits inside the safe zone");
    }

    @Test
    @DisplayName("Restart restores magazine and reserve ammunition")
    void testRestartAmmo() {
        GameSession s = newSession();
        s.getPlayer().setAmmoForTest(3, 5);
        s.restart();
        assertEquals(Player.MAGAZINE_CAPACITY, s.getPlayer().getMagazine());
        assertEquals(Player.STARTING_RESERVE, s.getPlayer().getReserve());
    }

    @Test
    @DisplayName("Restart resets the score")
    void testRestartScore() {
        GameSession s = newSession();
        damageHeavy(s, Integer.MAX_VALUE);
        s.tick(W, H);
        assertTrue(s.getScore() > 0, "score should rise after a kill");
        s.restart();
        assertEquals(0, s.getScore(), "restart zeroes the score");
    }

    @Test
    @DisplayName("Restart restores both enemies at full health")
    void testRestartEnemies() {
        GameSession s = newSession();
        damagePatrol(s, Integer.MAX_VALUE);
        s.tick(W, H);
        damageHeavy(s, 20);
        s.tick(W, H);
        assertNull(s.getPatrol(), "patrol was destroyed before restart");
        s.restart();
        s.tick(W, H);
        assertNotNull(s.getPatrol(), "patrol restored after restart");
        assertNotNull(s.getHeavy(), "heavy restored after restart");
        assertEquals(Enemy.MAX_HEALTH, s.getPatrol().getHealth());
        assertEquals(HeavyChasingEnemy.MAX_HEALTH, s.getHeavy().getHealth());
    }

    @Test
    @DisplayName("Restart clears all bullets and projectiles")
    void testRestartClearsBullets() {
        GameSession s = newSession();
        // Fire some player bullets into the field (outside the safe zone so the
        // shot is allowed) to guarantee at least one live projectile exists.
        double[] sc = SafeZone.spawnCenter(W, H);
        s.getPlayer().setPositionCenter(W * 0.8, H * 0.5);
        s.setAimTarget(sc[0], sc[1]); // aim somewhere; range is 300px
        s.tryFire();
        assertFalse(s.getBullets().isEmpty(),
                "there should be a live bullet before restart");
        s.restart();
        assertTrue(s.getBullets().isEmpty(), "restart clears every bullet");
    }

    @Test
    @DisplayName("Restart clears the inventory and temporary upgrades")
    void testRestartClearsInventory() {
        GameSession s = newSession();
        s.collectUpgrade("SUPPRESSED_BARREL");
        assertTrue(s.getInventory().has("SUPPRESSED_BARREL"));
        assertEquals(1.5, s.getInventory().getDamageMultiplier(), 0.0001);
        s.restart();
        assertEquals(0, s.getInventory().size(), "inventory emptied on restart");
        assertFalse(s.getInventory().has("SUPPRESSED_BARREL"));
        assertEquals(1.0, s.getInventory().getDamageMultiplier(), 0.0001);
    }

    @Test
    @DisplayName("Restart resets reload and cooldown states")
    void testRestartResetsReloadCooldown() {
        GameSession s = newSession();
        s.getPlayer().setAmmoForTest(5, 48);
        s.reload();
        assertTrue(s.getPlayer().isReloading(), "reload started before restart");
        s.restart();
        assertFalse(s.getPlayer().isReloading(), "reload cleared on restart");
        assertEquals(0, s.getPlayer().getReloadFrames());
        assertEquals(0, s.getPlayer().getFireCooldown());
        assertEquals(0, s.getPlayer().getDamageCooldown());
    }

    @Test
    @DisplayName("Restart returns the game state to PLAYING")
    void testRestartReturnsToPlaying() {
        CountingListener l = new CountingListener();
        GameSession s = newSession(l);
        damagePatrol(s, Integer.MAX_VALUE);
        damageHeavy(s, Integer.MAX_VALUE);
        s.tick(W, H); // -> victory
        assertEquals(GameState.VICTORY, s.getState());
        int victoriesBeforeRestart = l.victories; // one victory already fired
        s.restart();
        assertEquals(GameState.PLAYING, s.getState());
        // A fresh loop of ticks must not re-fire victory from the prior run: the
        // count must stay exactly where it was when the game ended.
        for (int i = 0; i < 5; i++) {
            s.tick(W, H);
        }
        assertEquals(victoriesBeforeRestart, l.victories,
                "restart must not trigger a new victory; enemies are alive again");
        // The restarted game is genuinely fresh: both enemies are back.
        assertNotNull(s.getPatrol());
        assertNotNull(s.getHeavy());
    }

    @Test
    @DisplayName("Restart from game over yields a fully playable fresh game")
    void testRestartFromDefeatPlayable() {
        GameSession s = newSession();
        s.getPlayer().takeDamage(Player.MAX_HEALTH);
        s.tick(W, H); // -> game over
        s.restart();
        s.tick(W, H);
        assertEquals(GameState.PLAYING, s.getState());
        // Player can act again now that it is playing.
        assertNotNull(s.getPlayer());
        assertTrue(s.getPlayer().getHealth() > 0);
    }

    // ------------------------------------------------------------------
    // Game state machine
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Gameplay actions are blocked in VICTORY")
    void testActionsBlockedInVictory() {
        GameSession s = newSession();
        // Get the player out of the safe zone and prove firing works while PLAYING.
        s.getPlayer().setPositionCenter(W * 0.8, H * 0.5);
        assertNotNull(s.tryFire(), "should be able to fire while playing");
        damagePatrol(s, Integer.MAX_VALUE);
        damageHeavy(s, Integer.MAX_VALUE);
        s.tick(W, H); // -> victory
        assertEquals(GameState.VICTORY, s.getState());
        assertNull(s.tryFire(), "firing is blocked in VICTORY");
        s.reload();
        assertFalse(s.getPlayer().isReloading(), "reloading blocked in VICTORY");
    }

    @Test
    @DisplayName("Gameplay actions are blocked in GAME_OVER")
    void testActionsBlockedInGameOver() {
        GameSession s = newSession();
        s.getPlayer().takeDamage(Player.MAX_HEALTH);
        s.tick(W, H); // -> game over
        assertEquals(GameState.GAME_OVER, s.getState());
        s.getPlayer().setPositionCenter(W * 0.8, H * 0.5); // clear of safe zone
        assertNull(s.tryFire(), "firing is blocked in GAME_OVER");
    }

    @Test
    @DisplayName("Victory and defeat are mutually exclusive")
    void testVictoryDefeatMutuallyExclusive() {
        CountingListener l = new CountingListener();
        GameSession s = newSession(l);
        // Kill both enemies AND the player on the same frame: defeat is checked
        // first, so the game must end as GAME_OVER and never also VICTORY.
        s.getPlayer().takeDamage(Player.MAX_HEALTH);
        damagePatrol(s, Integer.MAX_VALUE);
        damageHeavy(s, Integer.MAX_VALUE);
        s.tick(W, H);
        assertEquals(GameState.GAME_OVER, s.getState());
        assertEquals(1, l.gameOvers);
        assertEquals(0, l.victories,
                "a frame that ends the game as a loss must not also report a win");
        // And it can never flip to victory later.
        for (int i = 0; i < 10; i++) {
            s.tick(W, H);
        }
        assertEquals(GameState.GAME_OVER, s.getState());
        assertEquals(0, l.victories);
    }

    @Test
    @DisplayName("A finished game loop stays finished (no lingering updates)")
    void testEndedGameStaysEnded() {
        GameSession s = newSession();
        s.getPlayer().takeDamage(Player.MAX_HEALTH);
        s.tick(W, H); // game over
        GameState after = s.getState();
        // Simulate the loop continuing to run after the panel stopped it: state
        // must remain terminal and unchanged.
        for (int i = 0; i < 50; i++) {
            s.tick(W, H);
        }
        assertEquals(after, s.getState(), "ended game must not change state again");
        assertEquals(GameState.GAME_OVER, s.getState());
    }

    @Test
    @DisplayName("tick() before the field has a size does not place entities")
    void testTickWithZeroSizeIsNoOp() {
        CountingListener l = new CountingListener();
        GameSession s = new GameSession(0, 0, l);
        s.tick(0, 0);
        assertEquals(GameState.PLAYING, s.getState(),
                "zero-size frames must not advance or end the game");
        assertEquals(0, l.victories);
        assertEquals(0, l.gameOvers);
    }
}
