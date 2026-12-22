import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * LevelConfig class
 *
 * The immutable blueprint for one campaign level (and for the legacy single
 * battlefield). It carries everything the headless {@link GameSession} needs to
 * build a level WITHOUT any Swing: the world size, the terrain theme, the
 * hand-authored solid-obstacle layout, the fenced safe zone, the player spawn
 * and sprite scale, the final bunker, and the *intentionally placed* enemy
 * line-up (counts and positions are fixed, never random).
 *
 * Geometry rules used here:
 *  - Obstacles and the safe zone are stored in ABSOLUTE WORLD PIXELS (Obstacle
 *    absolute mode), so a level's layout is identical regardless of the (fixed)
 *    viewport size and is only scrolled by the camera at draw time.
 *  - Enemy spawn positions are stored as fractions of the world (0.0 - 1.0) so
 *    they line up with the existing fractional Enemy / HeavyChasingEnemy
 *    constructors. The pixel centre can be derived for validation/tests.
 *
 * The three campaign levels grow progressively larger, harder, and more
 * heavily defended; Level 3 adds a fortified bunker that is the final objective.
 *
 * @author Purdue CS
 * @version April 10, 2026
 */

class LevelConfig {

    /** Visual theme of a level's terrain (drives the Graphics2D background). */
    enum Terrain {
        BATTLEFIELD, DESERT, HEADQUARTERS
    }

    // One intentionally placed vertical patrol soldier (fractions of the world).
    static final class PatrolSpec {
        final double fx, fy, minFracY, maxFracY, speed;

        PatrolSpec(double fx, double fy, double minFracY, double maxFracY,
                double speed) {
            this.fx = fx;
            this.fy = fy;
            this.minFracY = minFracY;
            this.maxFracY = maxFracY;
            this.speed = speed;
        }
    }

    // One intentionally placed heavy chasing robot (fractions of the world).
    static final class HeavySpec {
        final double fx, fy;

        HeavySpec(double fx, double fy) {
            this.fx = fx;
            this.fy = fy;
        }
    }

    // One weapon crate placed at an absolute world-pixel spot with the weapon it
    // grants. Crates are non-solid proximity objects (see WeaponCrate).
    static final class CrateSpec {
        final int x, y;
        final WeaponType weapon;

        CrateSpec(int x, int y, WeaponType weapon) {
            this.x = x;
            this.y = y;
            this.weapon = weapon;
        }
    }

    // --- Identity / progression ---
    private final int number;
    private final String name;
    private final String description;
    private final int nextLevel;        // 0 == final level (no next)
    private final boolean campaign;     // false == legacy single battlefield

    // --- World / view ---
    private final int worldW;
    private final int worldH;
    private final Terrain terrain;

    // --- Sprite scales ---
    private final double playerScale;
    private final double patrolScale;
    private final double heavyScale;

    // --- Safe zone (absolute world pixels) ---
    // Set by the static factories during construction (mutable only there).
    private Rectangle safeZone;         // outer fence rectangle
    private int fenceThick;
    private int gateCenterX;            // pixel x-centre of the gate (top wall)
    private int gateWidth;

    // --- Solids ---
    private final ArrayList<Obstacle> solids = new ArrayList<>();

    // --- Enemies ---
    private final ArrayList<PatrolSpec> patrols = new ArrayList<>();
    private final ArrayList<HeavySpec> heavies = new ArrayList<>();

    // --- Weapon crates (SMG / RPG pickups, absolute world pixels) ---
    private final ArrayList<CrateSpec> crates = new ArrayList<>();

    // --- Final bunker (Level 3 only) ---
    private Rectangle bunker;           // walkable objective pad (null if none)

    // ------------------------------------------------------------------
    // Factories
    // ------------------------------------------------------------------

    // Legacy single battlefield: behaves EXACTLY like the original game (world ==
    // viewport, one patrol + one heavy, fractional obstacles / safe zone). It is
    // represented as a campaign=false config so GameSession can keep one code
    // path, but its placement mirrors the old constants.
    static LevelConfig legacy() {
        LevelConfig c = new LevelConfig(1, "Battlefield", "", 0, false,
                0, 0, Terrain.BATTLEFIELD, 1.0, 1.0, 1.8);
        return c;
    }

    static LevelConfig level1() {
        // Battlefield Outskirts — introductory, 1600 x 1000.
        LevelConfig c = new LevelConfig(1, "Battlefield Outskirts",
                "The outer battlefield has been secured. Advance toward the "
                        + "desert stronghold.",
                2, true, 1600, 1000, Terrain.BATTLEFIELD, 1.0, 1.0, 1.6);

        // Safe zone: bottom-left staging area.
        c.safeZone = new Rectangle(40, 760, 320, 200);
        c.fenceThick = 14;
        c.gateCenterX = 200;   // centred under the zone
        c.gateWidth = 70;

        // Solids (cover without blocking every route).
        c.solid(560, 300, 220, 150, Obstacle.Kind.BUNKER);
        c.solid(1000, 520, 240, 140, Obstacle.Kind.BUNKER);
        c.solid(360, 430, 90, 110, Obstacle.Kind.ROCK);
        c.solid(1200, 210, 80, 120, Obstacle.Kind.ROCK);
        c.solid(760, 720, 90, 110, Obstacle.Kind.ROCK);
        c.solid(1320, 360, 80, 100, Obstacle.Kind.ROCK);

        // Three vertical patrol soldiers spread across the map.
        c.patrols.add(new PatrolSpec(0.45, 0.16, 0.12, 0.52, 2.0));
        c.patrols.add(new PatrolSpec(0.70, 0.12, 0.10, 0.48, 2.0));
        c.patrols.add(new PatrolSpec(0.86, 0.34, 0.30, 0.74, 2.0));

        // One heavy robot far from the safe zone (top-left, opposite corner).
        c.heavies.add(new HeavySpec(0.15, 0.12));

        // Weapon crates on open, reachable ground (not inside any solid, the
        // bunker, or the safe zone): SMG top-centre, RPG bottom-right.
        c.crate(450, 150, WeaponType.SMG);
        c.crate(1450, 650, WeaponType.RPG);
        return c;
    }

    static LevelConfig level2() {
        // Desert Stronghold — larger, 2200 x 1500, two heavies + five patrols.
        LevelConfig c = new LevelConfig(2, "Desert Stronghold",
                "The enemy defenses have been breached. Move toward their "
                        + "headquarters.",
                3, true, 2200, 1500, Terrain.DESERT, 0.9, 0.9, 1.4);

        c.safeZone = new Rectangle(50, 1180, 340, 220);
        c.fenceThick = 15;
        c.gateCenterX = 220;
        c.gateWidth = 76;

        // Sand walls / barricades / crates forming corridors and narrow gaps.
        // Mid-field wall with a gap at x ~ 1040-1180.
        c.solid(360, 560, 680, 70, Obstacle.Kind.WALL);
        c.solid(1180, 560, 560, 70, Obstacle.Kind.WALL);
        // Vertical wall upper-right with a passage.
        c.solid(1560, 120, 70, 320, Obstacle.Kind.WALL);
        c.solid(1560, 560, 70, 360, Obstacle.Kind.WALL);
        // Barricades / crates guard the routes.
        c.solid(520, 200, 150, 70, Obstacle.Kind.BARRICADE);
        c.solid(980, 820, 160, 70, Obstacle.Kind.BARRICADE);
        c.solid(1820, 980, 70, 160, Obstacle.Kind.BARRICADE);
        c.solid(680, 980, 120, 120, Obstacle.Kind.CRATE);
        c.solid(1300, 200, 120, 120, Obstacle.Kind.CRATE);
        c.solid(360, 820, 90, 110, Obstacle.Kind.ROCK);
        c.solid(1980, 320, 90, 120, Obstacle.Kind.ROCK);
        c.solid(1460, 1160, 100, 120, Obstacle.Kind.ROCK);

        // Two heavies in SEPARATE far areas (not both near spawn).
        c.heavies.add(new HeavySpec(0.12, 0.10));
        c.heavies.add(new HeavySpec(0.80, 0.30));

        // Five patrols guard important routes / passages.
        c.patrols.add(new PatrolSpec(0.30, 0.14, 0.12, 0.42, 2.0));
        c.patrols.add(new PatrolSpec(0.52, 0.62, 0.56, 0.92, 2.0));
        c.patrols.add(new PatrolSpec(0.70, 0.12, 0.10, 0.46, 2.0));
        c.patrols.add(new PatrolSpec(0.86, 0.50, 0.42, 0.82, 2.0));
        c.patrols.add(new PatrolSpec(0.42, 0.70, 0.64, 0.95, 2.0));

        // Weapon crates on open ground away from walls / solids: SMG upper-middle,
        // RPG far bottom-right.
        c.crate(780, 380, WeaponType.SMG);
        c.crate(2050, 1300, WeaponType.RPG);
        return c;
    }

    static LevelConfig level3() {
        // Enemy Headquarters — largest, 3000 x 2000, three heavies + seven
        // patrols, and a fortified bunker that is the final objective.
        LevelConfig c = new LevelConfig(3, "Enemy Headquarters",
                "Fight through the headquarters and reach the enemy bunker.",
                0, true, 3000, 2000, Terrain.HEADQUARTERS, 0.82, 0.85, 1.3);

        c.safeZone = new Rectangle(60, 1650, 360, 230);
        c.fenceThick = 16;
        c.gateCenterX = 240;
        c.gateWidth = 80;

        // Final bunker: a large, visible, WALKABLE objective pad in the
        // top-right, fronted by a fortified compound with a single entrance.
        c.bunker = new Rectangle(2560, 160, 300, 220);

        // Outer HQ walls (concrete) with gaps, creating corridors to fight
        // through before reaching the bunker compound.
        c.solid(360, 560, 760, 80, Obstacle.Kind.WALL);
        c.solid(1320, 560, 760, 80, Obstacle.Kind.WALL);
        c.solid(2300, 320, 80, 320, Obstacle.Kind.WALL);
        // Bunker compound walls (left + bottom + a top stub) leaving an
        // entrance at the compound's lower-left.
        c.solid(2440, 120, 80, 200, Obstacle.Kind.WALL);
        c.solid(2440, 360, 80, 160, Obstacle.Kind.WALL);
        c.solid(2440, 520, 420, 80, Obstacle.Kind.WALL);

        // Interior cover: sandbags, crates, equipment.
        c.solid(640, 920, 140, 70, Obstacle.Kind.SANDBAG);
        c.solid(1080, 240, 140, 70, Obstacle.Kind.SANDBAG);
        c.solid(1500, 1000, 140, 70, Obstacle.Kind.SANDBAG);
        c.solid(1900, 700, 140, 70, Obstacle.Kind.SANDBAG);
        c.solid(820, 1280, 130, 130, Obstacle.Kind.CRATE);
        c.solid(1680, 1280, 130, 130, Obstacle.Kind.CRATE);
        c.solid(2060, 1100, 130, 130, Obstacle.Kind.CRATE);
        c.solid(520, 360, 90, 110, Obstacle.Kind.ROCK);
        c.solid(1320, 760, 100, 120, Obstacle.Kind.ROCK);
        c.solid(2200, 1400, 110, 130, Obstacle.Kind.ROCK);

        // Three heavies at strategic points, none beside the bottom-left spawn.
        c.heavies.add(new HeavySpec(0.16, 0.12));
        c.heavies.add(new HeavySpec(0.50, 0.22));
        c.heavies.add(new HeavySpec(0.78, 0.42));

        // Seven patrols guard corridors / entrances / routes to the bunker.
        c.patrols.add(new PatrolSpec(0.28, 0.16, 0.12, 0.40, 2.0));
        c.patrols.add(new PatrolSpec(0.42, 0.60, 0.55, 0.90, 2.0));
        c.patrols.add(new PatrolSpec(0.55, 0.14, 0.12, 0.46, 2.0));
        c.patrols.add(new PatrolSpec(0.66, 0.55, 0.50, 0.85, 2.0));
        c.patrols.add(new PatrolSpec(0.80, 0.62, 0.55, 0.90, 2.0));
        c.patrols.add(new PatrolSpec(0.88, 0.30, 0.16, 0.55, 2.0));
        c.patrols.add(new PatrolSpec(0.72, 0.18, 0.14, 0.44, 2.0));

        // Weapon crates on open ground: SMG mid-left (before the first wall),
        // RPG to the right below the bunker compound.
        c.crate(720, 220, WeaponType.SMG);
        c.crate(2360, 1560, WeaponType.RPG);
        return c;
    }

    // ------------------------------------------------------------------
    // Construction helper
    // ------------------------------------------------------------------

    private LevelConfig(int number, String name, String description,
            int nextLevel, boolean campaign, int worldW, int worldH,
            Terrain terrain, double playerScale, double patrolScale,
            double heavyScale) {
        this.number = number;
        this.name = name;
        this.description = description;
        this.nextLevel = nextLevel;
        this.campaign = campaign;
        this.worldW = worldW;
        this.worldH = worldH;
        this.terrain = terrain;
        this.playerScale = playerScale;
        this.patrolScale = patrolScale;
        this.heavyScale = heavyScale;
    }

    private void solid(int x, int y, int w, int h, Obstacle.Kind kind) {
        solids.add(new Obstacle(x, y, w, h, kind));
    }

    // Register a weapon crate at an absolute world-pixel spot (top-left).
    private void crate(int x, int y, WeaponType weapon) {
        crates.add(new CrateSpec(x, y, weapon));
    }

    /*
     * Build a FRESH (uncollected) list of this level's weapon crates. Called by
     * GameSession on every spawn/restart so collected state never persists.
     */
    ArrayList<WeaponCrate> buildCrates() {
        ArrayList<WeaponCrate> out = new ArrayList<>();
        for (CrateSpec c : crates) {
            out.add(new WeaponCrate(c.x, c.y, c.weapon));
        }
        return out;
    }

    // ------------------------------------------------------------------
    // Lookups
    // ------------------------------------------------------------------

    /** All three campaign configs in order. */
    static LevelConfig campaign(int number) {
        switch (number) {
            case 2:
                return level2();
            case 3:
                return level3();
            case 1:
            default:
                return level1();
        }
    }

    int number() {
        return number;
    }

    String name() {
        return name;
    }

    String description() {
        return description;
    }

    int nextLevel() {
        return nextLevel;
    }

    boolean isCampaign() {
        return campaign;
    }

    boolean isFinal() {
        return campaign && nextLevel == 0;
    }

    int worldW() {
        return worldW;
    }

    int worldH() {
        return worldH;
    }

    Terrain terrain() {
        return terrain;
    }

    double playerScale() {
        return playerScale;
    }

    double patrolScale() {
        return patrolScale;
    }

    double heavyScale() {
        return heavyScale;
    }

    boolean hasBunker() {
        return bunker != null;
    }

    Rectangle bunker() {
        return bunker == null ? null : new Rectangle(bunker);
    }

    ArrayList<PatrolSpec> patrols() {
        return new ArrayList<>(patrols);
    }

    ArrayList<HeavySpec> heavies() {
        return new ArrayList<>(heavies);
    }

    int patrolCount() {
        return patrols.size();
    }

    int heavyCount() {
        return heavies.size();
    }

    int totalEnemyCount() {
        return patrols.size() + heavies.size();
    }

    // ------------------------------------------------------------------
    // Solid lists (fence is appended here)
    // ------------------------------------------------------------------

    /*
     * Build the complete set of solids the PLAYER collides with: level solids +
     * the safe-zone fence (with a gate gap the player can walk out through).
     */
    ArrayList<Obstacle> playerObstacles() {
        ArrayList<Obstacle> list = new ArrayList<>(solids);
        list.addAll(fenceObstacles(false));
        return list;
    }

    /*
     * Build the complete set of solids the ENEMIES collide with: the player's
     * solids plus the gate filler, so the safe zone is sealed for enemies and
     * their bullets.
     */
    ArrayList<Obstacle> enemyObstacles() {
        ArrayList<Obstacle> list = new ArrayList<>(solids);
        list.addAll(fenceObstacles(true));
        return list;
    }

    // Fence as absolute-pixel Obstacles with a gate gap in the top wall (open)
    // or filled (for enemies).
    private ArrayList<Obstacle> fenceObstacles(boolean closed) {
        ArrayList<Obstacle> f = new ArrayList<>();
        int x = safeZone.x;
        int y = safeZone.y;
        int w = safeZone.width;
        int h = safeZone.height;
        int t = fenceThick;
        int gateStart = gateCenterX - gateWidth / 2;
        int gateEnd = gateCenterX + gateWidth / 2;

        if (closed) {
            f.add(new Obstacle(gateStart, y, gateEnd - gateStart, t,
                    Obstacle.Kind.FENCE));
        }
        // Top wall, split around the gate.
        f.add(new Obstacle(x, y, gateStart - x, t, Obstacle.Kind.FENCE));
        f.add(new Obstacle(gateEnd, y, x + w - gateEnd, t, Obstacle.Kind.FENCE));
        // Left / right / bottom walls.
        f.add(new Obstacle(x, y, t, h, Obstacle.Kind.FENCE));
        f.add(new Obstacle(x + w - t, y, t, h, Obstacle.Kind.FENCE));
        f.add(new Obstacle(x, y + h - t, w, t, Obstacle.Kind.FENCE));
        return f;
    }

    // ------------------------------------------------------------------
    // Safe-zone geometry (absolute world pixels)
    // ------------------------------------------------------------------

    Rectangle safeZoneOuter() {
        return safeZone == null ? null : new Rectangle(safeZone);
    }

    Rectangle safeZoneInterior() {
        int t = fenceThick;
        return new Rectangle(safeZone.x + t, safeZone.y + t,
                safeZone.width - 2 * t, safeZone.height - 2 * t);
    }

    double[] spawnCenter() {
        Rectangle r = safeZoneInterior();
        return new double[] { r.x + r.width / 2.0, r.y + r.height / 2.0 };
    }

    Rectangle gateRect() {
        int gateStart = gateCenterX - gateWidth / 2;
        return new Rectangle(gateStart, safeZone.y, gateWidth, fenceThick);
    }

    boolean isInsideSafeZone(double px, double py) {
        return safeZoneInterior().contains(px, py);
    }

    // ------------------------------------------------------------------
    // Derived enemy pixel centres (for validation / tests)
    // ------------------------------------------------------------------

    List<double[]> patrolCenters() {
        List<double[]> out = new ArrayList<>();
        for (PatrolSpec p : patrols) {
            out.add(new double[] { p.fx * worldW, p.fy * worldH });
        }
        return out;
    }

    List<double[]> heavyCenters() {
        List<double[]> out = new ArrayList<>();
        for (HeavySpec h : heavies) {
            out.add(new double[] { h.fx * worldW, h.fy * worldH });
        }
        return out;
    }

    // Smallest distance from any heavy-robot centre to the safe-zone rect.
    double minHeavyDistanceToSafeZone() {
        if (heavies.isEmpty()) {
            return Double.POSITIVE_INFINITY;
        }
        double best = Double.MAX_VALUE;
        for (double[] hc : heavyCenters()) {
            best = Math.min(best, distanceToRect(hc[0], hc[1], safeZone));
        }
        return best;
    }

    // Distance from a point to the nearest edge of a rectangle (0 if inside).
    static double distanceToRect(double px, double py, Rectangle r) {
        double dx = Math.max(Math.max(r.x - px, 0), px - (r.x + r.width));
        double dy = Math.max(Math.max(r.y - py, 0), py - (r.y + r.height));
        return Math.sqrt(dx * dx + dy * dy);
    }
}
