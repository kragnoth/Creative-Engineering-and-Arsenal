# Creative Engineering

A NeoForge addon for **Create**, for Minecraft 26.1.2. It brings Immersive Engineering and Immersive Petroleum style industry into Create, built the Create way: machines you set up in the world, run by rotation, heat, belts and funnels, without menus. Its own addon, **Creative Arsenal** (guns and mech suits), is in the same repository.

By Kragnoth. Version **1.0.0-beta.2**.

## What's in it
- **Steel:** iron to blister steel with a fan, Coke Oven, Blast Furnace for cast iron and steel, blister steel tools and armour.
- **Metalworking:** dies for the Mechanical Press (rods, gears).
- **Oil:** Seismic Probe, Pumpjack and Wellhead, distilling column with taps, steel tanks and pipes, asphalt, paraffin wax, and an Oil Can that lubricates Create machines.
- **Diesel engine:** crankcases and cylinders in a row, a flywheel, drive chains. It burns creosote, plant oil, ethanol, fermented drinks, crude oil and the fuels made from it.
- **Fermenting and distilling:** a vat for wine, cider, mead, ale and hooch; the column makes spirits of them.
- **Treated timber**, campfire stands, and gunpowder from sulfur and niter.
- Goggles, Ponder scenes, and support for JEI and Jade.

What's in the arsenal: [`arsenal/README.md`](arsenal/README.md). What changed: [`CHANGELOG.md`](CHANGELOG.md).

## Requirements
- Minecraft 26.1.2, NeoForge 26.1.2.130 or newer, Java 25
- Create 6.0.11.11 or newer, below 6.0.12. On 26.1.2 this is **Create Reforged**, Kragnoth's port (mod id `create`). The older `creating-minamalism` port does not work, whatever its version number.
- Optional: JEI, Jade. For the arsenal also Curios.

## Build
You need JDK 25, and the source of [Create Reforged](https://github.com/kragnoth/create-reforged-public) beside this repository, in a folder called `create-reforged`:
```
git clone https://github.com/kragnoth/Creative-Engineering-and-Arsenal
git clone https://github.com/kragnoth/create-reforged-public create-reforged
cd Creative-Engineering-and-Arsenal/mod
./gradlew build
```
If Create Reforged is somewhere else, add `-Pcreate_dir=<path to it>`. This makes both jars: `mod/build/libs/creativeengineering-neoforge-26.1.2-<version>.jar` and `arsenal/build/libs/creativearsenal-neoforge-26.1.2-<version>.jar`. `./gradlew runClient` starts a client with both mods, JEI, Jade and Curios (`-Pdev_jade=false` drops Jade); `./gradlew runBaseClient` starts the base mod alone.

Tests, for both mods and for the base alone:
```
cd mod; ./gradlew runGameTestServer runBaseGameTestServer
```
Known issue: an empty Steel Storage Tank placed between two tanks with different fluids joins them, and one fluid is lost.

## Where things are

| Path | What |
|---|---|
| `CHANGELOG.md` | What changed, for players |
| `mod/` | Creative Engineering, the base mod. Gradle runs from here for both |
| `arsenal/` | Creative Arsenal, the addon with guns and mech suits. Own README, LICENSE and CREDITS |
| `LICENSE`, `LICENSES/` | Which licence covers which files: GPL-3.0-or-later (own work), MIT and CC BY 4.0 (textures altered from Mekanism and unused-textures). `arsenal/` has its own |
| `CREDITS.md` | Protection Pixel (JEDIGD), Excalibur (Maffhew), unused-textures (Malcolm Riley), Mekanism, Create. Scorched Guns 2 and the armour: `arsenal/CREDITS.md` |

## For pack makers

Recipes are data files, so datapacks or KubeJS (`event.custom({...})`) can add, remove or change recipes.

**Coking** (Coke Oven), `creativeengineering:coking`:
```json
{ "type": "creativeengineering:coking",
  "ingredient": "minecraft:coal",
  "result": { "id": "creativeengineering:coal_coke", "count": 1 },
  "creosote": 250,
  "time": 400 }
```
- `ingredient` is an item id, a list of ids, or a tag with `#` in front (Minecraft 26.1.2's own form).
- `creosote` is the mB of creosote oil per item. It's optional and defaults to 0. When the oven's tank is full, the rest is vented.
- `time` is ticks per item at ×1 heat. It's optional and defaults to 400.
- Speed by heat source: passive heat ×0.5, blaze burner ×1, superheated ×2.

**Other hooks:**
- **Cementation** is a plain `minecraft:blasting` recipe (carbon-packed iron → blister steel). Create's fan runs it in bulk.
- **Packing** is `create:compacting`.
- **Coke as fuel** is set in the NeoForge `furnace_fuels` data map, which Create's blaze burners also read.
- **Heat sources** are anything registered with Create's `BoilerHeater` API, or in `#create:passive_boiler_heaters`.
- **Tags:**
  - `c:coal_coke` (any mod's coke works)
  - `c:creosote` (fluid)
  - `creativeengineering:steel_grade` (blister steel or steel; used by the blister steel tools and armour)
  - `creativeengineering:cast_grade` (cast iron or steel; for packs, no recipe of ours uses it yet)
- **Blast Furnace:** recipe type `creativeengineering:blast_smelting`; fuels in the data map `creativeengineering:blast_furnace_fuel` (`iron_units` per item).
- **Vat and column:** recipe types `creativeengineering:fermenting` and `creativeengineering:distilling`.
- **Engine fuels:** the fluid data map `creativeengineering:engine_fuel` (`stress` per cylinder, `burn` in mB per second).

### Alloying (removed in 0.21.0)
The Alloy Furnace and its `creativeengineering:alloying` recipe type were removed in the 0.21.0 polish pass. Use Create's heated mixing for alloys.

### Die pressing (`creativeengineering:die_pressing`, 0.5.0)
```json
{"type": "creativeengineering:die_pressing",
 "die": "creativeengineering:rod_die",
 "ingredient": "#c:ingots/aluminum",
 "results": [{"id": "somemod:aluminum_rod", "count": 2}]}
```
While a die is fitted in a Mechanical Press, only these recipes run for it. `results` use Create's output format (optional `chance`). New dies: any item in `#creativeengineering:dies`.
