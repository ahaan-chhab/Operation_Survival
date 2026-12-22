import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionListener;

/**
 * ResultScreen class
 *
 * Shared base for the end-of-game screens (victory and defeat). It reproduces
 * the title screen's military look — same dark-green background, olive border,
 * tan monospaced text — and lays out a column: a big headline, a short message,
 * the final score, and two buttons (a primary "play again / restart" action and
 * a "return to main menu" action).
 *
 * Concrete subclasses just supply their headline + sub-message and label their
 * primary button; the rest (styling, score line, menu button) is shared so the
 * two screens stay visually consistent.
 *
 * @author Purdue CS
 * @version April 10, 2026
 */

abstract class ResultScreen extends JPanel {

    // Military theme colors copied from the title screen.
    static final Color DARK_GREEN = new Color(27, 58, 27);
    static final Color OLIVE = new Color(110, 120, 60);
    static final Color TAN = new Color(210, 180, 140);

    // The headline colour differs: gold for victory, red for defeat.
    private final Color headlineColor;

    ResultScreen(String headline, Color headlineColor, String subMessage,
            int finalScore, ActionListener onPrimary, String primaryLabel,
            ActionListener onMenu) {
        this.headlineColor = headlineColor;

        setLayout(new GridBagLayout());
        setBackground(DARK_GREEN);
        setBorder(BorderFactory.createLineBorder(OLIVE, 8));

        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = 0;
        c.insets = new Insets(10, 10, 10, 10);

        // Big headline ("MISSION COMPLETE!" / "GAME OVER").
        JLabel title = new JLabel(headline);
        title.setFont(new Font("Monospaced", Font.BOLD, 48));
        title.setForeground(this.headlineColor);
        add(title, c);

        // Short congratulation / consolation message.
        c.gridy++;
        JLabel message = new JLabel(subMessage);
        message.setFont(new Font("Monospaced", Font.PLAIN, 18));
        message.setForeground(OLIVE);
        add(message, c);

        // Final score line.
        c.gridy++;
        JLabel score = new JLabel("FINAL SCORE:  " + finalScore);
        score.setFont(new Font("Monospaced", Font.BOLD, 26));
        score.setForeground(TAN);
        add(score, c);

        // Buttons row: primary action + return to menu.
        c.gridy++;
        JPanel buttons = new JPanel();
        buttons.setOpaque(false);
        buttons.setLayout(new BoxLayout(buttons, BoxLayout.X_AXIS));
        buttons.add(makeButton(primaryLabel, onPrimary));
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
