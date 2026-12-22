import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.List;

/**
 * TitleScreen class
 * A simple Swing panel shown when the game first opens.
 * It displays the game title, the objective, the planned controls, and a level
 * SELECTOR: one button per campaign level. Every level is selectable from the
 * menu (the campaign can be entered at any stage for testing / replay); starting
 * one always begins a fresh battlefield state for that level. A legacy "START
 * GAME" action is still supported for the single-battlefield build.
 *
 * @author Purdue CS
 * @version April 10, 2026
 */

class TitleScreen extends JPanel {

    /** Notified with the 1-based level the player chose to start. */
    interface LevelSelectHandler {
        void start(int level);
    }

    // Military theme colors that match the battlefield
    private static final Color DARK_GREEN = new Color(27, 58, 27);
    private static final Color OLIVE = new Color(110, 120, 60);
    private static final Color TAN = new Color(210, 180, 140);

    // The level cards, in display order.
    private final List<JButton> levelButtons = new ArrayList<>();

    /*
     * TitleScreen constructor
     * Takes a {@link LevelSelectHandler} invoked with the chosen level number when
     * the player clicks one of the three level buttons. The panel builds its own
     * title, objective, control list, and the per-level buttons.
     */
    public TitleScreen(LevelSelectHandler onSelect) {
        // GridBagLayout keeps everything centered as a single column
        setLayout(new GridBagLayout());
        setBackground(DARK_GREEN);
        setBorder(BorderFactory.createLineBorder(OLIVE, 8));

        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = 0;
        c.insets = new Insets(10, 10, 10, 10);

        // Big game title
        JLabel title = new JLabel("OPERATION SURVIVAL");
        title.setFont(new Font("Monospaced", Font.BOLD, 48));
        title.setForeground(TAN);
        add(title, c);

        // Short objective line
        c.gridy++;
        JLabel objective = new JLabel(
                "Survive enemy forces across three increasingly difficult stages.");
        objective.setFont(new Font("Monospaced", Font.PLAIN, 16));
        objective.setForeground(OLIVE);
        add(objective, c);

        // Controls box (transparent so the green shows through)
        c.gridy++;
        JPanel controls = new JPanel();
        controls.setOpaque(false);
        controls.setLayout(new BoxLayout(controls, BoxLayout.Y_AXIS));
        controls.add(controlLine("WASD", "Move"));
        controls.add(controlLine("Mouse", "Aim"));
        controls.add(controlLine("Left Click", "Shoot"));
        controls.add(controlLine("1", "Equip Pistol"));
        controls.add(controlLine("2", "Equip SMG (find crate)"));
        controls.add(controlLine("3", "Equip RPG (find crate)"));
        controls.add(controlLine("R", "Reload current weapon"));
        controls.add(controlLine("E", "Collect weapon crate"));
        add(controls, c);

        // "SELECT OPERATION" heading above the level buttons.
        c.gridy++;
        JLabel select = new JLabel("SELECT OPERATION");
        select.setFont(new Font("Monospaced", Font.BOLD, 18));
        select.setForeground(GOLD);
        add(select, c);

        // One button per campaign level; clicking starts that level fresh.
        c.gridy++;
        JPanel levelPanel = new JPanel();
        levelPanel.setOpaque(false);
        levelPanel.setLayout(new BoxLayout(levelPanel, BoxLayout.Y_AXIS));
        for (int i = 1; i <= CampaignProgress.TOTAL_LEVELS; i++) {
            JButton b = makeLevelButton(LevelConfig.campaign(i), onSelect);
            levelButtons.add(b);
            levelPanel.add(b);
            levelPanel.add(Box.createVerticalStrut(8));
        }
        add(levelPanel, c);
    }

    // Build one labelled level button wired to the selector.
    private JButton makeLevelButton(LevelConfig level, LevelSelectHandler onSelect) {
        int n = level.number();
        JButton b = new JButton("LEVEL " + n + " - " + level.name());
        b.setFont(new Font("Monospaced", Font.BOLD, 18));
        b.setForeground(DARK_GREEN);
        b.setBackground(TAN);
        b.setFocusPainted(false);
        b.setAlignmentX(Component.CENTER_ALIGNMENT);
        b.setCursor(new Cursor(Cursor.HAND_CURSOR));
        b.setToolTipText(level.description());
        b.addActionListener(e -> onSelect.start(n));
        return b;
    }

    // Mark a level button as completed (cosmetic; every level stays selectable).
    public void markCompleted(int level) {
        if (level >= 1 && level <= levelButtons.size()) {
            JButton b = levelButtons.get(level - 1);
            String text = b.getText();
            if (!text.endsWith(" [CLEARED]")) {
                b.setText(text + "  [CLEARED]");
            }
        }
    }

    // Helper that builds one "KEY: Action" line for the controls list
    private JLabel controlLine(String key, String action) {
        JLabel label = new JLabel(key + ": " + action);
        label.setFont(new Font("Monospaced", Font.PLAIN, 18));
        label.setForeground(TAN);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        return label;
    }

    // Gold accent reused locally.
    private static final Color GOLD = new Color(240, 200, 80);
}
