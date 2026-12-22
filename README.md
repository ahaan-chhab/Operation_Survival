# Operation Survival

Operation Survival is a Java-based, top-down military shooter where the player must survive three increasingly difficult levels, defeat enemies, collect weapons, and reach the final bunker to win.

Use **WASD** to move, the **mouse** to aim, and **left-click** to shoot. Press **1, 2, or 3** to switch between the pistol, SMG, and RPG. Press **R** to reload and **E** to collect nearby weapon crates.

The game includes two types of enemies: Patrol Soldiers that move along set routes and Heavy Soldiers that chase the player. Players must manage their health and ammunition while fighting enemies and progressing through the three levels.

**To compile and run:** Open a terminal in the project folder and use:

```powershell
Get-ChildItem -Filter *.java |
    Where-Object { $_.Name -notmatch 'Test' } |
    ForEach-Object { $_.Name } |
    Set-Content main_sources.txt

javac -encoding UTF-8 -d out_main @main_sources.txt
java -cp out_main Main
```

The game window will open. Select a level from the title screen to begin playing.

The game uses Java Swing and Graphics2D. No Maven or Gradle is required.
