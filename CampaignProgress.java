import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * CampaignProgress class
 *
 * The small, headless book-keeping object that carries a player's run from one
 * campaign level to the next. When a level is cleared the {@link GameSession}
 * snapshots the player's health / magazine / reserve and the running score into
 * an instance of this class; when the next level starts a fresh session is
 * seeded FROM this instance so the player continues where they left off.
 *
 * It also remembers which levels the player has already finished, so the title
 * screen can mark them and so "any level selectable" still reports progress.
 *
 * There is deliberately NO Swing dependency here: the whole carry-over rule set
 * is plain data that the JUnit tests can drive without opening a window.
 *
 * @author Purdue CS
 * @version April 10, 2026
 */

class CampaignProgress {

    // How many levels the campaign has (used to bound the completed set).
    public static final int TOTAL_LEVELS = 3;

    // Carried combat stats.
    private int score = 0;
    private int health = Player.MAX_HEALTH;
    private int magazine = Player.MAGAZINE_CAPACITY;
    private int reserve = Player.STARTING_RESERVE;

    // The weapon the player had equipped when the level was cleared (so the next
    // level resumes with the same gun in hand). Defaults to the pistol.
    private String equippedWeapon = WeaponType.PISTOL.displayName;

    // Upgrade / collected-weapon names kept across levels. A weapon's display
    // name ("SMG" / "RPG") in this set means that weapon is unlocked for the run.
    private final Set<String> upgrades = new LinkedHashSet<>();

    // The 1-based level currently being played / most recently entered.
    private int currentLevel = 1;

    // 1-based levels that have been completed at least once.
    private final Set<Integer> completedLevels = new LinkedHashSet<>();

    /**
     * A brand-new campaign: full health, a loaded weapon, no score, no upgrades,
     * nothing completed. Starting any level "fresh" uses this state.
     */
    public CampaignProgress() {
        // Defaults already describe the fresh state.
    }

    /*
     * Copy constructor: a brand-new object holding the same carried stats,
     * upgrades, current-level pointer, and completed set as {@code other}. Used
     * when a level is (re)started so retrying does not mutate the progress that
     * produced the current run, and so each level start captures its own snapshot.
     */
    public CampaignProgress(CampaignProgress other) {
        if (other != null) {
            this.score = other.score;
            this.health = other.health;
            this.magazine = other.magazine;
            this.reserve = other.reserve;
            this.equippedWeapon = other.equippedWeapon;
            this.currentLevel = other.currentLevel;
            this.upgrades.addAll(other.upgrades);
            this.completedLevels.addAll(other.completedLevels);
        }
    }

    // ------------------------------------------------------------------
    // Snapshot / seed (used to carry over between levels)
    // ------------------------------------------------------------------

    /*
     * Record the live player + score into this progress object. Called when a
     * level is cleared so the next level can resume exactly here. Values are
     * clamped to legal ranges so a snapshot can never corrupt the run.
     */
    public void snapshotFrom(Player p, int runningScore) {
        if (p != null) {
            this.health = clamp(p.getHealth(), 1, Player.MAX_HEALTH);
            WeaponType eq = p.getEquipped();
            this.equippedWeapon = eq.displayName;
            this.magazine = clamp(p.getMagazine(), 0, eq.magazineCapacity);
            this.reserve = Math.max(0, p.getReserve());
        }
        this.score = Math.max(0, runningScore);
    }

    // Collect an upgrade name so it persists across levels.
    public void addUpgrade(String name) {
        if (name != null) {
            upgrades.add(name);
        }
    }

    // --- Seed accessors (read by the next GameSession to restore the run) ---

    public int getScore() {
        return score;
    }

    public void setScore(int score) {
        this.score = Math.max(0, score);
    }

    public int getHealth() {
        return health;
    }

    public int getMagazine() {
        return magazine;
    }

    public int getReserve() {
        return reserve;
    }

    public ArrayList<String> getUpgrades() {
        return new ArrayList<>(upgrades);
    }

    // The weapon that was equipped when the level was cleared.
    public String getEquippedWeapon() {
        return equippedWeapon;
    }

    // ------------------------------------------------------------------
    // Level tracking
    // ------------------------------------------------------------------

    public int getCurrentLevel() {
        return currentLevel;
    }

    public void setCurrentLevel(int level) {
        this.currentLevel = clamp(level, 1, TOTAL_LEVELS);
    }

    /*
     * Mark a level as finished. Also advances the "current level" pointer to the
     * next unfinished level (or keeps it at the final level once everything is
     * done) so the title screen / continue flow knows where to resume.
     */
    public void markCompleted(int level) {
        if (level >= 1 && level <= TOTAL_LEVELS) {
            completedLevels.add(level);
        }
    }

    public boolean isCompleted(int level) {
        return completedLevels.contains(level);
    }

    public Set<Integer> completedLevels() {
        return new LinkedHashSet<>(completedLevels);
    }

    /*
     * Reset the whole run: full health, loaded weapon, zero score, no upgrades,
     * nothing completed. Used when the player starts a brand-new campaign.
     */
    public void reset() {
        score = 0;
        health = Player.MAX_HEALTH;
        magazine = Player.MAGAZINE_CAPACITY;
        reserve = Player.STARTING_RESERVE;
        equippedWeapon = WeaponType.PISTOL.displayName;
        upgrades.clear();
        completedLevels.clear();
        currentLevel = 1;
    }

    /*
     * Wipe only the live run state (health back to full, ammo to the pistol's
     * starting load, equipped = pistol, score zero, collected weapons cleared) but
     * KEEP which levels have been completed. Used when a level is (re)started
     * "fresh" from the menu or the game-over screen: a restart must never carry a
     * previous (damaged) run forward, yet the title still shows earlier clears.
     */
    public void clearRunState() {
        score = 0;
        health = Player.MAX_HEALTH;
        magazine = Player.MAGAZINE_CAPACITY;
        reserve = Player.STARTING_RESERVE;
        equippedWeapon = WeaponType.PISTOL.displayName;
        upgrades.clear();
        currentLevel = 1;
    }

    // Clamps a value into [lo, hi].
    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
