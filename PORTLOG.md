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
| [#5197](https://github.com/AlexModGuy/Ice_and_Fire/issues/5197), [#4297](https://github.com/AlexModGuy/Ice_and_Fire/issues/4297) myrmex queen leaves or vanishes from her hive | A queen that "saw the sky" (`canSeeSkyFromBelowWater`: also under water, e.g. a water entrance above her, or a broken ceiling) dug a new nest, teleported into it and left her hive. Only a queen without a hive digs now; the queen wanders only without a hive; myrmexes wander to their own hive first. Self-test reproduces it (water shaft above the queen) |
| Block updates (podium, lectern, dragonforge, jar, pixie house) went to every player of every dimension (a player in the Nether got the podium of the same position in the Overworld); dragon forge sent its cook time every tick to everybody while a dragon breathed on it | All 25 `sendMSGToAll` → players tracking the entity or the chunk of the block, in its level (`IceAndFire.sendMSGToTracking`) |
| Light gray banner patterns showed their raw key in every language (`.silver` instead of `light_gray`) | Keys renamed in the 15 languages |
| Dragon corpses in caves below y 0 floated (sink check at y > -1) | World floor |
| [#5369](https://github.com/AlexModGuy/Ice_and_Fire/issues/5369) health above 1024 from the config silently capped | Config comments name the Minecraft limit, a warning in the log when a value is above it |
| Client packets: arbitrary damage to any entity within 100 blocks (`MessageMultipartInteract`), attack at range (`MessagePlayerHitMultipart`), saddle/armor any hippogryph, teleport ridden death worms/amphitheres/hippocampi, rewrite any myrmex hive, any bestiary page on any lectern, fire breath of any dragon anywhere | Both multipart messages removed (never sent by a real client), the server reads its own inventories, positions within 10 blocks, lectern pages chosen on the server, staff edits only rooms/breeding by a player holding the staff with command reputation, fire sync server to client only |
| Every right click with a myrmex staff added an empty hive to the world data (cleanup was commented out) | Removed; hive data goes to the player using the staff, not to everybody |
| "Fell into the void" checks at y < -1 made hippogryphs and amphitheres take off in caves below 0, path starts stopped at y 0 | World floor (`getMinBuildHeight`) |
| Helmets showed the hat layer of the skin ([#5112](https://github.com/AlexModGuy/Ice_and_Fire/issues/5112)) | Helmets get their own layer (0.55) above the hat layer (0.5) |
| CurseForge report 2026-11-01: a stone statue (gorgon victim, troll in daylight) crashed the client on 1.21.11 and 26.x, and again on every load of the world: the model of the trapped creature was posed with a render state of another renderer (fallback pig model, `ClassCastException`), on 26.2+ the hollow copy had no entity id (`Tried to access entity ID before ID assignment`) | Only a model of the same renderer is posed, the copy gets a negative id, a creature of another mod whose render state fails is drawn in its rest pose; the pig model is baked once instead of every frame. Scene: statue of every living creature, a gorgon in a pen; self-test: statues saved with a chunk and loaded again |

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
  (the client ticks every entity of loaded chunks in 1.21.1, the dead flag is synced data; a dragon received dead
  starts in the pose since beta.1). Needs a report with the server mods.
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

## 26.1.2 (branch `mc/26.1.2`, 2026-10-31)
Port of the multiloader 1.21.1 code to Minecraft 26.1.2 (NeoForge 26.1.2.121, Fabric 0.155.3, Rampart 1.1.0, JEI 29).
Mechanical rewrites in `tools/port26` (shared with the Rats port, plus `port_iaf_26.py` and the other `*_26.py`),
resources by `tools/port26/convert_iaf_26.py`. Write-up of the pitfalls: modding-kb
`porting/mc-versions/26.1/ice-and-fire.md`.
- Rendering on render states and the submit collector: mob renderers on Rampart's `RampartMobRenderer`; the 1.21.1
  drawing code of block entities, items, particles and complex layers kept through `IafBufferSource` (records the
  vertices, submits them as custom geometry). Rampart models drawn by hand go through `IafModels.render` (pose sync);
  layers that read the parent's parts pose it once per entity (`IafEntityLayer.poseParent`).
- Items drawn in code: special model `iceandfire:item_renderer` chosen per display context; ghost chest on the chest
  atlas (own `BlockEntityRenderer`, vanilla chest item model). Armor: equipment assets per material, models cached per
  item and slot (1.21.1 baked one every frame), textures from the items (NeoForge item client extensions, Fabric
  `ArmorRenderer`).
- Ghost and siren appearances: a particle group of their own (NeoForge `RegisterParticleGroupsEvent`, Fabric
  `ParticleGroupRegistry`). Dragon skins/armor: `ArrayLayeredTexture` as a reloadable texture.
- NeoForge: item capabilities on the transfer API (journaled `ResourceHandler` over the common handlers), entity data
  attachment on value input/output (same NBT), recipes synced for JEI (`OnDatapackSyncEvent` /
  `RecipesReceivedEvent`), keys through `RegisterKeyMappingsEvent`. Fabric: `RecipeSynchronization` +
  `ClientRecipeSynchronizedEvent`, `KeyMappingHelper`, mixins retargeted to 26.1 (hurtServer, causeFallDamage(double),
  alignWithEntity, startRiding(ZZ), spawnAtLocation(Vec3)); the render mixins moved to common.
- Fixed on the way: dread sword with enchantability 0 (26.x refuses it: material with 1, enchantable component
  removed); dragonsteel's config attributes were ignored by NeoForge (prototype component; `ItemAttributeModifierEvent`);
  tempt range attribute for the mod's animals; `minecraft:chain` → `minecraft:iron_chain` in the chainmail recipes.
- Tests (macOS, both loaders): selftest 29/29, client scene 0 failed checks (28 mobs, GUIs, bestiary, armor), no
  errors in the logs. Test scripts run on the knowledge base's hang watchdog; empty test servers no longer pause
  (`pause-when-empty-seconds=0`).
- Stress (SEED=1234, 4096 chunks, 30 adult dragons + 100 creatures, 5 unload/reload cycles): NeoForge 13/13, 8.6 ms
  average tick (7.8 ms in a second run), generation 97-104 s; Fabric 13/13, 9.9 ms, generation 90 s. 1.21.1 `main`
  had 10.1 ms (NeoForge) / 7.5 ms (Fabric) with another seed: same range (26.1 worlds differ anyway). Wild dragons kill
  each other in the arena (the test now logs each death and every dragon gone between checks): one run lost a dragon
  to a fight between two checks; no dragon or part is lost through the disk.
- Net test (dedicated server, client rides an adult dragon, flies, dismounts): 0 failed checks on both loaders, client
  120 FPS while riding.

## 26.2 (branch `mc/26.2`, on `mc/26.1.2`, 2026-10-31)
NeoForge 26.2.0.93, Fabric API 0.161.0, JEI 30.48, Rampart `1.1.0+26.2`. After `tools/port26/port_262.py` (the
knowledge base's generic script; the local copy skips `MyrmexHive.getCenter()`) and `port_26.py <26.2 sources>`: 226
errors in common, none in the loaders. Write-up: modding-kb `porting/mc-versions/26.2/ice-and-fire.md`.
- `MultiBufferSource` is gone: the mod's own interface of the same shape (`client/render/MultiBufferSource`), so the
  1.21.1 drawing code stays; `VertexMultiConsumer` and `net.minecraft.util.Tuple` replaced by small classes.
- `AgeableMob.isBaby()` is final: dragons and myrmexes keep the vanilla age in step with their growth stage, so every
  `isBaby()` (the mod's, vanilla's, the client's) means what it meant.
- Pipelines on bind group layouts (as vanilla's entity_cutout / end portal), structure processors as an interface with
  `codec()` (the registry holds the codecs), `knockback(..., source, 0)`, the Fabric screen hook on `Gui.setScreen`.
- Data (`tools/port26/convert_iaf_262.py`): entity predicates as maps of sub-predicates (15 files).
- 26.2 logs every worldgen read outside the write zone: the dragon caves and roosts gave hundreds of thousands of lines
  per self-test (and built a string per read); the original's `WorldGenRegionMixin` now silences that log too (the
  reads happen as in 1.21.1).
- Tests (macOS, both loaders): selftest 29/29, client scene 0 failed checks (screenshots match 26.1.2), stress 13/13
  with SEED=1234 (NeoForge 8.7 ms average tick, Fabric 6.8 ms; generation 93-95 s), net test 0 failed checks.

## 26.3 (branch `mc/26.3`, on `mc/26.2`, 2026-10-31)
NeoForge 26.3.0.99, Fabric API 0.165.0, JEI 31.17, Rampart `1.1.0+26.3`. After `port_263_input.py` (knowledge base),
`tools/port26/port_263_iaf.py` and `port_26.py <26.3 sources>`: 556 errors in common. Write-up: modding-kb
`porting/mc-versions/26.3/ice-and-fire.md`.
- Features are an interface with `codec()` and configured features are data: the 15 features of the mod extend
  `world/gen/IafFeature` (unit codec, `place(level, generator, random, origin)` → the old body on a `Context` record
  with the names of `FeaturePlaceContext`), data in `worldgen/feature/<id>.json`.
- Blocks without codecs, `AxeItem/ShovelItem/HoeItem` → `Properties.axe/shovel/hoe`, keys on SDL codes (the numeric
  GLFW codes replaced by `InputConstants.KEY_*`), swing state (`swing(hand, SwingAnimation.DEFAULT, true)`,
  `getSwingAnimation`), loot pools in code with holders, glint on the patterned shield / trimmed armor passes
  (`setUv3` in `IafBufferSource`), dread portal shaders with `#include` and explicit locations, post effects of the
  local player, NeoForge biome modifiers with `RegistryAccess` and `ModConfig.Type.LOCAL`.
- `PotionBrewing` is gone: brewing recipes as data (`recipe/brewing`), the trade check reads the brewing recipes.
- Data (`tools/port26/convert_iaf_263.py`, from the Rats/Spartan converter): features, loot `{min, max}` shorthand →
  uniform providers, advancement entity shorthand → `entity_properties`, trades.
- Self-test has a new check: every structure template of the mod is placed and puts blocks in the world.
- Tests (macOS, both loaders): selftest 30/30, client scene 0 failed checks, stress 13/13 with SEED=1234 (NeoForge
  11.9 ms average tick, Fabric 7.5 ms), net test 0 failed checks. 26.3 servers have the white list on by default, the test
  server now turns it off.

## 26.4 (branch `mc/26.4`, from `mc/26.3`, 2026-12-24)
NeoForge 26.4.0.34-beta, Fabric Loader 0.20.1, Fabric API 0.169.4, JEI 32.5, Rampart `1.1.0+26.4` (branch `mc/26.4` there: push it
first, the CI builds Rampart from the branch of the same name). 533 errors in common, about half fixed by
`tools/port26/port_264_iaf.py`. Write-up: modding-kb `porting/mc-versions/26.4/ice-and-fire.md`.
- Entity and block entity renderers, menu screens and item model types are client registries (NeoForge: `RegisterEvent`,
  Fabric: `Registry.register` in the client entry point).
- Block sound sets and dispenser behaviour are data / item properties; immunity to effects is entity type tags
  (`canBeAffected` is final, the old tags stopped working without an error).
- `Entity.is(Entity)` is gone: the parts of the dragons compare through a helper of the mod.
- Compared with 26.3 by script: no override of a vanilla method lost without an error, no dead `minecraft:` tags, no
  clash with private vanilla methods.
- Tests (NeoForge / Fabric): self-test 90/90 and 89/89; client scene 0 failed, with the compat mods too (Sodium, Iris, Lithium,
  FerriteCore, Jade, EntityCulling, LambDynamicLights, Puzzles Lib); ride net test 0 failed, flight 39/39.
- Stress (SEED=1234, 30 dragons and 100 creatures, average tick, each run alone on the Mac):
  | | 26.3 | 26.4 |
  |---|---|---|
  | NeoForge | 11.0, 8.9 ms | 8.4, 8.2 ms |
  | Fabric | 18.2, 8.7, 7.5 ms | 9.8, 6.1, 7.5, 15.9 ms |

  13/13 in every run but one (10 ok, 3 failed: a dragon counted as lost, before the test could tell gorgon victims apart). The fights
  are random, one run on Fabric is about twice the others on both versions; the cause of that spread was not looked into.
- One more Fabric run hung in world generation: `MissingPaletteEntryException` in the light engine. No code of the mod in the
  stack; a data race of vanilla (`LinearPalette` read without a lock, ARM), reproduced with the plain classes. Run it again.
- FPS (`SCENE_ONLY=fps sh tools/scenetest.sh`: camera still over the stage, 0 and 30 adult dragons in view; OpenGL on both versions, no
  vsync and no limit; mean of 4 samples per cell in ms per frame, two alternating rounds):
  | | 26.3 empty | 26.3 with 30 dragons | 26.4 empty | 26.4 with 30 dragons |
  |---|---|---|---|---|
  | NeoForge | 9.3 | 12.6 | 10.2 | 13.2 |
  | Fabric | 9.3 | 12.5 | 10.1 | 13.4 |

  30 dragons cost 3.0 - 3.3 ms per frame on both versions. The frame without any dragon is about 0.9 ms (9 %) longer on 26.4; not
  compared with the game without the mod. In the flight test FPS differs more between runs than between versions: not used.
  26.4 draws through Vulkan by default, which stays at 120 FPS on this Mac: compare with `preferredGraphicsBackend:"opengl"`.

## 2.1.13-beta.10 (2026-11-08): crash fixes after the CurseForge report and a code audit

- CurseForge report (2.1.13-beta.9, Fabric 26.3): the client crashed with "Ticking entity" and `ClassCastException: ClientLevel cannot be cast to ServerLevel` in the projectiles: `EntityStymphalianFeather.remove` (removed by age in `tick`), `EntitySeaSerpentBubbles.onHit` and `EntityHydraBreath.onHit` (both run from `tick` on the client too). Fix: `instanceof ServerLevel` checks on those paths; the feather drop runs on the server only.
- Right-click on a wall with a chained mob: the knot was created on the client too, with no id. On the off-hand click (the main hand returned PASS) `ArrayList.contains` → `Entity.equals` → `getId()` threw `Tried to access entity ID before ID assignment` (`ChainData.isChainedTo` ← `ItemChain.attachToFence` ← `ServerEvents.onPlayerRightClick` ← `UseBlockCallback`). Fix: entities made in the interaction handler on the server only (`if (level.isClientSide()) return;` first).
- First chain lost at once, no error: fresh chain data started with `isInitialized = false`, and its first tick rebuilt the list from the empty saved ids. Fix: fresh data starts initialized (`private boolean isInitialized = true;`); only deserialization sets it to false. Before the fix the scene lost the first chain in 10 of 10 runs; after it, 10 of 10 pass.
- Code audit (no report, not reproduced one by one): NBT indices clamped (troll variant and weapon, hippogryph variant and `EggOrdinal`, dragon egg `Color`, ice egg `Color` byte, pixie jar and house `PixieType`, dragon skull stage 1..5); dragon horn: `type.create` may return null, and `read("EntityUUID").orElse(null)` gave `setUUID(null)` and a server crash; myrmex staff screens rebuilt their widgets every frame (`renderables.clear()` + `addWidget`, `children` grew, old buttons answered clicks), now `clearWidgets()`, and the hive-null message runs through `enqueueWork`; cockatrice egg chance `nextInt(max + 1)` overflowed at `Integer.MAX_VALUE`. Covered by compiling and by the scenes not crashing.
- Scene, new steps: projectiles with late feathers (the server sets `tickCount = -1000`, so the client removes them by its own age) and a chain to a wall (right-click on the wall with a chained mob).
- Results: the scene caught the old feather, bubbles and hydra breath crashes and the old right-click chain crash on 26.3 Fabric. With the fixes it passes with 0 failed checks on 1.21.1, 1.21.11, 26.1.2, 26.2 and 26.3, Fabric and NeoForge.
- Server selftest: Fabric and NeoForge pass on this branch (40 checks, 0 failed, no slow chunks); all five versions × both loaders pass (10 runs, 2026-11-08). Only log noise in the errors: the Yggdrasil key fetch without network, and on 1.21.1 Fabric "No data fixer registered" for the mod's entities.

## Unreleased (2026-11-14): code audit, batches 1 and 2

Branch `mc/26.1.2`. Measurements and pregeneration below are from this branch (NeoForge 26.1.2 and Fabric 26.1.2).

Fixed (both batches; batch 1: b30a67f, b39840d; batch 2: eba1e21, c681a97 self-test, 90f6d23 breath strip fix):

Multiplayer and PvP:
- A client may get off a mob but no longer mount one by packet. The rider position a client sends is limited to one step per tick, in a loaded chunk, outside blocks.
- Chains go on no players and no other players' pets. The gorgon head and the cockatrice scepter spare other players' pets and respect PvP and claim mods (attack event); a refused target is asked again at most once a second.
- The hive packet has an NBT quota of 256 KiB (see the deviations below).
- Podium and lectern menus check the block and the reach (an item dupe from far away or after the block was gone).
- The deathworm gauntlet and the scepter keep their use state per player, not in the item.
- The right click handler runs on the server, main hand only.

Fixes:
- `isChained()` was inverted: wild dragons fly as long as meant; only chained or tame dragons go to a forge lure.
- A crystal summon runs on the next tick, not inside the level's entity tracking callback.
- Gorgon temple world generation wrote into neighbouring chunks ("Accessing PalettedContainer from multiple threads"); it clears water only in the chunk being placed.
- The gorgon head stops at the first block (it turned mobs to stone through walls).
- World data is kept per level (one static list was shared by all dimensions) and saved only when changed.
- Read-only uses of entity data (attackers, falls, deaths, chains) no longer create it.
- Dragon positions and hives save without a UUID (a null threw on every autosave); the hive wander radius loads.
- A hippocampus gets its chest storage as soon as the chest is put in.
- A baby dragon rides its owner's shoulder on the server too (since 1.21.11 the server refuses players as vehicles).
- The scepter damage names its caster; scepter targets are written where they are read.
- Pathfinding runs on the configured number of threads (the pool never grew past one).
- Pending summons and path tracking are cleared when the server stops.
- Siren data asks for a sync only when a charm ends.
- Staff edits of a hive add one room or entrance per message; an empty hive message is ignored.
- Fabric: nested drop captures; both `forEachModifier` overloads.

Server performance:
- Dragon breath: one ray per tick instead of about 100; blocks change every 5 ticks with the chances of all hits since; the fire is synced on a change and every 10 ticks, with a stop packet.
- Dragonforge: the shape is read every 10 ticks, dragons are lured every 20.
- Pathfinding: the chunk cache reaches at most 48 blocks past start and end (was 1.5 times the follow range); a path to a moving entity is not restarted every tick.
- Myrmex: food is searched section by section with a pause after an empty search; cocoons through the block entities; far rooms load no chunks; at most 64 aggressors per hive.
- Death worms and sirens sample their targets instead of reading whole cubes; the siren song packet only on a change.
- Wild dragons look for mobs within 32 blocks of height (players: the whole range).
- Animals look for feared mobs about once a second.
- Dragon parts: the parent is cached, the size is refreshed only when it changes, pushes every other tick.
- Flight targets of dragons, hippogryphs, birds and cockatrices load no chunks.
- Dragon caves: a bit mask instead of hash sets, cut to the chunks a feature may write; the lake check reads the region's structure references.

Client:
- A dragon's pose is computed once per frame and replayed for its layers. Checked with `-Diceandfire.verifyPoseCache=true` (every replay also computed in full and compared): 4001 replays, 0 mismatches, on NeoForge and Fabric; the dragons screenshot shows whole dragons.

Behaviour changes for players (release notes):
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

Stress scenes, `tools/stresstest.sh`, seed 1234567, one run per state and loader, 700 ticks a scene, 2026-11-15. Released 2.1.13-beta.11 against this batch (the "before" 0409e29 already had batch 1, which held the siren fix).

Scene "packets": 5 players without a client (a listener counts the packets) and 30 villagers, all with mod entity data; 150 player-villager pairs in range.

| | SyncEntityData per second | packets to the 5 players per second | MSPT |
|---|---|---|---|
| NeoForge beta.11 | 1636.6 (villagers 53780, players 3500 in 35 s) | 2009 | 7.70 |
| NeoForge after | 0.9 | 214 | 7.71 |
| Fabric beta.11 | 1652.3 | 1891 | 8.44 |
| Fabric after | 0.6 | 222 | 7.98 |

The tick time does not change. The cost of the old packets is the network threads and the clients' bandwidth: about 20 full mod-data packets per second per entity and observer.

Scene "new-chunks": a player without a client flies east at 1.5 blocks a tick (1050 blocks in 700 ticks) over chunks never generated.
- MSPT: NeoForge 3.90 (beta.11), 4.04 (after); Fabric 3.67 (beta.11), 3.71 (after). Within run noise.
- Maximum tick: 138-164 ms in all runs.
- Full chunks along the path: +189 in every run.
- Generation fell behind the player the same way in all four runs. No errors.
- The lake check runs on the worldgen threads, so it does not show in the server tick.

Self-tests (server, both loaders):
- 26.1.2 72/72; 26.2 72/72; 26.3 73/73; 1.21.11 72/72; 1.21.1 69/69 (68/69 before c11f693).

Death worm under a rider (2026-11-15):
- Fix: a ridden death worm stood still under its rider on a server and was pulled back in sand.
- Cause 1: since 1.21.2 a mob steered by a player has no server AI (`isEffectiveAi` is false on the server), so the worm's ride goal `EntityGroundAIRide` never ran. On 1.21.1 the goal ran but only set the worm's own input, and the server never moves a player-steered vehicle.
- Fix 1: the worm moves on the rider's client (`tickRidden`, `getRiddenInput`, `getRiddenSpeed`; 1.8 x movement speed, a quarter sideways, 0.15 backwards, as the goal gave).
- Cause 2: the server vehicle check (`isEntityCollidingWithAnythingNew` on 1.21.2+, `noCollision` in `handleMoveVehicle` on 1.21.1) counted the sand the worm passes through as collisions and sent the worm back every tick with no log line (641 vehicle corrections in 30 s).
- Fix 2: mixin `VehiclePassThroughMixin` skips blocks an `ICustomCollisions` mob can pass through (runs only for such mobs, per vehicle move packet, over the mob's box).
- The rider position limit in `MessageDragonControl` was not the cause and is unchanged.
- Cause 3 (seen on 26.3 in about half of the runs, possible on every version): `EntityDeathWorm` adds +0.08 upward motion every tick while `isInSandStrict()` (the float of the original 1.20 code; it ran on the server too). Under a rider the client moves the worm. At the sand's surface the server's float switched on and off every tick, `ServerEntity` sent each change as `ClientboundSetEntityMotionPacket` to the tracking players, the rider included, and the client's `lerpMotion` overwrote the worm's own motion with (0, 0, 0) or (0, 0.08, 0). Slow 26.3 run: 206 motion packets for the worm in 30 s (path 30.4); fast run: 3 (path 169.7, worm submerged, the server value never changed).
- Fix 3: the float runs only on the side that moves the worm: `isInSandStrict() && canSimulateMovement()` on 26.x and 1.21.11, `isControlledByLocalInstance()` on 1.21.1. It also removes the needless motion packets.
- The yellow swirls over the rider and the sword effect icon seen in the slow runs were the vanilla Strength effect from the tame dragon's roar (`EntityDragonBase.roar` gives the owner Strength, as in the original 1.20 with DAMAGE_BOOST): intended, not the cause.

NetTest scene (dedicated server + real client): after the dragon flight the player rides a tame death worm in a walled 65x65 sand field for 30 s, turning slowly. All runs below: 0 vehicle corrections from the server, 0 "moved wrongly", rider stayed on, dragon flight 0 corrections, dismount OK.

Before Cause 3 / Fix 3 (the sand float motion packets):

| Version | Loader | Horizontal path in 30 s | Position jumps > 2 blocks |
|---|---|---|---|
| 26.1.2 | NeoForge | 170.1 | 0 |
| 26.1.2 | Fabric | 98.4 | 0 |
| 26.3 | NeoForge | 30.5 | 0 |
| 1.21.11 | NeoForge | 162.6 | 0 |
| 1.21.11 | Fabric | 159.1 (1 jump of 2.26 at the mount: the client catching up with the worm after the mount teleport; the NetTest no longer counts the first 3 ticks after a mount), rerun 123.5 | 1, rerun 0 |
| 1.21.1 | NeoForge | 142.9 | 0 |
| 1.21.1 | Fabric | 142.9 | 0 |

After Cause 3 / Fix 3 (2026-11-15, same NetTest). Motion packets for the ridden worm: 0-1 in every run. Every run: 0 vehicle corrections, 0 position jumps, 0 "moved wrongly", rider stayed on, dismount OK.

| Version | Loader | Horizontal path in 30 s |
|---|---|---|
| 26.3 | NeoForge (3 runs) | 169.7 / 169.6 / 169.9 |
| 26.3 | Fabric | 169.7 |
| 26.2 | NeoForge (control) | 169.7 |
| 1.21.11 | NeoForge | 169.7 |
| 1.21.1 | NeoForge | 142.9 |

The NetTest gained diagnostics: worm state (height, ground, health, speed attribute and modifiers, effects on worm and rider, block), a count of motion packets for the ridden worm, and no jump count in the first 3 ticks after the mount.

Before the fix (26.1.2 NeoForge): the server worm did not move at all; with only the mixin missing the client sank it into sand and got 641 corrections in 30 s.

Not checked / open:
- Resolved 2026-11-15: the slow death worm on 26.3 (30.5 blocks) was the sand float motion packets (Cause 3 / Fix 3 above). The yellow swirls and the effect icon were the Strength effect from the tame dragon's roar, intended.
- One "moved too quickly" line for the player itself in each run comes from the test teleporting the player 400-650 blocks back to the start after the flight; it is not about the vehicle.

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

## 2.1.13-beta.18 (2026-12-03, 1.21.11 and 26.x, Fabric): crash on startup next to a mod that widens Mob.isSunBurnTick

- Report (CurseForge, 26.2 Fabric, beta.17): `IncompatibleClassChangeError: class ...EntityGhost overrides final method
  net.minecraft.world.entity.Mob.isSunBurnTick()Z` while `IafBlockRegistry` loads.
- Cause: from 1.21.11 vanilla `Mob.isSunBurnTick()` is private, so the ghost's own `protected isSunBurnTick()` is just a
  method with the same name. A Fabric access widener `accessible` on a private method also makes it final, so with any
  mod that widens it the JVM refuses to load EntityGhost. 1.21.1 is not affected: there the vanilla method is protected
  and the ghost really overrides it.
- Fix: renamed to `isGhostSunBurnTick` (private) and, the same way, `DreadSpawnerBaseLogic.isNearPlayer` (shadows the
  private `BaseSpawner.isNearPlayer`) to `isPlayerNearSpawner`. `EntityDeathWorm.collide` stays: the mod's own access
  widener and transformer open and extend `Entity.collide`.
- Found by loading every class of the jar and comparing its methods with private methods of vanilla superclasses.
  Checked on 26.2 Fabric with a temporary widener on both methods: the old code does not compile (`cannot override
  isSunBurnTick() in Mob`), the new one passes the self-test 84/84. Fabric and NeoForge compile on 1.21.11, 26.1.2,
  26.2 and 26.3.
- Released as 2.1.13-beta.18 on 1.21.11 and 26.x (1.21.1 stays on beta.17): GitHub pre-releases `v2.1.13-beta.18+<mc>`, CurseForge files (Fabric/NeoForge) 1.21.11 10007091/10007107; 26.1.2 10007140/10007156; 26.2 10007176/10007189; 26.3 10007193/10007236.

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
    From 1.21.5 on vanilla also logged "Serialization errors ... SummonerUUID ... Not a list" on every load; an egg in ice without an
    owner did the same. Self-test: all 99 kinds of entities and block entities of the mod are saved and loaded without a
    problem report; on the old code it names exactly these two.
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
