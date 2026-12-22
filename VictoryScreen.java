import java.awt.Color;
import java.awt.event.ActionListener;

/**
 * VictoryScreen class
 *
 * The dedicated screen shown when the player defeats BOTH enemies. It extends
 * the shared {@link ResultScreen} military styling used by the title screen and
 * displays "MISSION COMPLETE!", a congratulation line, the final score, a
 * "PLAY AGAIN" button, and a "MAIN MENU" button.
 *
 * @author Purdue CS
 * @version April 10, 2026
 */

class VictoryScreen extends ResultScreen {

    // Gold headline for the win.
    private static final Color VICTORY_GOLD = new Color(240, 200, 80);

    VictoryScreen(int finalScore, ActionListener onPlayAgain,
            ActionListener onMenu) {
        super("MISSION COMPLETE!", VICTORY_GOLD,
                "Outstanding work, soldier. All hostiles eliminated.",
                finalScore, onPlayAgain, "PLAY AGAIN", onMenu);
    }
}
