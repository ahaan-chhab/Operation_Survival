import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;

/**
 * Player class
 * Manages the soldier's position, WASD movement, aiming, shooting, and
 * rendering. It implements the existing Sprite interface so the GamePanel can
 * draw it inside the current addSprite / paintComponent loop.
 *
 * Movement uses Swing key bindings (not a raw KeyListener) so holding several
 * keys at once is reliable. The soldier faces the mouse cursor and can fire
 * bullets toward it with the left mouse button (handled by the GamePanel).
 *
 * @author Purdue CS
 * @version April 10, 2026
 */

class Player implements Sprite {

    // Position of the soldier on the battlefield
    private double x;
    private double y;

    // Uniform display/collision scale. 1.0 = the artwork's native pixel size
    // (the legacy behaviour, left untouched). Campaign levels lower this on the
    // larger maps so the soldier stays proportional to the bigger world. It is
    // applied to BOTH drawing and the collision box so they always agree, and it
    // keeps the image's original aspect ratio (width and height scale together).
    private double scale = 1.0;

    // Movement speed in pixels per frame
    private static final double SPEED = 4.0;

    // One boolean per direction lets us hold multiple keys at the same time
    private boolean up;
    private boolean down;
    private boolean left;
    private boolean right;

    // The soldier image for the currently equipped weapon (gun drawn in).
    private final BufferedImage image;

    // One sprite per weapon (indexed by WeaponType.slot - 1): pistol uses the
    // constructor's filename, SMG soldier1_silencer.png, RPG soldier1_machine.png.
    private final BufferedImage[] weaponImages =
            new BufferedImage[WeaponType.values().length];

    // The reload artwork (soldier1_reload.png). Shown instead of the normal
    // sprite only while a reload is in progress. Optional: if the file is
    // missing we simply keep drawing the normal sprite (no crash).
    private BufferedImage reloadImage;

    // --- Three-weapon arsenal ---
    // The pistol legacy constants are kept (they equal WeaponType.PISTOL's
    // values) so existing tests / HUD referencing them still work. The live
    // magazine / reserve / reload fields below always describe the EQUIPPED
    // weapon (the pistol by default), preserving all legacy behaviour.
    public static final int MAGAZINE_CAPACITY = 12;
    public static final int STARTING_RESERVE = 48;
    // Frames a reload takes. Shooting is blocked until it finishes.
    public static final int RELOAD_FRAMES = 45;
    // Current rounds in the equipped magazine and reserve (never negative).
    private int magazine = MAGAZINE_CAPACITY;
    private int reserve = STARTING_RESERVE;
    // True while a reload is counting down.
    private boolean reloading = false;
    // Frames left before the reload completes.
    private int reloadFrames = 0;

    // Which weapon is currently in the player's hands (pistol from the start).
    private WeaponType equipped = WeaponType.PISTOL;
    // Per-weapon unlock state (pistol true; SMG / RPG until a crate collected).
    private final boolean[] unlocked = new boolean[WeaponType.values().length];
    // Per-weapon stored ammo + reload state, so switching preserves each weapon.
    private final int[] mags = new int[WeaponType.values().length];
    private final int[] reserves = new int[WeaponType.values().length];
    private final boolean[] reloadingArr = new boolean[WeaponType.values().length];
    private final int[] reloadFramesArr = new int[WeaponType.values().length];

    // --- Safe-zone shooting restriction ---
    // The pixel rectangle of the safe-zone interior (set by GamePanel each
    // frame). While the player's center is inside it, firing is blocked.
    private Rectangle safeZoneBounds = null;

    // --- Transient HUD message (e.g. "Cannot fire inside safe zone") ---
    public static final int MESSAGE_FRAMES = 90;
    private String message = "";
    private int messageTimer = 0;

    // Solid obstacles the player must not walk through. Provided by the
    // GamePanel via setObstacles(). May be empty on the title screen.
    private ArrayList<Obstacle> obstacles = new ArrayList<>();

    // --- Health + damage cooldown ---
    private int health = 100;
    // How many frames the player is "immune" for after taking damage
    private int damageCooldown = 0;
    // Contact damage amount and cooldown length (in frames)
    public static final int CONTACT_DAMAGE = 10;
    public static final int DAMAGE_COOLDOWN_FRAMES = 30;
    public static final int MAX_HEALTH = 100;

    // --- Aiming + shooting ---
    public static final int SHOOTING_RANGE = 300;        // pixels (req 3)
    public static final int PLAYER_BULLET_DAMAGE = 1;    // one HP per hit
    public static final int FIRE_COOLDOWN_FRAMES = 15;   // frames between shots
    private static final double BULLET_SPEED = 8.0;      // pixels per frame

    // Angle (radians) the player is currently facing (toward the cursor)
    private double aimAngle = 0;
    // Frames left until the player can fire again
    private int fireCooldown = 0;

    /*
     * Player constructor
     * Loads the soldier image, sets the starting position, and installs the
     * WASD key bindings on the given component (the GamePanel).
     */
    public Player(String filename, double startX, double startY, JComponent inputComponent) {
        this.x = startX;
        this.y = startY;

        BufferedImage img = null;
        try {
            img = ImageIO.read(new File(filename));
        } catch (IOException e) {
            e.printStackTrace();
        }
        this.image = img;

        // Load one sprite per weapon. The pistol uses the constructor filename
        // (the legacy soldier1_gun.png); SMG uses soldier1_silencer.png and the
        // RPG soldier1_machine.png. A missing file falls back to the pistol image
        // so the soldier never disappears when that weapon is equipped.
        for (WeaponType w : WeaponType.values()) {
            BufferedImage wi = (w == WeaponType.PISTOL) ? img : null;
            if (w != WeaponType.PISTOL) {
                try {
                    wi = ImageIO.read(new File(w.spriteFile));
                } catch (IOException e) {
                    wi = null;
                }
            }
            weaponImages[w.slot - 1] = (wi != null) ? wi : img;
        }

        // Load the optional reload frame. If it is missing we just fall back to
        // the normal sprite during reloading (handled in draw()).
        try {
            this.reloadImage = ImageIO.read(new File("soldier1_reload.png"));
        } catch (IOException e) {
            this.reloadImage = null;
        }

        initArsenal();
        setupKeyBindings(inputComponent);
    }

    /*
     * (Re)initialise the arsenal to its starting state: pistol unlocked and
     * loaded, SMG / RPG locked (each still holding its own starting ammo), and
     * the pistol equipped. Called by the constructor and by resetToStart().
     */
    private void initArsenal() {
        for (WeaponType w : WeaponType.values()) {
            int idx = w.slot - 1;
            unlocked[idx] = (w == WeaponType.PISTOL);
            mags[idx] = w.magazineCapacity;
            reserves[idx] = w.startingReserve;
            reloadingArr[idx] = false;
            reloadFramesArr[idx] = 0;
        }
        equipped = WeaponType.PISTOL;
        loadEquippedMirror();
    }

    // Copy the equipped weapon's stored ammo / reload state into the live fields.
    private void loadEquippedMirror() {
        int idx = equipped.slot - 1;
        magazine = mags[idx];
        reserve = reserves[idx];
        reloading = reloadingArr[idx];
        reloadFrames = reloadFramesArr[idx];
    }

    // Store the live fields back into the equipped weapon's slot in the arrays.
    private void storeEquippedMirror() {
        int idx = equipped.slot - 1;
        mags[idx] = magazine;
        reserves[idx] = reserve;
        reloadingArr[idx] = reloading;
        reloadFramesArr[idx] = reloadFrames;
    }

    /*
     * Gives the player the list of solid obstacles to avoid. The GamePanel
     * calls this once after creating the player.
     */
    public void setObstacles(ArrayList<Obstacle> obstacles) {
        this.obstacles = obstacles;
    }

    /*
     * Test seam: sets the four movement direction flags directly.
     * In the real game these are toggled by the WASD key bindings, so this
     * does not change gameplay behavior; it only lets automated tests drive
     * movement without a keyboard or window.
     */
    public void setMovement(boolean up, boolean down, boolean left, boolean right) {
        this.up = up;
        this.down = down;
        this.left = left;
        this.right = right;
    }

    /*
     * Test seam: advances the player by a single movement frame. It just calls
     * the same private updatePosition() the game uses inside draw(), so the
     * tests exercise the real movement + collision logic without needing a
     * Graphics2D canvas.
     */
    public void step(int frameW, int frameH) {
        updatePosition(frameW, frameH);
    }

    /*
     * Installs key bindings for W/A/S/D (press AND release) on the component.
     * Pressing a key sets its boolean true; releasing sets it false.
     * WHEN_IN_FOCUSED_WINDOW makes movement work as soon as the battlefield
     * is visible, without needing to click it first.
     */
    private void setupKeyBindings(JComponent c) {
        // No component means no keyboard input (used by headless tests).
        if (c == null) {
            return;
        }
        InputMap im = c.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = c.getActionMap();

        bindMove(im, am, "up", KeyEvent.VK_W, true);
        bindMove(im, am, "up", KeyEvent.VK_W, false);
        bindMove(im, am, "down", KeyEvent.VK_S, true);
        bindMove(im, am, "down", KeyEvent.VK_S, false);
        bindMove(im, am, "left", KeyEvent.VK_A, true);
        bindMove(im, am, "left", KeyEvent.VK_A, false);
        bindMove(im, am, "right", KeyEvent.VK_D, true);
        bindMove(im, am, "right", KeyEvent.VK_D, false);

        // Pressing R starts a manual reload (release is ignored).
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_R, 0, false), "reload");
        am.put("reload", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                reload();
            }
        });
    }

    // Helper that creates one press or release binding for a direction
    private void bindMove(InputMap im, ActionMap am, String dir, int keyCode, boolean isPress) {
        // Third argument: false = key pressed, true = key released
        KeyStroke stroke = KeyStroke.getKeyStroke(keyCode, 0, !isPress);
        String name = dir + (isPress ? "Press" : "Release");
        im.put(stroke, name);
        am.put(name, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                setDirection(dir, isPress);
            }
        });
    }

    // Turns a direction flag on (pressed) or off (released)
    private void setDirection(String dir, boolean on) {
        switch (dir) {
            case "up" -> up = on;
            case "down" -> down = on;
            case "left" -> left = on;
            case "right" -> right = on;
            default -> { }
        }
    }

    /*
     * Interface draw method. The GamePanel calls this every frame to RENDER the
     * soldier. Per-frame logic (movement, cooldowns, reloads) now runs in the
     * GameSession.tick() via step(), so draw() only paints. frameW / frameH are
     * kept for the Sprite interface signature.
     */
    @Override
    public void draw(Graphics2D g, double xx, double yy, int frameW, int frameH) {
        // The artwork for the equipped weapon (falls back to the pistol image).
        BufferedImage equippedImg = weaponImages[equipped.slot - 1];
        if (equippedImg == null) {
            equippedImg = image;
        }
        // Show the reload frame while reloading (if the asset loaded); otherwise
        // fall back to the equipped weapon's sprite so the player never disappears.
        BufferedImage frame = (reloading && reloadImage != null)
                ? reloadImage : equippedImg;
        if (frame != null) {
            int dw = displayW();
            int dh = displayH();
            // Rotate the sprite about its center so the gun points at the
            // cursor. The +90 degrees assumes the artwork faces "up" by default.
            AffineTransform old = g.getTransform();
            g.rotate(aimAngle + Math.PI / 2, x + dw / 2.0, y + dh / 2.0);
            // drawImage with explicit width/height scales uniformly (same factor
            // on both axes) so the aspect ratio is preserved.
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(frame, (int) x, (int) y, dw, dh, null);
            g.setTransform(old);
        }
    }

    /*
     * Set the uniform display/collision scale (1.0 = native artwork size). The
     * GameSession applies this so sprites look proportional on the larger
     * campaign maps. It affects drawing AND the collision/center math together.
     */
    public void setScale(double scale) {
        this.scale = scale > 0 ? scale : 1.0;
    }

    public double getScale() {
        return scale;
    }

    // Displayed width/height in pixels (scale applied, aspect ratio preserved).
    // With scale == 1.0 these equal the raw image size (legacy behaviour).
    private int displayW() {
        return image != null ? Math.max(1, (int) Math.round(image.getWidth() * scale))
                : 0;
    }

    private int displayH() {
        return image != null ? Math.max(1, (int) Math.round(image.getHeight() * scale))
                : 0;
    }

    /*
     * Moves the player based on which keys are held.
     *
     * 1. Diagonal movement is normalized so it is not faster than straight
     *    movement.
     * 2. X and Y are handled separately. This means if the player walks into a
     *    wall while also pressing a second direction, the blocked axis stops
     *    but the free axis keeps going, so the player slides along the wall.
     *    This makes collision work for horizontal, vertical, and diagonal
     *    movement.
     * 3. The final position is kept inside the battlefield boundaries.
     */
    private void updatePosition(int frameW, int frameH) {
        // Tick both cooldowns down by one frame (runs even when standing still),
        // so they are independent of movement and easy to test.
        if (damageCooldown > 0) {
            damageCooldown--;
        }
        if (fireCooldown > 0) {
            fireCooldown--;
        }
        // Tick the transient HUD message down by one frame.
        if (messageTimer > 0) {
            messageTimer--;
            if (messageTimer == 0) {
                message = "";
            }
        }
        // Advance an in-progress reload even if the player is standing still
        // (or keeps moving). When it finishes, top up the magazine from the
        // reserve. Movement is never interrupted by reloading.
        if (reloading) {
            reloadFrames--;
            if (reloadFrames <= 0) {
                finishReload();
            }
        }

        // Work out the raw direction: -1, 0, or 1 on each axis
        double dx = (right ? 1 : 0) - (left ? 1 : 0);
        double dy = (down ? 1 : 0) - (up ? 1 : 0);

        // Normalize so diagonal (e.g. up+right) is not faster than straight.
        double length = Math.sqrt(dx * dx + dy * dy);
        if (length == 0) {
            return; // not moving this frame
        }
        dx = (dx / length) * SPEED;
        dy = (dy / length) * SPEED;

        int imgW = displayW();
        int imgH = displayH();

        // --- Try the horizontal move on its own ---
        double newX = x + dx;
        if (!collides(newX, y, imgW, imgH, frameW, frameH)) {
            x = newX;
        }

        // --- Try the vertical move on its own ---
        double newY = y + dy;
        if (!collides(x, newY, imgW, imgH, frameW, frameH)) {
            y = newY;
        }
    }

    /*
     * Returns true if a player box placed at (px, py) would leave the
     * battlefield or overlap any solid obstacle. A small margin (1 px) is used
     * so the player rests right against an obstacle instead of overlapping it.
     */
    private boolean collides(double px, double py, int imgW, int imgH,
                             int frameW, int frameH) {
        // Off the battlefield edge?
        if (px < 0 || py < 0 || px > frameW - imgW || py > frameH - imgH) {
            return true;
        }

        // Player's bounding box at the proposed position
        Rectangle playerBox = new Rectangle((int) px + 1, (int) py + 1,
                Math.max(1, imgW - 2), Math.max(1, imgH - 2));

        // Does it hit any obstacle?
        for (Obstacle o : obstacles) {
            if (playerBox.intersects(o.toRectangle(frameW, frameH))) {
                return true;
            }
        }
        return false;
    }

    /*
     * Aiming: point the player toward a screen position (the mouse cursor).
     * Computes the angle from the player's center to that point.
     */
    public void setAimTarget(double targetX, double targetY) {
        double dx = targetX - getCenterX();
        double dy = targetY - getCenterY();
        aimAngle = Math.atan2(dy, dx);
    }

    /*
     * Fires a bullet toward the current aim angle, if the gun is ready AND the
     * shot is allowed. Returns the new Bullet, or null when the shot is blocked
     * (cooldown, empty magazine, reloading, or standing in the safe zone).
     *
     * A successful shot consumes exactly one magazine round. If that was the
     * last round, an automatic reload is kicked off. No round is consumed when
     * the shot is blocked.
     */
    public Bullet tryFire(ArrayList<Obstacle> obstacles) {
        if (fireCooldown > 0) {
            return null; // still cycling the action between shots
        }
        if (reloading) {
            return null; // cannot shoot until the reload finishes
        }
        if (magazine <= 0) {
            // Dry: start reloading instead of firing (no ammo to consume).
            reload();
            return null;
        }
        if (isInsideSafeZone()) {
            showMessage("Cannot fire inside safe zone");
            return null; // friendly-fire restriction; ammo not consumed
        }

        // Every firing parameter comes from the equipped weapon. The pistol
        // reproduces the legacy values exactly (speed 8.0, range 300, damage 1,
        // cooldown 15). The SMG fires faster for less damage; the RPG is slow
        // but heavy and flagged as a rocket that detonates on impact.
        double speed = equipped.bulletSpeed;
        double vx = Math.cos(aimAngle) * speed;
        double vy = Math.sin(aimAngle) * speed;
        fireCooldown = equipped.fireCooldownFrames;
        magazine--; // consume one round (guarded to stay >= 0 above)
        storeEquippedMirror();
        if (magazine <= 0) {
            reload(); // empty magazine -> automatic reload
        }
        return new Bullet(getCenterX(), getCenterY(), vx, vy, obstacles,
                false, equipped.maxRange, equipped.damage,
                equipped.isRocket());
    }

    // --- Three-weapon arsenal accessors (HUD, GameSession + tests) ---

    // The currently equipped weapon.
    public WeaponType getEquipped() {
        return equipped;
    }

    // True once the given weapon has been collected from a crate (pistol always).
    public boolean isWeaponUnlocked(WeaponType w) {
        return unlocked[w.slot - 1];
    }

    // Equip a weapon if it is unlocked. Returns true when the switch happened.
    // Switching to a locked weapon (or the already-equipped one that is locked)
    // does nothing and returns false, so it never crashes or unequips the pistol.
    public boolean equip(WeaponType w) {
        if (w == null || !unlocked[w.slot - 1]) {
            return false;
        }
        if (w == equipped) {
            return true;
        }
        storeEquippedMirror();
        equipped = w;
        loadEquippedMirror();
        return true;
    }

    // Unlock a weapon from a crate and give it a fresh starting loadout. If the
    // weapon is already unlocked this does nothing (ammo is never reset or
    // duplicated), so collecting a duplicate crate cannot inflate reserves.
    public void collectWeapon(WeaponType w) {
        if (w == null) {
            return;
        }
        int idx = w.slot - 1;
        if (unlocked[idx]) {
            return; // already owned; leave its ammo untouched
        }
        unlocked[idx] = true;
        mags[idx] = w.magazineCapacity;
        reserves[idx] = w.startingReserve;
        reloadingArr[idx] = false;
        reloadFramesArr[idx] = 0;
    }

    // Ammo for an arbitrary weapon (used by the HUD unlocked-weapon strip).
    public int getMagazineFor(WeaponType w) {
        return (w == equipped) ? magazine : mags[w.slot - 1];
    }

    public int getReserveFor(WeaponType w) {
        return (w == equipped) ? reserve : reserves[w.slot - 1];
    }

    /*
     * Begins a manual reload (also used for the automatic reload when the
     * magazine empties). Ignored while already reloading or when there is no
     * reserve left and the magazine is already full, so it can neither restart
     * an active reload nor manufacture ammunition.
     */
    public void reload() {
        if (reloading) {
            return; // do not restart an in-progress reload
        }
        // Reload only affects the currently equipped weapon. Its capacity and
        // reload time come from the WeaponType (the pistol keeps 12 / 45 frames).
        int capacity = equipped.magazineCapacity;
        if (reserve <= 0 || magazine >= capacity) {
            return; // nothing to load
        }
        reloading = true;
        reloadFrames = equipped.reloadFrames;
    }

    /*
     * Completes a reload: move as many rounds as possible from the reserve into
     * the magazine (never exceeding the equipped weapon's capacity, never driving
     * the reserve below zero, and topping up by the exact remainder when
     * reserve < capacity).
     */
    private void finishReload() {
        int capacity = equipped.magazineCapacity;
        int toLoad = Math.min(capacity - magazine, reserve);
        if (toLoad < 0) {
            toLoad = 0;
        }
        magazine += toLoad;
        reserve -= toLoad;
        reloading = false;
        reloadFrames = 0;
        storeEquippedMirror();
    }

    // Is the player's center currently inside the safe-zone interior?
    public boolean isInsideSafeZone() {
        return safeZoneBounds != null
                && safeZoneBounds.contains(getCenterX(), getCenterY());
    }

    // Set the pixel rectangle of the safe-zone interior (from GamePanel).
    public void setSafeZoneBounds(Rectangle bounds) {
        this.safeZoneBounds = bounds;
    }

    // --- Ammo / reload / message accessors (HUD + tests) ---

    public int getMagazine() {
        return magazine;
    }

    public int getReserve() {
        return reserve;
    }

    public boolean isReloading() {
        return reloading;
    }

    public int getReloadFrames() {
        return reloadFrames;
    }

    // Test seam: force the equipped weapon's ammo state so reload/edge cases are
    // easy to verify. Clamped to the equipped weapon's capacity (12 for the
    // pistol, matching the legacy behaviour tests rely on).
    public void setAmmoForTest(int magazine, int reserve) {
        int capacity = equipped.magazineCapacity;
        this.magazine = Math.max(0, Math.min(capacity, magazine));
        this.reserve = Math.max(0, reserve);
        storeEquippedMirror();
    }

    private void showMessage(String text) {
        this.message = text;
        this.messageTimer = MESSAGE_FRAMES;
    }

    // Public hook so GameSession can surface a transient HUD message (e.g. an
    // "already collected" crate notice) without exposing the private setter.
    public void showCollectedMessage(String text) {
        showMessage(text);
    }

    // Current transient HUD message ("" when none is active).
    public String getMessage() {
        return messageTimer > 0 ? message : "";
    }

    public double getAimAngle() {
        return aimAngle;
    }

    public int getFireCooldown() {
        return fireCooldown;
    }

    /*
     * Places the player so that its center is at the given pixel point. Used
     * by the GamePanel to spawn the player inside the safe zone once the
     * battlefield has a real size.
     */
    public void setPositionCenter(double cx, double cy) {
        this.x = cx - displayW() / 2.0;
        this.y = cy - displayH() / 2.0;
    }

    public double getCenterX() {
        return x + displayW() / 2.0;
    }

    public double getCenterY() {
        return y + displayH() / 2.0;
    }

    /*
     * Reduces the player's health by the given amount and starts the damage
     * cooldown. If the player is already cooling down, this does nothing and
     * returns false; otherwise it returns true. Health never drops below 0.
     */
    public boolean takeDamage(int amount) {
        if (damageCooldown > 0) {
            return false; // still immune from a recent hit
        }
        health = Math.max(0, health - amount);
        damageCooldown = DAMAGE_COOLDOWN_FRAMES;
        return true;
    }

    public int getHealth() {
        return health;
    }

    /*
     * Set the player's health directly, clamped to [0, MAX_HEALTH]. Used by the
     * campaign carry-over (GameSession) to restore a run's health at the start of
     * the next level. A fresh player starts at MAX_HEALTH, so this is only ever
     * called to carry a damaged state forward, never to heal past full.
     */
    public void setHealth(int value) {
        health = Math.max(0, Math.min(MAX_HEALTH, value));
    }

    // Bounding box of the player, used for contact detection with enemies.
    public Rectangle getBounds() {
        return new Rectangle((int) x, (int) y, displayW(), displayH());
    }

    // Frames remaining before the player can be damaged again (for tests/HUD)
    public int getDamageCooldown() {
        return damageCooldown;
    }

    // True once the player's health has reached zero (used by GameSession).
    public boolean isDead() {
        return health <= 0;
    }

    /*
     * Reset every per-run player value back to its starting state so a fresh
     * game (Restart / Play Again) never keeps the previous run's health, ammo,
     * cooldowns, reload, aim, held keys, or HUD message. The position is NOT
     * touched here because it depends on the battlefield size; GameSession
     * re-places the player via setPositionCenter() on the next frame.
     */
    public void resetToStart() {
        health = MAX_HEALTH;
        // Restore the full starting arsenal: pistol unlocked and loaded, SMG /
        // RPG locked, pistol equipped, no in-progress reload. This guarantees a
        // fresh restart never carries over collected weapons or their ammo.
        initArsenal();
        fireCooldown = 0;
        damageCooldown = 0;
        message = "";
        messageTimer = 0;
        aimAngle = 0;
        up = false;
        down = false;
        left = false;
        right = false;
    }

    // Interface getters used by the GamePanel draw loop
    @Override
    public double getX() {
        return this.x;
    }

    @Override
    public double getY() {
        return this.y;
    }
}
