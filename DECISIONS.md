# Operation Survival — DECISIONS

**Name:** Ahaan Chhabria

**Added Extra Feature:** My added feature is a **Three-Weapon Arsenal and Crate Pickup System**. Players begin with a pistol and can discover and collect an SMG and an RPG from weapon crates. Each weapon has its own ammunition, firing behavior, and combat characteristics. Players can store collected weapons in their inventory and switch between them during gameplay.

**Why This Feature Is the Right Size:** This feature changes how players approach combat by giving them different weapons with different strengths, firing rates, damage, and ammunition limits. Players must explore the battlefield to find weapon crates, collect new weapons, manage their ammunition, and choose the appropriate weapon for different situations. The system involves multiple connected parts, including crate interaction, weapon unlocking, inventory management, ammunition tracking, weapon switching, and distinct projectile behavior. Its rules can be tested through JUnit tests for collecting weapons, switching between unlocked weapons, ammunition management, and weapon-specific combat.

## Decomposition

| # | Step | Oracle |
| -- | -- | -- |
| 1 | Create the game window, title screen, and render the battlefield | Eyes |
| 2 | Add the player and WASD movement | Eyes + run |
| 3 | Implement wall and obstacle collision | Test + run |
| 4 | Add the patrol enemy, its movement, and player damage | Eyes + run |
| 5 | Implement player aiming, shooting, enemy shooting, and enemy defeat | Test + run |
| 6 | Add a second enemy type with chasing behavior and different attack range | Test + eyes |
| 7 | Add health bars, health, score, ammunition, and status indicators | Eyes |
| 8 | Implement victory, defeat, and restart conditions | Test + run |
| 9 | Create three progressively harder levels | Test + run |
| 10 | Add character visuals, animation assets, and hit/pickup effects | Eyes |
| 11 | **Twist Part 1:** Create weapon crates and implement proximity-based E interaction to collect the SMG and RPG | Test + run |
| 12 | **Twist Part 2:** Implement the three-weapon inventory, weapon unlocking, number-key switching, and independent ammunition management | Test |
| 13 | **Twist Part 3:** Implement distinct pistol, SMG, and RPG firing behavior, including RPG projectiles and explosion damage | Test + run |
| 14 | Add off-screen directional indicators for enemies and uncollected weapon crates | Eyes + run |
| 15 | Update the main screen with all controls and improve restart-state handling | Eyes + test |

---

# Development Decision Log

### Entry 1: Game window, title screen, and battlefield

**Prompt(s):** Asked Zoo to modify the Purdue starter code for Operation Survival. Requested that it keep the existing Java structure, remove the demo sprites, create a military-style battlefield, and add a title screen with the game objective, controls, and a Start Game button.

**Result:** ACCEPTED. Zoo updated `Main.java` to use CardLayout to switch between the title screen and battlefield. It created `TitleScreen.java` and updated `GamePanel.java` with grass texture, dirt patches, rocks, and a border. `Sprite.java` and `PixelSprite.java` were kept for future use.

**Verified by:** Ran `javac *.java` and launched the game using `java Main`. The title screen appeared, and clicking Start Game successfully displayed the battlefield.

**Went wrong:** Nothing major. The changes compiled and ran successfully on the first try.

### Entry 2: Player character and WASD movement

**Prompt(s):** Asked Zoo to add a player character using the existing `soldier1_gun.png` image. Requested smooth WASD movement, diagonal movement, and battlefield boundary restrictions. Also specified that separate walking animations or leg movements were not necessary.

**Result:** ACCEPTED. Zoo added the player character and implemented WASD movement. The soldier uses the same gun-holding image while moving. I REJECTED the idea of adding separate walking and leg-animation frames because I wanted to keep the player visuals simple and use the existing sprite.

**Verified by:** Tested player movement in the game and confirmed that the soldier could move around the battlefield.

**Went wrong:** I initially considered using separate walking images for each direction, but decided that this would add unnecessary complexity. Keeping one gun-holding image was sufficient for the game.

### Entry 3: Walls and obstacle collision

**Prompt(s):** Asked Zoo to add solid obstacles, such as rocks and bunkers, and implement collision detection so the player could not walk through them.

**Result:** ACCEPTED. Zoo added walls and obstacles to the battlefield and implemented collision behavior for the player.

**Verified by:** Tested the battlefield and checked that the player interacted with the obstacles while moving. The player could not simply walk through solid obstacles.

**Went wrong:** No major issues were encountered during this step.

### Entry 4: Patrol enemy and enemy combat

**Prompt(s):** Asked Zoo to add the first enemy type, a Patrol Soldier, using the existing `robot1_gun.png` image. Requested patrolling within a predefined area, reversing direction at patrol boundaries and obstacles, and aiming and shooting at the player within shooting range.

**Result:** ACCEPTED. The Patrol Soldier was implemented with 50 HP and deals 5 damage per bullet. Its shooting range was later increased from 150 to 180 pixels. Its vertical patrol movement was initially broken, so I used a more focused debugging prompt to fix its movement.

**Verified by:** Tested the movement and combat logic. During an earlier testing stage, the JUnit test suite successfully ran 31 tests, with all 31 passing and zero failures. The later complete test run also passed 114 tests.

**Went wrong:** The initial enemy implementation appeared on the battlefield but remained stationary. Its movement logic passed tests, but the actual game did not update its position correctly. I described the symptom to Zoo and used a more focused prompt to debug the game loop and movement implementation. The vertical movement was subsequently fixed.

### Entry 5: Heavy Chasing Soldier

**Prompt(s):** Asked Zoo to implement a second enemy type called `HeavyChasingEnemy`. Requested a heavily armored robot with its own sprite, greater health, stronger attacks, and chasing behavior instead of vertical patrol movement.

**Result:** ACCEPTED. The Heavy Chasing Soldier was added using `heavy_robot.png`. It has 100 HP, deals 15 damage per bullet, detects the player within 450 pixels, and has a shooting range of 350 pixels. It uses chasing behavior to pursue the player and attacks when within shooting range.

**Verified by:** The Heavy Chasing Soldier was implemented as a separate enemy type. Its movement and combat logic were included in the completed game and the full JUnit suite later passed 114 tests with zero failures. Manual gameplay should also be used to confirm its chasing and attack distances.

**Went wrong:** The two enemy types needed different movement systems. I kept the Heavy Chasing Soldier's chasing behavior separate from the Patrol Soldier's existing patrol behavior so that changing one enemy would not unintentionally affect the other.

### Entry 6: Rejected diff — Combining enemy movement systems

**Prompt(s):** Considered a proposed change that would combine the movement behavior of the Patrol Soldier and Heavy Chasing Soldier into one shared movement system, using conditions to determine whether each enemy should patrol or chase the player.

**Result:** REJECTED. I decided not to combine the two movement systems. The Patrol Soldier uses a predefined patrol route, while the Heavy Chasing Soldier actively detects and pursues the player. Keeping their movement logic separate made each enemy easier to maintain and reduced the risk of changing one enemy's behavior when modifying the other.

**Verified by:** Compared the intended behaviors of both enemy types and kept their separate movement implementations. The full JUnit suite later passed 114 tests with zero failures.

**Went wrong:** Combining the systems would have introduced unnecessary conditions and complexity because the enemies have fundamentally different movement behaviors. Keeping them separate was the simpler design decision.

### Entry 7: Three-level campaign, terrain design, and level selection

**Prompt(s):** Asked Zoo to expand Operation Survival from one battlefield into a complete three-level military campaign. Requested distinct environments, progressively larger maps, increasing enemy difficulty, a scrolling camera, level selection on the main menu, transition screens, and a final bunker objective. Also required using Java `Graphics2D` for the new rendering while preserving the existing game architecture and features.

**Result:** ACCEPTED. Zoo implemented the three-level campaign, with each level having its own terrain, map layout, map dimensions, and enemy lineup.

- **Level 1 — Battlefield Outskirts:** Contains one Heavy Chasing Robot and three vertical Patrol Robots. It uses grass, dirt patches, rocks, bunkers, and additional terrain details.
- **Level 2 — Desert Stronghold:** Contains two Heavy Chasing Robots and five Patrol Robots. It introduces a larger desert environment with sand, rocks, sand-colored structures, military barricades, and abandoned equipment.
- **Level 3 — Enemy Headquarters:** Contains three Heavy Chasing Robots and seven Patrol Robots. It features darker ground, concrete structures, reinforced walls, sandbags, military equipment, and a large fortified bunker. The player must eliminate every enemy and reach the bunker to complete the campaign.

The campaign also includes a scrolling camera, world-coordinate positioning, camera-aware mouse aiming, distinct terrain layouts, safe zones, level transitions, carryover of player health and ammunition, level selection, and a final bunker objective.

**Verified by:** The three-level campaign was implemented in the completed game. The full JUnit suite later passed 114 tests with zero failures. A full manual playthrough should confirm the level transitions, camera behavior, and final bunker victory condition.

**Went wrong:** The original game was designed around a single battlefield and a fixed screen. Expanding it into larger maps required separating world coordinates from screen coordinates. The camera needed to move the visible area without changing the actual positions of game objects or breaking mouse aiming, bullet movement, collision detection, and enemy behavior.

### Entry 8: Three-weapon arsenal, weapon crates, and combat indicators

**Prompt(s):** Asked Zoo to replace the original extra-feature plan with a Three-Weapon Arsenal and Crate Pickup System. Requested a pistol, SMG, and RPG; separate ammunition for each weapon; weapon crates that require the player to press E nearby; weapon switching with number keys; distinct firing behavior; RPG explosions; and off-screen indicators for enemies and uncollected crates. Also requested updated main-screen controls, a Patrol Soldier shooting range increase, and improved restart-state handling.

**Result:** ACCEPTED. The three-weapon system and weapon-crate features were implemented.

- The player begins with a pistol and can collect the SMG and RPG from weapon crates.
- The player must approach a crate and press E to collect its weapon.
- The player switches between the pistol, SMG, and RPG using keys 1, 2, and 3.
- Each weapon has independent ammunition: 12/48 for the pistol, 30/90 for the SMG, and 1/5 for the RPG.
- The SMG has a faster firing rate than the pistol.
- The RPG fires a slower rocket projectile that creates an explosion and deals area damage.
- Graphics2D draws weapon crates, RPG projectiles, explosion effects, and directional off-screen indicators.
- Off-screen indicators point toward living enemies and uncollected weapon crates and disappear when targets are defeated, collected, or visible on screen.
- The main screen displays the controls, including WASD, mouse aiming, left-click shooting, weapon switching, R to reload, and E to interact.
- The Patrol Soldier's shooting range was increased to 180 pixels.
- Restart handling was updated to restore the player's starting state instead of carrying over the previous run's damage and equipment state.

**Verified by:** Compiled the main and test classes successfully, receiving `TEST_COMPILE_OK`. Ran the complete JUnit test suite using the JUnit Platform Console. The result was **114 tests successful and 0 tests failed**. The new tests covered weapon unlocking, weapon switching, RPG projectile behavior, crate collection, and RPG explosion damage.

**Went wrong:** The first weapon tests incorrectly assumed that collecting a crate automatically equipped the weapon. Code inspection showed that `collectWeapon()` only unlocks the weapon; it does not equip it. I corrected the tests to explicitly call `switchWeapon()` after collecting a crate. I also adjusted the firing tests to use fresh and longer tick loops so that the weapons had enough time to fire. After these corrections, the full test suite passed.

---

## Grader Tour

1. Launch the game using `java -cp out_main Main` and view the title screen, objective, and displayed controls.
2. Start a game and use WASD to move the soldier around the battlefield. Try moving against walls and obstacles to see the collision behavior.
3. Aim with the mouse and shoot with the left mouse button. Observe the Patrol Soldier and Heavy Chasing Soldier using their different movement and combat behaviors.
4. Enter the battlefield levels and monitor the player's health, ammunition, score, and level information on the HUD.
5. Approach a weapon crate and press E to collect the weapon. Use 1, 2, and 3 to switch between the pistol, SMG, and RPG. Use R to reload.
6. Try the RPG to observe its projectile and area-damage explosion. Look for directional indicators when enemies or weapon crates are outside the visible screen.
7. Complete the three levels in order. Defeat all enemies in each level, and in the final level reach the bunker after defeating every enemy.
8. Test the defeat and restart flow to check that a new run begins with the intended starting state.

---

## Asset Sources

**Player soldier image:** Top Down Man With Gun - Animated, created by Technopeasant and collaborators, from OpenGameArt.

**Patrol enemy image:** `robot1_gun.png`, from the same OpenGameArt asset source.

**Heavy enemy image:** `heavy_robot.png`, from the same OpenGameArt asset source.
**Additional weapon-holding player images:** `soldier1_silencer.png` for the SMG and `soldier1_machine.png` for the RPG.

**Graphics2D-generated assets:** Weapon crates, directional arrows, RPG projectiles, and RPG explosion effects are drawn using Java Graphics2D rather than external image files.

**License:** The OpenGameArt assets from the cited source are CC0. 

**OpenGameArt Source:** https://opengameart.org/content/top-down-man-with-gun-animated





