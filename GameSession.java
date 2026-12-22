import java.awt.Rectangle;
import java.util.ArrayList;

/**
 * GameSession class
 *
 * The headless heart of the game: it owns the player, the enemies, the bullets,
 * the obstacles, the score, the inventory, the camera, and — most importantly —
 * the single {@link GameState} that decides what may happen each frame. It has
 * NO Swing / Graphics2D dependencies, so the entire rule set (victory / defeat /
 * restart, plus the new three-level campaign progression, level completion and
 * camera) can be exercised by plain JUnit tests (no JFrame, no GamePanel).
 *
 * Two modes share this class:
 *
 *  - LEGACY single battlefield ({@code new GameSession(w, h, listener)}): the
 *    original one-patrol / one-heavy battlefield, unchanged. Here the world IS
 *    the viewport (no camera), and victory fires when both enemies are gone.
 *    Every existing test depends on this path behaving exactly as before.
 *
 *  - CAMPAIGN level ({@code new GameSession(config, carry, viewW, viewH, lis)}):
 *    a hand-authored {@link LevelConfig} whose WORLD is larger than the fixed
 *    viewport. The simulation runs in WORLD coordinates; the camera follows the
 *    player (clamped to the map) purely for rendering, and the view converts
 *    mouse screen points back to world points before aiming. Clearing every
 *    enemy finishes the level (LEVEL_COMPLETE on a non-final level, VICTORY on
 *    the final level once the bunker is also reached), and the player's health /
 *    ammo / score / inventory carry into the next level.
 *
 * @author Purdue CS
 * @version April 10, 2026
 */

class GameSession {

    // --- Single-battlefield layout (reused verbatim from the old GamePanel) ---
    // Patrol soldier: spawn (x=0.68, y=0.18), vertical patrol 0.10 - 0.70, speed 2.0.
    private static final double PATROL_SPAWN_X = 0.68;
    private static final double PATROL_SPAWN_Y = 0.18;
    private static final double PATROL_MIN_Y = 0.10;
    private static final double PATROL_MAX_Y = 0.70;
    private static final double PATROL_SPEED = 2.0;
    // Heavy chasing soldier spawns in clear ground on the left.
    private static final double HEAVY_SPAWN_X = 0.10;
    private static final double HEAVY_SPAWN_Y = 0.20;
    // Player initial top-left before it is re-centred in the safe zone.
    private static final double PLAYER_START_X = 100;
    private static final double PLAYER_START_Y = 100;

    // Points awarded for each defeat (shown on the victory / game-over screens).
    public static final int PATROL_SCORE = 100;
    public static final int HEAVY_SCORE = 500;

    // --- Owned entities ---
    private Player player;
    private Enemy patrol;            // null once defeated (legacy) / first patrol
    private HeavyChasingEnemy heavy; // null once defeated (legacy) / first heavy
    private final ArrayList<Bullet> bullets = new ArrayList<>();

    // Solid world (rebuilt once; identical between restarts).
    private final ArrayList<Obstacle> obstacles;
    private final ArrayList<Obstacle> enemyObstacles;

    // Per-run bookkeeping.
    private int score = 0;
    private final Inventory inventory = new Inventory();
    private GameState state = GameState.PLAYING;

    // Has the player been placed at the safe-zone center for the current size?
    // Reset to false on restart() so the player re-spawns fresh.
    private boolean playerPlaced = false;

    // The view is notified exactly once, when the game first ends.
    private GameResultListener listener;

    // Most recent real viewport size (0 until the panel has a size).
    private int fieldW = 0;
    private int fieldH = 0;

    // ------------------------------------------------------------------
    // Campaign-only state (unused / default in the legacy path)
    // ------------------------------------------------------------------
    private final boolean campaign;
    private final LevelConfig config;
    // World dimensions: == viewport in legacy mode; fixed per level in campaign.
    private int worldW = 0;
    private int worldH = 0;
    // Camera top-left, in world pixels (always 0,0 in legacy mode).
    private double camX = 0;
    private double camY = 0;
    // Full enemy rosters (campaign). The first living element is mirrored into
    // patrol / heavy so the legacy accessors and renderer keep working.
    private final ArrayList<Enemy> patrols = new ArrayList<>();
    private final ArrayList<HeavyChasingEnemy> heavies = new ArrayList<>();

    // Weapon crates (campaign) + transient explosion effects. Rebuilt fresh on
    // every spawn/restart so collected state and old blasts never persist.
    private final ArrayList<WeaponCrate> crates = new ArrayList<>();
    private final ArrayList<Explosion> explosions = new ArrayList<>();

    /*
     * Builds a fresh LEGACY game with the given battlefield size. w/h may be 0
     * until the panel is laid out; entities are placed lazily on the first tick()
     * that has a real size (mirrors the old "spawn once it has a size" behaviour).
     */
    public GameSession(int w, int h, GameResultListener listener) {
        this.campaign = false;
        this.config = null;
        this.listener = listener;
        this.obstacles = buildObstacles();
        this.obstacles.addAll(SafeZone.buildFenceObstacles());
        this.enemyObstacles = new ArrayList<>(obstacles);
        this.enemyObstacles.add(SafeZone.buildGateFiller());
        spawnEntities();
    }

    /*
     * Builds a CAMPAIGN level from a blueprint, optionally seeded from a carried
     * {@link CampaignProgress} (health / ammo / score / upgrades). viewW/viewH is
     * the fixed window size the camera scrolls within; the WORLD is config-sized.
     * Passing a null progress starts the level fresh.
     */
    public GameSession(LevelConfig config, CampaignProgress carry, int viewW,
            int viewH, GameResultListener listener) {
        this.campaign = true;
        this.config = config;
        this.worldW = config.worldW();
        this.worldH = config.worldH();
        this.listener = listener;
        this.obstacles = config.playerObstacles();
        this.enemyObstacles = config.enemyObstacles();
        spawnCampaignEntities();
        if (carry != null) {
            applyCarry(carry);
        }
    }

    // Lets Main / tests attach or replace the end-of-game callback.
    public void setResultListener(GameResultListener listener) {
        this.listener = listener;
    }

    /*
     * (Re)creates the player and both enemies from scratch. Kept separate from
     * restart() so the very first frame and every restart share one code path.
     */
    private void spawnEntities() {
        player = new Player("soldier1_gun.png", PLAYER_START_X, PLAYER_START_Y,
                null);
        player.setObstacles(obstacles);
        patrol = new Enemy(PATROL_SPAWN_X, PATROL_SPAWN_Y, PATROL_MIN_Y,
                PATROL_MAX_Y, PATROL_SPEED);
        patrol.setObstacles(enemyObstacles);
        heavy = new HeavyChasingEnemy(HEAVY_SPAWN_X, HEAVY_SPAWN_Y);
        heavy.setObstacles(enemyObstacles);
        playerPlaced = false;
    }

    /*
     * Build the campaign player + the full, intentionally-placed enemy roster at
     * this level's sprite scales. The first living patrol/heavy is mirrored into
     * the legacy fields so the shared accessors stay meaningful.
     */
    private void spawnCampaignEntities() {
        player = new Player("soldier1_gun.png", PLAYER_START_X, PLAYER_START_Y,
                null);
        player.setObstacles(obstacles);
        player.setScale(config.playerScale());

        patrols.clear();
        heavies.clear();
        for (LevelConfig.PatrolSpec p : config.patrols()) {
            Enemy e = new Enemy(p.fx, p.fy, p.minFracY, p.maxFracY, p.speed);
            e.setObstacles(enemyObstacles);
            e.setScale(config.patrolScale());
            patrols.add(e);
        }
        for (LevelConfig.HeavySpec h : config.heavies()) {
            HeavyChasingEnemy e = new HeavyChasingEnemy(h.fx, h.fy);
            e.setObstacles(enemyObstacles);
            e.setScale(config.heavyScale());
            heavies.add(e);
        }
        patrol = patrols.isEmpty() ? null : patrols.get(0);
        heavy = heavies.isEmpty() ? null : heavies.get(0);

        // Fresh, uncollected weapon crates for this attempt at the level.
        crates.clear();
        crates.addAll(config.buildCrates());
        explosions.clear();

        playerPlaced = false;
    }

    // Restore carried stats into a freshly-spawned campaign session. Carries the
    // player's health, the equipped weapon's ammo, and the set of collected
    // weapons (so the SMG / RPG stay unlocked across levels).
    private void applyCarry(CampaignProgress carry) {
        score = Math.max(0, carry.getScore());
        player.setHealth(carry.getHealth());
        for (String u : carry.getUpgrades()) {
            inventory.collect(u);
            WeaponType w = weaponFromName(u);
            if (w != null) {
                player.collectWeapon(w);
            }
        }
        // Equip the carried weapon (if it was unlocked), then restore its ammo.
        WeaponType carried = weaponFromName(carry.getEquippedWeapon());
        if (carried != null) {
            player.equip(carried);
        }
        player.setAmmoForTest(carry.getMagazine(), carry.getReserve());
    }

    // Map an inventory/carry name to a WeaponType, or null if not a weapon.
    private static WeaponType weaponFromName(String name) {
        if (name == null) {
            return null;
        }
        for (WeaponType w : WeaponType.values()) {
            if (w.displayName.equals(name)) {
                return w;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------
    // Frame advance (the headless equivalent of the old paintComponent logic)
    // ------------------------------------------------------------------

    /*
     * Advance the simulation one frame. Does nothing unless the state is
     * PLAYING, so after victory/defeat the enemies stop moving/shooting and the
     * player can no longer be damaged.
     */
    public void tick(int w, int h) {
        this.fieldW = w;
        this.fieldH = h;
        if (state != GameState.PLAYING || w <= 0 || h <= 0) {
            return;
        }
        if (campaign) {
            tickCampaign(w, h);
            return;
        }

        // Place the player at the safe-zone center once the field has a size.
        if (!playerPlaced) {
            double[] sc = SafeZone.spawnCenter(w, h);
            player.setPositionCenter(sc[0], sc[1]);
            player.setSafeZoneBounds(SafeZone.interiorPixels(w, h));
            playerPlaced = true;
        }

        // Per-frame player logic (movement + cooldowns + reload).
        player.step(w, h);

        // Enemy AI: patrol + shoot, and the heavy robot chase + shoot.
        Rectangle pc = player.getBounds();
        double pcx = pc.x + pc.width / 2.0;
        double pcy = pc.y + pc.height / 2.0;
        if (patrol != null) {
            patrol.updateForGame(pcx, pcy, w, h, bullets);
        }
        if (heavy != null) {
            heavy.updateForGame(pcx, pcy, w, h, bullets);
        }

        // Move bullets and resolve hits (enemy bullets hurt the player; player
        // bullets hurt the enemies).
        for (int i = bullets.size() - 1; i >= 0; i--) {
            Bullet b = bullets.get(i);
            b.step(w, h);
            if (b.isAlive()) {
                if (b.isFromEnemy()) {
                    if (b.getBounds().intersects(player.getBounds())) {
                        b.kill();
                        player.takeDamage(b.getDamage());
                    }
                } else if (patrol != null
                        && b.getBounds().intersects(patrol.getBounds())) {
                    b.kill();
                    patrol.takeDamage(b.getDamage());
                } else if (heavy != null
                        && b.getBounds().intersects(heavy.getBounds())) {
                    b.kill();
                    heavy.takeDamage(b.getDamage());
                }
            }
            if (!b.isAlive()) {
                bullets.remove(i);
            }
        }

        // Contact damage from the (still alive) enemies.
        if (patrol != null && player.getBounds().intersects(patrol.getBounds())) {
            player.takeDamage(Player.CONTACT_DAMAGE);
        }
        if (heavy != null && player.getBounds().intersects(heavy.getBounds())) {
            player.takeDamage(Player.CONTACT_DAMAGE);
        }

        // Defeat the enemies that just lost all their health -> award score.
        if (patrol != null && patrol.isDead()) {
            score += PATROL_SCORE;
            patrol = null;
        }
        if (heavy != null && heavy.isDead()) {
            score += HEAVY_SCORE;
            heavy = null;
        }

        checkEndConditions();
    }

    /*
     * One campaign frame. Entities live in WORLD coordinates, so the world size
     * (not the viewport) drives movement, collision, AI, and bullets. After the
     * player moves, the camera is re-centred on the player and clamped to the
     * map, so the viewport never shows outside the level.
     */
    private void tickCampaign(int viewW, int viewH) {
        if (!playerPlaced) {
            double[] sc = config.spawnCenter();
            player.setPositionCenter(sc[0], sc[1]);
            player.setSafeZoneBounds(config.safeZoneInterior());
            playerPlaced = true;
        }

        player.step(worldW, worldH);

        Rectangle pc = player.getBounds();
        double pcx = pc.x + pc.width / 2.0;
        double pcy = pc.y + pc.height / 2.0;

        for (Enemy e : patrols) {
            e.updateForGame(pcx, pcy, worldW, worldH, bullets);
        }
        for (HeavyChasingEnemy e : heavies) {
            e.updateForGame(pcx, pcy, worldW, worldH, bullets);
        }

        // Bullets + collisions (in world space).
        for (int i = bullets.size() - 1; i >= 0; i--) {
            Bullet b = bullets.get(i);
            b.step(worldW, worldH);
            if (b.isAlive()) {
                if (b.isFromEnemy()) {
                    if (b.getBounds().intersects(player.getBounds())) {
                        b.kill();
                        player.takeDamage(b.getDamage());
                    }
                } else if (b.isRocket()) {
                    // A rocket does NOT do single-target damage on contact; it
                    // only detonates (area damage) so a blast never double-hits.
                    if (hitsAnyEnemyCampaign(b)) {
                        b.kill();
                    }
                } else {
                    boolean consumed = false;
                    for (Enemy e : patrols) {
                        if (b.getBounds().intersects(e.getBounds())) {
                            b.kill();
                            e.takeDamage(b.getDamage());
                            consumed = true;
                            break;
                        }
                    }
                    if (!consumed) {
                        for (HeavyChasingEnemy e : heavies) {
                            if (b.getBounds().intersects(e.getBounds())) {
                                b.kill();
                                e.takeDamage(b.getDamage());
                                break;
                            }
                        }
                    }
                }
            }
            // Any rocket that just died (hit an obstacle / enemy / max range /
            // left the map) detonates at its final position.
            if (b.isRocket() && !b.isAlive()) {
                detonateCampaign(b.getX(), b.getY());
            }
            if (!b.isAlive()) {
                bullets.remove(i);
            }
        }

        // Advance and cull explosion effects.
        for (int i = explosions.size() - 1; i >= 0; i--) {
            if (explosions.get(i).step()) {
                explosions.remove(i);
            }
        }

        // Contact damage from any living enemy.
        Rectangle pb = player.getBounds();
        for (Enemy e : patrols) {
            if (pb.intersects(e.getBounds())) {
                player.takeDamage(Player.CONTACT_DAMAGE);
            }
        }
        for (HeavyChasingEnemy e : heavies) {
            if (pb.intersects(e.getBounds())) {
                player.takeDamage(Player.CONTACT_DAMAGE);
            }
        }

        // Remove defeated enemies and award score.
        for (int i = patrols.size() - 1; i >= 0; i--) {
            if (patrols.get(i).isDead()) {
                patrols.remove(i);
                score += PATROL_SCORE;
            }
        }
        for (int i = heavies.size() - 1; i >= 0; i--) {
            if (heavies.get(i).isDead()) {
                heavies.remove(i);
                score += HEAVY_SCORE;
            }
        }
        patrol = patrols.isEmpty() ? null : patrols.get(0);
        heavy = heavies.isEmpty() ? null : heavies.get(0);

        updateCamera(viewW, viewH);
        checkCampaignEnd();
    }

    /*
     * Centre the camera on the player and clamp it so the viewport never leaves
     * the world. If the world is smaller than the viewport on an axis the camera
     * is pinned to 0 on that axis (the "stop scrolling at the edges" rule).
     */
    private void updateCamera(int viewW, int viewH) {
        double pcx = player.getCenterX();
        double pcy = player.getCenterY();
        double maxX = Math.max(0, worldW - viewW);
        double maxY = Math.max(0, worldH - viewH);
        camX = clamp(pcx - viewW / 2.0, 0, maxX);
        camY = clamp(pcy - viewH / 2.0, 0, maxY);
    }

    private static double clamp(double v, double lo, double hi) {
        if (hi < lo) {
            return lo;
        }
        return Math.max(lo, Math.min(hi, v));
    }

    /*
     * Decide whether the frame ended the game. Defeat is checked first so the
     * two outcomes stay mutually exclusive even on a frame that would otherwise
     * satisfy both. Each transition fires its callback exactly once because we
     * only ever move OUT of PLAYING.
     */
    private void checkEndConditions() {
        if (state != GameState.PLAYING) {
            return;
        }
        if (player.isDead()) {
            state = GameState.GAME_OVER;
            if (listener != null) {
                listener.onGameOver(score);
            }
            return;
        }
        // Victory only when BOTH enemies are actually gone (health-based), never
        // because one merely walked off-screen.
        if (patrol == null && heavy == null) {
            state = GameState.VICTORY;
            if (listener != null) {
                listener.onVictory(score);
            }
        }
    }

    /*
     * Campaign completion. Defeat always wins (mutual exclusivity). Otherwise:
     *  - every enemy must be dead for the level to count as cleared;
     *  - on a NON-final level that immediately ends it as LEVEL_COMPLETE;
     *  - on the FINAL level the player must ALSO reach the bunker pad; until then
     *    the level stays PLAYING so the objective guides the last stretch.
     */
    private void checkCampaignEnd() {
        if (state != GameState.PLAYING) {
            return;
        }
        if (player.isDead()) {
            state = GameState.GAME_OVER;
            if (listener != null) {
                listener.onGameOver(score);
            }
            return;
        }
        boolean allDead = patrols.isEmpty() && heavies.isEmpty();
        if (!allDead) {
            return;
        }
        if (config.isFinal()) {
            if (atBunker()) {
                state = GameState.VICTORY;
                if (listener != null) {
                    listener.onVictory(score);
                }
            }
            // enemies dead but bunker not reached -> keep PLAYING (objective).
            return;
        }
        state = GameState.LEVEL_COMPLETE;
        if (listener != null) {
            listener.onLevelComplete(config.number(), score);
        }
    }

    // Is the player's center standing on the final-bunker objective pad?
    public boolean atBunker() {
        if (!campaign || !config.hasBunker()) {
            return false;
        }
        return config.bunker().contains(player.getCenterX(), player.getCenterY());
    }

    // ------------------------------------------------------------------
    // Player actions (guarded so they only work during PLAYING)
    // ------------------------------------------------------------------

    /*
     * Attempt a player shot (mouse click). Returns the new bullet added to the
     * field, or null when blocked (wrong state, cooldown, dry, safe zone). The
     * GamePanel calls this from its mouse handler.
     */
    public Bullet tryFire() {
        if (state != GameState.PLAYING) {
            return null;
        }
        Bullet b = player.tryFire(obstacles);
        if (b != null) {
            bullets.add(b);
        }
        return b;
    }

    // Aim the player toward a point (already in the player's world coordinate
    // space; the GamePanel converts mouse screen -> world before calling this).
    public void setAimTarget(double x, double y) {
        if (state == GameState.PLAYING) {
            player.setAimTarget(x, y);
        }
    }

    // Manual reload (R key).
    public void reload() {
        if (state == GameState.PLAYING) {
            player.reload();
        }
    }

    // Test seam: drive the player's held movement keys (no keyboard needed).
    public void setMovement(boolean up, boolean down, boolean left,
            boolean right) {
        player.setMovement(up, down, left, right);
    }

    // Collect a weapon upgrade into the inventory (legacy hook, kept for tests).
    public void collectUpgrade(String name) {
        inventory.collect(name);
    }

    /*
     * Equip one of the arsenal weapons by number (1 = pistol, 2 = SMG, 3 = RPG).
     * Returns true when the weapon was unlocked and is now equipped. Pressing a
     * locked slot returns false and changes nothing, so it never crashes or
     * unequips the pistol.
     */
    public boolean switchWeapon(WeaponType w) {
        if (state != GameState.PLAYING) {
            return false;
        }
        boolean ok = player.equip(w);
        if (ok) {
            inventory.collect(w.displayName);
        }
        return ok;
    }

    /*
     * Interact key (E): collect the nearest UNCOLLECTED crate the player is within
     * range of. Exactly one crate can be collected per press (it returns after the
     * first match). If the player already owns that weapon, its ammo is untouched
     * and the crate still counts as collected; a brief message is shown. Returns
     * true if a crate was collected this press.
     */
    public boolean interact() {
        if (state != GameState.PLAYING || !campaign) {
            return false;
        }
        double pcx = player.getCenterX();
        double pcy = player.getCenterY();
        for (WeaponCrate c : crates) {
            if (c.isCollected() || !c.isPlayerInRange(pcx, pcy)) {
                continue;
            }
            WeaponType w = c.getWeapon();
            boolean alreadyOwned = player.isWeaponUnlocked(w);
            player.collectWeapon(w);
            c.markCollected();
            inventory.collect(w.displayName);
            if (alreadyOwned) {
                player.showCollectedMessage(w.displayName + " already collected");
            }
            return true;
        }
        return false;
    }

    // True when an uncollected crate is within interaction range of the player.
    public boolean nearUncollectedCrate() {
        if (!campaign) {
            return false;
        }
        double pcx = player.getCenterX();
        double pcy = player.getCenterY();
        for (WeaponCrate c : crates) {
            if (!c.isCollected() && c.isPlayerInRange(pcx, pcy)) {
                return true;
            }
        }
        return false;
    }

    // Does the (player) bullet's box overlap any living campaign enemy?
    private boolean hitsAnyEnemyCampaign(Bullet b) {
        for (Enemy e : patrols) {
            if (b.getBounds().intersects(e.getBounds())) {
                return true;
            }
        }
        for (HeavyChasingEnemy e : heavies) {
            if (b.getBounds().intersects(e.getBounds())) {
                return true;
            }
        }
        return false;
    }

    /*
     * Detonate an RPG rocket at a world point: spawn the visual blast and apply
     * area damage to every living enemy whose centre lies within the RPG's blast
     * radius. Each enemy is damaged at most once per explosion (single pass), and
     * the player is never harmed (no friendly fire).
     */
    // Package-private so JUnit can drive a single, deterministic blast.
    void detonateCampaign(double cx, double cy) {
        WeaponType rpg = WeaponType.RPG;
        explosions.add(new Explosion(cx, cy, rpg.explosionRadius));
        int radius = rpg.explosionRadius;
        int dmg = rpg.explosionDamage;
        for (Enemy e : patrols) {
            if (withinBlast(e.getCenterX(), e.getCenterY(), cx, cy, radius)) {
                e.takeDamage(dmg);
            }
        }
        for (HeavyChasingEnemy e : heavies) {
            if (withinBlast(e.getCenterX(), e.getCenterY(), cx, cy, radius)) {
                e.takeDamage(dmg);
            }
        }
    }

    private static boolean withinBlast(double ex, double ey, double cx,
            double cy, int radius) {
        double dx = ex - cx;
        double dy = ey - cy;
        return Math.sqrt(dx * dx + dy * dy) <= radius;
    }

    // Live explosion effects + crates (campaign rendering / tests).
    public ArrayList<Explosion> getExplosions() {
        return explosions;
    }

    public ArrayList<WeaponCrate> getCrates() {
        return new ArrayList<>(crates);
    }

    // ------------------------------------------------------------------
    // Restart
    // ------------------------------------------------------------------

    /*
     * Rebuild the entire battlefield to a genuinely fresh state and return to
     * PLAYING. Player health/position/ammo/cooldowns/reload, both enemies and
     * their health + state, the score, the inventory, and all bullets are reset;
     * the safe zone/fence is restored (it is static, so re-spawned entities sit
     * against it again from frame one). This does NOT reopen the same panel with
     * stale data — every per-run value is wiped.
     */
    public void restart() {
        bullets.clear();
        score = 0;
        inventory.clear();
        if (campaign) {
            spawnCampaignEntities();
        } else {
            spawnEntities();      // brand-new player + both enemies at full health
        }
        camX = 0;
        camY = 0;
        state = GameState.PLAYING;
    }

    /*
     * Snapshot the current run so the NEXT campaign level can resume from it.
     * Records the live health / ammo, the running score, the collected upgrades,
     * the level just completed, and advances the current-level pointer.
     */
    public void snapshotInto(CampaignProgress progress, int completedLevel) {
        if (progress == null) {
            return;
        }
        progress.snapshotFrom(player, score);
        for (String u : new ArrayList<>(allUpgradeNames())) {
            progress.addUpgrade(u);
        }
        progress.markCompleted(completedLevel);
        progress.setCurrentLevel(completedLevel + 1);
    }

    /*
     * Names carried across levels: the legacy suppressed barrel (if present) plus
     * the display name of every collected weapon (SMG / RPG). The pistol is the
     * default and is never listed (it is always unlocked on a fresh spawn).
     */
    private java.util.Set<String> allUpgradeNames() {
        java.util.Set<String> names = new java.util.LinkedHashSet<>();
        if (inventory.has("SUPPRESSED_BARREL")) {
            names.add("SUPPRESSED_BARREL");
        }
        for (WeaponType w : WeaponType.values()) {
            if (w != WeaponType.PISTOL && player.isWeaponUnlocked(w)) {
                names.add(w.displayName);
            }
        }
        return names;
    }

    // ------------------------------------------------------------------
    // View accessors (used by GamePanel for drawing + hit-testing)
    // ------------------------------------------------------------------

    public Player getPlayer() {
        return player;
    }

    public Enemy getPatrol() {
        return patrol;
    }

    public HeavyChasingEnemy getHeavy() {
        return heavy;
    }

    public ArrayList<Bullet> getBullets() {
        return bullets;
    }

    public ArrayList<Obstacle> getObstacles() {
        return obstacles;
    }

    // All currently-living patrol soldiers (campaign).
    public ArrayList<Enemy> getPatrols() {
        return new ArrayList<>(patrols);
    }

    // All currently-living heavy robots (campaign).
    public ArrayList<HeavyChasingEnemy> getHeavies() {
        return new ArrayList<>(heavies);
    }

    public ArrayList<Sprite> getSprites() {
        ArrayList<Sprite> list = new ArrayList<>();
        list.add(player);
        if (campaign) {
            list.addAll(patrols);
            list.addAll(heavies);
            return list;
        }
        if (patrol != null) {
            list.add(patrol);
        }
        if (heavy != null) {
            list.add(heavy);
        }
        return list;
    }

    // ------------------------------------------------------------------
    // Camera / world accessors (campaign rendering)
    // ------------------------------------------------------------------

    public boolean isCampaign() {
        return campaign;
    }

    public LevelConfig getLevelConfig() {
        return config;
    }

    public int worldWidth() {
        return campaign ? worldW : fieldW;
    }

    public int worldHeight() {
        return campaign ? worldH : fieldH;
    }

    public double getCamX() {
        return camX;
    }

    public double getCamY() {
        return camY;
    }

    // Convert a viewport (screen) point into a world point by adding the camera.
    public double screenToWorldX(double sx) {
        return sx + camX;
    }

    public double screenToWorldY(double sy) {
        return sy + camY;
    }

    /*
     * Is a WORLD point currently inside the visible viewport? Used by the
     * off-screen indicator logic in GamePanel (and testable headlessly). A point
     * is on-screen when it lies within [cam, cam + view] on both axes. In legacy
     * mode (no camera, cam = 0) this is just [0, view].
     */
    public boolean isWorldPointOnScreen(double wx, double wy, int viewW,
            int viewH) {
        return wx >= camX && wx <= camX + viewW
                && wy >= camY && wy <= camY + viewH;
    }

    // Number of enemies still alive in the current level.
    public int enemiesRemaining() {
        if (campaign) {
            return patrols.size() + heavies.size();
        }
        return (patrol != null ? 1 : 0) + (heavy != null ? 1 : 0);
    }

    // ------------------------------------------------------------------
    // State / test accessors
    // ------------------------------------------------------------------

    public GameState getState() {
        return state;
    }

    public boolean isPlaying() {
        return state == GameState.PLAYING;
    }

    public int getScore() {
        return score;
    }

    public Inventory getInventory() {
        return inventory;
    }

    public boolean isPlayerPlaced() {
        return playerPlaced;
    }

    /*
     * Builds the list of solid obstacles for the current battlefield (a couple
     * of bunkers and a few large rocks). Kept here (headless) so the rules and
     * collision use one source of truth. The safe-zone fence is appended in the
     * constructor; the gate filler is added to the enemy-only copy.
     */
    private ArrayList<Obstacle> buildObstacles() {
        ArrayList<Obstacle> list = new ArrayList<>();
        // Military bunkers (rectangular cover)
        list.add(new Obstacle(0.35, 0.30, 0.12, 0.16, true));
        list.add(new Obstacle(0.62, 0.55, 0.14, 0.12, true));
        // Large rocks (solid boulders)
        list.add(new Obstacle(0.20, 0.62, 0.07, 0.10, false));
        list.add(new Obstacle(0.74, 0.22, 0.06, 0.09, false));
        list.add(new Obstacle(0.45, 0.72, 0.06, 0.08, false));
        return list;
    }
}
