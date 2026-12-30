# Changelog

For players. Both mods share one version number.

## 1.0.0-beta.3 for Minecraft 26.1.2

Creative Engineering has no changes, it only shares the number.

### Creative Arsenal
**Changed**
- **A shotgun blast is one hit.** Pellets that reach the same target together add up to a single hit, so thorns and mobs that answer a hit do it once per shot. Damage, armour and knockback are as before. The same goes for every weapon that fires several rounds at once.

**Fixed**
- Shots no longer pass through a mob that stands right up against you.

## 1.0.0-beta.2 for Minecraft 26.1.2

Creative Engineering has no changes, it only shares the number.

### Creative Arsenal
**New: vanilla's mace and spears.** Each has a switch in `config/creative_arsenal-startup.toml`, read when the game starts.
- **Mace:** a fully charged hit knocks back everything around its target, without a fall. The extra damage and Wind Burst still take a fall.
- **Spears on foot:** they do a sword's damage, 1.1 jabs a second, and hit what stands right in front of you. The held charge hurts at walking speed. Their reach is the same as before. Mobs with spears hit harder too.
- **Thrown spears:** sneak and hold right click to raise the spear, let go to throw, like a trident. Let go within half a second and it stays in your hand. It hits as hard as a full jab, sticks where it lands and stays until you pick it up.
- Spears take Loyalty, Impaling and Channeling. No Riptide, they have Lunge.
- Works for other mods' spears in the tag `minecraft:spears`. Which ones can be thrown: item tag `creative_arsenal:throwable_spears`.
- **Planted thrust:** stand still for half a second with a spear and your jabs do half as much damage again and push harder, until you move. With Better Combat it has its own animation, a full lunge.
- **Other mods' spears** get all of this too: Hephaestus' Tools, Neo Vitae's sentient spear and Thaumaturge's three. What a spear does on a hit, it also does when thrown. Artifacts' umbrella counts as a spear, but isn't thrown.
- With Better Combat: spears get a thrust, a sweep and a heavy last thrust, and one mace swing is one slam however many it hits.

**Fixed**
- The game no longer crashes at startup when Curios isn't installed.

## 1.0.0-beta.1 for Minecraft 26.1.2

The first beta. Version numbers start over here; the last one before it was 0.32.1-alpha.

Compared with 0.30.2-alpha for Minecraft 1.21.1. Not all of this has been checked in game yet.

### Both mods
- Now for Minecraft 26.1.2 with NeoForge 26.1.2.130 or newer, Java 25 and Create Reforged 6.0.11.11 or newer (below 6.0.12).
- Guns, ammunition, suits and undersuits are now a separate mod, **Creative Arsenal**. Creative Engineering works without it.
- Worlds from the 1.21.1 version are not supported.
- The Config button in the mod list opens NeoForge's config screen for both mods. Server settings are changed there while you're in a world, and count for all your worlds.

### Creative Engineering
**New**
- The Seismic Probe draws a gold line along the ground towards the nearest oil vein.
- Superheated Blaze Burners under a Blast Furnace now save up to a third of the fuel, besides doubling the speed.
- New textures for metals, bricks, treated wood, creosote, and blister steel tools and armour.

**Changed**
- A Blast Furnace spreads its fuel evenly over all bricks, and any brick can use it. A single coal waits until there is enough fuel for a whole iron.
- A Deployer that swaps a press die stops once its own die is in. It keeps the old one until you take it out.
- Steel Pipes and Steel Storage Tanks are made of steel or blister steel, in the shapes of Create's copper ones: sheet, ingot, sheet for 4 pipes; sheet, barrel, sheet for a tank.
- Steel Pipes take brackets, like Create's own pipes.
- Steel Storage Tanks work on contraptions.
- Machines, drive chains and recipe lookups do less work per tick and per frame.

**Fixed**
- Goggles on a Blast Furnace or Coke Oven show how many slots are busy, and tell you when fuel is missing.
- Coke Ovens and Blast Furnaces share a stack out over all bricks, so big ones work at full speed.
- Distilling columns hold 1200 mB per block instead of 1000, so one that is a single block wide can fill a bucket.
- Goggles and Jade list each drink in a vat separately.
- Comparators beside any brick of a big Coke Oven or Blast Furnace show the right value.
- Vats and distilling columns keep their running batch when you make them bigger or join them, or break one of their blocks.
- A pumpjack placed turned or mirrored by a schematic, structure or contraption keeps working: its Walking Beam Bearing turns with it.
- Lying treated beams keep their timber in a schematic turned by a quarter turn.
- Chained flywheels and Drive Sprockets stay chained when a contraption sets them down turned. If it takes away only one of two chained wheels, one Drive Chain drops instead of two.
- A full Coke Oven or Steel Storage Tank no longer loses fluid when you break a part of it.
- A distilling column keeps its residue when it is widened.
- Taps, wellheads and engines stop using a tank at once when it is broken.
- A diesel engine keeps running when you add a crankcase at its output end.
- A wellhead no longer risks losing oil when you leave the area.

### Creative Arsenal
**New**
- With Mob Rules 0.10.0 or newer installed, some raiders wear pieces of the Trench Kit, which you see if you have Mob Rules yourself, and some undead wear pieces of the suits: rare, seldom a full suit, and better suits only far from world spawn. Parched carry guns like other skeletons.
- New icons for the undersuits, blueprints, canvas, oilskin, rubber sheet and unfinished armour.

**Changed**
- Steel Pipe junctions with three or more joins have a middle again.
- The Blast Furnace recipe page no longer covers its own labels.
- Guns stay in the hand while reloading in third person; muzzle-loaders stand upright and the free hand works the ramrod.
- Pillagers and vindicators hold guns properly, instead of like an axe.
- All ten suits sit closer to the body: loose plates are pulled in or joined up, and their iron has new tones.
- Ids now start with `creative_arsenal:`.

**Fixed**
- Heavy rounds go through up to three mobs again.
- In creative, guns that load one round at a time fill up completely even if you carry no ammo.
- No more thin slits in a few plates of four suits.
- The boxes that show or hide armour no longer appear on the hotbar in the creative item tabs.
- Being shot with a renamed gun gives a proper death message, with the gun's name.
- A gun value that a datapack no longer sets goes back to normal on `/reload`.
- A datapack gun with more than 64 pellets should no longer disconnect players nearby.

**Known problem**
- Most assembly lines for guns, suits, rounds and blueprints can't be started yet. The cause is in the Create port, not in this mod.

## Older versions
Versions up to 0.31.1-alpha have no changelog.
