# Operation Survival — Reflection

For this development entry, I worked on a major update to Operation Survival by replacing my original weapon upgrade system with a three-weapon arsenal consisting of a pistol, SMG, and RPG. I gave the AI a detailed prompt explaining how each weapon should function, including its ammunition, damage, firing speed, and controls. I also requested weapon crates that players could collect by pressing E, directional indicators for off-screen enemies and crates, and a fix for a restart bug that prevented the player's health from resetting correctly. I specifically instructed the AI to preserve my existing classes and game architecture instead of rewriting the project.

The AI modified several existing files and added the weapon inventory, crate interactions, RPG projectiles and explosions, HUD indicators, and additional JUnit tests. Each weapon now has its own ammunition, and players can switch between weapons using the number keys. The RPG also required separate projectile and explosion logic so that nearby enemies could take damage when the rocket detonated.

One issue occurred while adding the new JUnit tests. The first version of the tests incorrectly assumed that collecting a weapon crate automatically equipped the weapon. However, after inspecting the existing `collectWeapon()` method, Zoo discovered that collecting a crate only unlocks the weapon. It does not automatically equip it. This meant that some of the original tests were based on incorrect assumptions about how the game was designed.

To fix this, Zoo inspected the existing implementation and corrected the tests to explicitly call `switchWeapon()` after collecting a crate. It also increased the number of game-update ticks in the firing tests to give projectiles enough time to travel. This was a useful recovery technique because it involved checking the existing code and correcting the tests instead of changing working game functionality just to satisfy incorrect tests.

I verified the changes by compiling the main project and test files and running the complete JUnit test suite. The final output reported **114 tests successful and 0 tests failed**. The new tests covered weapon unlocking, switching, crate collection, RPG projectile behavior, and explosion damage. For example, one test confirmed that an RPG explosion damages nearby enemies without damaging the player.

**Code evidence — weapon switching:**

```java
// E collects the nearest in-range uncollected weapon crate.
im.put(KeyStroke.getKeyStroke(KeyEvent.VK_E, 0, false), "interact");
am.put("interact", new AbstractAction() {
    @Override
    public void actionPerformed(ActionEvent e) {
        session.interact();
    }
});
```

The implementation also added number-key controls for switching weapons and a HUD that displays ammunition and unlocked weapons.

Looking back, I would divide large requests like this into smaller prompts and test each feature before moving on to the next one. I would also inspect existing methods before writing tests so that the tests match the actual behavior of the game. This experience showed me that successful testing requires understanding the code, not just checking whether the program compiles.