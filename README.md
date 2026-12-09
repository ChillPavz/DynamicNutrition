# Dynamic Nutrition

Five nutrients, tracked from everything you eat, with values modelled on real nutritional data.
For Minecraft **1.20** through **26.4** on **Fabric**, **NeoForge** and **Forge**: see
[Versions](#versions) for exactly which.

Hunger tells you how long since you last ate. It says nothing about what you ate. Dynamic Nutrition
adds the other half: carbohydrates, protein, fat, vitamins and minerals, each filled by different
foods and each drained at its own rate.

## How it works

- **Every food is worth real amounts of five nutrients.** A carrot is worth far more vitamins than
  cooked beef, and cooked beef is worth far more protein than a carrot, because the numbers come
  from actual per-100g composition rather than from a category label.
- **Nutrients drain at different speeds.** Carbohydrates burn fastest, fat is storage and barely
  moves. Five bars that emptied together would be one bar with five labels.
- **Eating the same thing over and over is worth less.** Of your last several meals, each repeat of
  a food costs part of its value, down to a floor it never drops below. Variety is the mechanic, and
  it affects nutrition only, never hunger.
- **Each nutrient has its own effect.** Above its green line it gives one and below its red line
  another: carbs give Speed or Slowness, protein Strength or Weakness, fat Resistance or Hunger,
  vitamins Regeneration or Blindness, and minerals Haste or Mining Fatigue. Each works at half the
  strength of the vanilla level I effect by default, and each can be set anywhere from 0 to 100% in
  the config. Milk does not clear them: the cure for a deficiency is food.
- **Two icons, not ten.** Every buff your diet earns shows as **Well Nourished** and every debuff as
  **Malnourished**, both at once if you are doing well on one nutrient and badly on another. Hover
  either one beside your inventory to see exactly which effects it stands for, each coloured like
  its nutrient. A potion or beacon that gives the same vanilla effect keeps its own icon, and you
  never see an effect twice. Hovering a bar on the nutrition screen names the two effects that bar
  controls.

- **What you do decides which nutrients you burn.** Running draws on carbs, swimming on carbs and
  fat, fighting on protein, working with tools on minerals, healing on vitamins, the cold on fat, and
  heat on vitamins and minerals. The total stays the same, so this moves decay and adds none.
- **What you eat changes how long it fills you.** Protein and fat last longer, carbs run out sooner.
- **Ketosis.** A full in-game day of low carbs with fat to spare turns your body to fat for fuel:
  carbs barely fall, fat falls faster, low carbs stop slowing you and meals last longer. Your fat
  percentage turns yellow while it lasts, and hovering it explains why. Eating real carbs ends it.

## Where to look

- **Press N** to open the nutrition screen, or use the small button in your inventory. The keybind
  is the primary route, so if the button ever collides with another mod you can simply turn it off.
- **A strip beside the hunger bar** shows all five at a glance. Each section is ten pixels, so one
  pixel is worth exactly ten points. It sits above whatever else is in the right-hand column, so a
  bar another mod adds there keeps its place and the strip moves up (see
  [HUD mods tested](#hud-mods-tested)).
- **The food finder** opens from the question mark on the nutrition screen, or by clicking a
  nutrient. Pick a nutrient to list the foods with the most of it, or use the star for the best
  foods for you right now. Foods that can harm you have their names in red.
- **The food browser** opens from the crate on the food finder and lists one mod's foods at a time,
  Minecraft first in the drop-down. Foods are sorted by a fixed score, the same for every player: the
  sum of the five nutrients divided by 100. Foods with no values are left out unless you turn them on
  in the Inventory tab.
- **Holding a food** previews it: the strip fills in white up to where the meal would land, and the
  nutrition screen shows a pale extension on each bar.
- **Food tooltips** show what that food is worth to you right now. Hold F3 and H for where the value
  came from.
- **The bars are marked** with the two thresholds for that nutrient. The marks turn white once you
  are past them.

## Food from other mods

Values for foods the mod has no data for are worked out automatically, in stages. Explicit data
first, including base values for common modded ingredients such as flour, butter, cheese and tofu.
Then item tags, then the recipe graph, so bread is a carbohydrate because wheat is, even through
ingredients that cannot be eaten on their own. A dish takes the mix of its ingredients in proportion,
so fried rice is mostly carbohydrates, and its size follows its hunger value. Then the food and drink
convention tags, including the subtags mods add for themselves, so dragon meat reads as meat. Then a
food served differently, such as a stew in a cup or a slice of a feast, is worth what that food is
worth, and last a food's own name is read: spider meat is meat.

In 18 test packs with over 400 food mods on 1.20.1 and 1.21.1 (30,668 foods), 97.6% of the foods
got values this way; on NeoForge 26.2 (28 food mods) 99.5%, and on 26.1.2 (45 food mods) 98.5%. The
rest have none, and `/dynamicnutrition unassigned` lists them. Writing values by hand for every food
mod is not realistic: there are thousands of modded foods, they change between versions, and many are
fantasy foods with no real counterpart. The automatic resolver is what covers the most, and it
improves with every reported case of a food that gets no values or the wrong ones.

Expanded Foodsystem keeps the recipes of its cooking pot, oven, frying pan, grill, blender, cutting
board, fermentation, chilling, drying rack and mortar outside the game's recipe list. Dynamic
Nutrition reads them directly, so those dishes, including dishes made from other dishes, get their
values from their ingredients. Tested with Expanded Foodsystem 2.2.0 on Fabric 26.3 and 1.20.1 and on
NeoForge 26.3, 1.21.11 and 1.21.1.

To set a food's values yourself, add a JSON file to a datapack at `data/<namespace>/nutrition/`, each
entry an item id and the nutrients it gives (`carbohydrates`, `protein`, `fat`, `vitamins`,
`minerals`). A food listed this way uses exactly those numbers, up to 32 per nutrient. A file in any
namespace other than `dynamicnutrition` replaces the built-in entry for the same food.

## Configuration

Cloth Config gives the mod a settings screen in six tabs: the HUD strip, the inventory button and
tooltips, the variety mechanic, the nutrient effects, where each of the ten effects has its own
strength, from 0 to turn it off to 100, and you can hide Well Nourished and Malnourished from the top
of the screen, from beside the inventory, or both, then the effects' extra attributes, and hunger
(drain speed, fullness, activity and ketosis). Hidden effects still work. The explanations shown when
hovering a setting can be turned off at the top of the HUD tab. Where Cloth is optional, the mod runs on its
defaults without it and there is no settings screen.

### Extra attributes per effect

Each effect also has a list of extra attributes, vanilla or from other mods, in the Attributes
tab. One per line: `<attribute id> <amount at 100%> <add|multiply_base|multiply_total>`, for
example `ranged_weapon:haste 10 add`. The effect's strength scales every line, so 0 still turns the
whole effect off, and an attribute no installed mod registers is skipped. A line can end in a group,
such as `@ranged`: lines of one group share a single total between the mods that are installed, so
a pack with three archery mods gives the same bonus as a pack with one. Lines without a group add up
in full. On a server, the server's list applies, and hovering Well Nourished or Malnourished shows
each extra attribute with its amount.

By default, ranged damage, spell power, draw speed and spell haste follow the same nutrients as
melee: Strength and Weakness also change ranged damage (`@ranged`: Ranged Weapon API, Apothic
Attributes, Pufferfish's Attributes) and spell power (Spell Power Attributes, Iron's Spells 'n
Spellbooks, Ars Nouveau), and Haste and Mining Fatigue change draw speed (`@draw`: Ranged Weapon API,
Apothic Attributes) and spell haste (Spell Power Attributes, Iron's Spells 'n Spellbooks). Tested in
game on NeoForge 26.3 with Ranged Weapon API, Spell Power Attributes and Pufferfish's Attributes,
and on NeoForge 1.21.1 with Apothic Attributes, Iron's Spells 'n Spellbooks and Ars Nouveau.

## Body temperature mods

With one of these installed, your real body temperature decides whether you count as cold or hot
instead of the biome, so clothing that keeps you warm or cool counts if the mod includes it. Tested:

- **Tough As Nails**: Fabric 26.3, 26.1.2, 1.21.1 and 1.20.1; NeoForge 26.2, 1.21.11 and 1.21.1; Forge 1.20.1
- **Cold Sweat**: NeoForge 1.21.1, Forge 1.20.1
- **Legendary Survival Overhaul**: NeoForge 1.21.1, Forge 1.20.1
- **Survive**: NeoForge 1.21.1
- **Frostiful**: Fabric 26.1.2

Forge 1.20.1 was checked on a server that finds the mod and starts, not with a player reading a
temperature. These mods on other versions or loaders have not been tested, and without a working
reading the biome decides.

AppleSkin's saturation preview shows what a meal will really give. Tested on Fabric 26.3, 1.21.1 and
1.20.1, NeoForge 26.2 and 1.21.1, and Forge 1.20.1.

## Languages

English, Chinese (Simplified), Russian, Portuguese (Brazil), Spanish, German, French, Japanese and
Korean. The translations are machine-assisted; corrections are welcome on the issue tracker.

## HUD mods tested

Checked in game with 2.5.0, one mod at a time, with and without the air bubbles showing: nothing
drawn over the strip and nothing hidden under it.

- **NeoForge 1.21.1**: Tough As Nails 10.1.0.13, Iron's Spells 'n Spellbooks 3.16.3, Thirst Was Taken 2.1.5, Legendary Survival Overhaul 2.4.7.2, Survive 10.2.0, AsteorBar 1.5.3, ParCool 4.0.1.2 and Cold Sweat 2.4.3.1, plus Tough As Nails, Thirst Was Taken and Iron's Spells 'n Spellbooks together
- **Fabric 1.21.1**: Tough As Nails 10.1.0.13 and AsteorBar 1.5.3
- **Fabric 1.20.1**: Tough As Nails 9.2.0.171, Dehydration 1.3.6 and AsteorBar 1.5.3

Other HUD mods, and these mods on other loaders or versions, have not been tested.

## Commands

| Command | Who | What |
|---|---|---|
| `/dynamicnutrition get` | anyone | your current levels |
| `/dynamicnutrition variety` | anyone | your recent meals, and what your held food is worth |
| `/dynamicnutrition unassigned` | anyone | foods that resolved to no nutrients |
| `/dynamicnutrition export` | operators | the whole resolved table as a CSV, for pack authors |

## Versions

| Minecraft | Loaders | Cloth Config | Source folder |
|---|---|---|---|
| 26.1, 26.2, 26.3 | Fabric, NeoForge | optional | `26.x` |
| 26.4 | Fabric, NeoForge | optional | `26.x` |
| 1.21.11 | Fabric, NeoForge | required | `1.21` |
| 1.21, 1.21.1 | Fabric, NeoForge | required | `1.21` |
| 1.20, 1.20.1 | Fabric, Forge (also runs on NeoForge 47.1) | optional | `1.20` |

Forge on 1.21.1 and 1.21.11 gets no further updates: its last release is 3.0.0, which stays
available. Forge 1.20.1 is still supported, with the official Cloth Config Forge build.

## Building

Each folder is its own Gradle build, because each needs a different Gradle, plugin set or JDK.
Code and art that are identical in every version live once, in `shared/`.

| Folder | JDK to run Gradle | Command |
|---|---|---|
| `26.x` | 25 | `./gradlew build` and `./gradlew build -Pmc=26.4` |
| `1.21` | 24 | `./gradlew build -Pmc=1.21.1` and `./gradlew build -Pmc=1.21.11` |
| `1.20` | 22 | `./gradlew build` |

`1.21` builds both 1.21.x versions from one tree: what differs between them lives in
`src/1.21.1` and `src/1.21.11` inside each module, and `versions/<version>.properties` holds every
version number. Jars land in each loader's `build/libs`.

## Licence

All Rights Reserved. See `LICENSE`, and `NOTICE.txt` for third party material. Releases before 4.0.0 stay under the PolyForm Shield License 1.0.0.
