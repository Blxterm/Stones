# Stones (Fabric 26.3, Java 25)

Build: `gradle build --no-daemon` (needs JDK 25)

Jar: `build/libs/stones-1.0.0.jar` -> `mods/` on the server and every client, with Fabric Loader 0.20.1+ and Fabric API for Minecraft 26.3.

Items: Red Stone, Yellow Stone, Green Stone, Black Stone, Blue Stone, Purple Stone, and The Master Of stones.

Purple Stone gives Resistance I, Regeneration I, and Strength III while carried. Hitting a living entity with it applies Poison, Weakness II, and Slowness II for 15 seconds.

Stones work while carried in the inventory (not only in hand), and the Black Stone is fully black (particles, outline, name). Black Stone gives Resistance I, Red Stone gives Regeneration I, and Yellow Stone gives Strength III.

The Master Of stones is crafted from one of each of the six stones in any order and grants all stone effects.

Stones show square colour dots rising from the ground, a coloured box around the hitbox and a coloured outline; carried/held stones give fewer dots and no enchant shimmer. The Master Of stones uses a different colour per corner and shows the holder name with each letter in a different colour.

Command: `/stone-drop <stone> <meteors> <waves 1-15> <stoneWave>` where stoneWave is 1-15 (exact wave) or random1-3 / random3-6. `/fake-drop <waves> <meteors>` runs the same show with no stone. Op + name Aliahmedme88 only.
