# Dynamic Nutrition

Five nutrients, tracked from everything you eat, with values modelled on real nutritional data.
For Minecraft **1.20** to **26.4.1** on **Fabric**, **NeoForge** and **Forge**, see
[Versions](#versions).

Hunger tells you how long it has been since you ate. The nutrients tell you what you ate:
carbohydrates, protein, fat, vitamins and minerals, each filled by different foods and each drained at
its own rate.

## What it does

- **Every food is worth different amounts of five nutrients**, based on real food.
- **Each nutrient has two effects**, one above its green line and one below its red line. They show as
  two icons, Well Nourished and Malnourished. Milk does not clear them, food does.
- **Eating the same food again is worth less.** This changes nutrition only, never hunger.
- **What you do decides which nutrients you burn**, and what you eat decides how long it fills you.
- **Ketosis** after a full day of few carbs with fat to spare.
- **Screens:** press N for the nutrition screen, with a food finder and a food browser. A strip beside
  the hunger bar shows all five nutrients, and food tooltips say what a food is worth to you.
- **Settings:** with Cloth Config, a settings screen in six tabs. Each effect has its own strength and
  its own list of extra attributes, vanilla or from other mods.

## Food from other mods

Most foods of other mods get their values automatically. In 18 test packs with over 400 food mods on
1.20.1 and 1.21.1 (30,668 foods), 97.6% of the foods got values. On NeoForge 26.2 (28 food mods) it was
99.5%, and on 26.1.2 (45 food mods) 98.5%. `/dynamicnutrition unassigned` lists the foods that have none:
please report them, or values that look wrong, on the issue tracker.

To set a food's values yourself, add a JSON file to a data pack at `data/<namespace>/nutrition/`. Each
entry is an item id with the nutrients it gives (`carbohydrates`, `protein`, `fat`, `vitamins`,
`minerals`), up to 32 each. A file in a namespace of your own replaces the built-in entry for that food.

## Extra attributes

One per line in the Attributes tab: `<attribute id> <amount at 100%> <add|multiply_base|multiply_total>`,
for example `ranged_weapon:haste 10 add`. The effect's strength scales every line, and an attribute that
no installed mod has is skipped. A line can end in a group such as `@ranged`: the lines of one group
share a single total. On a server, the server's list applies.

## Tested with

**Body temperature mods.** With one of these, your real body temperature decides whether you count as
cold or hot. Without one, the biome does.

- **Tough As Nails**: Fabric 26.3, 26.1.2, 1.21.1 and 1.20.1; NeoForge 26.2, 1.21.11 and 1.21.1; Forge 1.20.1
- **Cold Sweat**: NeoForge 1.21.1, Forge 1.20.1
- **Legendary Survival Overhaul**: NeoForge 1.21.1, Forge 1.20.1
- **Survive**: NeoForge 1.21.1
- **Frostiful**: Fabric 26.1.2

Forge 1.20.1 was checked on a server that finds the mod and starts, not with a player.

**HUD mods**, checked with version 2.5.0, one at a time:

- **NeoForge 1.21.1**: Tough As Nails 10.1.0.13, Iron's Spells 'n Spellbooks 3.16.3, Thirst Was Taken 2.1.5,
  Legendary Survival Overhaul 2.4.7.2, Survive 10.2.0, AsteorBar 1.5.3, ParCool 4.0.1.2 and Cold Sweat 2.4.3.1
- **Fabric 1.21.1**: Tough As Nails 10.1.0.13 and AsteorBar 1.5.3
- **Fabric 1.20.1**: Tough As Nails 9.2.0.171, Dehydration 1.3.6 and AsteorBar 1.5.3

**Extra attributes**: Ranged Weapon API, Spell Power Attributes and Pufferfish's Attributes on NeoForge
26.3; Apothic Attributes, Iron's Spells 'n Spellbooks and Ars Nouveau on NeoForge 1.21.1.

**AppleSkin**: Fabric 26.3, 1.21.1 and 1.20.1; NeoForge 26.2 and 1.21.1; Forge 1.20.1.

**Expanded Foodsystem** 2.2.0: Fabric 26.3 and 1.20.1; NeoForge 26.3, 1.21.11 and 1.21.1.

Other versions and loaders of these mods have not been tested.

## Commands

| Command | Who | What |
|---|---|---|
| `/dynamicnutrition get` | anyone | your current levels |
| `/dynamicnutrition variety` | anyone | your recent meals, and what your held food is worth |
| `/dynamicnutrition unassigned` | anyone | foods without values |
| `/dynamicnutrition export` | operators | all values as a CSV, for pack authors |

## Versions

| Minecraft | Loaders | Cloth Config |
|---|---|---|
| 26.1 to 26.4.1 | Fabric, NeoForge | optional |
| 1.21.11 | Fabric, NeoForge | required |
| 1.21, 1.21.1 | Fabric, NeoForge | required |
| 1.20, 1.20.1 | Fabric, Forge (also runs on NeoForge 47.1) | optional |

Forge on 1.21.1 and 1.21.11 gets no further updates: its last release, 3.0.0, stays available.

## Building

Each folder is a Gradle build of its own. Jars land in each loader's `build/libs`.

| Folder | JDK | Command |
|---|---|---|
| `26.x` | 25 | `./gradlew build` and `./gradlew build -Pmc=26.4` |
| `1.21` | 24 | `./gradlew build -Pmc=1.21.1` and `./gradlew build -Pmc=1.21.11` |
| `1.20` | 22 | `./gradlew build` |

## Licence

All Rights Reserved. See `LICENSE`, and `NOTICE.txt` for third party material. Releases before 4.0.0
stay under the PolyForm Shield License 1.0.0. The translations are machine-assisted, and corrections are
welcome on the issue tracker.
