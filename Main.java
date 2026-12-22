import javax.swing.*;
import java.awt.*;

/**
 * Main class
 * Builds the single JFrame and a CardLayout that switches between the title
 * screen, the battlefield, the inter-level transition, and the victory / game-over
 * screens.
 *
 * Screen lifecycle (so we never leave stray windows / timers / game loops):
 *  - The title screen is the only permanent card.
 *  - Starting a level builds a BRAND-NEW GamePanel (fresh GameSession) for that
 *    level, so every game begins with genuine starting state — we never reopen a
 *    used panel.
 *  - When a level ENDS, the panel has already stopped its own timer; Main reacts
 *    to the terminal state:
 *      * LEVEL_COMPLETE  -> show a TransitionScreen, then start the next level
 *                           with the player's health/ammo/score/inventory carried
 *                           over from the just-finished run.
 *      * VICTORY (final) -> show the victory screen (whole campaign cleared).
 *      * GAME_OVER       -> show the defeat screen (retry the SAME level from the
 *                           carry that was active when it began, or the menu).
 *  - "Continue"/"Play again"/"Restart" discard the current cards and build a new
 *    panel; "Main menu" simply flips back to the title card.
 *
 * @author Purdue CS
 * @version April 10, 2026
 */

public class Main {

    // Card names in the shared CardLayout.
    private static final String TITLE = "title";
    private static final String BATTLE = "battle";
    private static final String RESULT = "result";

    // Fixed window / viewport size. The campaign world is larger and the camera
    // scrolls within this fixed viewport, so the window never changes size.
    private static final int VIEW_W = 960;
    private static final int VIEW_H = 640;

    private JFrame frame;
    private CardLayout cards;
    private JPanel root;

    // The currently displayed battlefield + result/transition card, so they can
    // be cleanly stopped and removed before a new one is created.
    private GamePanel currentPanel;
    private JComponent currentResult;

    // The campaign run in progress (null until a level starts). Carries stats
    // between levels and remembers which levels have been cleared.
    private CampaignProgress progress;

    // The 1-based level currently being played.
    private int currentLevel = 1;

    // Main method for the program
    public static void main(String[] args) {
        // Run the GUI
        createGUI();
    }

    /*
     * Sets up the JFrame and the CardLayout of screens, starting on the title.
     */
    private static void createGUI() {
        SwingUtilities.invokeLater(() -> {
            new Main().build();
        });
    }

    private void build() {
        frame = new JFrame("Operation Survival");

        cards = new CardLayout();
        root = new JPanel(cards);
        root.setBackground(Color.decode("#2f7a30"));

        // Title screen is created once. Choosing a level starts that level fresh.
        TitleScreen title = new TitleScreen(this::startLevel);

        root.add(title, TITLE);
        cards.show(root, TITLE);

        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(VIEW_W, VIEW_H);
        frame.setLocationRelativeTo(null);
        frame.add(root);
        frame.setVisible(true);
    }

    /*
     * Begin a campaign level from scratch: a brand-new CampaignProgress seeds the
     * level with full health / loaded weapon / zero score. Any earlier completed
     * level marks are preserved so the menu keeps showing progress.
     */
    private void startLevel(int level) {
        // Keep a record of the campaign selection for the title's completed tags.
        if (progress == null) {
            progress = new CampaignProgress();
        }
        // Starting a level from the menu is always a FRESH run: restore full
        // health, the starting pistol / ammo, and zero score, while preserving the
        // completed-level marks so the title still shows earlier clears.
        progress.clearRunState();
        startLevelFresh(level, progress);
    }

    /*
     * Build a fresh GamePanel for {@code level}, seeded from {@code carry}. Any
     * previous panel is stopped and removed first, guaranteeing exactly one live
     * game loop at a time and a genuinely new game state (not reused stale data).
     */
    private void startLevelFresh(int level, CampaignProgress carry) {
        removeBattle();
        removeResult();

        currentLevel = Math.max(1, Math.min(CampaignProgress.TOTAL_LEVELS, level));

        LevelConfig config = LevelConfig.campaign(currentLevel);
        currentPanel = new GamePanel(config, new CampaignProgress(carry),
                Color.decode("#2f7a30"));
        currentPanel.setGameEndHandler(this::onGameEnd);
        root.add(currentPanel, BATTLE);
        cards.show(root, BATTLE);
        // Give the battlefield keyboard focus so WASD / R work immediately.
        currentPanel.requestFocusInWindow();
    }

    /*
     * Called by a GamePanel when its session reports victory, level-complete, or
     * defeat. The panel has already stopped its own timer; here we route to the
     * right screen and (for campaign levels) carry the run state forward.
     */
    private void onGameEnd(GameState endState, int finalScore) {
        removeResult();

        // Persist the carried stats + completed level into the shared progress.
        carryFromPanel(endState);

        if (endState == GameState.LEVEL_COMPLETE) {
            int next = currentLevel + 1;
            LevelConfig nextCfg = next <= CampaignProgress.TOTAL_LEVELS
                    ? LevelConfig.campaign(next)
                    : LevelConfig.campaign(CampaignProgress.TOTAL_LEVELS);
            currentResult = new TransitionScreen(currentLevel, nextCfg,
                    progress.getScore(),
                    e -> startLevelFresh(next, progress),
                    e -> returnToMenu());
        } else if (endState == GameState.VICTORY) {
            currentResult = new VictoryScreen(finalScore,
                    e -> startLevelFresh(1, new CampaignProgress()),
                    e -> returnToMenu());
        } else {
            // Defeat: the RESTART button rebuilds the SAME level from a genuinely
            // fresh state (full health, starting pistol + ammo, empty inventory,
            // no collected crates), NOT the damaged run that just ended. Completed
            // level marks live on the shared progress and are unaffected here.
            currentResult = new GameOverScreen(finalScore,
                    e -> startLevelFresh(currentLevel, new CampaignProgress()),
                    e -> returnToMenu());
        }
        root.add(currentResult, RESULT);
        cards.show(root, RESULT);
    }

    /*
     * Fold the finished panel's session state into the shared {@link
     * CampaignProgress}: running score, current health/ammo, collected upgrades,
     * and (on a cleared non-final level) the completed-level mark + pointer to the
     * next level. On defeat the run is NOT advanced (the retry restores entryCarry).
     */
    private void carryFromPanel(GameState endState) {
        if (currentPanel == null) {
            return;
        }
        GameSession s = currentPanel.getSession();
        if (progress == null) {
            progress = new CampaignProgress();
        }
        // On DEFEAT there is nothing to carry forward (the RESTART button rebuilds
        // the level fresh), so do NOT snapshot the dead run's damaged health /
        // ammo or mark the level completed. Only a cleared level advances the run.
        if (endState == GameState.LEVEL_COMPLETE) {
            s.snapshotInto(progress, currentLevel);
        } else if (endState == GameState.VICTORY) {
            s.snapshotInto(progress, currentLevel);
            progress.markCompleted(currentLevel);
            progress.setCurrentLevel(currentLevel);
        }
    }

    // Flip back to the original title screen, cleaning up the finished game.
    private void returnToMenu() {
        removeBattle();
        removeResult();
        if (currentResult != null) {
            root.remove(currentResult);
            currentResult = null;
        }
        cards.show(root, TITLE);
    }

    // Stop and discard the current battlefield panel (and its game loop).
    private void removeBattle() {
        if (currentPanel != null) {
            currentPanel.stopGameLoop();
            root.remove(currentPanel);
            currentPanel = null;
        }
    }

    // Discard the current victory / game-over / transition card.
    private void removeResult() {
        if (currentResult != null) {
            root.remove(currentResult);
            currentResult = null;
        }
    }
}
