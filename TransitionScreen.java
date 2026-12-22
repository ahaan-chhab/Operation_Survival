import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionListener;

/**
 * TransitionScreen class
 *
 * The inter-level briefing shown after a campaign level is cleared and before the
 * NEXT level begins. While this card is up the previous battlefield panel has
 * already stopped its game loop, so gameplay is fully paused. It reuses the
 * title / result screen's military look (dark-green panel, olive border, tan
 * monospaced text) and shows:
 *   - which level was just completed,
 *   - the number and name of the level the player is advancing to,
 *   - that next level's description,
 *   - the carried campaign score,
 *   - a CONTINUE button (Main starts the next level) and a MAIN MENU button.
 *
 * @author Purdue CS
 * @version April 10, 2026
 */

class TransitionScreen extends JPanel {

    // Military theme colors, shared with the title / result screens.
    private static final Color DARK_GREEN = new Color(27, 58, 27);
    private static final Color OLIVE = new Color(110, 120, 60);
    private static final Color TAN = new Color(210, 180, 140);
    private static final Color GOLD = new Color(240, 200, 80);

    /*
     * Build the briefing for the transition INTO {@code next} after {@code
     * completedLevel} was cleared, showing the running {@code score}. The CONTINUE
     * button fires {@code onContinue}; the menu button fires {@code onMenu}.
     */
    TransitionScreen(int completedLevel, LevelConfig next, int score,
            ActionListener onContinue, ActionListener onMenu) {
        setLayout(new GridBagLayout());
        setBackground(DARK_GREEN);
        setBorder(BorderFactory.createLineBorder(OLIVE, 8));

        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = 0;
        c.insets = new Insets(8, 16, 8, 16);

        // "LEVEL X SECURED" headline for the stage just finished.
        JLabel cleared = new JLabel("LEVEL " + completedLevel + " SECURED");
        cleared.setFont(new Font("Monospaced", Font.BOLD, 40));
        cleared.setForeground(GOLD);
        add(cleared, c);

        c.gridy++;
        JLabel arrow = new JLabel("ADVANCING TO");
        arrow.setFont(new Font("Monospaced", Font.PLAIN, 16));
        arrow.setForeground(OLIVE);
        add(arrow, c);

        // Next level number + name.
        c.gridy++;
        JLabel nextTitle = new JLabel("LEVEL " + next.number() + ": "
                + next.name());
        nextTitle.setFont(new Font("Monospaced", Font.BOLD, 30));
        nextTitle.setForeground(TAN);
        add(nextTitle, c);

        // Next level briefing text (wrapped over two lines if long).
        c.gridy++;
        JLabel desc = new JLabel("<html><div style='width:420px;text-align:center;'>"
                + next.description() + "</div></html>");
        desc.setFont(new Font("Monospaced", Font.PLAIN, 16));
        desc.setForeground(OLIVE);
        add(desc, c);

        // Carried score line.
        c.gridy++;
        JLabel scoreLine = new JLabel("CAMPAIGN SCORE:  " + score);
        scoreLine.setFont(new Font("Monospaced", Font.BOLD, 22));
        scoreLine.setForeground(TAN);
        add(scoreLine, c);

        // Buttons row: continue + main menu.
        c.gridy++;
        JPanel buttons = new JPanel();
        buttons.setOpaque(false);
        buttons.setLayout(new BoxLayout(buttons, BoxLayout.X_AXIS));
        buttons.add(makeButton("CONTINUE", onContinue));
        buttons.add(Box.createHorizontalStrut(20));
        buttons.add(makeButton("MAIN MENU", onMenu));
        add(buttons, c);
    }

    // Build one military-styled button with a hand cursor.
    private JButton makeButton(String text, ActionListener action) {
        JButton b = new JButton(text);
        b.setFont(new Font("Monospaced", Font.BOLD, 20));
        b.setForeground(DARK_GREEN);
        b.setBackground(TAN);
        b.setFocusPainted(false);
        b.setCursor(new Cursor(Cursor.HAND_CURSOR));
        b.addActionListener(action);
        return b;
    }
}
