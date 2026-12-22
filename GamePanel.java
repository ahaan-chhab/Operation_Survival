import javax.swing.*;
import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.Random;

/**
 * GamePanel class
 * A thin Swing "view" for one game. It owns nothing about the rules: the player,
 * enemies, bullets, score, camera, victory/defeat/level-complete, and restart all
 * live in the headless {@link GameSession}. This panel only:
 *   1. starts a repaint timer and calls session.tick() once per frame,
 *   2. forwards mouse / WASD / R input to the session (converting the mouse from
 *      screen to WORLD coordinates first, so aiming works while the camera moves),
 *   3. draws the level using a {@link java.awt.Graphics2D} camera transform.
 *
 * Rendering is split cleanly:
 *  - WORLD layer (terrain, obstacles, safe-zone fence, sprites, bullets, enemy
 *    health bars) is drawn through a translated copy of the graphics
 *    ({@code g2.create()} then {@code translate(-camX, -camY)}) so the camera
 *    scrolls the (larger) map without moving any game logic. Collision and AI
 *    happen entirely in world space inside the session and are unaffected.
 *  - SCREEN layer (border, player health bar, ammo HUD, messages, crosshair,
 *    objective text) is drawn in ordinary viewport pixels so the HUD never slides.
 *
 * In the LEGACY single battlefield the camera is always (0,0) and the world equals
 * the viewport, so the translated layer is pixel-identical to the old renderer.
 *
 * When the session reports the game ended (victory / level-complete / defeat) the
 * panel stops its timer (so nothing keeps acting and no loop lingers) and notifies
 * Main through a {@link GameEndHandler} so the matching screen can be shown.
 *
 * @author Purdue CS
 * @version April 10, 2026
 */

class GamePanel extends JPanel {
    /**
     * Notified once when this game ends, carrying the terminal state and the
     * running score so Main can switch to the victory / transition / game-over
     * screen.
     */
    interface GameEndHandler {
        void handle(GameState endState, int finalScore);
    }

    // The headless rules engine for this game.
    private final GameSession session;

    // The level blueprint (null in the legacy single-battlefield path). Drives
    // the terrain palette and the final-bunker objective rendering.
    private final LevelConfig config;

    // Battlefield decorations, stored as fractions of the WORLD size so the map
    // looks correct regardless of the fixed viewport (Purely visual.)
    private final double[][] grassTufts;   // {x, y}
    private final double[][] dirtPatches;  // {x, y, width, height}
    private final double[][] rocks;        // {x, y, radius}

    // The repaint loop. Kept as a field so it can be stopped on game end / when
    // the panel is discarded, preventing leftover timers / game loops.
    private final Timer timer;

    // Current mouse position (screen pixels; for drawing the crosshair).
    private int mouseX;
    private int mouseY;

    // Held movement keys, mirrored into the session each change so the
    // headless session never needs to know about Swing key bindings.
    private boolean keyUp;
    private boolean keyDown;
    private boolean keyLeft;
    private boolean keyRight;

    // Who to call when the game ends (set by Main).
    private GameEndHandler endHandler;

    /*
     * Legacy single-battlefield panel. Builds the original GameSession and keeps
     * the military grass-green background, exactly as before.
     */
    public GamePanel(Color color) {
        this(null, null, color);
    }

    /*
     * Campaign panel: plays one LevelConfig, optionally seeded from a carried
     * CampaignProgress. The viewport stays fixed; the world is larger and the
     * camera scrolls it.
     */
    public GamePanel(LevelConfig config, CampaignProgress carry, Color color) {
        this.config = config;
        setBackground(terrainBackground(color));
        setFocusable(true);

        // Build the random-but-fixed battlefield layout once (seeded so the
        // decorations never change between repaints / frames).
        Random rng = new Random(1337);
        grassTufts = buildGrassTufts(rng, 260);
        dirtPatches = buildDirtPatches(rng, 10);
        rocks = buildRocks(rng, 18);

        // Create the headless game. It implements the result callback so the
        // panel can react to victory / level-complete / defeat.
        if (config != null) {
            session = new GameSession(config, carry, 0, 0,
                    new GameResultListener() {
                        @Override
                        public void onVictory(int finalScore) {
                            handleGameEnd(GameState.VICTORY, finalScore);
                        }

                        @Override
                        public void onGameOver(int finalScore) {
                            handleGameEnd(GameState.GAME_OVER, finalScore);
                        }

                        @Override
                        public void onLevelComplete(int levelNumber,
                                int finalScore) {
                            handleGameEnd(GameState.LEVEL_COMPLETE, finalScore);
                        }
                    });
        } else {
            session = new GameSession(0, 0, new GameResultListener() {
                @Override
                public void onVictory(int finalScore) {
                    handleGameEnd(GameState.VICTORY, finalScore);
                }

                @Override
                public void onGameOver(int finalScore) {
                    handleGameEnd(GameState.GAME_OVER, finalScore);
                }
            });
        }

        // Hide the system cursor so our drawn crosshair is the only pointer.
        setCursor(transparentCursor());

        // The player aims toward the mouse and fires on a left click. The aim
        // point is converted from screen to WORLD space so it tracks the cursor
        // correctly no matter where the camera currently is.
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e)) {
                    session.tryFire();
                }
            }
        });
        addMouseMotionListener(new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                updateAim(e.getX(), e.getY());
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                updateAim(e.getX(), e.getY());
            }
        });

        // Install WASD + R on this panel, routing them to the session.
        setupKeyBindings();

        // The game loop: one repaint (and one simulation tick inside it) per
        // frame. Stopped automatically when the game ends.
        timer = new Timer(64, this::onFrame);
        timer.start();
    }

    // Store the screen mouse point and hand the session a WORLD aim target.
    private void updateAim(int sx, int sy) {
        mouseX = sx;
        mouseY = sy;
        session.setAimTarget(session.screenToWorldX(sx),
                session.screenToWorldY(sy));
    }

    // The terrain base color: the campaign overrides the palette per level; the
    // legacy path keeps the color Main passed in.
    private Color terrainBackground(Color passed) {
        if (config == null) {
            return passed;
        }
        return switch (config.terrain()) {
            case DESERT -> new Color(201, 168, 110);
            case HEADQUARTERS -> new Color(64, 66, 74);
            case BATTLEFIELD -> new Color(58, 96, 46);
        };
    }

    // One frame: advance the simulation, then repaint the scene.
    private void onFrame(ActionEvent e) {
        session.tick(getWidth(), getHeight());
        repaint();
    }

    // Let Main register what to do when the game ends.
    public void setGameEndHandler(GameEndHandler handler) {
        this.endHandler = handler;
    }

    // Expose the session for tests / inspection.
    public GameSession getSession() {
        return session;
    }

    // The level blueprint this panel is playing (null in legacy mode).
    public LevelConfig getLevelConfig() {
        return config;
    }

    // Stop the loop. Called on game end and again by Main when this panel is
    // about to be replaced, so no stray timer keeps running.
    public void stopGameLoop() {
        if (timer.isRunning()) {
            timer.stop();
        }
    }

    // The game has ended: freeze the simulation, then tell Main.
    private void handleGameEnd(GameState endState, int finalScore) {
        stopGameLoop();
        if (endHandler != null) {
            endHandler.handle(endState, finalScore);
        }
    }

    // ------------------------------------------------------------------
    // Input plumbing
    // ------------------------------------------------------------------

    /*
     * WASD movement and R reload, bound to this panel for the focused window.
     * Each press/release toggles one boolean and pushes the combined state to
     * the session, which only applies it while playing.
     */
    private void setupKeyBindings() {
        InputMap im = getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = getActionMap();
        bindMove(im, am, "up", KeyEvent.VK_W, true);
        bindMove(im, am, "up", KeyEvent.VK_W, false);
        bindMove(im, am, "down", KeyEvent.VK_S, true);
        bindMove(im, am, "down", KeyEvent.VK_S, false);
        bindMove(im, am, "left", KeyEvent.VK_A, true);
        bindMove(im, am, "left", KeyEvent.VK_A, false);
        bindMove(im, am, "right", KeyEvent.VK_D, true);
        bindMove(im, am, "right", KeyEvent.VK_D, false);

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_R, 0, false), "reload");
        am.put("reload", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                session.reload();
            }
        });

        // Number keys switch the equipped weapon. A locked slot is ignored by the
        // session (switchWeapon returns false) so nothing crashes or unequips.
        bindWeapon(im, am, "1", KeyEvent.VK_1, WeaponType.PISTOL);
        bindWeapon(im, am, "2", KeyEvent.VK_2, WeaponType.SMG);
        bindWeapon(im, am, "3", KeyEvent.VK_3, WeaponType.RPG);

        // E collects the nearest in-range uncollected weapon crate.
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_E, 0, false), "interact");
        am.put("interact", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                session.interact();
            }
        });
    }

    // Binds one number key to switch to the given weapon.
    private void bindWeapon(InputMap im, ActionMap am, String key, int keyCode,
            WeaponType weapon) {
        String name = "weapon" + key;
        im.put(KeyStroke.getKeyStroke(keyCode, 0, false), name);
        am.put(name, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                session.switchWeapon(weapon);
            }
        });
    }

    private void bindMove(InputMap im, ActionMap am, String dir, int keyCode,
            boolean isPress) {
        KeyStroke stroke = KeyStroke.getKeyStroke(keyCode, 0, !isPress);
        String name = dir + (isPress ? "Press" : "Release");
        im.put(stroke, name);
        am.put(name, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                setDirection(dir, isPress);
                session.setMovement(keyUp, keyDown, keyLeft, keyRight);
            }
        });
    }

    private void setDirection(String dir, boolean on) {
        switch (dir) {
            case "up" -> keyUp = on;
            case "down" -> keyDown = on;
            case "left" -> keyLeft = on;
            case "right" -> keyRight = on;
            default -> { }
        }
    }

    // An invisible cursor so the battlefield only shows our crosshair.
    private Cursor transparentCursor() {
        BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        return Toolkit.getDefaultToolkit().createCustomCursor(
                img, new Point(0, 0), "crosshair");
    }

    // ------------------------------------------------------------------
    // Rendering (draws whatever the session currently holds)
    // ------------------------------------------------------------------

    @Override
    protected void paintComponent(Graphics g) {
        // This super call is required!
        super.paintComponent(g);

        Graphics2D g2 = (Graphics2D) g;
        // Makes the battlefield shapes look smooth instead of jagged
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);

        int w = getWidth();
        int h = getHeight();

        // World dimensions: the campaign world is larger than the viewport; the
        // legacy world equals the viewport.
        int worldW = session.isCampaign() ? session.worldWidth() : w;
        int worldH = session.isCampaign() ? session.worldHeight() : h;
        // Camera offset (always 0,0 in legacy mode -> identical to old renderer).
        double camX = session.getCamX();
        double camY = session.getCamY();

        // ---- WORLD layer: translated by the camera via a child Graphics2D ----
        Graphics2D wg = (Graphics2D) g2.create();
        try {
            wg.translate(-camX, -camY);

            // Terrain background fills the whole world (not just the viewport) so
            // scrolling never reveals the panel default colour.
            wg.setColor(getBackground());
            wg.fillRect((int) camX, (int) camY, w, h);

            drawDirtPatches(wg, worldW, worldH);
            drawRocks(wg, worldW, worldH);
            drawGroundTexture(wg, worldW, worldH);
            drawObstacles(wg, worldW, worldH);
            drawBunkerObjective(wg);
            drawSafeZone(wg, worldW, worldH);

            // Loop through the live sprites (player + enemies) and draw each.
            for (Sprite s : session.getSprites()) {
                s.draw(wg, s.getX(), s.getY(), worldW, worldH);
            }

            // Draw bullets on top of the sprites
            for (Bullet b : session.getBullets()) {
                b.draw(wg);
            }

            // Weapon crates (campaign). Draw uncollected ones; show the "Press E"
            // prompt only when the player is within interaction range.
            if (session.isCampaign()) {
                Player p = session.getPlayer();
                double pcx = p.getCenterX();
                double pcy = p.getCenterY();
                for (WeaponCrate c : session.getCrates()) {
                    if (!c.isCollected()) {
                        c.draw(wg, c.isPlayerInRange(pcx, pcy));
                    }
                }
            }

            // Explosion blasts (purely visual; damage is applied in the session).
            for (Explosion ex : session.getExplosions()) {
                ex.draw(wg);
            }

            // Floating health bars above every living enemy.
            if (session.isCampaign()) {
                for (Enemy e : session.getPatrols()) {
                    drawEnemyHealthBar(wg, e);
                }
                for (HeavyChasingEnemy e : session.getHeavies()) {
                    drawEnemyHealthBar(wg, e);
                }
            } else {
                drawEnemyHealthBar(wg, session.getPatrol());
                drawEnemyHealthBar(wg, session.getHeavy());
            }
        } finally {
            wg.dispose();
        }

        // ---- SCREEN layer: fixed HUD, never moved by the camera ----
        drawBattlefieldBorder(g2, w, h);

        // Edge arrows for off-screen enemies and uncollected crates. Drawn before
        // the HUD panels so the health bar / ammo / objective never sit under them.
        if (session.isCampaign()) {
            drawOffscreenIndicators(g2, w, h, camX, camY);
        }

        drawHealthBar(g2);
        drawAmmoHud(g2, w, h);
        drawObjectiveHud(g2, w, h);

        // Draw a bullseye/crosshair where the mouse is aiming (screen space).
        drawCrosshair(g2, mouseX, mouseY);
    }

    /*
     * Draws a simple bullseye/crosshair at the given point using Graphics2D.
     */
    private void drawCrosshair(Graphics2D g2, int cx, int cy) {
        int r = 12;
        g2.setColor(new Color(220, 40, 40));
        g2.drawOval(cx - r, cy - r, r * 2, r * 2);          // outer ring
        g2.drawOval(cx - 2, cy - 2, 4, 4);                  // center dot
        g2.drawLine(cx - r - 6, cy, cx - r + 4, cy);        // left tick
        g2.drawLine(cx + r - 4, cy, cx + r + 6, cy);        // right tick
        g2.drawLine(cx, cy - r - 6, cx, cy - r + 4);        // top tick
        g2.drawLine(cx, cy + r - 4, cx, cy + r + 6);        // bottom tick
    }

    /*
     * Draws a small floating health bar above a Patrol Soldier. Does nothing if
     * the enemy is null (already defeated / removed).
     */
    private void drawEnemyHealthBar(Graphics2D g2, Enemy e) {
        if (e == null) {
            return;
        }
        Rectangle b = e.getBounds();
        drawEnemyBar(g2, b.x, b.y - 8, b.width, e.getHealthPercent());
    }

    /*
     * Draws a small floating health bar above the Heavy Chasing Soldier.
     */
    private void drawEnemyHealthBar(Graphics2D g2, HeavyChasingEnemy e) {
        if (e == null) {
            return;
        }
        Rectangle b = e.getBounds();
        drawEnemyBar(g2, b.x, b.y - 8, b.width, e.getHealthPercent());
    }

    /*
     * Shared health-bar renderer for any enemy. The fill width is the health
     * percentage, green (high) -> yellow (medium) -> red (low).
     */
    private void drawEnemyBar(Graphics2D g2, int x, int top, int barW,
            double pct) {
        int barH = 5;
        g2.setColor(new Color(30, 30, 30));
        g2.fillRect(x - 1, top - 1, barW + 2, barH + 2);
        Color fill;
        if (pct > 0.5) {
            fill = new Color(60, 200, 70);      // green: healthy
        } else if (pct > 0.25) {
            fill = new Color(230, 200, 50);     // yellow: hurt
        } else {
            fill = new Color(210, 60, 50);      // red: nearly dead
        }
        g2.setColor(fill);
        g2.fillRect(x, top, Math.max(0, (int) Math.round(barW * pct)), barH);
    }

    /*
     * Draws the military safe zone fence (visual only; collision lives in the
     * session's obstacle list) plus a gate and a "SAFE ZONE" label. Works in both
     * legacy (fractional) and campaign (absolute) obstacle modes.
     */
    private void drawSafeZone(Graphics2D g2, int w, int h) {
        for (Obstacle o : session.getObstacles()) {
            if (!o.isFence()) {
                continue;
            }
            Rectangle r = o.toRectangle(w, h);
            // Dark green frame.
            g2.setColor(new Color(40, 70, 35));
            g2.fillRect(r.x, r.y, r.width, r.height);
            // Lighter chain-link cross-hatch inside the rail.
            g2.setColor(new Color(150, 165, 140));
            int step = 6;
            for (int xx = r.x; xx < r.x + r.width; xx += step) {
                g2.drawLine(xx, r.y, Math.min(xx + step, r.x + r.width),
                        r.y + r.height);
                g2.drawLine(xx, r.y + r.height,
                        Math.min(xx + step, r.x + r.width), r.y);
            }
        }

        // Gate: two open posts on either side of the top-wall gap.
        Rectangle gate = (config != null) ? config.gateRect()
                : SafeZone.gatePixels(w, h);
        int postW = Math.max(3, w / 120);
        int postH = Math.max(12, h / 33);
        g2.setColor(new Color(90, 70, 40));
        g2.fillRect(gate.x - postW, gate.y - postH + 2, postW, postH);
        g2.fillRect(gate.x + gate.width, gate.y - postH + 2, postW, postH);
        // Red "gate open" stripes between the posts.
        g2.setColor(new Color(180, 50, 40));
        g2.drawRect(gate.x, gate.y - 2, gate.width, 3);

        // A small military sign inside the zone.
        Rectangle sz = (config != null) ? config.safeZoneOuter() : null;
        int labelX;
        int labelY;
        if (sz != null) {
            labelX = sz.x + 12;
            labelY = sz.y + sz.height / 2;
        } else {
            labelX = (int) (0.05 * w);
            labelY = (int) (0.88 * h);
        }
        g2.setColor(new Color(225, 225, 210));
        g2.setFont(new Font("Monospaced", Font.BOLD, Math.max(10, w / 80)));
        g2.drawString("SAFE ZONE", labelX, labelY);
    }

    private void drawHealthBar(Graphics2D g2) {
        int barX = 16;
        int barY = 16;
        int barW = 200;
        int barH = 22;
        Player player = session.getPlayer();
        int health = player.getHealth();
        double fraction = Math.max(0, Math.min(1,
                health / (double) Player.MAX_HEALTH));

        // Frame
        g2.setColor(new Color(40, 40, 40));
        g2.fillRect(barX, barY, barW, barH);
        // Fill (green -> red as health drops)
        g2.setColor(new Color((int) (255 * (1 - fraction)),
                (int) (180 * fraction), 60));
        g2.fillRect(barX + 2, barY + 2, (int) ((barW - 4) * fraction), barH - 4);
        // Border
        g2.setColor(new Color(200, 180, 140));
        g2.drawRect(barX, barY, barW, barH);
        // Text
        g2.setColor(new Color(245, 245, 245));
        g2.setFont(new Font("Monospaced", Font.BOLD, 14));
        g2.drawString("HEALTH: " + health, barX + barW + 10, barY + 16);
    }

    /*
     * Draws the pistol ammunition "mag / reserve", a RELOADING hint, and any
     * transient center message.
     */
    private void drawAmmoHud(Graphics2D g2, int w, int h) {
        Player player = session.getPlayer();
        WeaponType equipped = player.getEquipped();
        String ammo = player.getMagazine() + " / " + player.getReserve();
        int pad = 16;

        g2.setFont(new Font("Monospaced", Font.BOLD, Math.max(16, w / 45)));
        int textW = g2.getFontMetrics().stringWidth(ammo);
        int boxW = textW + 16;
        int boxX = w - pad - boxW;
        int boxY = h - pad - 30;

        // Weapon name directly above the ammo box (right-aligned with it).
        String label = equipped.displayName;
        g2.setFont(new Font("Monospaced", Font.BOLD, Math.max(13, w / 60)));
        int lw = g2.getFontMetrics().stringWidth(label);
        int lx = boxX + boxW / 2 - lw / 2;
        int ly = boxY - 8;
        g2.setColor(new Color(20, 20, 20, 200));
        g2.fillRect(lx - 6, ly - 13, lw + 12, 18);
        g2.setColor(new Color(245, 220, 140));
        g2.drawString(label, lx, ly);

        g2.setFont(new Font("Monospaced", Font.BOLD, Math.max(16, w / 45)));
        // Background box
        g2.setColor(new Color(30, 30, 30));
        g2.fillRect(boxX, boxY, boxW, 30);
        g2.setColor(new Color(200, 180, 140));
        g2.drawRect(boxX, boxY, boxW, 30);
        // Ammo text
        g2.setColor(new Color(245, 245, 245));
        g2.drawString(ammo, boxX + 8, boxY + 21);

        // Reloading hint just left of the ammo box.
        if (player.isReloading()) {
            g2.setColor(new Color(230, 200, 50));
            g2.drawString("RELOADING...", boxX - g2.getFontMetrics()
                    .stringWidth("RELOADING...") - 12, boxY + 21);
        }

        // Unlocked-weapon strip (1 = Pistol, 2 = SMG, 3 = RPG). The equipped slot is
        // highlighted; locked slots show a dash so the player sees what to collect.
        if (session.isCampaign()) {
            drawWeaponStrip(g2, player, boxX, boxY - 34);
        }

        // Transient center message (e.g. safe-zone fire restriction, crate pickup).
        String msg = player.getMessage();
        if (!msg.isEmpty()) {
            g2.setFont(new Font("Monospaced", Font.BOLD, Math.max(14, w / 55)));
            g2.setColor(new Color(220, 80, 70));
            int mw = g2.getFontMetrics().stringWidth(msg);
            g2.drawString(msg, (w - mw) / 2, (int) (h * 0.12));
        }
    }

    /*
     * A compact row of the three arsenal slots, right-aligned above the ammo box.
     * Unlocked-and-equipped is highlighted amber; unlocked-but-stowed is plain;
     * locked shows its number with a dash placeholder.
     */
    private void drawWeaponStrip(Graphics2D g2, Player player, int rightX,
            int y) {
        g2.setFont(new Font("Monospaced", Font.BOLD, 13));
        WeaponType equipped = player.getEquipped();
        // Build the three labels first so we can right-align the whole strip.
        String[] labels = new String[WeaponType.values().length];
        int totalW = 0;
        for (WeaponType wt : WeaponType.values()) {
            String tag;
            if (!player.isWeaponUnlocked(wt)) {
                tag = wt.slot + ":--";
            } else {
                tag = wt.slot + ":" + wt.displayName;
            }
            labels[wt.slot - 1] = tag;
            totalW += g2.getFontMetrics().stringWidth(tag) + 12;
        }
        int x = rightX - totalW + 12;
        for (WeaponType wt : WeaponType.values()) {
            String tag = labels[wt.slot - 1];
            boolean isEq = (wt == equipped);
            boolean unlocked = player.isWeaponUnlocked(wt);
            int tw = g2.getFontMetrics().stringWidth(tag);
            if (isEq) {
                g2.setColor(new Color(20, 20, 20, 200));
                g2.fillRect(x - 4, y - 12, tw + 8, 16);
                g2.setColor(new Color(245, 220, 140));
            } else if (unlocked) {
                g2.setColor(new Color(170, 170, 160));
            } else {
                g2.setColor(new Color(90, 90, 90));
            }
            g2.drawString(tag, x, y);
            x += tw + 12;
        }
    }

    /*
     * Draws edge arrows pointing to living enemies and uncollected crates that are
     * currently OUTSIDE the viewport. Each indicator is clamped to sit just inside
     * the window border, faces toward the object's world position, and is styled by
     * type (red = enemy, olive = SMG crate, brown = RPG crate). On-screen, dead, or
     * collected objects are skipped, so an indicator never appears for them.
     */
    private void drawOffscreenIndicators(Graphics2D g2, int w, int h,
            double camX, double camY) {
        int margin = 26;
        for (Enemy e : session.getPatrols()) {
            drawOneIndicator(g2, e.getCenterX(), e.getCenterY(), w, h, camX,
                    camY, margin, new Color(210, 60, 50), "E");
        }
        for (HeavyChasingEnemy e : session.getHeavies()) {
            drawOneIndicator(g2, e.getCenterX(), e.getCenterY(), w, h, camX,
                    camY, margin, new Color(150, 60, 60), "H");
        }
        for (WeaponCrate c : session.getCrates()) {
            if (c.isCollected()) {
                continue;
            }
            Color col = (c.getWeapon() == WeaponType.RPG)
                    ? new Color(150, 95, 45) : new Color(150, 170, 90);
            drawOneIndicator(g2, c.getCenterX(), c.getCenterY(), w, h, camX,
                    camY, margin, col, c.getWeapon().displayName);
        }
    }

    /*
     * Draws a single edge-arrow if the given world point is off-screen. The arrow
     * sits at the viewport edge on the line from the screen center toward the
     * target's screen-projected direction, with a small letter tag for the type.
     */
    private void drawOneIndicator(Graphics2D g2, double wx, double wy, int w,
            int h, double camX, double camY, int margin, Color color,
            String tag) {
        if (session.isWorldPointOnScreen(wx, wy, w, h)) {
            return; // visible in the viewport already -> no arrow
        }
        // Direction from the viewport centre to the object's screen position.
        double sx = wx - camX;
        double sy = wy - camY;
        double cx = w / 2.0;
        double cy = h / 2.0;
        double dx = sx - cx;
        double dy = sy - cy;
        if (dx == 0 && dy == 0) {
            return;
        }
        // Intersect that ray with the inner rectangle to place the arrow on-edge.
        double halfW = w / 2.0 - margin;
        double halfH = h / 2.0 - margin;
        double scaleX = (dx != 0) ? halfW / Math.abs(dx) : Double.POSITIVE_INFINITY;
        double scaleY = (dy != 0) ? halfH / Math.abs(dy) : Double.POSITIVE_INFINITY;
        double scale = Math.min(scaleX, scaleY);
        int px = (int) Math.round(cx + dx * scale);
        int py = (int) Math.round(cy + dy * scale);

        double ang = Math.atan2(dy, dx);
        AffineTransform old = g2.getTransform();
        g2.translate(px, py);
        g2.rotate(ang);
        // Triangle pointing outward (toward the target).
        int s = 11;
        Polygon arrow = new Polygon(
                new int[] { s, -s, -s }, new int[] { 0, -s + 1, s - 1 }, 3);
        g2.setColor(new Color(20, 20, 20, 210));
        g2.fillPolygon(new Polygon(
                new int[] { s + 2, -s - 1, -s - 1 },
                new int[] { 0, -s, s }, 3));
        g2.setColor(color);
        g2.fillPolygon(arrow);
        g2.rotate(-ang);
        // Unrotated letter tag beside the arrow.
        g2.setFont(new Font("Monospaced", Font.BOLD, 11));
        int tw = g2.getFontMetrics().stringWidth(tag);
        g2.setColor(new Color(20, 20, 20, 210));
        g2.fillRect(-tw / 2 - 3, 12, tw + 6, 14);
        g2.setColor(Color.WHITE);
        g2.drawString(tag, -tw / 2, 22);
        g2.setTransform(old);
    }

    /*
     * Campaign HUD line: which level we are on and how many enemies remain (or
     * the final objective once they are all down). Legacy mode shows nothing.
     */
    private void drawObjectiveHud(Graphics2D g2, int w, int h) {
        if (config == null) {
            return;
        }
        g2.setFont(new Font("Monospaced", Font.BOLD, 15));
        String line;
        int remaining = session.enemiesRemaining();
        if (remaining > 0) {
            line = "LEVEL " + config.number() + "  |  " + config.name()
                    + "  |  Enemies left: " + remaining;
        } else if (config.hasBunker()) {
            line = "ALL ENEMIES DOWN — REACH THE ENEMY BUNKER";
        } else {
            line = "LEVEL CLEARED";
        }
        int tw = g2.getFontMetrics().stringWidth(line);
        int bx = (w - tw) / 2 - 10;
        int by = 14;
        g2.setColor(new Color(20, 20, 20, 200));
        g2.fillRect(bx, by, tw + 20, 24);
        g2.setColor(new Color(245, 220, 140));
        g2.drawString(line, bx + 10, by + 17);
    }

    /*
     * Draws the Level-3 fortified bunker as a visible walkable objective pad with
     * a pulsing outline and an "OBJECTIVE" marker. No-op outside Level 3.
     */
    private void drawBunkerObjective(Graphics2D g2) {
        if (config == null || !config.hasBunker()) {
            return;
        }
        Rectangle b = config.bunker();
        // Reinforced concrete pad.
        g2.setColor(new Color(120, 122, 130));
        g2.fillRect(b.x, b.y, b.width, b.height);
        g2.setColor(new Color(80, 82, 90));
        for (int xx = b.x; xx < b.x + b.width; xx += 24) {
            g2.drawLine(xx, b.y, xx, b.y + b.height);
        }
        // Hazard-striped objective border.
        g2.setColor(new Color(230, 200, 50));
        g2.setStroke(new BasicStroke(5f, BasicStroke.CAP_BUTT,
                BasicStroke.JOIN_MITER, 10f, new float[] { 14f, 10f }, 0f));
        g2.drawRect(b.x, b.y, b.width, b.height);
        g2.setStroke(new BasicStroke(1f));
        // Marker text.
        g2.setColor(new Color(245, 245, 245));
        g2.setFont(new Font("Monospaced", Font.BOLD, 18));
        String label = "ENEMY BUNKER";
        int lw = g2.getFontMetrics().stringWidth(label);
        g2.drawString(label, b.x + (b.width - lw) / 2, b.y + b.height / 2);
    }

    // ------------------------------------------------------------------
    // Battlefield decoration drawing helpers (purely visual)
    // ------------------------------------------------------------------

    // Dirt / dune / floor patches, coloured by terrain.
    private void drawDirtPatches(Graphics2D g2, int w, int h) {
        Color fill;
        Color edge;
        switch (terrain()) {
            case DESERT -> {
                fill = new Color(224, 196, 140);
                edge = new Color(198, 168, 110);
            }
            case HEADQUARTERS -> {
                fill = new Color(74, 76, 84);
                edge = new Color(56, 58, 64);
            }
            default -> {
                fill = new Color(101, 78, 55);
                edge = new Color(80, 60, 42);
            }
        }
        for (double[] d : dirtPatches) {
            int x = (int) (d[0] * w);
            int y = (int) (d[1] * h);
            int dw = (int) (d[2] * w);
            int dh = (int) (d[3] * h);
            g2.setColor(fill);
            g2.fillOval(x, y, dw, dh);
            g2.setColor(edge);
            g2.drawOval(x, y, dw, dh);
        }
    }

    // Small scattered stones / rubble, tinted by terrain.
    private void drawRocks(Graphics2D g2, int w, int h) {
        Color base;
        Color light;
        Color dark;
        switch (terrain()) {
            case DESERT -> {
                base = new Color(180, 150, 100);
                light = new Color(205, 178, 128);
                dark = new Color(140, 112, 72);
            }
            case HEADQUARTERS -> {
                base = new Color(96, 98, 106);
                light = new Color(130, 132, 140);
                dark = new Color(64, 66, 72);
            }
            default -> {
                base = new Color(120, 120, 120);
                light = new Color(160, 160, 160);
                dark = new Color(80, 80, 80);
            }
        }
        for (double[] r : rocks) {
            int cx = (int) (r[0] * w);
            int cy = (int) (r[1] * h);
            int radius = Math.max(2, (int) (r[2] * w));

            g2.setColor(base);
            g2.fillOval(cx - radius, cy - radius, radius * 2, radius * 2);
            g2.setColor(light);
            int hr = Math.max(1, radius / 2);
            g2.fillOval(cx - hr, cy - hr, hr, hr);
            g2.setColor(dark);
            g2.drawOval(cx - radius, cy - radius, radius * 2, radius * 2);
        }
    }

    // Ground speckle: grass tufts on the battlefield, tread lines in the HQ,
    // ripples in the desert. All drawn in world coordinates.
    private void drawGroundTexture(Graphics2D g2, int w, int h) {
        LevelConfig.Terrain t = terrain();
        if (t == LevelConfig.Terrain.HEADQUARTERS) {
            // Concrete expansion joints (grid lines across the world).
            g2.setColor(new Color(54, 56, 62));
            int gap = 160;
            for (int x = 0; x <= w; x += gap) {
                g2.drawLine(x, 0, x, h);
            }
            for (int y = 0; y <= h; y += gap) {
                g2.drawLine(0, y, w, y);
            }
            return;
        }
        Color[] palette;
        if (t == LevelConfig.Terrain.DESERT) {
            palette = new Color[] {
                    new Color(214, 186, 130),
                    new Color(196, 166, 112),
                    new Color(226, 200, 150)
            };
        } else {
            palette = new Color[] {
                    new Color(58, 122, 47),
                    new Color(45, 100, 40),
                    new Color(70, 138, 58)
            };
        }
        int i = 0;
        for (double[] tu : grassTufts) {
            int x = (int) (tu[0] * w);
            int y = (int) (tu[1] * h);
            g2.setColor(palette[i % palette.length]);
            g2.drawLine(x, y, x, y - 4);
            g2.drawLine(x, y, x - 2, y - 3);
            g2.drawLine(x, y, x + 2, y - 3);
            i++;
        }
    }

    private LevelConfig.Terrain terrain() {
        return config == null ? LevelConfig.Terrain.BATTLEFIELD
                : config.terrain();
    }

    private void drawBattlefieldBorder(Graphics2D g2, int w, int h) {
        LevelConfig.Terrain t = terrain();
        Color edge = switch (t) {
            case DESERT -> new Color(150, 120, 70);
            case HEADQUARTERS -> new Color(30, 32, 38);
            default -> new Color(35, 60, 30);
        };
        g2.setColor(edge);
        g2.setStroke(new BasicStroke(8));
        g2.drawRect(4, 4, w - 8, h - 8);
        g2.setStroke(new BasicStroke(1));
    }

    /*
     * Draws every solid obstacle. Fence segments are skipped (the safe-zone
     * renderer handles them). Each {@link Obstacle.Kind} has its own look so the
     * three terrains read differently. Legacy fractional obstacles come through as
     * BUNKER / ROCK, matching the old rendering.
     */
    private void drawObstacles(Graphics2D g2, int w, int h) {
        for (Obstacle o : session.getObstacles()) {
            Rectangle r = o.toRectangle(w, h);
            if (o.isFence()) {
                continue;
            }
            switch (o.kind()) {
                case BUNKER -> drawBunker(g2, r);
                case WALL -> drawWall(g2, r);
                case SANDBAG -> drawSandbags(g2, r);
                case BARRICADE -> drawBarricade(g2, r);
                case CRATE -> drawCrate(g2, r);
                case OBJECTIVE -> drawBunker(g2, r);
                default -> drawRock(g2, r);
            }
        }
    }

    // Concrete/earth bunker cover (legacy tan blocks + campaign compounds).
    private void drawBunker(Graphics2D g2, Rectangle r) {
        g2.setColor(new Color(150, 130, 80));
        g2.fillRect(r.x, r.y, r.width, r.height);
        g2.setColor(new Color(90, 80, 45));
        g2.drawRect(r.x, r.y, r.width, r.height);
        g2.drawLine(r.x, r.y + r.height / 3, r.x + r.width, r.y + r.height / 3);
        g2.drawLine(r.x, r.y + 2 * r.height / 3, r.x + r.width,
                r.y + 2 * r.height / 3);
    }

    // Tall concrete wall with a brick seam pattern.
    private void drawWall(Graphics2D g2, Rectangle r) {
        g2.setColor(new Color(140, 140, 145));
        g2.fillRect(r.x, r.y, r.width, r.height);
        g2.setColor(new Color(96, 96, 102));
        g2.drawRect(r.x, r.y, r.width, r.height);
        int rowH = Math.max(10, r.height / 4);
        g2.drawLine(r.x, r.y + rowH, r.x + r.width, r.y + rowH);
        if (r.height > 2 * rowH) {
            g2.drawLine(r.x, r.y + 2 * rowH, r.x + r.width, r.y + 2 * rowH);
        }
    }

    // Stacked sandbags.
    private void drawSandbags(Graphics2D g2, Rectangle r) {
        g2.setColor(new Color(160, 140, 96));
        int bw = Math.max(10, r.width / 5);
        int bh = Math.max(8, r.height / 2);
        for (int yy = r.y; yy < r.y + r.height; yy += bh) {
            int off = ((yy - r.y) / bh) % 2 == 0 ? 0 : bw / 2;
            for (int xx = r.x - off; xx < r.x + r.width; xx += bw) {
                int sx = Math.max(r.x, xx);
                int ex = Math.min(r.x + r.width, xx + bw);
                if (ex > sx) {
                    g2.fillRoundRect(sx + 1, yy + 1, ex - sx - 2, bh - 2, 6, 6);
                }
            }
        }
        g2.setColor(new Color(110, 94, 60));
        g2.drawRect(r.x, r.y, r.width, r.height);
    }

    // Striped road-block barricade.
    private void drawBarricade(Graphics2D g2, Rectangle r) {
        g2.setColor(new Color(210, 200, 190));
        g2.fillRect(r.x, r.y, r.width, r.height);
        g2.setColor(new Color(200, 60, 50));
        int stripe = Math.max(10, r.height);
        Shape old = g2.getClip();
        g2.clip(r);
        for (int x = r.x - stripe; x < r.x + r.width + stripe; x += stripe * 2) {
            g2.fillPolygon(new int[] { x, x + stripe, x + stripe + r.height,
                    x + r.height },
                    new int[] { r.y, r.y, r.y + r.height, r.y + r.height }, 4);
        }
        g2.setClip(old);
        g2.setColor(new Color(90, 90, 90));
        g2.drawRect(r.x, r.y, r.width, r.height);
    }

    // Supply crate.
    private void drawCrate(Graphics2D g2, Rectangle r) {
        g2.setColor(new Color(120, 92, 54));
        g2.fillRect(r.x, r.y, r.width, r.height);
        g2.setColor(new Color(80, 60, 36));
        g2.drawRect(r.x, r.y, r.width, r.height);
        g2.drawLine(r.x, r.y, r.x + r.width, r.y + r.height);
        g2.drawLine(r.x + r.width, r.y, r.x, r.y + r.height);
    }

    // Boulder (legacy rocks).
    private void drawRock(Graphics2D g2, Rectangle r) {
        g2.setColor(new Color(110, 110, 110));
        g2.fillOval(r.x, r.y, r.width, r.height);
        g2.setColor(new Color(150, 150, 150));
        g2.fillOval(r.x + r.width / 4, r.y + r.height / 4,
                r.width / 3, r.height / 3);
        g2.setColor(new Color(70, 70, 70));
        g2.drawOval(r.x, r.y, r.width, r.height);
    }

    // ------------------------------------------------------------------
    // Layout decoration builders (run once in the constructor)
    // ------------------------------------------------------------------

    private double[][] buildGrassTufts(Random rng, int count) {
        double[][] result = new double[count][2];
        for (int i = 0; i < count; i++) {
            result[i][0] = rng.nextDouble();
            result[i][1] = rng.nextDouble();
        }
        return result;
    }

    private double[][] buildDirtPatches(Random rng, int count) {
        double[][] result = new double[count][4];
        for (int i = 0; i < count; i++) {
            result[i][0] = rng.nextDouble() * 0.9;
            result[i][1] = rng.nextDouble() * 0.9;
            result[i][2] = 0.05 + rng.nextDouble() * 0.08;
            result[i][3] = 0.04 + rng.nextDouble() * 0.06;
        }
        return result;
    }

    private double[][] buildRocks(Random rng, int count) {
        double[][] result = new double[count][3];
        for (int i = 0; i < count; i++) {
            result[i][0] = rng.nextDouble();
            result[i][1] = rng.nextDouble();
            result[i][2] = 0.004 + rng.nextDouble() * 0.006;
        }
        return result;
    }
}
