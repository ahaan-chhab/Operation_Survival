/**
 * WeaponType enum
 *
 * The three-weapon arsenal that replaces the old single-pistol power-up twist.
 * Each constant bundles the per-weapon combat data so {@link Player} can hold an
 * independent magazine/reserve per weapon and {@link GameSession} can spawn the
 * right kind of projectile. It is intentionally headless (plain data, no Swing)
 * so both the engine and the JUnit tests share one source of truth.
 *
 * Balance summary (see DECISIONS.md):
 *  - PISTOL  : the original weapon (12 / 48). 1 damage, 300px range, medium rate.
 *              Unlocked from the start.
 *  - SMG     : collectable. Big magazine (30 / 90) and a much faster fire rate
 *              than the pistol (automatic) at 1 damage per round.
 *  - RPG     : collectable. Single rocket (1 / 5), slow projectile, and a large
 *              area explosion. Strong but slow so it does not trivialize the
 *              Heavy Chasing Soldier (15 HP).
 *
 * The pistol values match the legacy {@code Player} constants exactly, so every
 * existing test that drives the default (equipped) weapon keeps passing.
 *
 * @author Purdue CS
 * @version April 10, 2026
 */

enum WeaponType {

    // soldier1_gun.png
    PISTOL(1, "Pistol", "soldier1_gun.png",
            12, 48, 45, 15, 8.0, 1, 300, false, 0, 0),

    // soldier1_silencer.png
    SMG(2, "SMG", "soldier1_silencer.png",
            30, 90, 55, 5, 8.0, 1, 300, false, 0, 0),

    // soldier1_machine.png
    RPG(3, "RPG", "soldier1_machine.png",
            1, 5, 70, 60, 5.0, 8, 420, true, 90, 8);

    /** Inventory slot number (1 = pistol, 2 = SMG, 3 = RPG). */
    final int slot;
    /** Short display name shown on the HUD. */
    final String displayName;
    /** The player artwork shown while this weapon is equipped. */
    final String spriteFile;

    /** Rounds the magazine holds when full. */
    final int magazineCapacity;
    /** Reserve rounds granted when the weapon is first collected. */
    final int startingReserve;
    /** Frames a reload of this weapon takes. */
    final int reloadFrames;
    /** Frames the player must wait between shots of this weapon. */
    final int fireCooldownFrames;
    /** Projectile speed in pixels per frame. */
    final double bulletSpeed;
    /** Direct-hit damage (for the RPG this is the explosion damage). */
    final int damage;
    /** Maximum projectile travel distance in pixels. */
    final double maxRange;

    /** True when the projectile detonates in an area explosion (RPG). */
    final boolean rocket;
    /** Blast radius in world pixels (0 when not a rocket). */
    final int explosionRadius;
    /** Area damage applied to every enemy inside the blast (0 when not a rocket). */
    final int explosionDamage;

    WeaponType(int slot, String displayName, String spriteFile,
            int magazineCapacity, int startingReserve, int reloadFrames,
            int fireCooldownFrames, double bulletSpeed, int damage,
            double maxRange, boolean rocket, int explosionRadius,
            int explosionDamage) {
        this.slot = slot;
        this.displayName = displayName;
        this.spriteFile = spriteFile;
        this.magazineCapacity = magazineCapacity;
        this.startingReserve = startingReserve;
        this.reloadFrames = reloadFrames;
        this.fireCooldownFrames = fireCooldownFrames;
        this.bulletSpeed = bulletSpeed;
        this.damage = damage;
        this.maxRange = maxRange;
        this.rocket = rocket;
        this.explosionRadius = explosionRadius;
        this.explosionDamage = explosionDamage;
    }

    /** Returns the weapon bound to a pressed number key, or null if unmapped. */
    static WeaponType fromSlot(int slot) {
        for (WeaponType w : values()) {
            if (w.slot == slot) {
                return w;
            }
        }
        return null;
    }

    /** True when this weapon's projectile detonates in an area explosion. */
    boolean isRocket() {
        return rocket;
    }
}
