# Creative Arsenal

Guns and mech suits for **Create**, as an addon to **Creative Engineering**. Mod id `creative_arsenal`, by Kragnoth.

**Status: beta.**

## Requirements

Version 1.0.0-beta.1, always the same as Creative Engineering's.

- Minecraft 26.1.2, NeoForge 26.1.2.130 or newer, Java 25
- Create 6.0.11.11 or newer, below 6.0.12 (on 26.1.2 this is **Create Reforged**, Kragnoth's port)
- Creative Engineering, the same version or newer: its steel, oils, Oil Can and die pressing are used to make and maintain the guns and suits

Optional:
- Curios 15 or newer: a body slot for the undersuits.
- Mob Rules 0.10.0 or newer: rules are included that give some skeletons, zombies and raiders guns, and some undead and raiders pieces of the suits. Without it no mob spawns armed.
- Hallmarked: item tags for its grades are included; not tried on 26.1.2.

## What's in it

- **52 guns**, from the Pipe Pistol to relics, with their ammunition. Gun stats are data files, so a datapack can change them.
- **Gun making the Create way:** casings and rivets from press dies, barrels, mechanisms, and guns and rounds built by sequenced assembly.
- **Blueprints** that gate the higher tiers. Some are researched, the rest are found in loot.
- **Armed mobs:** a mob that is given a gun uses it.
- **Ten armour suits** with set bonuses: Scrapwright, Prospector's, Millwright, Trench, Foundry, Refinery Hazard, Salvage Diver, Penitent's, Night Choir and Fogwalker.
- **Nine undersuits**, among them the Penumbra Shroud, and the cloths they are made of.

Blister steel tools and armour are part of Creative Engineering, not of this mod.

### Vanilla's mace and spears
- A fully charged mace hit slams the ground without a fall: it knocks back everything within 3.5 blocks of the target. Extra damage still takes a fall.
- Spears are usable on foot: a sword's damage, 1.1 jabs a second, no more blind spot up close. Sneak and hold right click, then let go to throw, like a trident; Loyalty, Impaling and Channeling work. Stand still for half a second and jabs hit half as hard again. Works for Hephaestus' Tools, Neo Vitae and Thaumaturge spears too.
- Switches: `config/creative_arsenal-startup.toml`, the same on the server and its players. Tag for what can be thrown: `creative_arsenal:throwable_spears`.
- Better Combat is supported and not needed.

## Building

This mod lives in `arsenal/`, beside Creative Engineering in `mod/`. The two are built together from `mod/`, with Create Reforged's source checked out beside this repository as `create-reforged`:
```
cd mod; ./gradlew build
```
The jar lands in `arsenal/build/libs/`. `./gradlew runClient` starts a client with both mods.

## Licences

`LICENSE` says which licence covers which files, `CREDITS.md` who made what. In short:

| Part | Licence |
|---|---|
| Kragnoth's own work, code included | GPL-3.0-or-later |
| Gun art and sounds derived from Scorched Guns 2 (Ribs498) | GPL-3.0-or-later |
| Armour art derived from Protection Pixel (JEDIGD) | AFL-3.0 |
| Iron tones on the scavenger, frontier and relic guns: colours sampled from Excalibur (Maffhew), no pictures | the colours are used with Maffhew's permission, under a waiver to Kragnoth only; not passed on |

JEDIGD gave written permission (private message to Kragnoth, 2026-12-16) to combine the armour suits and the guns in one mod, with proper credit. No Excalibur sprite is in this mod.
