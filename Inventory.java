import java.util.ArrayList;

/**
 * Inventory class
 *
 * Holds the weapon upgrades / collected items the player has picked up during a
 * game, plus the resulting combat modifiers. This is the data the restart system
 * must wipe back to its starting state. It is intentionally headless (no Swing),
 * so {@link GameSession} and the JUnit tests can build, inspect, and clear it
 * without a window.
 *
 * @author Purdue CS
 * @version April 10, 2026
 */

class Inventory {

    // Names of the upgrades the player has collected this game.
    private final ArrayList<String> upgrades = new ArrayList<>();

    // A damage multiplier applied to the player's bullets once certain upgrades
    // are collected. Starts neutral (1.0) and returns to neutral on clear().
    private double damageMultiplier = 1.0;

    /*
     * Collect an upgrade by name and apply its effect. Unknown names are still
     * tracked in the inventory so the HUD/count is accurate even before the
     * matching effect is wired up.
     */
    public void collect(String name) {
        if (name == null) {
            return;
        }
        upgrades.add(name);
        if ("SUPPRESSED_BARREL".equals(name)) {
            damageMultiplier = 1.5;
        }
    }

    // Has the named upgrade been collected?
    public boolean has(String name) {
        return upgrades.contains(name);
    }

    // How many upgrades are currently held.
    public int size() {
        return upgrades.size();
    }

    // The player's current bullet damage multiplier (>= 1.0).
    public double getDamageMultiplier() {
        return damageMultiplier;
    }

    /*
     * Wipe the inventory back to its starting state (no upgrades, neutral
     * multiplier). Called by GameSession.restart() so a fresh game never keeps
     * the previous run's power-ups.
     */
    public void clear() {
        upgrades.clear();
        damageMultiplier = 1.0;
    }
}
