import java.awt.Color;
import java.awt.event.ActionListener;

/**
 * GameOverScreen class
 *
 * The dedicated screen shown when the player's health reaches zero. It reuses
 * the same {@link ResultScreen} military layout as the victory screen and
 * displays "GAME OVER", a short message, the final score, a "RESTART" button,
 * and a "MAIN MENU" button.
 *
 * @author Purdue CS
 * @version April 10, 2026
 */

class GameOverScreen extends ResultScreen {

    // Red headline for the loss.
    private static final Color DEFEAT_RED = new Color(210, 70, 60);

    GameOverScreen(int finalScore, ActionListener onRestart,
            ActionListener onMenu) {
        super("GAME OVER", DEFEAT_RED,
                "You were overrun by enemy forces. Regroup and try again.",
                finalScore, onRestart, "RESTART", onMenu);
    }
}
