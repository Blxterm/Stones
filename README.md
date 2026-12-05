# Stones (Fabric, Minecraft 1.21.3 -> 26.3)

Every push builds one jar per Minecraft version in GitHub Actions (build.yml). The jars are in the run's **stones-all-versions** artifact, named like `stones-1.0.0+mc1.21.5.jar`.
Put the jar that matches your Minecraft version in `mods/` on the server and every client, with Fabric Loader 0.20.1+ and Fabric API.

Local build for one version: `gradle build --no-daemon -Pmc=1.21.5 -Pfapi=<fabric api version>` (JDK 25). Without `-P` it builds 26.3.

Items: Red Stone, Yellow Stone, Green Stone, Black Stone, Blue Stone, Purple Stone, and The Master Of stones.

**Stones only work while they are in the main inventory (the 27 storage slots).** In a hand or in the hotbar they do nothing at all: no effects, no colour, no particles.
In the inventory: Black Stone gives Resistance I, Red Stone Regeneration I, Yellow Stone Strength III. Purple Stone gives Resistance I, Regeneration I and Strength III, and hitting a living entity applies Poison, Weakness II and Slowness II for 15 seconds. Blue Stone adds reach.
The holder gets a glowing outline and name colour in the stone's colour, plus a few square colour dots. The Black Stone is fully black.

The Master Of stones is crafted from one of each of the six stones in any order and grants all stone effects. Its name/outline colour and its ground hitbox change colour every second.

All stones are in the Creative inventory (Tools & Utilities tab).

On the ground every stone shows rising square dots, a coloured box around its hitbox and a coloured outline.

Command: `/stone-drop <stone> <meteors> <waves 1-15> <stoneWave>` where stoneWave is 1-15 (exact wave) or random1-3 / random3-6. `/fake-drop <waves> <meteors>` runs the same show with no stone. Needs op (permission level 2) only.
