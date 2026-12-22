/**
 * GameState enum
 *
 * The single, explicit game-state used by {@link GameSession}. Replacing the
 * old scattered booleans, the whole rules engine only advances gameplay while
 * the state is PLAYING. MENU is the initial state before a game starts, and
 * VICTORY / GAME_OVER are terminal: once entered they are left ONLY through an
 * explicit restart.
 *
 * @author Purdue CS
 * @version April 10, 2026
 */

enum GameState {
    /** On the title screen; no battlefield is active. */
    MENU,
    /** Normal gameplay: movement, shooting, enemy AI, and damage all run. */
    PLAYING,
    /**
     * A campaign level has been cleared (every enemy defeated; on the final
     * level the bunker has also been reached). The transition / victory screen
     * is shown and the simulation is frozen until the player continues.
     */
    LEVEL_COMPLETE,
    /** Both enemies defeated; the victory screen is shown. */
    VICTORY,
    /** Player health reached zero; the game-over screen is shown. */
    GAME_OVER
}
