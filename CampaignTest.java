import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Rectangle;
import java.util.ArrayList;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * CampaignTest class
 *
 * Headless JUnit coverage for the three-level campaign: per-level configuration
 * (names, sizes, enemy counts, sprite scales), safe-zone / spawn placement rules
 * (enemies never inside the safe zone, heavy robots never beside it), level
 * completion + progression, the Level-3 bunker objective, defeat priority, the
 * cross-level carry-over, "any level selectable" independence, and the camera /
 * world-coordinate model.
 *
 * These tests never open a JFrame: they drive {@link LevelConfig},
 * {@link GameSession} and {@link CampaignProgress} directly, mirroring how the
 * existing victory/defeat tests exercise the engine.
 *
 * @author Purdue CS
 * @version April 10, 2026
 */

class CampaignTest {

    // Fixed viewport used to drive camera-based sessions.
    private static final int VIEW_W = 960;
    private static final int VIEW_H = 640;

    // A small counting listener that records which terminal events fired.
    private static final class Spy implements GameResultListener {
        int victory;
        int gameOver;
        int levelComplete;
        int completedLevel;

        @Override
        public void onVictory(int score) {
            victory++;
        }

        @Override
        public void onGameOver(int score) {
            gameOver++;
        }

        @Override
        public void onLevelComplete(int levelNumber, int score) {
            levelComplete++;
            completedLevel = levelNumber;
        }
    }

    private static GameSession sessionAt(int level, CampaignProgress carry) {
        Spy spy = new Spy();
        GameSession s = new GameSession(LevelConfig.campaign(level), carry,
                VIEW_W, VIEW_H, spy);
        // One tick to place the player and entities in the world.
        s.tick(VIEW_W, VIEW_H);
        return s;
    }

    // Kill every enemy currently alive (both rosters), no rendering involved.
    private static void killAllEnemies(GameSession s) {
        for (Enemy e : s.getPatrols()) {
            while (!e.isDead()) {
                e.takeDamage(Enemy.MAX_HEALTH);
            }
        }
        for (HeavyChasingEnemy h : s.getHeavies()) {
            while (!h.isDead()) {
                h.takeDamage(HeavyChasingEnemy.MAX_HEALTH);
            }
        }
    }

    // ------------------------------------------------------------------
    // Level configuration
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Levels 1-3 have the specified names, terrain and increasing size")
    void levelConfigsAreProgressive() {
        LevelConfig l1 = LevelConfig.campaign(1);
        LevelConfig l2 = LevelConfig.campaign(2);
        LevelConfig l3 = LevelConfig.campaign(3);

        assertEquals(1, l1.number());
        assertEquals(2, l2.number());
        assertEquals(3, l3.number());
        assertEquals("Battlefield Outskirts", l1.name());
        assertEquals("Desert Stronghold", l2.name());
        assertEquals("Enemy Headquarters", l3.name());

        assertEquals(LevelConfig.Terrain.BATTLEFIELD, l1.terrain());
        assertEquals(LevelConfig.Terrain.DESERT, l2.terrain());
        assertEquals(LevelConfig.Terrain.HEADQUARTERS, l3.terrain());

        // Each level is strictly larger (both area and each dimension).
        assertTrue(l2.worldW() > l1.worldW() && l2.worldH() > l1.worldH());
        assertTrue(l3.worldW() > l2.worldW() && l3.worldH() > l2.worldH());

        // Sprite scales shrink on the bigger maps (player), preserving aspect.
        assertTrue(l1.playerScale() >= l2.playerScale());
        assertTrue(l2.playerScale() >= l3.playerScale());
    }

    @Test
    @DisplayName("Each level has the specified patrol / heavy counts")
    void enemyCountsMatchSpec() {
        LevelConfig l1 = LevelConfig.campaign(1);
        LevelConfig l2 = LevelConfig.campaign(2);
        LevelConfig l3 = LevelConfig.campaign(3);

        assertEquals(1, l1.heavyCount(), "L1: 1 heavy");
        assertEquals(3, l1.patrolCount(), "L1: 3 patrols");
        assertEquals(2, l2.heavyCount(), "L2: 2 heavies");
        assertEquals(5, l2.patrolCount(), "L2: 5 patrols");
        assertEquals(3, l3.heavyCount(), "L3: 3 heavies");
        assertEquals(7, l3.patrolCount(), "L3: 7 patrols");

        assertEquals(4, l1.totalEnemyCount());
        assertEquals(7, l2.totalEnemyCount());
        assertEquals(10, l3.totalEnemyCount());
    }

    @Test
    @DisplayName("Only Level 3 carries the final bunker objective")
    void bunkerOnlyOnFinalLevel() {
        assertFalse(LevelConfig.campaign(1).hasBunker());
        assertFalse(LevelConfig.campaign(2).hasBunker());
        LevelConfig l3 = LevelConfig.campaign(3);
        assertTrue(l3.hasBunker());
        assertNotNull(l3.bunker());
        // Bunker sits in the top-right, far from the bottom-left spawn.
        Rectangle b = l3.bunker();
        double[] spawn = l3.spawnCenter();
        assertTrue(b.x > l3.worldW() * 0.5);
        assertTrue(spawn[0] < l3.worldW() * 0.5 && spawn[1] > l3.worldH() * 0.5);
    }

    // ------------------------------------------------------------------
    // Placement safety rules
    // ------------------------------------------------------------------

    @Test
    @DisplayName("No enemy spawns inside its level's safe zone")
    void noEnemyInsideSafeZone() {
        for (int lvl = 1; lvl <= 3; lvl++) {
            LevelConfig c = LevelConfig.campaign(lvl);
            for (double[] p : c.patrolCenters()) {
                assertFalse(c.isInsideSafeZone(p[0], p[1]),
                        "L" + lvl + " patrol inside safe zone at " + p[0] + "," + p[1]);
            }
            for (double[] h : c.heavyCenters()) {
                assertFalse(c.isInsideSafeZone(h[0], h[1]),
                        "L" + lvl + " heavy inside safe zone at " + h[0] + "," + h[1]);
            }
        }
    }

    @Test
    @DisplayName("Heavy robots never spawn right beside the safe zone")
    void heaviesKeepDistanceFromSafeZone() {
        for (int lvl = 1; lvl <= 3; lvl++) {
            LevelConfig c = LevelConfig.campaign(lvl);
            // At least several hundred world-pixels from the fenced zone.
            assertTrue(c.minHeavyDistanceToSafeZone() > 200.0,
                    "L" + lvl + " heavy too close to safe zone: "
                            + c.minHeavyDistanceToSafeZone());
        }
    }

    @Test
    @DisplayName("Player spawn point is inside the safe zone interior")
    void spawnInsideSafeZone() {
        for (int lvl = 1; lvl <= 3; lvl++) {
            LevelConfig c = LevelConfig.campaign(lvl);
            double[] spawn = c.spawnCenter();
            assertTrue(c.isInsideSafeZone(spawn[0], spawn[1]),
                    "L" + lvl + " spawn not inside safe zone");
        }
    }

    // ------------------------------------------------------------------
    // Level completion + progression
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Clearing a non-final level fires LEVEL_COMPLETE exactly once")
    void clearingLevel1CompletesOnce() {
        Spy spy = new Spy();
        GameSession s = new GameSession(LevelConfig.campaign(1), null, VIEW_W,
                VIEW_H, spy);
        s.tick(VIEW_W, VIEW_H);

        killAllEnemies(s);
        s.tick(VIEW_W, VIEW_H);

        assertEquals(GameState.LEVEL_COMPLETE, s.getState());
        assertEquals(0, s.enemiesRemaining());
        assertEquals(1, spy.levelComplete);
        assertEquals(1, spy.completedLevel);
        assertEquals(0, spy.victory);

        // Further ticks do not re-fire the event or change the state.
        s.tick(VIEW_W, VIEW_H);
        s.tick(VIEW_W, VIEW_H);
        assertEquals(1, spy.levelComplete);
        assertEquals(GameState.LEVEL_COMPLETE, s.getState());
    }

    @Test
    @DisplayName("Defeating some but not all enemies does NOT complete the level")
    void partialClearDoesNotComplete() {
        GameSession s = sessionAt(1, null);
        ArrayList<Enemy> before = s.getPatrols();
        // Kill just one enemy, leave the rest alive.
        Enemy one = before.get(0);
        while (!one.isDead()) {
            one.takeDamage(Enemy.MAX_HEALTH);
        }
        s.tick(VIEW_W, VIEW_H);

        assertTrue(s.enemiesRemaining() > 0);
        assertEquals(GameState.PLAYING, s.getState());
    }

    @Test
    @DisplayName("Final level needs all enemies dead AND the bunker reached")
    void finalLevelRequiresBunker() {
        Spy spy = new Spy();
        GameSession s = new GameSession(LevelConfig.campaign(3), null, VIEW_W,
                VIEW_H, spy);
        s.tick(VIEW_W, VIEW_H);

        // Wipe the roster but keep the player at the safe-zone spawn.
        killAllEnemies(s);
        s.tick(VIEW_W, VIEW_H);

        assertEquals(0, s.enemiesRemaining());
        // Enemies gone but bunker not reached -> still playing (objective).
        assertEquals(GameState.PLAYING, s.getState());
        assertEquals(0, spy.victory);

        // Now step the player onto the bunker pad and advance.
        Rectangle bunker = s.getLevelConfig().bunker();
        s.getPlayer().setPositionCenter(bunker.x + bunker.width / 2.0,
                bunker.y + bunker.height / 2.0);
        s.tick(VIEW_W, VIEW_H);

        assertTrue(s.atBunker());
        assertEquals(GameState.VICTORY, s.getState());
        assertEquals(1, spy.victory);
    }

    @Test
    @DisplayName("Reaching the bunker before clearing all enemies is not a win")
    void bunkerBeforeClearIsNotVictory() {
        GameSession s = sessionAt(3, null);
        Rectangle bunker = s.getLevelConfig().bunker();
        s.getPlayer().setPositionCenter(bunker.x + bunker.width / 2.0,
                bunker.y + bunker.height / 2.0);
        s.tick(VIEW_W, VIEW_H);

        assertTrue(s.enemiesRemaining() > 0);
        assertTrue(s.atBunker());
        assertEquals(GameState.PLAYING, s.getState());
    }

    @Test
    @DisplayName("Player death always ends in defeat, even on the final level")
    void defeatHasPriorityOnFinalLevel() {
        Spy spy = new Spy();
        GameSession s = new GameSession(LevelConfig.campaign(3), null, VIEW_W,
                VIEW_H, spy);
        s.tick(VIEW_W, VIEW_H);
        killAllEnemies(s);

        // Kill the player too; defeat must win over any completion. (setHealth
        // bypasses the per-frame damage cooldown that takeDamage enforces.)
        s.getPlayer().setHealth(0);
        s.tick(VIEW_W, VIEW_H);

        assertEquals(GameState.GAME_OVER, s.getState());
        assertEquals(1, spy.gameOver);
        assertEquals(0, spy.victory);
        assertEquals(0, spy.levelComplete);
    }

    // ------------------------------------------------------------------
    // Carry-over between levels
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Health / ammo / score carry into the next level via progress")
    void statsCarryAcrossLevels() {
        GameSession l1 = sessionAt(1, null);
        // Damage the player and burn a little ammo so the snapshot is non-default.
        l1.getPlayer().takeDamage(37);
        l1.getPlayer().setAmmoForTest(4, 20);
        // Score for clearing.
        killAllEnemies(l1);
        l1.tick(VIEW_W, VIEW_H);

        CampaignProgress carry = new CampaignProgress();
        l1.snapshotInto(carry, 1);
        int scoreAfterL1 = carry.getScore();
        int healthAfterL1 = carry.getHealth();

        // Start level 2 seeded from that carry.
        GameSession l2 = sessionAt(2, carry);

        assertEquals(scoreAfterL1, l2.getScore());
        assertEquals(healthAfterL1, l2.getPlayer().getHealth());
        assertEquals(4, l2.getPlayer().getMagazine());
        assertEquals(20, l2.getPlayer().getReserve());
        // A fresh level has its full roster again.
        assertEquals(LevelConfig.campaign(2).totalEnemyCount(),
                l2.enemiesRemaining());
    }

    @Test
    @DisplayName("Completed levels are tracked and the pointer advances")
    void completedLevelsAreTracked() {
        CampaignProgress p = new CampaignProgress();
        assertFalse(p.isCompleted(1));
        GameSession l1 = sessionAt(1, p);
        killAllEnemies(l1);
        l1.tick(VIEW_W, VIEW_H);
        l1.snapshotInto(p, 1);

        assertTrue(p.isCompleted(1));
        assertEquals(2, p.getCurrentLevel());
        assertFalse(p.isCompleted(2));
    }

    // ------------------------------------------------------------------
    // Level-selection independence
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Any level can be started fresh without finishing earlier ones")
    void anyLevelSelectable() {
        // Start directly at level 3 with no prior progress at all.
        GameSession s = sessionAt(3, null);
        assertEquals(LevelConfig.campaign(3).totalEnemyCount(),
                s.enemiesRemaining());
        assertEquals(GameState.PLAYING, s.getState());
        // A fresh start has full health and a loaded weapon.
        assertEquals(Player.MAX_HEALTH, s.getPlayer().getHealth());
        assertEquals(Player.MAGAZINE_CAPACITY, s.getPlayer().getMagazine());
        assertEquals(0, s.getScore());
    }

    @Test
    @DisplayName("Restarting a level rebuilds its full enemy roster")
    void restartRebuildsRoster() {
        GameSession s = sessionAt(2, null);
        killAllEnemies(s);
        s.tick(VIEW_W, VIEW_H);
        assertEquals(0, s.enemiesRemaining());

        s.restart();
        s.tick(VIEW_W, VIEW_H);
        assertEquals(LevelConfig.campaign(2).totalEnemyCount(),
                s.enemiesRemaining());
        assertEquals(GameState.PLAYING, s.getState());
    }

    // ------------------------------------------------------------------
    // Camera / world coordinates
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Camera centres on the player but never leaves the map edges")
    void cameraStopsAtMapEdges() {
        GameSession s = sessionAt(1, null);
        LevelConfig c = s.getLevelConfig();

        // Near the left/top edge: camera is clamped to 0.
        s.getPlayer().setPositionCenter(40, 40);
        s.tick(VIEW_W, VIEW_H);
        assertEquals(0.0, s.getCamX());
        assertEquals(0.0, s.getCamY());

        // Past the right/bottom edge: camera is clamped to (world - viewport).
        s.getPlayer().setPositionCenter(c.worldW() - 10, c.worldH() - 10);
        s.tick(VIEW_W, VIEW_H);
        assertEquals(c.worldW() - VIEW_W, s.getCamX(), 0.001);
        assertEquals(c.worldH() - VIEW_H, s.getCamY(), 0.001);

        // Mid-map: camera keeps the player roughly centred.
        double midX = c.worldW() / 2.0;
        double midY = c.worldH() / 2.0;
        s.getPlayer().setPositionCenter(midX, midY);
        s.tick(VIEW_W, VIEW_H);
        assertEquals(midX - VIEW_W / 2.0, s.getCamX(), 1.0);
        assertEquals(midY - VIEW_H / 2.0, s.getCamY(), 1.0);
    }

    @Test
    @DisplayName("Screen points convert to world points by adding the camera")
    void screenToWorldConversion() {
        GameSession s = sessionAt(1, null);
        // Park the camera away from the origin first.
        s.getPlayer().setPositionCenter(1500, 900);
        s.tick(VIEW_W, VIEW_H);
        assertTrue(s.getCamX() > 0);

        // A screen point maps to that point plus the camera offset.
        assertEquals(s.getCamX() + 100.0, s.screenToWorldX(100.0), 0.001);
        assertEquals(s.getCamY() + 50.0, s.screenToWorldY(50.0), 0.001);
    }

    @Test
    @DisplayName("Legacy single battlefield has no camera offset (world == view)")
    void legacyPathHasNoCamera() {
        GameSession legacy = new GameSession(VIEW_W, VIEW_H, new Spy());
        legacy.tick(VIEW_W, VIEW_H);
        assertFalse(legacy.isCampaign());
        assertEquals(0.0, legacy.getCamX());
        assertEquals(0.0, legacy.getCamY());
        assertEquals(VIEW_W, legacy.worldWidth());
        assertEquals(VIEW_H, legacy.worldHeight());
    }

    @Test
    @DisplayName("World dimensions of a campaign session match its config")
    void worldSizeMatchesConfig() {
        GameSession s = sessionAt(1, null);
        LevelConfig c = s.getLevelConfig();
        assertEquals(c.worldW(), s.worldWidth());
        assertEquals(c.worldH(), s.worldHeight());
    }

    // ------------------------------------------------------------------
    // Weapon arsenal / crates / RPG explosion (the multi-weapon twist)
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Pressing E near a crate unlocks that weapon (then it can equip)")
    void interactUnlocksCrateWeapon() {
        GameSession s = sessionAt(1, null);
        Player p = s.getPlayer();
        // Fresh level: only the pistol is unlocked and equipped.
        assertEquals(WeaponType.PISTOL, p.getEquipped());
        assertFalse(p.isWeaponUnlocked(WeaponType.SMG));

        // Walk the player onto the first (SMG) crate and interact.
        WeaponCrate smg = s.getCrates().get(0);
        assertEquals(WeaponType.SMG, smg.getWeapon());
        p.setPositionCenter(smg.getCenterX(), smg.getCenterY());
        assertTrue(s.nearUncollectedCrate());
        assertTrue(s.interact());

        // The crate is consumed and the SMG unlocked, but the pistol stays in
        // hand until the player explicitly switches.
        assertTrue(smg.isCollected());
        assertTrue(p.isWeaponUnlocked(WeaponType.SMG));
        assertEquals(WeaponType.PISTOL, p.getEquipped());
        assertTrue(s.switchWeapon(WeaponType.SMG));
        assertEquals(WeaponType.SMG, p.getEquipped());
    }

    @Test
    @DisplayName("A locked weapon cannot be equipped; an unlocked one can")
    void switchWeaponRespectsUnlockState() {
        GameSession s = sessionAt(1, null);
        Player p = s.getPlayer();
        // RPG is locked at the start, so switching must be refused and the
        // pistol must remain equipped (never unequipped / no crash).
        assertFalse(s.switchWeapon(WeaponType.RPG));
        assertEquals(WeaponType.PISTOL, p.getEquipped());

        // Unlocking the RPG via its crate makes the switch succeed.
        WeaponCrate rpg = s.getCrates().get(1);
        assertEquals(WeaponType.RPG, rpg.getWeapon());
        p.setPositionCenter(rpg.getCenterX(), rpg.getCenterY());
        assertTrue(s.interact());
        assertTrue(s.switchWeapon(WeaponType.RPG));
        assertEquals(WeaponType.RPG, p.getEquipped());
    }

    @Test
    @DisplayName("Re-collecting an owned crate neither duplicates ammo nor re-equips")
    void duplicateCrateDoesNotInflateAmmo() {
        GameSession s = sessionAt(1, null);
        Player p = s.getPlayer();
        WeaponCrate smg = s.getCrates().get(0);
        p.setPositionCenter(smg.getCenterX(), smg.getCenterY());

        // First pickup unlocks the SMG and loads a fresh starting magazine/reserve.
        assertTrue(s.interact());
        int reserveAfterFirst = p.getReserveFor(WeaponType.SMG);
        assertEquals(WeaponType.SMG.magazineCapacity, p.getMagazineFor(WeaponType.SMG));

        // A second collectWeapon on the same owned weapon is a no-op: ammo is
        // preserved (not reset, not added).
        p.collectWeapon(WeaponType.SMG);
        assertEquals(reserveAfterFirst, p.getReserveFor(WeaponType.SMG));
        assertEquals(WeaponType.SMG.magazineCapacity, p.getMagazineFor(WeaponType.SMG));
    }

    @Test
    @DisplayName("RPG detonation damages enemies in the blast and spares the player")
    void rpgDetonationAppliesAreaDamage() {
        GameSession s = sessionAt(1, null);
        Player p = s.getPlayer();
        int playerHealthBefore = p.getHealth();

        // Pick the nearest living patrol as a blast target.
        Enemy target = null;
        for (Enemy e : s.getPatrols()) {
            if (!e.isDead()) {
                target = e;
                break;
            }
        }
        assertNotNull(target);

        // Detonate exactly on the target's centre: it takes the RPG blast damage.
        double tx = target.getCenterX();
        double ty = target.getCenterY();
        int healthBefore = target.getHealth();
        s.detonateCampaign(tx, ty);
        assertTrue(target.getHealth() < healthBefore);

        // The blast spawned a visual explosion and never harmed the player.
        assertFalse(s.getExplosions().isEmpty());
        assertEquals(playerHealthBefore, p.getHealth());

        // A detonation far off-map damages nobody and leaves everyone's health.
        GameSession s2 = sessionAt(1, null);
        java.util.ArrayList<Integer> before = new java.util.ArrayList<>();
        for (Enemy e : s2.getPatrols()) {
            before.add(e.getHealth());
        }
        s2.detonateCampaign(s2.worldWidth() + 5000.0, s2.worldHeight() + 5000.0);
        java.util.ArrayList<Integer> after = new java.util.ArrayList<>();
        for (Enemy e : s2.getPatrols()) {
            after.add(e.getHealth());
        }
        assertEquals(before, after);
    }

    @Test
    @DisplayName("An RPG projectile is flagged as a rocket; a pistol round is not")
    void rpgFiresRocketBullet() {
        GameSession s = sessionAt(1, null);
        Player p = s.getPlayer();

        // A plain pistol shot is not a rocket.
        p.setPositionCenter(s.worldWidth() / 2.0, s.worldHeight() / 2.0);
        p.setAimTarget(p.getCenterX() + 100.0, p.getCenterY());
        Bullet pistolShot = s.tryFire();
        assertNotNull(pistolShot);
        assertFalse(pistolShot.isRocket());

        // Unlock + equip the RPG; its shot is a rocket.
        WeaponCrate rpg = s.getCrates().get(1);
        p.setPositionCenter(rpg.getCenterX(), rpg.getCenterY());
        assertTrue(s.interact());
        assertTrue(s.switchWeapon(WeaponType.RPG));
        // Move off the crate onto open world, aim, and tick out the cooldown.
        p.setPositionCenter(s.worldWidth() / 2.0, s.worldHeight() / 2.0);
        Bullet rocketShot = null;
        for (int i = 0; i < 200 && rocketShot == null; i++) {
            p.setAimTarget(p.getCenterX() + 100.0, p.getCenterY());
            rocketShot = s.tryFire();
            s.tick(VIEW_W, VIEW_H);
        }
        assertNotNull(rocketShot);
        assertTrue(rocketShot.isRocket());
    }
}
