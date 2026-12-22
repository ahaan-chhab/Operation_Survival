import java.awt.*;
import java.awt.geom.GeneralPath;

/**
 * WeaponCrate class
 *
 * A stationary, world-positioned supply crate that hands the player a weapon
 * (SMG or RPG) when they stand near it and press E. Crates are NOT solid: they
 * sit in open, reachable ground and the player walks up to them. This class is
 * headless logic + a self-contained {@link Graphics2D} renderer (no external
 * images), so {@link GameSession} and the JUnit tests can drive pickup without a
 * window while {@link GamePanel} draws the crate and its prompt in world space.
 *
 * A crate is drawn as a colored military box with a simple weapon silhouette so
 * an SMG crate reads differently from an RPG crate. Once collected it stops being
 * drawn / hinted.
 *
 * @author Purdue CS
 * @version April 10, 2026
 */

class WeaponCrate {

    // Interaction radius (world pixels): the player must be within this of the
    // crate's center before E will collect it.
    public static final int INTERACT_RADIUS = 90;

    // Crate footprint in world pixels (top-left + size).
    private final double x;
    private final double y;
    private final int width;
    private final int height;

    // The weapon this crate grants (SMG or RPG).
    private final WeaponType weapon;

    // False until the player collects it (then it is removed from the world).
    private boolean collected = false;

    WeaponCrate(double x, double y, WeaponType weapon) {
        this.x = x;
        this.y = y;
        this.width = 56;
        this.height = 44;
        this.weapon = weapon;
    }

    // --- Geometry ---

    double getCenterX() {
        return x + width / 2.0;
    }

    double getCenterY() {
        return y + height / 2.0;
    }

    Rectangle getBounds() {
        return new Rectangle((int) x, (int) y, width, height);
    }

    WeaponType getWeapon() {
        return weapon;
    }

    boolean isCollected() {
        return collected;
    }

    void markCollected() {
        collected = true;
    }

    /*
     * Is the given world point (the player's center) close enough to interact?
     */
    boolean isPlayerInRange(double playerCX, double playerCY) {
        double dx = playerCX - getCenterX();
        double dy = playerCY - getCenterY();
        return Math.sqrt(dx * dx + dy * dy) <= INTERACT_RADIUS;
    }

    /** The prompt text shown above the crate when the player is close. */
    String promptText() {
        return "Press E to collect " + weapon.displayName;
    }

    /** Short "already collected" line shown if the weapon is owned. */
    String alreadyText() {
        return weapon.displayName + " already collected";
    }

    /*
     * Crate colors: SMG is olive/steel with a rifle silhouette; RPG is a darker
     * crate with a red band and a rocket silhouette. Distinct color + symbol.
     */
    private Color bodyColor() {
        return weapon == WeaponType.RPG
                ? new Color(96, 70, 44) : new Color(96, 110, 70);
    }

    private Color edgeColor() {
        return weapon == WeaponType.RPG
                ? new Color(60, 40, 24) : new Color(56, 66, 40);
    }

    private Color accentColor() {
        return weapon == WeaponType.RPG
                ? new Color(200, 60, 50) : new Color(210, 210, 180);
    }

    /*
     * Draws the crate in world coordinates. {@code showPrompt} adds the floating
     * "Press E" hint above the box (only when the player is in range).
     */
    void draw(Graphics2D g2, boolean showPrompt) {
        Rectangle r = getBounds();
        // Body
        g2.setColor(bodyColor());
        g2.fillRect(r.x, r.y, r.width, r.height);
        // Border
        g2.setColor(edgeColor());
        g2.setStroke(new BasicStroke(3f));
        g2.drawRect(r.x, r.y, r.width, r.height);
        g2.setStroke(new BasicStroke(1f));
        // Corner braces (military shipping-crate look)
        g2.setColor(accentColor());
        int cb = 8;
        g2.drawLine(r.x, r.y, r.x + cb, r.y);
        g2.drawLine(r.x, r.y, r.x, r.y + cb);
        g2.drawLine(r.x + r.width, r.y, r.x + r.width - cb, r.y);
        g2.drawLine(r.x + r.width, r.y, r.x + r.width, r.y + cb);
        g2.drawLine(r.x, r.y + r.height, r.x + cb, r.y + r.height);
        g2.drawLine(r.x, r.y + r.height, r.x, r.y + r.height - cb);
        g2.drawLine(r.x + r.width, r.y + r.height, r.x + r.width - cb, r.y + r.height);
        g2.drawLine(r.x + r.width, r.y + r.height, r.x + r.width, r.y + r.height - cb);
        // Simple weapon silhouette (drawn, not an image)
        g2.setColor(accentColor());
        if (weapon == WeaponType.RPG) {
            drawRocketGlyph(g2, r);
        } else {
            drawSmgGlyph(g2, r);
        }

        if (showPrompt) {
            drawPrompt(g2, r);
        }
    }

    // A compact submachine-gun silhouette centred in the crate box.
    private void drawSmgGlyph(Graphics2D g2, Rectangle r) {
        int cx = r.x + r.width / 2;
        int cy = r.y + r.height / 2;
        // Barrel
        g2.fillRect(cx - 16, cy - 3, 28, 5);
        // Body
        g2.fillRect(cx - 16, cy - 5, 12, 10);
        // Magazine (down-forward)
        g2.fillRect(cx - 6, cy + 2, 5, 9);
        // Grip
        g2.fillRect(cx - 15, cy + 2, 4, 8);
    }

    // A compact rocket / tube silhouette centred in the crate box.
    private void drawRocketGlyph(Graphics2D g2, Rectangle r) {
        int cx = r.x + r.width / 2;
        int cy = r.y + r.height / 2;
        // Tube
        g2.fillRect(cx - 18, cy - 3, 30, 6);
        // Warhead cone
        GeneralPath cone = new GeneralPath();
        cone.moveTo(cx + 12, cy - 6);
        cone.lineTo(cx + 22, cy);
        cone.lineTo(cx + 12, cy + 6);
        cone.closePath();
        g2.fill(cone);
        // Fins
        g2.fillRect(cx - 18, cy - 7, 4, 4);
        g2.fillRect(cx - 18, cy + 3, 4, 4);
    }

    // "Press E to collect X" in a small dark bubble above the crate.
    private void drawPrompt(Graphics2D g2, Rectangle r) {
        String text = promptText();
        g2.setFont(new Font("Monospaced", Font.BOLD, 13));
        FontMetrics fm = g2.getFontMetrics();
        int tw = fm.stringWidth(text);
        int th = fm.getHeight();
        int bx = r.x + r.width / 2 - tw / 2 - 6;
        int by = r.y - th - 10;
        g2.setColor(new Color(15, 15, 15, 210));
        g2.fillRoundRect(bx, by, tw + 12, th + 6, 8, 8);
        g2.setColor(new Color(245, 220, 140));
        g2.drawString(text, bx + 6, by + 4 + fm.getAscent());
    }
}
