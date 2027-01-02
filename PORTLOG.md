# Port log: Ice and Fire 2.1.13 (Forge 1.20.1) → NeoForge 1.21.1

Source: `AlexModGuy/Ice_and_Fire`, branch `1.20` (last commit 2025-09-05, "fix: #5543"), mod version 2.1.13,
LGPL-3.0. 707 Java files, ~92k lines. Dependency: Citadel (AlexModGuy) — NeoForge 1.21.1 build 2.7.1 exists on
Modrinth, so it stays an external dependency.

## Plan

1. Build skeleton (ModDevGradle, JDK 21, NeoForge 21.1, Citadel 2.7.1, JEI API).
2. Copy sources and resources from the original; keep packages and class names.
3. Resources: singular data folders, recipes/loot/advancements/tags format of 1.21, `forge:` → `c:`/`neoforge:`.
4. Java: registries (`DeferredRegister`/`DeferredHolder`), events, network (`SimpleChannel` → payloads),
   capabilities → data attachments, item NBT → data components, attributes/effects as holders, armor materials
   as registry entries, enchantments as data, worldgen/structures codecs, rendering API.
5. Fix the bugs below, then functional, stress and compatibility tests.

## Bugs of the original to fix in the port

Collected from open issues of `AlexModGuy/Ice_and_Fire` (sorted by reactions and comments, 2026-10-18).

| Issue | Problem | Plan |
|---|---|---|
| [#5089](https://github.com/AlexModGuy/Ice_and_Fire/issues/5089), [#5360](https://github.com/AlexModGuy/Ice_and_Fire/issues/5360) | Log flooded with "UUID of added entity already exists: Dragon Part" | Multipart parts must get fresh UUIDs and must not be re-added/saved with the chunk |
| [#5335](https://github.com/AlexModGuy/Ice_and_Fire/issues/5335), [#5592](https://github.com/AlexModGuy/Ice_and_Fire/issues/5592) | Crash "asking a region for a chunk out of bound" near the world border (dragon caves, nests, siren islands) | Bounds checks in feature placement / `WorldGenRegionMixin` |
| [#5192](https://github.com/AlexModGuy/Ice_and_Fire/issues/5192), [#5208](https://github.com/AlexModGuy/Ice_and_Fire/issues/5208) | Riding a dragon on a server lags the rider out / times out | Investigate rider sync packets and position updates |
| [#5495](https://github.com/AlexModGuy/Ice_and_Fire/issues/5495) | Server watchdog crash in `EntityDataProvider.getCapability` (HashMap from several threads) | Capabilities become data attachments |
| [#4468](https://github.com/AlexModGuy/Ice_and_Fire/issues/4468) | Summoning crystal does not work when the dragon is far away (chunk not loaded, flag always false) | Load the chunk and fix the logic in `ItemSummoningCrystal` |
| [#5196](https://github.com/AlexModGuy/Ice_and_Fire/issues/5196) | Dragon horn cannot pick a dragon (clicks on a part, culled parts with EntityCulling) | Interaction through parts forwards to the parent |
| [#5146](https://github.com/AlexModGuy/Ice_and_Fire/issues/5146) | Structures (graveyards, skeletons) spawn on top of oceans | Check the biome at the real structure position |
| [#5064](https://github.com/AlexModGuy/Ice_and_Fire/issues/5064), [#5251](https://github.com/AlexModGuy/Ice_and_Fire/issues/5251) | Hippogryphs and griffins fly up and hover, never land | Flight/ground state logic |
| [#5157](https://github.com/AlexModGuy/Ice_and_Fire/issues/5157) | Sitting amphithere can be ridden and stays still in the air | Stand up on mount |
| [#5197](https://github.com/AlexModGuy/Ice_and_Fire/issues/5197), [#4297](https://github.com/AlexModGuy/Ice_and_Fire/issues/4297) | Myrmex queen leaves or vanishes from the hive | Queen must not despawn and must stay in the hive |
| [#5112](https://github.com/AlexModGuy/Ice_and_Fire/issues/5112), [#5205](https://github.com/AlexModGuy/Ice_and_Fire/issues/5205) | Armor models clip with the skin's outer layer / broken armor textures | Armor rendering in the new API |
| [#5297](https://github.com/AlexModGuy/Ice_and_Fire/issues/5297) | Dragon corpses shown as standing dragons on servers | Sync of the dead/model state |
| [#5369](https://github.com/AlexModGuy/Ice_and_Fire/issues/5369) | Dragon health above 1024 from config has no effect | Attribute cap: document or raise via `max_health` range |
| [#4768](https://github.com/AlexModGuy/Ice_and_Fire/issues/4768) | Lightning dragon head twitches while flying | Animation |

## Fixed (covered by the tests in `tools/`)

| Problem | Fix |
|---|---|
| [#5495](https://github.com/AlexModGuy/Ice_and_Fire/issues/5495) watchdog crash in the entity data cache | Entity data is a NeoForge attachment, the static cache maps are gone |
| [#4398](https://github.com/AlexModGuy/Ice_and_Fire/issues/4398) "dangerous worldgen distance from spawn" did not work | The check took the Y of the spawn point as its Z |
| [#5146](https://github.com/AlexModGuy/Ice_and_Fire/issues/5146) graveyards and mausoleums on oceans | The biome is tested at the surface of the structure start, not anywhere within `max_distance_from_center` |
| Clients could send server-only messages (e.g. `MessageUpdatePodium`: any item on any podium) | Every message is registered for one direction; only four are bidirectional |
| Summoning crystal kept the summon state in the item singleton: two players summoning at once broke each other | Per-summon `PendingSummon`, chunk tickets via `TicketController`, client side of single player no longer summons |
| White and red deathworm armor were repaired with each other's chitin | Repair materials swapped back |
| Stymphalian feathers damaged a copy of the shield, never the shield | Damage the used shield |
| Hydra arrows broke the chest slot instead of the shield hand | Slot of the used hand |
| Myrmex foraging posted a grief event for every block in the search box (TPS) | Edible check first, event only for candidates |
| Server-only `I18n` in the summoning crystal tooltip | `Component.translatable` |
| [#5335](https://github.com/AlexModGuy/Ice_and_Fire/issues/5335), [#5592](https://github.com/AlexModGuy/Ice_and_Fire/issues/5592) features and structures at the world border | No generation within 96 blocks of the world border (`IafWorldRegistry.isInsideWorldBorder`) |
| [#5089](https://github.com/AlexModGuy/Ice_and_Fire/issues/5089), [#5360](https://github.com/AlexModGuy/Ice_and_Fire/issues/5360) "UUID of added entity already exists" spam | A part is added to the level once (`addedByParent`); a part in a section without entity access was re-added every tick. Part types are `noSave()`, parts of 1.20.1 worlds discard themselves, parents recreate unloaded parts, a part left in a hidden section is moved back to its parent |
| Hydra: only one neck had a hitbox | `updatePart(headBoxes[HEADS + i])` instead of `HEADS + 1` |
| Dread spawner crashed the generation of the dread mausoleum (1.21: `BlockEntity` checks the block of its type) | `TileEntityDreadSpawner extends BlockEntity implements Spawner` with its own type |
| [#5196](https://github.com/AlexModGuy/Ice_and_Fire/issues/5196) dragon horn (and other items) did nothing on a click on a dragon part | The part offers the held item to its parent, like `Player.interactOn` does for living entities |
| [#5064](https://github.com/AlexModGuy/Ice_and_Fire/issues/5064), [#5251](https://github.com/AlexModGuy/Ice_and_Fire/issues/5251) hippogryphs/griffins stay in the air with folded wings | `FlyingMoveControl` turned the gravity off, the switch back to the land navigator did not turn it on; stuck ones of old worlds are released on load |
| [#5157](https://github.com/AlexModGuy/Ice_and_Fire/issues/5157) amphithere sits in the air after the rider gets off | "Stay" applies again only on the ground |
| [#5192](https://github.com/AlexModGuy/Ice_and_Fire/issues/5192), [#5208](https://github.com/AlexModGuy/Ice_and_Fire/issues/5208) riding lag on servers (not reproduced: net test with an adult dragon keeps 20 game ticks per second on the client) | Every dragon part called `markHurt()` every tick: a motion packet per part per tick to every player tracking it, ~200 packets/s per dragon (measured with `tools/nettest.sh`). Removed |
| Server crash when a death worm of an unknown variant, a myrmex swarmer or a troll of an unknown type died (null loot table; found by the stress test: a dragon burning myrmexes) | `BuiltInLootTables.EMPTY`; the self-test kills every creature once |
| [#5197](https://github.com/AlexModGuy/Ice_and_Fire/issues/5197), [#4297](https://github.com/AlexModGuy/Ice_and_Fire/issues/4297) myrmex queen leaves or vanishes from her hive | A queen that "saw the sky" (`canSeeSkyFromBelowWater`: also under water, e.g. a water entrance above her, or a broken ceiling) dug a new nest, teleported into it and left her hive. Only a queen without a hive digs now; the queen wanders only without a hive; myrmexes wander to their own hive first. Self-test reproduces it (water shaft above the queen). After beta.19 she still could leave: the falling water lifted her up the shaft, on the surface she hunted every animal within 128 blocks (above going home), and the place of a lost target stayed the goal of the navigation, so the stuck handler teleported her there a minute later (97 blocks from the hive). Now she hunts only what is in her hive, walks out of the water (`MyrmexQueenAILeaveWater`), a lost target is forgotten (`AdvancedPathNavigate.forgetTarget`, all myrmexes), and after 30 s outside within 64 blocks without a fight she is put back into the hive (almost 3 blocks wide, she gets stuck on the way to the entrance). The self-test had passed by luck: its shaft was as wide as she is |
| Block updates (podium, lectern, dragonforge, jar, pixie house) went to every player of every dimension (a player in the Nether got the podium of the same position in the Overworld); dragon forge sent its cook time every tick to everybody while a dragon breathed on it | All 25 `sendMSGToAll` → players tracking the entity or the chunk of the block, in its level (`IceAndFire.sendMSGToTracking`) |
| Light gray banner patterns showed their raw key in every language (`.silver` instead of `light_gray`) | Keys renamed in the 15 languages |
| Dragon corpses in caves below y 0 floated (sink check at y > -1) | World floor |
| [#5369](https://github.com/AlexModGuy/Ice_and_Fire/issues/5369) health above 1024 from the config silently capped | Config comments name the Minecraft limit, a warning in the log when a value is above it |
| Client packets: arbitrary damage to any entity within 100 blocks (`MessageMultipartInteract`), attack at range (`MessagePlayerHitMultipart`), saddle/armor any hippogryph, teleport ridden death worms/amphitheres/hippocampi, rewrite any myrmex hive, any bestiary page on any lectern, fire breath of any dragon anywhere | Both multipart messages removed (never sent by a real client), the server reads its own inventories, positions within 10 blocks, lectern pages chosen on the server, staff edits only rooms/breeding by a player holding the staff with command reputation, fire sync server to client only |
| Every right click with a myrmex staff added an empty hive to the world data (cleanup was commented out) | Removed; hive data goes to the player using the staff, not to everybody |
| "Fell into the void" checks at y < -1 made hippogryphs and amphitheres take off in caves below 0, path starts stopped at y 0 | World floor (`getMinBuildHeight`) |
| Helmets showed the hat layer of the skin ([#5112](https://github.com/AlexModGuy/Ice_and_Fire/issues/5112)) | Helmets get their own layer (0.55) above the hat layer (0.5) |
| The stone statue renderer baked a pig model every frame for every statue | Baked once (CurseForge report 2026-11-01: the client scene shows a statue of every living creature and a gorgon turning mobs to stone; the self-test saves statues with a chunk and loads them again) |

## Port notes

- Item NBT stays in `minecraft:custom_data` with the old keys (`util/ItemNbt`): items of 1.20.1 worlds are upgraded
  into exactly that component. Dragon horns also read `minecraft:entity_data` (where the upgrade moves `EntityTag`).
- Dragon armor modifier id `minecraft:556e1665-...` = the old UUID: dragons from 1.20.1 worlds do not get it twice.
- Banner patterns are data (`data/iceandfire/banner_pattern`), keys in `IafBannerPatterns`.
- Mob types are entity type tags (`undead`, `arthropod`, `aquatic`), breathing under water too
  (`can_breathe_under_water`).
- `isFood` of the animals keeps the 1.20.1 default (wheat).
- Charges (dragon fire, hydra breath, pixie, bubbles) keep their own `xPower/yPower/zPower` fields:
  `AbstractHurtingProjectile` lost them in 1.20.5, their tick never used the vanilla acceleration.

## Unreleased (2027-01-01, every version): blocks that did nothing by random ticks

- CurseForge report 2027-01-01 (FruSttik): no ghosts on graveyard soil. `BlockBehaviour.randomTick` called `tick` in the
  original's 1.20.1 and is empty now, and five block classes had their random tick code in `tick`. Moved to `randomTick`:
  - `BlockGraveyardSoil`: ghosts at night;
  - `BlockReturningState`, `BlockFallingReturningState`, `BlockCharedPath`: ground burned, frozen or charged by a dragon turns
    back. Blocks without `revert` (placed by players, scriber houses) no longer take random ticks at all;
  - `BlockMyrmexBiolight`: breaks without support.
- A burned dirt path pressed by a solid block became burned dirt for good: the dirt now keeps the path's `revert`.
- Test: `RandomTickCheck` in the self-test, four checks with the game's own `tickChunk`.
- Tested: the self-test on both loaders of all six versions, 127-135 checks. Open: in one of 16 runs (26.4 NeoForge) the lying
  ice dragon never breathed at its target ("0 ticks"); not repeated, cause unknown. The check now prints the dragon's state.

## Unreleased (2026-12-24): ridden dragons, code audit

- CurseForge report 2026-12-24 (ash_m0use): a dragon does not take off with a rider, or flies straight on and cannot be
  brought up or down. Version and loader not given; three causes, each reproduced with a real client on a dedicated
  server (`IAF_NETTEST=flight tools/nettest.sh`: three dragon kinds, from the ground and in the air, the keys pressed as
  the keyboard does it):
  - 1.21.2 and newer: a ridden dragon broke no blocks (the server runs no AI step for a mob steered by a player, and
    the block breaking was in it), so it hung under leaves, dirt and ledges: 2.8 blocks up in 60 ticks under a roof of leaves
    and dirt, now 22-24. `IafDragonLogic.updateDragonServer` calls it for a ridden dragon.
  - 1.21.2 and newer: the server read the rider's `zza`, always 0 there, and thought the dragon hovers (0 of 35 ticks of
    forward flight seen, now 35). It reads `ServerPlayer.getLastClientInput()`.
  - Fabric 1.21.1: X (down) is also vanilla's "load toolbar" key and only one of two mappings on a key gets the press.
    `KeyMappingMixin` passes it on. The keys also act only on the player's own mount now.
- Audit:
  - 1.21.5 and newer: dragon and sea serpent scale blocks lost the tooltip with their colour (blocks have no tooltip
    method any more): `BlockItemWithTooltip`.
  - NeoForge 1.21.11 and newer: `NeoForgeTransfer` kept every item handler a hopper had asked, with its block entity
    and level, for good (a weak map whose values hold the keys). Self-test: 20 of 20 left before, 0 after.
  - Every version: the buttons of the myrmex staff screens were never drawn (`addWidget`, as in the original) and were built
    anew every frame. Drawn now, built when the hive or the page changes; the client scene checks both screens.
  - Every version: the title screen downloaded the splash texts on the render thread without a read timeout. Now in the
    background, the mod's own list until it is there.
  - Every version: every sheep-like animal searched for a cyclops every other tick, and the follow goal stopped while
    the cyclops lived (a new path search every other tick); an idle myrmex soldier searched its whole follow range every
    other tick. Once a second / twice a second now.
  - Every version: the cost tooltip of the bestiary lectern was made and never drawn (as in the original).
  - Every version: a swarm summoned with the myrmex swarm item forgot its summoner when its chunk was loaded again (written as a
    string, read only if it is a binary UUID, as in the original): it neither followed nor defended the player.
- Left as in the original: the tackle of a ridden dragon only exists on
  the client (no damage); the dragon view key switches every tick while held.
- Tests (macOS, 2026-12-24): flight test 39 checks, 0 failed, on every version from 1.21.1 to 26.4 on both loaders. The first runs
  on 26.3 and 26.1.2 Fabric stopped at "a right click mounts it": the player had picked up the drops of the broken roof, and
  a dragon is mounted with an empty hand only. The test empties the inventory now.
- Self-test 0 failed: 1.21.1 NeoForge 83, Fabric 81; 1.21.11 86 / 87; 26.1.2 89 / 85; 26.2 86 / 87; 26.3 89 / 86; 26.4 90 / 89 (the loader
  with the lower count ran before the save/load checks were added, except on 26.4).
  The generation step orders its chunks with tickets and waits across ticks: a blocking `getChunk` of the first far
  chunk took 10-60 s in one tick, and the watchdog stopped 1.21.1 NeoForge twice on the busy Mac. Hives are counted near the
  test's hive only (the world generates its own meanwhile).
- The stress test tells how each dragon left the arena. Gorgons among its creatures turn dragons to stone without a death
  event (as in the original): such a dragon counted as lost on the disk in one run, now it is told apart (seen in 4 of 4 runs).

## 2.1.13-beta.17 (2026-12-02, every version, Fabric): villagers never became scribes

- CurseForge report 2026-12-01 (1.21.11): villagers did not take the Scribe profession (`iceandfire:scribe`) from the
  Bestiary Lectern. On Fabric the POI type was registered without its block states: vanilla maps block states to POI
  types only for its own (`PoiTypes.registerBlockStates` in `PoiTypes.bootstrap`), NeoForge does it for every registered
  one. `PoiTypes.forState` found nothing for the lectern, so villagers never saw it as a job site. Every version, Fabric
  only; NeoForge was not affected.
- Fix: `FabricPlatform.registerAll` registers POI types with `Registry.registerForHolder` and calls
  `PoiTypes.registerBlockStates` (access widener). A lectern of an older world is found when its chunk section is loaded
  without saved POI data; in a section that already had POIs saved (a bed, a vanilla job block), break and place it again.
- Test: self-test check "bestiary lectern is the scribe's job site" (the lectern's POI, the job site tag, the profession
  accepts it). Before the fix (1.21.11 Fabric): FAIL `no POI`, 83/84. After: all five versions × both loaders pass with 0
  failed (1.21.1 81 on Fabric and 82 on NeoForge, 1.21.11, 26.1.2 and 26.2 84, 26.3 85 checks).
- Released as 2.1.13-beta.17 on every version: GitHub pre-releases `v2.1.13-beta.17+<mc>`, CurseForge files (Fabric/NeoForge) 1.21.1 9965734/9965735; 1.21.11 9965736/9965737; 26.1.2 9965738/9965739; 26.2 9965741/9965744; 26.3 9965747/9965748.
- CI of the release commits: three first runs failed on things unrelated to the fix and passed on a rerun: Maven could not resolve Rampart's build classpath (1.21.11); "myrmex queen stays in her hive under a water entrance" saw hives 3 -> 4 with the queen in her own hive (1.21.1 Fabric; likely the hiveless queen of the check before digging a nest, a race in the test); the 26.3 bug hunt stalled 10 min in `Fuzz.forceArea` waiting for a chunk with no worldgen worker left (the same run passed locally).

## 2.1.13-beta.16 (2026-11-28, 1.21.1 only): lightning dragon charge crash

- CurseForge report 2026-11-28 (no log): the game crashed when a lightning dragon charge was rendered. On 1.21.1 the
  renderer took `getBuffer(eyes)` and `getBuffer(energySwirl)` first and drew into the first one afterwards: both types use
  the shared buffer, the second `getBuffer` ended the first batch, `IllegalStateException: Not building!` at the first core
  vertex. The original (1.20) did not crash, its shared `BufferBuilder` restarted. 1.21.11 and 26.x draw through
  `IafBufferSource` (a buffer per type), not affected. Fix: each buffer right before drawing into it.
- Scene: fire, ice and lightning dragon charges hang in front of the camera (`scene_dragon_charges`). The old renderer
  crashed the NeoForge scene the same way; with the fix NeoForge and Fabric pass with 0 failed checks.
- Released: GitHub pre-release `v2.1.13-beta.16+1.21.1`, CurseForge files 9859130 (Fabric) and 9859132 (NeoForge).
  1.21.11, 26.2, 26.3 stay on beta.14, 26.1.2 on beta.15.

## Next release (2026-11-14, 1.21.11 and 26.x): death worm blast with PuzzlesLib

- CurseForge report 2026-11-11 (2.1.13-beta.10, Fabric 26.3, PuzzlesLib 26.3.17): the server crashed whenever a death worm
  bit, `NullPointerException: exploded positions is null` at `puzzleslib$hurtEntities` ← `BlockLaunchExplosion.explode` ←
  `EntityDeathWorm.doHurtTarget`.
- Cause: on 1.21.11 and 26.x the ground blast (worm bite and burrowing, dragon ground blast) ran the steps of
  `ServerExplosion.explode()` by hand: `calculateExplodedPositions()`, then `hurtEntities()`. PuzzlesLib's Fabric mixin keeps the
  blocks only from `explode()` and requires them in `hurtEntities()`. On NeoForge the same path handed the Detonate event an empty
  fixed list (the deprecated `hurtEntities()`), so protection mods could not take their blocks out of the blast.
  1.21.1 is not affected: its `BlockLaunchExplosion` extends `Explosion` and keeps the vanilla `explode()`.
- Fix: a vanilla `ServerExplosion` with `BlockInteraction.KEEP` runs its whole `explode()`; mixin `ServerExplosionBlocksMixin`
  (`@ModifyVariable` on the STORE of the block list in `explode`, `require = 0`) remembers the list, and the blast removes those
  blocks through `onBlockExploded` as before. The access wideners for `calculateExplodedPositions` and `hurtEntities` are gone.
- Tests: self-test `groundBlast` now runs a DESTROY and a KEEP blast with a pig next to each (blocks broken / kept, pig hurt);
  its chunks are forced from tick 30 (a blast finds no entities in a chunk loaded by `setBlock` alone). PuzzlesLib is in the
  compat runs (`compat_*_puzzles_lib`, on Fabric with Forge Config API Port; 26.3 uses 26.3.17, as 26.3.18 needs Fabric Loader
  0.20). Negative control on the old 26.3 code, Fabric + compat: both blasts fail with `exploded positions is null`. With the
  fix: CI green on mc/1.21.11, mc/26.1.2, mc/26.2, mc/26.3 (self-test NeoForge and Fabric, bug hunt with Lithium and
  PuzzlesLib); 26.3 self-test 43/43 on both loaders.

## Unreleased (2026-11-14): code audit, batches 1 and 2

Branch `multiloader` (1.21.1). Both batches are on this branch:
- batch 1: 342702d (self-test), d336980 (fixes), 526ec4c and 3669c0a (self-test), dae1202 (gorgon temple worldgen fix);
- batch 2: 840f77a (fixes), 5f72302 (self-test), 8417eaf (breath strip fix), c11f693 (riding owner check by UUID).

Fixed, batch 1 (d336980; the gorgon temple fix is dae1202):
- Podium and lectern menus check the block and the reach (an item dupe from far away or after the block was gone).
- Siren data asks for a sync only when a charm ends; read-only uses of entity data no longer create it.
- The gorgon head stops at the first block; a hippocampus gets its chest storage as soon as the chest is put in.
- Dragon positions and hives save and load without a UUID; the hive wander radius loads. Staff edits of a hive add one room or entrance per message.
- Scepter targets are written where they are read; pathfinding runs on the configured number of threads.
- The summoning crystal only pulls a dragon bound to a crystal; pending summons and path tracking are cleared when the server stops; myrmex food and villager tag keys are made once.
- The gorgon temple wrote into neighbouring chunks during world generation ("Accessing PalettedContainer from multiple threads"); it clears water only in the chunk being placed.

Fixed, batch 2 (840f77a and co.):

Multiplayer and PvP:
- A client may get off a mob but no longer mount one by packet. The rider position a client sends is limited to one step per tick, in a loaded chunk, outside blocks.
- The riding packet checks the owner by UUID (c11f693): on 1.21.1 `isOwnedBy` looks the owner up in the level's player list.
- Chains go on no players and no other players' pets. The gorgon head and the cockatrice scepter spare other players' pets and respect PvP and claim mods (attack event); a refused target is asked again at most once a second.
- The hive packet has an NBT quota of 256 KiB (see the deviations below).
- The deathworm gauntlet and the scepter keep their use state per player, not in the item.
- The right click handler runs on the server, main hand only.

Fixes:
- `isChained()` was inverted: wild dragons fly as long as meant; only chained or tame dragons go to a forge lure.
- A crystal summon runs after the tick (a `TickTask`; `server.execute` would run it at once), not inside the level's entity tracking callback.
- A baby dragon rides its owner's shoulder on the server too (1.21.1 `Entity.startRiding` lets a player be a vehicle, so no mixin).
- The scepter damage names its caster.
- World data is kept per level (a static list was shared by all dimensions and worlds) and saved only when changed.
- Fabric: nested drop captures; both `forEachModifier` overloads (`WrapOperation` instead of `Redirect`).

Server performance:
- Dragon breath: one ray per tick instead of about 100; blocks every 5 ticks with the chances of all hits since; the fire is synced on a change and every 10 ticks, with a stop packet. The strip fix is 8417eaf.
- Dragonforge: the shape is read every 10 ticks, dragons are lured every 20.
- Pathfinding: the chunk cache reaches at most 48 blocks past start and end (was 1.5 times the follow range); a path to a moving entity is not restarted every tick.
- Myrmex: food is searched section by section with a pause after an empty search; cocoons through the block entities, `isInHive` once a tick; far rooms load no chunks; at most 64 aggressors per hive.
- Death worms and sirens sample their targets instead of reading whole cubes; the siren song packet only on a change.
- Wild dragons look for mobs within 32 blocks of height (players: the whole range).
- Animals look for feared mobs about once a second.
- Dragon parts: the parent is cached, the size is refreshed only when it changes, pushes every other tick.
- Flight targets of dragons, hippogryphs, birds and cockatrices load no chunks.
- Dragon caves: a bit mask instead of hash sets, cut to the chunks a feature may write; the lake check reads the region's structure references.

Client:
- Dragon pose: cubes and poses are looked up by index instead of by name. No per-frame pose cache on 1.21.1 (the cache is on 26.1.2 and 1.21.11; its replay check was run on 26.1.2 only).

Behaviour changes for players (release notes; batch 2 items):
- Wild dragons fly as long as meant (isChained was inverted); only chained or tame dragons go to a forge lure.
- Wild dragons look for mobs only within 32 blocks above and below (players: the whole range).
- Chains go on no players and no other players' pets; the gorgon head and the cockatrice scepter spare other players' pets and respect PvP and claim mods.
- Animals react to feared mobs within about a second (were every other tick).
- Breath: blocks change every 5 ticks with the chances of the hits since; the fire packet on a change and every 10 ticks.
- Myrmex food search pauses after an empty search (food found up to 10 s later).
- The scepter damage names its caster; the hive packet has an NBT quota of 256 KiB.

Deviations from the audit plan:
- Hive packet NBT quota: 256 KiB, not the 64 KiB of the plan (the packet had the default 2 MiB). A hive of several hundred rooms must pass; a hive over the quota is not sent (the writer drops it, the reader gets null).
- Stuck digging of wild dragons stays off: `EntityDragonBase.WILD_DRAGONS_HANDLE_STUCK = false`, as in the original.

Stress, NeoForge 26.1.2, seed 1234567, ms per tick (average, range over runs). "before" = stress base 0409e29; "after" = this batch.

| Scene | before | after |
|---|---|---|
| idle (no mod entities, the vanilla base) | 0.86-1.18 | 1.04-1.38 |
| breath (3 stage-5 fire dragons at a stone wall) | 8.47-9.98 | 1.99-2.40 |
| hive-cold (40 myrmex workers, no food) | 2.48-3.47 | 2.02-2.41 |
| hive | 2.06-3.61 | 1.92-2.42 |
| farm (200 animals, a wild dragon 30 blocks away) | 5.59-7.31 | 5.74-7.30 (run noise 1.6 ms: no change) |
| worms (2 death worms, 5 sirens) | 5.05-6.88 | 1.91-2.61 |
| idle-end | 0.65-0.90 | 0.70-1.03 |

p95: breath 12.4-13.8 -> 3.6-4.7; worms 14.8-18.8 -> 3.1-4.0; hive-cold 6.0-8.2 -> 3.7-3.9.

Fabric 26.1.2, one run each. Before: idle 1.01, breath 8.34, hive-cold 2.90, hive 2.93, farm 6.81, worms 4.49, idle-end 0.76. After (fabA, before the breath strip fix): idle 1.17, breath 2.11, hive-cold 2.08, hive 2.39, farm 6.53, worms 2.40, idle-end 0.96.

Behaviour evidence:
- Breath wall blocks broken (39 checks): before 16058-16305; after 15528-15544. The throttled version before the strip fix broke 11283-11341; 90f6d23 fixed it.
- Farm: 200/200 animals alive with the fear goal; the same flee counts by the end. Hive, worms and sirens: same as before.

Pregeneration with C2ME (Fabric 26.1.2, C2ME 0.4.0-alpha.0.71+26.1.2, Chunky 1.5.66, radius 1000 = 16129 chunks): before (0409e29) 0:00:57, after 0:01:02, one run each, the same within run noise. No ERROR, "Caused by", ConcurrentModificationException, "Accessing PalettedContainer from multiple threads", "off the server thread" or saved-data warnings in either state; a restart of the same world is clean. Only noise: C2ME's mixin WARN `ca/spottedleaf/starlight/...` (ClassNotFoundException), the same in both states.

Self-test (server, both loaders):
- 1.21.1 69/69 on both loaders (68/69 before c11f693).

Measured on 26.1.2 (not on 1.21.1; see the 26.1.2 log for the scenes and the method): the MSPT table, the Fabric line, the wall blocks, the pregeneration and the pose cache check are the same numbers as there.

Not done:
- Stress scene "5 players and 30 villagers, packets per second".
- Stress scene "flight over new chunks with lakes".

Death worm under a rider (2026-11-15):
- Fix: a ridden death worm stood still under its rider on a server and was pulled back in sand.
- Cause 1: since 1.21.2 a mob steered by a player has no server AI (`isEffectiveAi` is false on the server), so the worm's ride goal `EntityGroundAIRide` never ran. On 1.21.1 the goal ran but only set the worm's own input, and the server never moves a player-steered vehicle.
- Fix 1: the worm moves on the rider's client (`tickRidden`, `getRiddenInput`, `getRiddenSpeed`; 1.8 x movement speed, a quarter sideways, 0.15 backwards, as the goal gave).
- Cause 2: the server vehicle check (`isEntityCollidingWithAnythingNew` on 1.21.2+, `noCollision` in `handleMoveVehicle` on 1.21.1) counted the sand the worm passes through as collisions and sent the worm back every tick with no log line (641 vehicle corrections in 30 s).
- Fix 2: mixin `VehiclePassThroughMixin` skips blocks an `ICustomCollisions` mob can pass through (runs only for such mobs, per vehicle move packet, over the mob's box).
- The rider position limit in `MessageDragonControl` was not the cause and is unchanged.
- Cause 3: `EntityDeathWorm` adds +0.08 upward motion every tick while `isInSandStrict()` (original 1.20 code, also on the server). At the sand's surface the server's float switched on and off, and each change went to the rider's client as `ClientboundSetEntityMotionPacket`, which replaced the client's own motion. Measured on 26.3 (same code): 206 motion packets for the worm in 30 s in a slow run, 3 in a fast run; not measured on 1.21.1 before the fix.
- Fix 3: the float runs only on the side that moves the worm: `isControlledByLocalInstance()`. It also removes the needless motion packets. NetTest after the fix (30 s worm ride, NeoForge): 142.9 blocks, 0-1 motion packets for the worm, 0 vehicle corrections, 0 position jumps, dismount OK.

On 1.21.1 the cause differs: the server AI does run there (the ride goal runs on the server), but the server never moved a player-steered vehicle. The mixin wraps the two `noCollision` calls in `handleMoveVehicle`.

NetTest scene (dedicated server + real client): after the dragon flight the player rides a tame death worm in a walled 65x65 sand field for 30 s, turning slowly. All runs below: 0 vehicle corrections from the server, 0 "moved wrongly", rider stayed on, dragon flight 0 corrections, dismount OK.

| Version | Loader | Horizontal path in 30 s | Position jumps > 2 blocks |
|---|---|---|---|
| 1.21.1 | NeoForge | 142.9 | 0 |
| 1.21.1 | Fabric | 142.9 | 0 |

- One "moved too quickly" line for the player itself in each run comes from the test teleporting the player 400-650 blocks back to the start after the flight; it is not about the vehicle.

## 2.1.13-beta.10 (2026-11-08): crash fixes after the CurseForge report and a code audit (1.21.1)

- CurseForge report (2.1.13-beta.9, Fabric 26.3): client crashes in the projectiles, `ClassCastException: ClientLevel cannot be cast to ServerLevel`. Not on 1.21.1: `getGameRules()` and `spawnAtLocation(ServerLevel, …)` are not ServerLevel-only there. Only the feather item now drops on the server.
- Right-click on a wall with a chained mob: the knot was created on the client too. On 1.21.1 its id comes from the constructor, so no crash; only a ghost knot in the chain list and a double placement sound. Fix: entities made in the interaction handler on the server only (`if (level.isClientSide()) return;` first).
- First chain lost at once, no error: fresh chain data started with `isInitialized = false`, and its first tick rebuilt the list from the empty saved ids. Fix: fresh data starts initialized (`private boolean isInitialized = true;`); only deserialization sets it to false. The first-chain check passes on 1.21.1 with the fix.
- Code audit (no report, not reproduced one by one): NBT indices clamped (troll variant and weapon, hippogryph variant and `EggOrdinal`, dragon egg `Color`, ice egg `Color` byte, pixie jar and house `PixieType`, dragon skull stage 1..5); dragon horn: `type.create` may return null, and `read("EntityUUID").orElse(null)` gave `setUUID(null)` and a server crash; myrmex staff screens rebuilt their widgets every frame (`renderables.clear()` + `addWidget`, `children` grew, old buttons answered clicks), now `clearWidgets()`, and the hive-null message runs through `enqueueWork`; cockatrice egg chance `nextInt(max + 1)` overflowed at `Integer.MAX_VALUE`. Covered by compiling and by the scenes not crashing.
- Scene, new steps: projectiles with late feathers (the server sets `tickCount = -1000`, so the client removes them by its own age) and a chain to a wall (right-click on the wall with a chained mob).
- Results: the scene caught the old feather, bubbles and hydra breath crashes and the old right-click chain crash on 26.3 Fabric. With the fixes it passes with 0 failed checks on 1.21.1, 1.21.11, 26.1.2, 26.2 and 26.3, Fabric and NeoForge.
- Server selftest: Fabric and NeoForge pass on this branch (39 checks, 0 failed, no slow chunks); all five versions × both loaders pass (10 runs, 2026-11-08). Only log noise in the errors: the Yggdrasil key fetch without network, and on 1.21.1 Fabric "No data fixer registered" for the mod's entities.

## 2.1.13-beta.9 (2026-11-08, 26.2 and 26.3 only)

- CurseForge report 2026-11-08 (Fabric 26.3, LambDynLights): the client crashed with "Ticking entity" as soon as a dragon came
  into view: `Tried to access entity ID before ID assignment` in `Entity.getId` ← `Entity.equals` ← LambDynLights
  `removeLightSource` ← `Entity.remove` ← `EntityMutlipartPart.remove` ← `EntityDragonBase.removeParts`. Reproduced on the
  unchanged 26.3 Fabric code with `tools/scenetest.sh -Pwith_compat` and LambDynLights.
- Cause: from 26.2 an entity takes its id from the level, and the client level gives 0. Dragon, hydra, death worm, sea serpent
  and cyclops also build their multipart parts on the client; those parts are never added to the client level, but LambDynLights
  hooks `Entity.remove` and compares entities with `equals`, which calls `getId()`.
- Fix: parts made on the client take negative ids in the `EntityMutlipartPart` constructor (from -1 000 000 down). The server never
  sends negative ids. New scene check "parts made on the client have ids"; LambDynLights in the compatibility runs
  (`compat_neo_lambdynamiclights`, `compat_fabric_lambdynamiclights`).
- Tests: the dragon scene on 26.3 and 26.2, Fabric and NeoForge: 33/33 checks each, no crash.
- Elytxtreme's report of 2026-11-05 (death worm bite, Lithium, `cachedResistances` null) is from beta.7 and is fixed in beta.8;
  the CI fuzz test with the same Lithium passes. Nothing new in beta.9 for it.
- 1.21.1, 1.21.11 and 26.1.2 stay on beta.8: their entities take ids from a static counter in the constructor, so the client
  parts are not affected.

## 2.1.13-beta.8 (2026-11-06)

- CurseForge report 2026-11-05: the bite of a death worm crashed the server with Lithium (`this.cachedResistances` is null):
  `BlockLaunchExplosion` called `explode()` and then `calculateExplodedPositions()` on one `ServerExplosion` (1.21.11 and 26.x; 1.21.1
  has its own `Explosion`). The steps of `explode()` one by one now. The same report says TPS under 15 with the mod, 20 without: NOT
  reproduced. On 1369 ticking chunks at the default settings a tick took about 5 ms, the mod 12% of it (no other mods, no hive in that
  world). Waiting for a spark report of the reporter (spark is in their pack).
- `tools/fuzztest.sh` (Fuzz, Fabric, with Lithium, on CI): every creature, item and block through bites, damage, animations, clicks,
  riding and breath, plus new chunks with every chance of the mod at 1. It found the queen spawn egg near a hive
  (`setCustomName(null)`), and with the old explosion it finds the crash of the report by itself. 0 exceptions on all 5 versions now.
  `FUZZ_RADIUS=15` locally: 961 chunks, 2543 dragons, no exception.
- From a JFR profile of the stress test (server thread samples, same seed): `DreadAIRideHorse` 50 -> 10 (a path search every tick),
  parts of dragons 60 -> 22 (a water check every tick), statues 99 -> 38. Tick 7.3 -> 6.6 ms, one run each: within the spread.
- Still open: `IafWorldData.check` (only the last entry), `Dragon Pathfinding Threads` has no effect, `isPositionClear` checks one cell.

## 2.1.13-beta.7 (2026-11-05)

- CurseForge report 2026-11-04: server crash on Fabric 1.21.11, `this.mob` is null from `PathNavigateDeathWormLand.isSafeToStandAt`.
  A worm without a rider uses its land navigation only on its first tick; `getPathTypeOfMob` reads the evaluator's mob, null outside
  a path search since 1.20.5. Now `getPathType`. Audit of the same class of bugs, on every version: the separation list of dangerous
  structures, the hive list and the shared hive and cave features were used by the worldgen threads without protection;
  `MyrmexHive.getQueen` threw on a queen without a hive; the ticket of the summoning crystal never expired.
- Self-test 38 checks (39 on 26.3) on both loaders, every version. Stress, Fabric 1.21.11, one seed (20261104): old code 10.4 and
  8.0 ms average tick, new code 7.9 and 6.7 ms, so no change beyond the spread. Without `SEED=` the same code gave 6.3 to 16.6 ms.
- Not fixed, found by the same audit: `IafWorldData.check` compares with the last entry only (`canGenerate` overwritten, as in the
  original; a fix means fewer structures in new chunks), `Dragon Pathfinding Threads` has no effect (unbounded queue, one thread),
  `PathNavigateDeathWormLand.isPositionClear` checks one cell (a list of one mutable `BlockPos`), `EntityMyrmexEgg` throws without
  `HiveUUID`, `EntityMyrmexQueen.setCustomName(null)` throws with a hive.

## Current state (2026-10-19, resume here)

- 2.1.13-beta.3: double scaling of 1.21 (`LivingEntityRenderer` and `LivingEntity.getDimensions` apply
  `getScale()` since 1.20.5; dragons and sea serpents also scaled their dimensions, six renderers scaled their models
  by the same factor) — `client/render/entity/VanillaScale.undo`, dimensions scaled once. Adult dragon hitbox 23 → 5.25
  blocks, rider on the back (net test logs the rider position and takes a third-person shot). #4768: flight cycle
  segment skipped when only its END frame equalled the flying pose (`DragonTabulaModelAnimator`), now only when both do.
- Tests on Windows (2026-10-19): self-test 29/29; client scene 28/28 with Sodium, Iris, Lithium, FerriteCore, ModernFix,
  Jade, EntityCulling, AttributeFix (`-Pwith_compat`); net test: rider on the back, dismount, no errors; stress 13/13
  (8.6 ms average tick, the queen stays 6000 ticks). Scene frames the sea serpent by its body length (the camera was
  inside it once its hitbox stopped being scaled twice).
- Tests on macOS: self-test 29/29, stress 13/13 (12.5 ms average tick with 30 dragons; the test hive has its queen,
  5 workers, 3 soldiers and a sentinel, 6000 ticks of /tick sprint, the queen stays), net test, scene.

## Citadel → Rampart (2026-10-24)

Citadel has no Fabric and no 26.x build, so Ice and Fire now depends on **Rampart** 1.1.0 (`Vladeezyy/rampart`, the
classes of Citadel the mod uses, LGPL-3.0): Advanced/Basic models, ModelAnimator, Animation(Handler), Tabula models
(TabulaModel, TabulaModelHandler, containers, ITabulaModelAnimator), custom collisions (ICustomCollisions,
CustomCollisionsNavigator), spawn biome configs, CustomToolMaterial, CitadelItemRenderProperties (NeoForge). Imports
`com.github.alexthe666.citadel.*` → `dev.vladeezyy.rampart.*` (121 files), dependency `rampart` in `neoforge.mods.toml`.
- Same scene as on Citadel (screenshots compared pair by pair: only random variants and animation phase differ),
  self-test 29/29, stress 13/13 (average tick 8.9 ms with 28 dragons and 100 creatures, 12.5 ms on Citadel: Rampart
  sends the animation packet only to the players tracking the creature), net test (riding a dragon) passes.

## TODO

- [#5297](https://github.com/AlexModGuy/Ice_and_Fire/issues/5297) dragon corpses standing on servers: not reproduced
  on 1.21.1 (NeoForge and Fabric). `tools/nettest.sh` now checks it on a dedicated server with a real client
  (`IAF_NETTEST=corpse` runs only this part): a dragon killed in view, then the client gets the corpse fresh three
  times: out of tracking range and back while its chunk stays loaded (the corpse keeps its in-memory `DYING` pose),
  after a reconnect, and after the server unloaded it with its chunk and loaded it from disk. Every copy: dead flag,
  death progress 20 on the first look, same age, model posed dead by the animator (0.33 rad off the dead pose over all
  cubes, 34.4 rad off the standing pose). Without the beta.1 `onSyncedDataUpdated` start (as in the original) all
  three copies fail the first look: progress 0.5, the model in the standing pose (34.6 rad off the dead pose), and the
  corpse falls over within 2 s; that is the only server-only case found in the mod itself. The issue's screenshot
  shows a corpse with open eyes (not the dead texture), so the client had the dead flag false: its synced data did not
  arrive or was misread, which fits the reporter's guess that another mod in their pack caused it. Needs a report
  with the server mods.
- [#8](https://github.com/Vladeezyy/IceAndFire/issues/8) hydras threw players out of the world ("Network Protocol Error",
  CurseForge 2026-11-16, two players): fixed for the next beta, all versions and both loaders. The hydra sent the end
  of a head's breath as entity event 60 + head; the vanilla client handles 63 itself before the entity (the sniffer's
  digging sound) and casts the entity to `Sniffer`, so the fourth head ending its breath (4+ heads, target 6+ blocks
  away) disconnected the client. Now 70-78; 60 (vanilla death poof) is no longer taken as head 0. Reproduced and
  checked by the hydra fight of the client scene (`SCENE_ONLY=hydra`): Fabric on all five versions, NeoForge and
  Fabric with the compat mods on 26.3, 0 failed. Not checked: a dedicated server, NeoForge on the other versions.
  A beta.13 server still sends 63, so server and client need the same version. Later: the dedicated server net test
  `IAF_NETTEST=hydra` (9 heads, every breath ended over the network, bites, the player's hits on heads, death) passes
  on all five versions and both loaders; with the old id 60 it fails with `disconnect.packetError`.
- [#11](https://github.com/Vladeezyy/IceAndFire/issues/11) Fabric: hits on dragon parts and hydra heads never reached
  the server (found by the hydra net test: 0 of 31 hits on 26.3 Fabric). Fabric asks `AttackEntityCallback` on the client
  before it sends the attack, and the part handler cancelled it there; the client now passes part hits on. Fixed for
  the next beta, all versions. Also fixed (bug of the original): a hit on a hydra head hurt the head of the previous
  hit (`triggerHeadFlags` after the attack). Self-test: hydra and cyclops caves (creature, chests, loot), a hydra after
  a fight through NBT and a chunk reload, a hit on head 2 hurts head 2.
- Self-test `dragons alive` failed once (2 of 3, 26.1.2 NeoForge, not again in the rerun); the check now names the
  dragon that is gone and its last damage.
- [#9](https://github.com/Vladeezyy/IceAndFire/issues/9) cyclops without a cave (CurseForge question, Raileen,
  2026-11-16): not a bug. As in the original, wandering cyclopes spawn alone in plains; caves are a beach feature, one
  try per chunk at its corner, chance 1 in 100, 800+ blocks from spawn, 300 from the last surface structure. 1.21.1
  probe over 6561 chunks: with the chance set to 1, 37 caves on NeoForge and 33 on Fabric; with the default chance
  about one cave per 3000-5000 chunks (estimate).
- Next: play-test feedback.

## Multiloader split (branch `multiloader`, 2026-10-24)
- Layout common / neoforge (fabric next), as Rats: game code in `common` compiles without NeoForge; loader hooks behind
  `dev.vladeezyy.iceandfire.platform.Platform` / `ClientPlatform`; the original's `@SubscribeEvent` listeners stay and
  run on the mod's own bus (`IafBus`, index generated by `tools/port_events.py`); each loader posts its events there.
- NeoForge extension methods: vanilla where there is one (structure processors `processBlock`, piston reaction in the
  block properties, vanilla chunk ticket for the summoning crystal, own `Tier` instead of `SimpleTier`, hippocampus in
  `minecraft:can_breathe_under_water`, death worm egg size as synced entity data); dragon load/unload and multipart
  tracking through a common mixin on `ServerLevel$EntityCallbacks`; the rest keep their NeoForge methods (marked
  "NeoForge extension method") and get Fabric mixins. Item renderers and armor models in `IafItemRenderers`.
- Tests (NeoForge, macOS): selftest 29/29, scene 0 failed checks (28 mobs), net test (mount, control, flight) OK,
  stress 13/13. Same seed A/B on this machine: split 10.2 ms average tick, `main` 10.1 ms (generation 117 s vs 120 s).
- Scripts: `LOADER=neoforge|fabric` (default neoforge), run directories in `<loader>/run`.
- Fabric module (same branch): Fabric API where it has the event, mixins for the rest (`fabric/.../mixin`: living
  tick, incoming damage, fall, item use tick, death drops, target change, finalize spawn, lightning, mount, projectile
  impact; client: living/player render, screen opening, camera angles, ghost chest material), data attachments for
  the entity data, the two biome modifiers through BiomeModifications, scribe trades through TradeOfferHelper, forge
  bricks/inputs as item storages. Armor textures and config-dependent dragonsteel stats through common interfaces
  (`IafArmorTextureItem`, `IafStackStatsItem`) that NeoForge's extension methods also satisfy.
- Fabric tests (macOS): selftest 29/29, scene 0 failed checks (28 mobs), stress 13/13 with the A/B seed (7.5 ms
  average tick, generation 111 s), net test (mount, control, flight) OK.
- Not on Fabric yet: the pixie jar gives no dust to hoppers, dragonbone arrows are used up with Infinity, no camera roll.
- Fixed on the way: Tabula models were read with ClassLoader#getResourceAsStream("/assets/...") (Fabric returns null
  for the leading slash); now Class#getResourceAsStream of the mod's own class.

## 2.1.13-beta.19 (2026-12-24, every version, first one for 26.4)

- Everything of "Unreleased (2026-12-24)" above.
- CI on 26.4 Fabric failed once at "wild dragon searches mobs 32 blocks up and down" (near null). The test, not the mod: a forced
  chunk hides its entities from every search until it is entity ticking (vanilla cancels the promotion to FULL when the ticket asks
  for more), which needs the chunks two around it. The test waited for the chunks at z -10 only (43 ticks in that run), the dragon
  stands in one at z -11. Now it waits for all six, as on 1.21.1.
- Released 2026-12-24 for 1.21.1, 1.21.11, 26.1.2, 26.2 and 26.3: GitHub pre-releases v2.1.13-beta.19+<mc>, CurseForge files
  (fabric/neoforge) 10573247/10573249, 10573251/10573254, 10573256/10573257, 10573258/10573260, 10573261/10573262. CI green on every
  branch (self-test NeoForge/Fabric: 83/82, 88/87, 89/87, 88/87, 89/88, 26.4 90/89). 26.4 the same day, files
  10573312/10573313, after Rampart v1.1.0+26.4 (10573306/10573307).

## Unreleased (2026-12-26): chains

- Option `realisticChains`, off by default: without it flight, griefing, the click and the look are as before; the fixed look-up
  of the knots (below) is always on.
- `EntityDragonBase.isHeldDown()`: tied to an `EntityChainTie` and the option on. Asked by `setFlying`/`setHovering` (every
  take-off goes through them), by `IafDragonLogic` (tied in the air) and by `DragonUtils.canGrief`. Not in water or lava.
- `EntityChainTie` anchor mode (synced flag, saved as `Anchor`): stands in the free block above a full top face. The click is
  `ItemChain.attachToGround`, called from the RightClickBlock event on both sides and canceled, or the client uses the off hand too.
- `ChainData`: a knot not loaded yet is looked up again every 10 ticks (server: for a minute) instead of once. Before, a chain to a
  knot in another chunk could be lost with a restart, and was not drawn after the knot left the client's view and came back.
- `RenderChain.renderHanging`: a parabola of up to 10 segments (3 beyond 32 blocks), clamped to the ground line.
- Tests: `ChainTest` (self-test), `SCENE_ONLY=chains tools/scenetest.sh` (pictures, the click, FPS and tick time).

## Unreleased (2026-12-27): tied dragons lie down

- Option `tiedDragonsLieDown`, off by default. `IafDragonLogic.updateLyingDown` (server, every 5 ticks) sets the synced flag
  `LYING_DOWN`; both sides count `lieProgress` from it. `isHeldDown()` is true with either of the two options.
- Behaviour: `canMove()` is false, but the target stays; the body never turns (`lookAt`, `tickHeadTurn`), the head up to 50 degrees
  to a side and 35 up. Attacks: bite when near, else breath, only at targets within 65 degrees of the front.
- Pose: `DragonTabulaModelAnimator.poseLying`: body, wings, legs and tail of the mod's own dead pose, the neck stretched out just above
  the ground (`lyingNeckAngle`, one number per kind). `EntityDragonBase.lyingHeadPosition` finds the mouth of that pose by the same
  bends, so the breath starts there: change them together. `LyingScene` compares the two.
- The hitboxes go down with it, the box of the head follows the mouth. The ray of the breath starts at the mouth, not at eye height.
- Tests: `LyingTest` (self-test), `SCENE_ONLY=lying tools/scenetest.sh` (pictures, mouth against breath, FPS and tick time;
  `SCENE_COST=0` leaves the cost out).
- Cost, 30 tied dragons in view, 1.21.1, one client: lying is 0.2-0.3 ms per frame cheaper on NeoForge (4.3-4.4 against 4.6 ms) and
  0.1-0.6 on Fabric (4.1-4.3 against 4.3-4.7), its pose replaces the usual one. Ms per tick the same (3.1-3.6 against 3.2-3.7).

## 2.1.13-beta.20 (2026-12-27, every version)

- Everything of the two "Unreleased" sections above and the myrmex queen (table, #5197).
- For Minecraft 26.4 there is one release now, `+26.4.1`: the jar loads on 26.4 and 26.4.1.
- Found by CI on the first try, before the release: the 64 blocks after which the queen is not brought home counted height too (a hive
  90 blocks under a mountain top; now only sideways, the self-test puts her 90 blocks above it), and `LyingTest` failed now and then,
  a dragon that turned right before it lay down had the target out of reach.
- A lying dragon now bites exactly as far as the bite hits (`IafDragonLogic.getBiteReach`) and starts it itself. Before, "near" was
  wider than the start of the bite in `aiStep`: an ice dragon neither bit nor breathed at a target in between. Measured with 2700
  dragons (3 kinds, 30/60/110 days, target 4-12 blocks away): each living one with the target in front of it attacked.
- `dragons alive` that failed once before beta.19: the dragons of that scene fight, the lightning dragon killed the ice dragon. Killed by
  another mob counts as fine now, gone or dead by itself does not.
- Released 2026-12-27: GitHub pre-releases v2.1.13-beta.20+<mc>, CurseForge files (Fabric/NeoForge) 1.21.1 10648598/10648601, 1.21.11 10648613/10648614, 
  26.1.2 10648621/10648623, 26.2 10648628/10648629, 26.3 10648632/10648634, 26.4 and 26.4.1 10648636/10648640.
  Not on Modrinth.

## Unreleased (2026-12-27): settings screen

- `IafConfigScreen` (common): all 148 options of both config files in one list, search by name or comment, reset, tooltip with the
  comment, range and default. Built from `ConfigHolder`'s specs, a new option shows up by itself. One screen for both loaders instead
  of NeoForge's own `ConfigurationScreen`: Fabric has none, and that one has no search.
- Opened by `IConfigScreenFactory` on NeoForge, by Mod Menu on Fabric (`IceAndFireModMenu`, compile only, not a dependency).
- Edits are kept as text until Done, which is off while a number is wrong. Done sets the values, writes the files and bakes
  `IafConfig` again; Cancel and Esc drop them. `ConfigSpec.ConfigValue` can be set and `ConfigSpec` saved for that on both loaders.
- What is read once at start (attributes, world generation...) needs a restart, the screen says so; connected to a server it says
  that the server's file decides there.
- Tests: `SCENE_ONLY=config tools/scenetest.sh`, on Fabric with `-Pwith_modmenu`: opens it the way the mod list does, 16 checks and
  5 pictures. All six versions, both loaders: 0 failed.

## 2.1.13-beta.21 (2027-01-02, every version)

- The settings screen and the random ticks (the two "Unreleased" sections of 2026-12-27 and 2027-01-01).
- 26.3 only, #14: with Improved Transparency the game crashed when a ghost or a cracked stone statue was drawn, their render types had
  no pipelines for that mode. Now they have (`IafRenderType`), checked by the client scene `OitScene` (commit 430b3e7d).
- Released on GitHub (pre-releases `v2.1.13-beta.21+<mc>`) and CurseForge, files 10830853, 10830856, 10830868, 10830876, 10830880,
  10830881, 10830883, 10830885, 10830889, 10830897, 10830911, 10830912 (Fabric then NeoForge, 1.21.1 to 26.4.1).
- CI of 1.21.1 was green on the second try: the "ice dragon breathes at what is in front of it" check of `LyingTest` failed once, the dragon
  never attacked in those 160 ticks. Cause unknown; the check now says whether it ticked and what it aimed at.

## Unreleased: the breath of a flying dragon leaves its mouth (2027-01-02, every version)

- Diving, the flame started above the head, climbing below it, up to 0.9 of a model's block (some 4 blocks for a big dragon). The
  renderer turns the whole dragon by its pitch around its feet, `getHeadPosition` of the original only raised or lowered the point a
  little, and took the dragon's own yaw while the model is drawn with the body's. Now the point is turned the same way.
  Level or standing nothing changes, apart from 0.2 further forward in hovering flight.
- The same point is where the breath hits from, where the lightning bolt starts and where a dragon picks up food.
- Tests: `SCENE_ONLY=flight tools/scenetest.sh` (`FlightScene`): four air poses at six pitches and live dragons of three kinds in all six
  versions: 0.05 to 0.11 apart (0.76 to 0.89 with the old formula, where the scene fails).
