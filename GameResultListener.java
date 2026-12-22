/**
 * GameResultListener interface
 *
 * Callback used by {@link GameSession} to tell the view layer (the GamePanel /
 * Main) that the game has just ended. Exactly one of the two methods fires,
 * once, at the moment the session transitions into VICTORY or GAME_OVER. The
 * argument is the player's final score.
 *
 * Keeping this as an interface (instead of the GamePanel poking into session
 * internals) lets the rules stay headless and unit-testable: a test simply
 * counts how many times the callback is invoked to verify victory/defeat only
 * trigger once.
 *
 * @author Purdue CS
 * @version April 10, 2026
 */

interface GameResultListener {

    // Called once when both enemies have been defeated (score = final score).
    void onVictory(int score);

    // Called once when the player's health reaches zero (score = final score).
    void onGameOver(int score);

    /*
     * Called once when a CAMPAIGN level (not the final one) has been cleared:
     * every enemy in the level is defeated. levelNumber is the level that was
     * just completed, score is the running campaign score. The default is a
     * no-op so the legacy single-battlefield listener keeps working unchanged.
     */
    default void onLevelComplete(int levelNumber, int score) {
        // no-op by default
    }
}
