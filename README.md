# Ice and Fire for NeoForge and Fabric (Minecraft 1.21.1 – 26.4.1)

<p>
  <a href="https://discord.gg/FPCQumm8kn"><img src="docs/discord.png" alt="Chat with us on Discord" height="56"></a>
  <a href="https://github.com/Vladeezyy/IceAndFire/issues"><img src="docs/report-a-bug.png" alt="Report a bug" height="56"></a>
</p>

Port of [Ice and Fire](https://www.curseforge.com/minecraft/mc-mods/ice-and-fire-dragons) by Alexthe666 and TheBv
(version 2.1.13, Forge 1.20.1) to NeoForge and Fabric. Beta.

| Minecraft | NeoForge | Fabric (with Fabric API) | Branch |
|---|---|---|---|
| 1.21.1 | 21.1.197 or newer (tested 21.1.262) | loader 0.16.14+, API 0.116.17+ | `multiloader` |
| 1.21.11 | 21.11.48+ | API 0.141.6+ | `mc/1.21.11` |
| 26.1.2 | 26.1.2.121+ | API 0.155.3+ | `mc/26.1.2` |
| 26.2 | 26.2.0.93+ | API 0.161.0+ | `mc/26.2` |
| 26.3 | 26.3.0.99+ | API 0.165.0+ | `mc/26.3` |
| 26.4, 26.4.1 | 26.4.0.34-beta+ | loader 0.20.1+, API 0.169.4+ | `mc/26.4` |

- One jar per Minecraft version and loader ([releases](../../releases)): `iceandfire-<loader>-<version>+<minecraft>.jar`.
- Requires [Rampart](https://github.com/Vladeezyy/rampart) 1.1.0+ (Citadel's model and animation classes, ported) for the
  same Minecraft version and loader; [JEI](https://www.curseforge.com/minecraft/mc-mods/jei) is optional. Needed on the
  server and on every client.
- Worlds and items of the 1.20.1 version are upgraded (item data keeps its keys in `minecraft:custom_data`).

Please report bugs of this port here, not to the original author.

## Settings

All settings can be changed in the game, with a search and a reset for each one:

- NeoForge: Mods, Ice and Fire, Config.
- Fabric: with [Mod Menu](https://www.curseforge.com/minecraft/mc-mods/modmenu) installed, Mods, Ice and Fire, the settings button.

Some need a restart of the game. The screen writes `config/iceandfire-client.toml` and `config/iceandfire-common.toml`; a dedicated
server goes by its own `iceandfire-common.toml`, edited there.

## Realistic chains (optional)

Off by default; config, "Realistic Chains". When on:

- A dragon chained to a wall or to the ground cannot fly, and does not break blocks (it broke the wall it was tied to). It still
  walks as far as the chain lets it, bites and breathes.
- A mob on a chain can be chained to the ground, not only to walls: click the top of a full block with an empty hand or with a
  chain in it.
- Chains hang and lie on the ground instead of being a straight line, and start from the nearest place of a dragon's body.

On a server the first two go by the server's config, the look by each player's own. Idea: Pengu.

## Tied dragons lie down (optional)

Off by default; config, "Tied Dragons Lie Down". A dragon chained to a wall or to the ground lies flat on the ground: it cannot
walk or fly and does not turn. It moves its head, bites what is next to it and breathes from its mouth at what is in front of it,
not at what is behind it. It gets up when freed, or when somebody rides it. Works with and without Realistic Chains; on a server
the server's config decides. Idea: Pengu.

## Fixed bugs of the original

- Log flooded with "UUID of added entity already exists: Dragon Part" ([#5089](https://github.com/AlexModGuy/Ice_and_Fire/issues/5089), [#5360](https://github.com/AlexModGuy/Ice_and_Fire/issues/5360)); dragon parts of old worlds
  no longer pile up.
- Features and structures generated at the world border ([#5335](https://github.com/AlexModGuy/Ice_and_Fire/issues/5335), [#5592](https://github.com/AlexModGuy/Ice_and_Fire/issues/5592)).
- Server watchdog crash in the entity data cache ([#5495](https://github.com/AlexModGuy/Ice_and_Fire/issues/5495)).
- "Dangerous worldgen distance from spawn" ignored ([#4398](https://github.com/AlexModGuy/Ice_and_Fire/issues/4398)).
- Graveyards and mausoleums on oceans ([#5146](https://github.com/AlexModGuy/Ice_and_Fire/issues/5146)).
- Dragon horn did nothing when the click hit a dragon part ([#5196](https://github.com/AlexModGuy/Ice_and_Fire/issues/5196)).
- Hippogryphs and griffins stuck in the air with folded wings ([#5064](https://github.com/AlexModGuy/Ice_and_Fire/issues/5064), [#5251](https://github.com/AlexModGuy/Ice_and_Fire/issues/5251)).
- Amphitheres sitting in the air after the rider gets off ([#5157](https://github.com/AlexModGuy/Ice_and_Fire/issues/5157)).
- The buttons of the myrmex staff screens (establish a room, delete a room, breeding, pages) worked but were never drawn.
- The main menu waited for a download on the render thread: a slow network froze the game at the title screen.
- Skin showing through helmets ([#5112](https://github.com/AlexModGuy/Ice_and_Fire/issues/5112)).
- Health above 1024 in the config silently capped by Minecraft: the config says so, the log warns ([#5369](https://github.com/AlexModGuy/Ice_and_Fire/issues/5369)).
- Summoning crystal state shared by all players.
- Dragons sent ~200 useless network packets per second each (a motion packet for every part every tick) to every
  player nearby; a likely cause of the riding lag on servers ([#5192](https://github.com/AlexModGuy/Ice_and_Fire/issues/5192),
  [#5208](https://github.com/AlexModGuy/Ice_and_Fire/issues/5208)), which could not be reproduced directly.
- Light gray banner patterns showed their raw translation key.
- Adult dragons (and big death worms, sea serpents, dread creatures, young myrmexes) were drawn several times too big
  and had a huge hitbox (an adult dragon 23 blocks high instead of 5): Minecraft 1.21 scales models and hitboxes by
  `getScale()` itself, and the mod scaled them again. The rider sat under the dragon's body; now on its back.
- Lightning dragon head twitched once per wing beat while flying ([#4768](https://github.com/AlexModGuy/Ice_and_Fire/issues/4768)):
  a segment of the flight cycle was skipped whenever its end frame equalled the still flying pose.
- The bestiary's contents could not be read: white entry names on the light parchment buttons; now dark ink like the
  pages.
- Server crash when a myrmex swarmer (or a death worm / troll of an unknown kind) died.
- Network: clients could deal any damage to any entity nearby, saddle and armor any hippogryph, teleport ridden
  creatures, rewrite any myrmex hive, add any bestiary page on any lectern, make any dragon breathe fire anywhere.
- Every right click with a myrmex staff added an empty hive to the world data.
- The myrmex queen left her hive whenever she "saw the sky", also through water (a water entrance above her, a broken
  ceiling): she dug a new nest and moved there ([#5197](https://github.com/AlexModGuy/Ice_and_Fire/issues/5197), [#4297](https://github.com/AlexModGuy/Ice_and_Fire/issues/4297)).
- Block updates (podium, lectern, dragon forge, jar, pixie house) went to every player of every dimension, the dragon
  forge's cook time every tick while a dragon breathed on it; now only to the players near the block.
- Hippogryphs and amphitheres taking off in caves below y 0, dragon corpses floating there.
- Only one hydra neck had a hitbox; deathworm armor repaired with the wrong chitin; Stymphalian feathers and hydra
  arrows damaged the wrong item.

## Thaumaturge

With [Thaumaturge](https://www.curseforge.com/projects/1628024) installed (NeoForge 1.21.1 and 26.1.2,
the versions Thaumaturge exists for), Ice and Fire items and creatures have aspects. Two new aspects: **Draco**
(dragon, Bestia + Praecantatio) and **Fulgur** (lightning, Potentia + Motus); fire and ice dragons use Thaumaturge's
Ignis and Gelum. Drops, ores and world blocks have their own aspects, everything crafted from them gets its aspects
from the recipe, and the thaumometer reads all 30 creatures. Without Thaumaturge nothing changes. Data:
`tools/gen_thaumaturge.py`; check: `SELFTEST_ONLY=thaumaturge tools/selftest.sh -Pwith_thaumaturge`.

## Tested with

A client scene (every creature, armor, the creative tabs, the bestiary and the mod's screens) with these mods, on
NeoForge and Fabric, without errors of this mod in the log (`tools/scenetest.sh -Pwith_compat`):

| Minecraft | Mods |
|---|---|
| 1.21.1 | Sodium 0.6.13, Iris 1.8.12 (NeoForge) / 1.8.8 (Fabric), Lithium 0.15.4, FerriteCore 7.0.3, ModernFix 5.27, Jade 15.10.6, EntityCulling 1.11.3, AttributeFix 21.1.3 (NeoForge) |
| 1.21.11 | Sodium 0.8.14, Iris 1.10.8, Lithium 0.21.4, FerriteCore 8.2.0, Jade 21.1, EntityCulling 1.11.3 |
| 26.1.2 | Sodium 0.9.2, Iris 1.11.4, Lithium 0.24.7, FerriteCore 9.0.0, ModernFix 5.27.25 (NeoForge), Jade 26.1, EntityCulling 1.11.3 |
| 26.2 | Sodium 0.9.2, Iris 1.11.4, Lithium 0.25.3, FerriteCore 9.0.0, Jade 26.2, EntityCulling 1.11.3 |
| 26.3 | Sodium 0.9.3-beta.1 (NeoForge: 0.9.2 does not load on NeoForge 26.3.0.99) / 0.9.2 (Fabric), Iris 1.11.7, Lithium 0.26.3, FerriteCore 9.0.0, Jade 26.3.5, EntityCulling 1.11.3 |
| 26.4 | Sodium 0.9.4, Iris 1.12.5, Lithium 0.27.1, FerriteCore 9.0.0, Jade 26.4.3, EntityCulling 1.12.3, LambDynamicLights 4.14.1, Puzzles Lib 26.4.6 |

JEI on every version. Not checked yet: Iris with a shader pack on. Dedicated server: a client riding an adult dragon;
load test with 30 adult dragons and 100 creatures, 4096 generated chunks, chunk reload cycles.

## Known issues

- Dragon corpses shown as standing dragons on some servers ([#5297](https://github.com/AlexModGuy/Ice_and_Fire/issues/5297)):
  not reproduced in the port. If you see it, please report it here with the list of your server mods.

## License

LGPL-3.0-only, like the original ([LICENSE](LICENSE)). Original code and assets © Alexthe666 and contributors.
