package com.github.alexthe666.iceandfire.selftest;

import com.github.alexthe666.iceandfire.IceAndFire;
import com.github.alexthe666.iceandfire.entity.EntityDragonBase;
import com.github.alexthe666.iceandfire.entity.EntityDragonPart;
import com.github.alexthe666.iceandfire.entity.IafEntityRegistry;
import com.github.alexthe666.iceandfire.entity.props.EntityDataProvider;
import com.github.alexthe666.iceandfire.item.IafItemRegistry;
import com.github.alexthe666.iceandfire.recipe.IafRecipeRegistry;
import com.github.alexthe666.iceandfire.util.ItemNbt;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Functional checks on a fresh dedicated server world (gradle runSelftest, tools/selftest.sh). Prints
 * "[selftest] CHECK OK/FAIL" lines and stops the server. Not part of the jar.
 */
public class SelfTest {
    private static final boolean ENABLED = Boolean.getBoolean("iceandfire.selftest");
    private static int tick = -1;
    private static int ok;
    private static int fail;
    private static final List<Entity> SPAWNED = new ArrayList<>();
    /** NeoForge only (Thaumaturge is a NeoForge mod): the compat check, set by the loader's test wiring; null on Fabric */
    public static java.util.function.Predicate<MinecraftServer> thaumaturge;
    /** SELFTEST_ONLY=thaumaturge: the registries and the Thaumaturge check, then stop */
    private static final boolean THAUMATURGE_ONLY = "thaumaturge".equals(System.getenv("SELFTEST_ONLY"));

    static void check(String name, boolean result, Object detail) {
        if (result) {
            ok++;
            IceAndFire.LOGGER.info("[selftest] CHECK OK {} {}", name, detail);
        } else {
            fail++;
            IceAndFire.LOGGER.error("[selftest] CHECK FAIL {} {}", name, detail);
        }
    }

    public static void onStarted(net.minecraft.server.MinecraftServer server) {
        if (ENABLED) {
            tick = 0;
        }
    }

    public static void onTick(net.minecraft.server.MinecraftServer server) {
        if (tick < 0) {
            return;
        }
        tick++;
        ServerLevel level = server.overworld();
        try {
            if (genIndex >= 0) {
                // the schedule waits for the generation: on a slow machine it takes many more ticks
                generateStep(level);
                tick--;
                return;
            }
            if (tick == 273 && !auditChunksReady(level) && auditWait++ < 400) {
                // the audit checks need the entities of their chunks: entity ticking, not only loaded
                tick--;
                return;
            }
            if (tick == 540 && !level.isPositionEntityTicking(PARTS_CHUNK.getMiddleBlockPosition(0)) && partsWait++ < 200) {
                // the forced chunk reaches entity ticking a few ticks after its neighbours are loaded
                tick--;
                return;
            }
            if (tick == 4700 && level.hasChunk(CRYSTAL_CHUNK.x, CRYSTAL_CHUNK.z) && crystalWait++ < 400) {
                // the unloading of the chunk takes a few more ticks
                tick--;
                return;
            }
            if (CaveCheck.hold(tick, level)) {
                // the caves wait for their chunks: entity ticking, unloaded, loaded again
                tick--;
                return;
            }
            if (RandomTickCheck.hold(tick, level) || ChainTest.hold(tick, level) || LyingTest.hold(tick, level)) {
                tick--;
                return;
            }
            CaveCheck.onTick(tick, level);
            RandomTickCheck.onTick(tick, level);
            ChainTest.onTick(tick, level);
            LyingTest.onTick(tick, level);
            switch (tick) {
                case 20 -> {
                    registries(server);
                    // Thaumaturge builds its aspect index on the first server tick
                    if (thaumaturge != null) {
                        check("Thaumaturge: Draco, Fulgur and the Ice and Fire aspects with it, no compat pack without it", thaumaturge.test(server), "");
                    }
                    if (THAUMATURGE_ONLY) {
                        finish(server);
                    }
                }
                case 40 -> spawnAll(level);
                case 240 -> checkSpawned(level);
                case 250 -> auditChunks(level, true);
                case 260 -> items(level);
                case 270 -> wormLandPath(level);
                case 272 -> {
                    groundBlast(level);
                    saveAndLoad(level);
                }
                case 273 -> {
                    auditFixes(level);
                    auditChunks(level, false);
                }
                case 275 -> worldDataThreads(level);
                case 280 -> features(server, level);
                case 480 -> structures(server, level);
                case 500 -> partsLoadChunk(level, true);
                case 540 -> partsSpawn(level);
                case 600 -> partsAdded(level);
                case 605 -> partsRestored(level);
                case 610 -> partsLoadChunk(level, false);
                case 700 -> partsUnloaded(level);
                case 780 -> partsReloaded(level);
                case 790 -> hivePlace(level);
                case 900 -> hiveSettled(level);
                case 901 -> hiveQueenLookup(level);
                case 902 -> crystalDragonGone(level);
                case 905 -> hiveFlood(level);
                case 1205 -> hiveAfterFlood(level);
                case 1210 -> crystalTicketAdd(level);
                case 1220 -> sprint(server);
                case 2400 -> hiveReturned(level);
                case 4700 -> crystalTicketExpired(level);
                case 4710 -> finish(server);
                default -> {
                }
            }
        } catch (Throwable t) {
            check("tick " + tick, false, t);
            IceAndFire.LOGGER.error("[selftest] exception", t);
        }
    }

    private static void registries(MinecraftServer server) {
        long items = BuiltInRegistries.ITEM.keySet().stream().filter(id -> id.getNamespace().equals(IceAndFire.MODID)).count();
        long blocks = BuiltInRegistries.BLOCK.keySet().stream().filter(id -> id.getNamespace().equals(IceAndFire.MODID)).count();
        long entities = BuiltInRegistries.ENTITY_TYPE.keySet().stream().filter(id -> id.getNamespace().equals(IceAndFire.MODID)).count();
        check("items registered", items > 400, items);
        check("blocks registered", blocks > 120, blocks);
        check("entity types registered", entities > 50, entities);

        long recipes = server.getRecipeManager().getRecipes().stream().filter(r -> r.id().getNamespace().equals(IceAndFire.MODID)).count();
        check("recipes loaded", recipes > 300, recipes);
        long forge = server.getRecipeManager().getAllRecipesFor(IafRecipeRegistry.DRAGON_FORGE_TYPE.get()).size();
        check("dragon forge recipes", forge >= 3, forge);

        int loot = 0;
        int empty = 0;
        for (ResourceLocation id : server.reloadableRegistries().getKeys(Registries.LOOT_TABLE)) {
            if (id.getNamespace().equals(IceAndFire.MODID)) {
                loot++;
                if (server.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id)) == LootTable.EMPTY) {
                    empty++;
                }
            }
        }
        check("loot tables loaded", loot > 80 && empty == 0, loot + " tables, " + empty + " empty");

        long advancements = server.getAdvancements().getAllAdvancements().stream().filter(a -> a.id().getNamespace().equals(IceAndFire.MODID)).count();
        check("advancements loaded", advancements > 300, advancements);

        long patterns = server.registryAccess().registryOrThrow(Registries.BANNER_PATTERN).keySet().stream().filter(id -> id.getNamespace().equals(IceAndFire.MODID)).count();
        check("banner patterns", patterns == 19, patterns);

        // villagers find job sites by block state (on Fabric only when the POI type's states are mapped)
        var lectern = net.minecraft.world.entity.ai.village.poi.PoiTypes.forState(com.github.alexthe666.iceandfire.block.IafBlockRegistry.LECTERN.get().defaultBlockState());
        check("bestiary lectern is the scribe's job site", lectern.isPresent() && lectern.get().is(net.minecraft.tags.PoiTypeTags.ACQUIRABLE_JOB_SITE)
                && com.github.alexthe666.iceandfire.entity.IafVillagerRegistry.SCRIBE.get().acquirableJobSite().test(lectern.get()), lectern.map(net.minecraft.core.Holder::getRegisteredName).orElse("no POI"));
    }

    private static void spawnAll(ServerLevel level) {
        int x = 0;
        int spawned = 0;
        List<String> failed = new ArrayList<>();
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
            if (!id.getNamespace().equals(IceAndFire.MODID) || id.getPath().contains("multipart") || id.getPath().equals("chain_tie")) {
                continue;
            }
            BlockPos pos = new BlockPos(x, 0, 64);
            // No player on the server: keep the chunks (and the entities in them) loaded
            level.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
            int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) + 1;
            Entity entity = type.create(level);
            if (entity == null) {
                failed.add(id.toString());
                continue;
            }
            entity.moveTo(pos.getX() + 0.5, y, pos.getZ() + 0.5, 0, 0);
            if (entity instanceof Mob mob) {
                mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.COMMAND, null);
                mob.setPersistenceRequired();
            }
            if (level.addFreshEntity(entity)) {
                SPAWNED.add(entity);
                spawned++;
            } else {
                failed.add(id.toString());
            }
            x += 24;
        }
        check("spawn every entity", failed.isEmpty(), spawned + " spawned, failed " + failed);
    }

    /**
     * CurseForge report 2026-11-04: a worm follows a path on its land navigation (its first tick, or with a rider) and the
     * server crashes, as the node evaluator has no mob outside a path search. A free platform high up, the worm is not added.
     */
    private static void wormLandPath(ServerLevel level) {
        BlockPos origin = new BlockPos(0, level.getMaxBuildHeight() - 21, -160);
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-4, 0, -4), origin.offset(24, 0, 4))) {
            level.setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        }
        var worm = IafEntityRegistry.DEATH_WORM.get().create(level);
        worm.setDeathWormScale(1F);
        worm.refreshDimensions();
        worm.moveTo(origin.getX() + 0.5, origin.getY() + 1, origin.getZ() + 0.5, 0, 0);
        worm.setOnGround(true);
        // A real search first: only after one the evaluator has a size (and no mob any more), as in the crash.
        // Its result is not used: it gives a worm this tall nothing here (OPEN costs more than WALKABLE for it), so a path by hand
        worm.getNavigation().createPath(origin.offset(5, 1, 0), 0);
        List<net.minecraft.world.level.pathfinder.Node> nodes = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            nodes.add(new net.minecraft.world.level.pathfinder.Node(origin.getX() + i, origin.getY() + 1, origin.getZ()));
        }
        var path = new net.minecraft.world.level.pathfinder.Path(nodes, origin.offset(5, 1, 0), true);
        boolean moved = worm.getNavigation().moveTo(path, 1.0D);
        String detail = "height " + worm.getBbHeight() + ", path " + path;
        try {
            for (int i = 0; moved && i < 5; i++) {
                worm.getNavigation().tick();
            }
            // past the second node: the direct move check ran and let it through
            check("death worm follows a path on land", moved && path.getNextNodeIndex() >= 2, detail + ", next node " + path.getNextNodeIndex());
        } catch (RuntimeException e) {
            check("death worm follows a path on land", false, detail + ": " + e);
        }
    }

    /** A summoned swarmer still knows its summoner after its chunk is loaded again */
    private static void saveAndLoad(ServerLevel level) {
        var swarmer = com.github.alexthe666.iceandfire.entity.IafEntityRegistry.MYRMEX_SWARMER.get();
        var summoned = new com.github.alexthe666.iceandfire.entity.EntityMyrmexSwarmer(swarmer, level);
        var summonedCopy = new com.github.alexthe666.iceandfire.entity.EntityMyrmexSwarmer(swarmer, level);
        java.util.UUID summoner = java.util.UUID.randomUUID();
        summoned.setSummonerID(summoner);
        summonedCopy.load(summoned.saveWithoutId(new CompoundTag()));
        check("a summoned myrmex swarmer keeps its summoner through NBT", summoner.equals(summonedCopy.getSummonerUUID()), summonedCopy.getSummonerUUID());
    }

    /** CurseForge report 2026-11-05: the bite of a death worm. A ServerExplosion computes its blocks once: with Lithium a second call throws. */
    private static void groundBlast(ServerLevel level) {
        BlockPos center = new BlockPos(0, level.getMaxBuildHeight() - 41, -160);
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-2, -2, -2), center.offset(2, 2, 2))) {
            level.setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState());
        }
        var worm = IafEntityRegistry.DEATH_WORM.get().create(level);
        worm.moveTo(center.getX() + 0.5, center.getY() + 5, center.getZ() + 0.5, 0, 0);
        try {
            var explosion = new com.github.alexthe666.iceandfire.entity.util.BlockLaunchExplosion(level, worm, center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5, 3F);
            explosion.explode();
            explosion.finalizeExplosion(true);
            int left = 0;
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-2, -2, -2), center.offset(2, 2, 2))) {
                if (level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.DIRT)) {
                    left++;
                }
            }
            check("ground blast breaks blocks", left < 125, left + " of 125 blocks left");
        } catch (RuntimeException e) {
            check("ground blast breaks blocks", false, e);
        }
    }

    private static int auditWait;

    /**
     * The chunks of the audit checks: x -1..1, z -11..-10 (blocks x -16..31, z -176..-145). No player on the server: a
     * chunk loaded by setBlock alone hides its entities, so they are forced long before the checks.
     */
    private static void auditChunks(ServerLevel level, boolean load) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -11; z <= -10; z++) {
                level.setChunkForced(x, z, load);
            }
        }
    }

    private static boolean auditChunksReady(ServerLevel level) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -11; z <= -10; z++) {
                if (!level.isPositionEntityTicking(new ChunkPos(x, z).getMiddleBlockPosition(64))) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Fixes of the code audit of 2026-11-14 (beta.12): each check failed on the code before them. In forced chunks of
     * their own (forced at tick 250, released right after), 60 blocks below the top of the world: in a chunk that is not
     * entity ticking the gorgon head finds no mob at all (the chunks of spawnAll are released at tick 240).
     */
    private static void auditFixes(ServerLevel level) {
        MinecraftServer server = level.getServer();
        net.minecraft.server.level.ServerPlayer player = new net.minecraft.server.level.ServerPlayer(server, level,
            new com.mojang.authlib.GameProfile(UUID.randomUUID(), "iaf_selftest"), net.minecraft.server.level.ClientInformation.createDefault());
        int y = level.getMaxBuildHeight() - 60;
        BlockPos base = new BlockPos(-12, y, -150);
        List<Entity> made = new ArrayList<>();
        try {
            // podium and lectern: the menu is valid near its block entity only (an item came back with the chunk while
            // the open menu took it out of the unloaded block entity)
            for (net.minecraft.world.level.block.Block block : List.of(com.github.alexthe666.iceandfire.block.IafBlockRegistry.PODIUM_OAK.get(), com.github.alexthe666.iceandfire.block.IafBlockRegistry.LECTERN.get())) {
                String name = BuiltInRegistries.BLOCK.getKey(block).getPath();
                level.setBlockAndUpdate(base, block.defaultBlockState());
                if (!(level.getBlockEntity(base) instanceof net.minecraft.world.Container container)) {
                    check(name + " menu only near its block", false, level.getBlockEntity(base));
                    continue;
                }
                player.setPos(base.getX() + 0.5, y, base.getZ() + 2.5);
                boolean near = container.stillValid(player);
                player.setPos(base.getX() + 0.5, y, base.getZ() + 40.5);
                boolean far = container.stillValid(player);
                level.removeBlock(base, false);
                player.setPos(base.getX() + 0.5, y, base.getZ() + 2.5);
                boolean gone = container.stillValid(player);
                check(name + " menu only near its block", near && !far && !gone, "near " + near + ", 40 blocks away " + far + ", block removed " + gone);
            }

            // siren: data without a charm asks for no client sync (the whole entity data went to the player and everyone
            // tracking it every tick)
            var villager = EntityType.VILLAGER.create(level);
            var siren = EntityDataProvider.getCapability(villager).orElseThrow().sirenData;
            siren.doesClientNeedUpdate();
            siren.tickCharmed(villager);
            boolean first = siren.doesClientNeedUpdate();
            siren.tickCharmed(villager);
            boolean second = siren.doesClientNeedUpdate();
            check("siren data without a charm asks for no sync", !first && !second, "tick 1 " + first + ", tick 2 " + second);

            // cockatrice scepter: its targets reach the client (written next to miscData, read from it)
            var misc = EntityDataProvider.getCapability(villager).orElseThrow().miscData;
            misc.addScepterTarget(EntityType.PIG.create(level));
            CompoundTag miscTag = new CompoundTag();
            misc.serialize(miscTag);
            check("scepter targets in the synced data", miscTag.getCompound("miscData").getIntArray("targetedByScepterIds").length == 1, miscTag);

            // a mob that attacks gets no entity data of the mod (it was made, saved and ticked for every attacker)
            var attacked = EntityType.PIG.create(level);
            attacked.setPos(base.getX() + 0.5, y, base.getZ() - 3.5);
            level.addFreshEntity(attacked);
            made.add(attacked);
            var attacker = EntityType.ZOMBIE.create(level);
            attacker.setPos(base.getX() + 1.5, y, base.getZ() - 3.5);
            attacked.hurt(level.damageSources().mobAttack(attacker), 1);
            check("an attacker gets no entity data", EntityDataProvider.getExisting(attacker).isEmpty() && attacked.getHealth() < attacked.getMaxHealth(), "attacker data " + EntityDataProvider.getExisting(attacker).isPresent() + ", health " + attacked.getHealth());

            // gorgon head: no stone through a wall (it removed tamed dragons and pets behind walls); without the wall it
            // still turns the mob to stone
            BlockPos wall = base.offset(3, 1, 0);
            for (boolean walled : new boolean[]{true, false}) {
                if (walled) {
                    level.setBlockAndUpdate(wall, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                } else {
                    level.removeBlock(wall, false);
                }
                var mob = EntityType.PIG.create(level);
                mob.setPos(base.getX() + 6.5, y + 1, base.getZ() + 0.5);
                level.addFreshEntity(mob);
                made.add(mob);
                player.setPos(base.getX() + 0.5, y, base.getZ() + 0.5);
                // a living entity looks where its head points (getViewYRot is yHeadRot): the body yaw alone looked along +z
                player.setYRot(-90);
                player.setYHeadRot(-90);
                player.setXRot(0);
                IafItemRegistry.GORGON_HEAD.get().releaseUsing(new ItemStack(IafItemRegistry.GORGON_HEAD.get()), level, player, 0);
                net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(base).inflate(10);
                List<com.github.alexthe666.iceandfire.entity.EntityStoneStatue> statues = level.getEntitiesOfClass(com.github.alexthe666.iceandfire.entity.EntityStoneStatue.class, box);
                made.addAll(statues);
                boolean stone = mob.isRemoved() && !statues.isEmpty();
                check(walled ? "gorgon head not through a wall" : "gorgon head turns a mob to stone", walled != stone, "removed " + mob.isRemoved() + ", statues " + statues.size());
                statues.forEach(Entity::discard);
                // the mob behind the wall stays: at the same spot the next round turned it to stone instead of its own mob
                mob.discard();
            }

            // gorgon temple: the water under its waterloggable blocks goes only inside the chunk being placed (a write into a
            // neighbour that another thread was still generating crashed the server)
            BlockPos wetIn = base.offset(0, -8, 0);
            BlockPos wetOut = wetIn.offset(5, 0, 0);
            level.setBlock(wetIn, net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(), 2);
            level.setBlock(wetOut, net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(), 2);
            var placing = new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings()
                .setBoundingBox(new net.minecraft.world.level.levelgen.structure.BoundingBox(wetIn).inflatedBy(1));
            for (BlockPos wet : List.of(wetIn, wetOut)) {
                com.github.alexthe666.iceandfire.world.gen.processor.GorgonTempleProcessor.clearWater(level,
                    new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo(wet, net.minecraft.world.level.block.Blocks.OAK_SLAB.defaultBlockState(), null), placing);
            }
            boolean clearedIn = level.getBlockState(wetIn).isAir();
            boolean keptOut = level.getFluidState(wetOut).is(net.minecraft.tags.FluidTags.WATER);
            level.setBlock(wetIn, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(wetOut, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            check("gorgon temple clears water only in its chunk", clearedIn && keptOut, "inside cleared " + clearedIn + ", outside kept " + keptOut);

            // the on/off switches of creatures and structures: switched off, a feature places nothing even when its chance is 1
            checkSwitchedOff(level, base.offset(0, 30, 0));

            // item and block hooks that NeoForge asks the item for and Fabric gets through mixins and its API
            checkItemHooks(level, base.offset(0, 40, 0));

            // hippocampus: a chest put in through the menu opens the storage at once (its slots threw and ate the items)
            var hippo = IafEntityRegistry.HIPPOCAMPUS.get().create(level);
            hippo.inventory.setItem(com.github.alexthe666.iceandfire.entity.EntityHippocampus.INV_SLOT_CHEST, new ItemStack(net.minecraft.world.level.block.Blocks.CHEST));
            check("hippocampus storage right after a chest", hippo.isChested() && hippo.inventory.getContainerSize() == 18, "chested " + hippo.isChested() + ", slots " + hippo.inventory.getContainerSize());

            // world data with an entry without its UUID loads and saves (1.21.1: getUUID threw while loading the world)
            CompoundTag dragons = new CompoundTag();
            net.minecraft.nbt.ListTag dragonMap = new net.minecraft.nbt.ListTag();
            CompoundTag noUuid = new CompoundTag();
            noUuid.putInt("DragonPosX", 1);
            dragonMap.add(noUuid);
            dragons.put("DragonMap", dragonMap);
            check("dragon positions without a UUID save", saves(() -> new com.github.alexthe666.iceandfire.world.DragonPosWorldData().load(dragons).save(new CompoundTag(), level.registryAccess())), dragons);
            CompoundTag hiveTag = new CompoundTag();
            net.minecraft.nbt.ListTag members = new net.minecraft.nbt.ListTag();
            members.add(new CompoundTag());
            hiveTag.put("HiveMembers", members);
            var hiveId = new java.util.concurrent.atomic.AtomicReference<UUID>();
            boolean hiveSaves = saves(() -> {
                var loadedHive = com.github.alexthe666.iceandfire.entity.util.MyrmexHive.fromNBT(hiveTag);
                hiveId.set(loadedHive.hiveUUID);
                loadedHive.toNBT();
            });
            check("hive without UUIDs saves", hiveSaves && hiveId.get() != null, "hive " + hiveId.get());

            // hive: the wander radius is saved (read as a UUID, never loaded)
            var wander = new com.github.alexthe666.iceandfire.entity.util.MyrmexHive();
            wander.setWanderRadius(30);
            int wanderLoaded = com.github.alexthe666.iceandfire.entity.util.MyrmexHive.fromNBT(wander.toNBT()).getWanderRadius();
            check("hive wander radius saved", wanderLoaded == 30, wanderLoaded);

            // staff edits of a hive: one room per edit (a client could send thousands, merged on the main thread)
            player.setPos(base.getX() + 0.5, y, base.getZ() + 0.5);
            var real = new com.github.alexthe666.iceandfire.entity.util.MyrmexHive();
            int many = applyRooms(real, player, base, 1000);
            check("hive edit with a thousand rooms refused", many == 0, many + " food rooms");
            int one = applyRooms(real, player, base, 1);
            check("hive edit with one room applied", one == 1, one + " food rooms");

            // pathfinding: the configured number of threads (a pool with an unbounded queue never grew past one)
            int threads = com.github.alexthe666.iceandfire.pathfinding.raycoms.Pathfinding.getExecutor().getCorePoolSize();
            int expected = Math.max(1, Math.min(com.github.alexthe666.iceandfire.IafConfig.dragonPathfindingThreads, Runtime.getRuntime().availableProcessors()));
            check("pathfinding threads", threads == expected, threads + " of " + expected);

            auditSecond(level, player, base, y, made);
        } finally {
            made.forEach(Entity::discard);
            level.removeBlock(base.offset(3, 1, 0), false);
        }
    }

    /**
     * The second part of the audit: riders, chains and other players' pets, the hive packet, the fear of animals, chained
     * dragons, the crystal summon and the world data. Each check failed on the code before its fix.
     */
    private static void auditSecond(ServerLevel level, net.minecraft.server.level.ServerPlayer player, BlockPos base, int y, List<Entity> made) {
        MinecraftServer server = level.getServer();
        var other = new net.minecraft.server.level.ServerPlayer(server, level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "iaf_selftest_other"),
            net.minecraft.server.level.ClientInformation.createDefault());
        player.setPos(base.getX() + 0.5, y, base.getZ() + 0.5);
        other.setPos(base.getX() + 2.5, y, base.getZ() + 0.5);

        // chained dragons: only a dragon with a chain is chained, and asking makes no mod data (isEmpty() was inverted)
        EntityDragonBase dragon = IafEntityRegistry.FIRE_DRAGON.get().create(level);
        dragon.setPos(base.getX() + 0.5, y, base.getZ() - 5.5);
        level.addFreshEntity(dragon);
        made.add(dragon);
        boolean hadData = EntityDataProvider.getExisting(dragon).isPresent();
        boolean freeChained = dragon.isChained();
        boolean askingMadeData = !hadData && EntityDataProvider.getExisting(dragon).isPresent();
        EntityDataProvider.getCapability(dragon).orElseThrow().chainData.attachChain(player);
        boolean tiedChained = dragon.isChained();
        EntityDataProvider.getCapability(dragon).orElseThrow().chainData.clearChains();
        check("only a chained dragon is chained", !freeChained && tiedChained && !askingMadeData, "free " + freeChained + ", chained " + tiedChained + ", data made by asking " + askingMadeData);

        // a baby dragon rides its owner's shoulder on the server (1.21.1 lets any mob ride a player: no mixin as on 1.21.11+,
        // so no check that other mobs may not)
        dragon.setTame(true, false);
        dragon.setOwnerUUID(player.getUUID());
        boolean seated = dragon.startRiding(player, true) && dragon.getVehicle() == player;
        check("a baby dragon rides its owner's shoulder", seated, "dragon " + seated);

        // a client may get off but not mount (a forced mount went past saddles, the passenger limit and walls)
        dev.vladeezyy.iceandfire.platform.PacketContext fromClient = new dev.vladeezyy.iceandfire.platform.PacketContext() {
            @Override
            public net.minecraft.world.entity.player.Player player() {
                return player;
            }

            @Override
            public void enqueueWork(Runnable work) {
                work.run();
            }

            @Override
            public net.minecraft.network.protocol.PacketFlow flow() {
                return net.minecraft.network.protocol.PacketFlow.SERVERBOUND;
            }
        };
        com.github.alexthe666.iceandfire.message.MessageStartRidingMob.Handler.handle(new com.github.alexthe666.iceandfire.message.MessageStartRidingMob(dragon.getId(), false, true), fromClient);
        boolean gotOff = dragon.getVehicle() == null;
        dragon.stopRiding();
        com.github.alexthe666.iceandfire.message.MessageStartRidingMob.Handler.handle(new com.github.alexthe666.iceandfire.message.MessageStartRidingMob(dragon.getId(), true, false), fromClient);
        boolean mounted = player.getVehicle() != null;
        player.stopRiding();
        check("a client may get off but not mount", gotOff && !mounted, "got off " + gotOff + ", mounted " + mounted);

        // the rider's position from a client: once a tick, a short step, no walls (10 blocks a packet with no rate limit
        // walked riders through walls); the death worm still passes through sand
        BlockPos stand = base.offset(12, 0, -5);
        var rider = EntityType.PIG.create(level);
        rider.setPos(stand.getX() + 0.5, y, stand.getZ() + 0.5);
        boolean far = control(rider, 3).isNear(rider);
        boolean near = control(rider, 0.5).isNear(rider);
        boolean twice = control(rider, 0.4).isNear(rider);
        var walled = EntityType.PIG.create(level);
        walled.setPos(stand.getX() + 0.5, y, stand.getZ() + 3.5);
        level.setBlock(stand.offset(1, 0, 3), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
        boolean intoWall = control(walled, 0.8).isNear(walled);
        level.removeBlock(stand.offset(1, 0, 3), false);
        var worm = IafEntityRegistry.DEATH_WORM.get().create(level);
        worm.setPos(stand.getX() + 0.5, y, stand.getZ() + 6.5);
        level.setBlock(stand.offset(1, 0, 6), net.minecraft.world.level.block.Blocks.SAND.defaultBlockState(), 2);
        boolean intoSand = control(worm, 0.8).isNear(worm);
        level.removeBlock(stand.offset(1, 0, 6), false);
        check("rider position from a client", !far && near && !twice && !intoWall && intoSand,
            "3 blocks " + far + ", half a block " + near + ", again this tick " + twice + ", into a wall " + intoWall + ", worm into sand " + intoSand);

        // chains: not on players nor on other players' pets; a click at a wall gives the mobs around no mod data
        var foreignPet = EntityType.WOLF.create(level);
        foreignPet.setTame(true, false);
        foreignPet.setOwnerUUID(UUID.randomUUID());
        foreignPet.setPos(base.getX() + 6.5, y + 1, base.getZ() + 0.5);
        level.addFreshEntity(foreignPet);
        made.add(foreignPet);
        var ownPet = EntityType.WOLF.create(level);
        ownPet.setTame(true, false);
        ownPet.setOwnerUUID(player.getUUID());
        ownPet.setPos(base.getX() + 0.5, y, base.getZ() + 3.5);
        var chain = IafItemRegistry.CHAIN.get();
        boolean onPlayer = chain.interactLivingEntity(new ItemStack(chain), player, other, net.minecraft.world.InteractionHand.MAIN_HAND) != net.minecraft.world.InteractionResult.PASS
            || chainedTo(other, player);
        boolean onForeignPet = chain.interactLivingEntity(new ItemStack(chain), player, foreignPet, net.minecraft.world.InteractionHand.MAIN_HAND) != net.minecraft.world.InteractionResult.PASS
            || chainedTo(foreignPet, player);
        chain.interactLivingEntity(new ItemStack(chain), player, ownPet, net.minecraft.world.InteractionHand.MAIN_HAND);
        boolean onOwnPet = chainedTo(ownPet, player);
        EntityDataProvider.getExisting(ownPet).ifPresent(data -> data.chainData.clearChains());
        var bystander = EntityType.COW.create(level);
        bystander.setPos(base.getX() - 3.5, y, base.getZ() + 0.5);
        level.addFreshEntity(bystander);
        made.add(bystander);
        com.github.alexthe666.iceandfire.item.ItemChain.attachToFence(player, level, base.offset(-1, 0, 0));
        boolean bystanderData = EntityDataProvider.getExisting(bystander).isPresent();
        check("chains not on players or others' pets", !onPlayer && !onForeignPet && onOwnPet && !bystanderData,
            "player " + onPlayer + ", other's pet " + onForeignPet + ", own pet " + onOwnPet + ", wall click made data " + bystanderData);
        ChainTest.clicks(level, player, base, y, made);

        // gorgon head and cockatrice scepter leave other players' pets alone (no damage, so no PvP or claim rule saw them)
        player.setPos(base.getX() + 0.5, y, base.getZ() + 0.5);
        player.setYRot(-90);
        player.setYHeadRot(-90);
        player.setXRot(0);
        IafItemRegistry.GORGON_HEAD.get().releaseUsing(new ItemStack(IafItemRegistry.GORGON_HEAD.get()), level, player, 0);
        List<com.github.alexthe666.iceandfire.entity.EntityStoneStatue> statues = level.getEntitiesOfClass(com.github.alexthe666.iceandfire.entity.EntityStoneStatue.class,
            new net.minecraft.world.phys.AABB(base).inflate(10));
        made.addAll(statues);
        boolean petStone = foreignPet.isRemoved() || !statues.isEmpty();
        boolean scepterPet = com.github.alexthe666.iceandfire.entity.util.IafAttackRules.mayHarm(player, foreignPet);
        boolean scepterCow = com.github.alexthe666.iceandfire.entity.util.IafAttackRules.mayHarm(player, bystander);
        check("gorgon head and scepter spare others' pets", !petStone && !scepterPet && scepterCow, "pet to stone " + petStone + ", scepter on the pet " + scepterPet + ", on a cow " + scepterCow);

        // the deathworm gauntlet and the cockatrice scepter keep no use state in the item (shared by all players)
        List<String> shared = new ArrayList<>();
        for (Class<?> item : List.of(com.github.alexthe666.iceandfire.item.ItemDeathwormGauntlet.class, com.github.alexthe666.iceandfire.item.ItemCockatriceScepter.class)) {
            for (java.lang.reflect.Field field : item.getDeclaredFields()) {
                if (!java.lang.reflect.Modifier.isStatic(field.getModifiers()) && !java.lang.reflect.Modifier.isFinal(field.getModifiers())) {
                    shared.add(item.getSimpleName() + "." + field.getName());
                }
            }
        }
        check("gauntlet and scepter keep no use state in the item", shared.isEmpty(), shared);

        // hive packet: past the quota the server sends nothing and a client's tag fails the decode (2 MiB were parsed and
        // merged on the main thread)
        CompoundTag huge = new CompoundTag();
        net.minecraft.nbt.ListTag rooms = new net.minecraft.nbt.ListTag();
        for (int i = 0; i < 3000; i++) {
            CompoundTag room = new CompoundTag();
            room.putInt("X", i);
            room.putInt("Y", 0);
            room.putInt("Z", 0);
            rooms.add(room);
        }
        huge.put("FoodRooms", rooms);
        int hugeSize = huge.sizeInBytes();
        var sent = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        com.github.alexthe666.iceandfire.message.MessageGetMyrmexHive.write(new com.github.alexthe666.iceandfire.message.MessageGetMyrmexHive(huge), sent);
        boolean dropped = com.github.alexthe666.iceandfire.message.MessageGetMyrmexHive.read(sent).hive == null;
        var forged = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        forged.writeNbt(huge);
        boolean refused;
        try {
            com.github.alexthe666.iceandfire.message.MessageGetMyrmexHive.read(forged);
            refused = false;
        } catch (RuntimeException e) {
            refused = true;
        }
        var normal = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        com.github.alexthe666.iceandfire.message.MessageGetMyrmexHive.write(new com.github.alexthe666.iceandfire.message.MessageGetMyrmexHive(new com.github.alexthe666.iceandfire.entity.util.MyrmexHive().toNBT()), normal);
        boolean passed = com.github.alexthe666.iceandfire.message.MessageGetMyrmexHive.read(normal).hive != null;
        // between the quota and vanilla's 2 MiB: the old code took it
        boolean sized = hugeSize > 256 * 1024 && hugeSize < 2 * 1024 * 1024;
        check("hive packet quota", sized && dropped && refused && passed, "tag " + hugeSize + " bytes, not sent " + dropped + ", refused " + refused + ", normal hive passed " + passed);

        // animals look for feared mobs about once a second (every other tick they walked all living entities of 60x6x60).
        // The search is counted by the feared-mob filter it runs (the flight after it needs a random spot: not tested here)
        var cow = EntityType.COW.create(level);
        cow.setPos(8.5, y, -164.5);
        level.addFreshEntity(cow);
        made.add(cow);
        var feared = EntityType.PIG.create(level);
        feared.setPos(11.5, y, -164.5);
        level.addFreshEntity(feared);
        made.add(feared);
        int[] asked = {0};
        var fear = new com.github.alexthe666.iceandfire.entity.ai.VillagerAIFearUntamed(cow, net.minecraft.world.entity.LivingEntity.class, 30, 1.0D, 0.5D, e -> {
            asked[0]++;
            return e == feared;
        });
        fear.canUse();
        int first = asked[0];
        fear.canUse();
        int again = asked[0] - first;
        check("animals look for feared mobs once a second", first > 0 && again == 0, "searched " + first + ", again in the same tick " + again);

        // crystal summon: queued for after the tick, not run inside onTrackingStart (moving the dragon there threw a CME
        // while the level walked an entity section)
        EntityDragonBase summoned = IafEntityRegistry.FIRE_DRAGON.get().create(level);
        summoned.setPos(base.getX() + 0.5, y, base.getZ() - 10.5);
        level.addFreshEntity(summoned);
        made.add(summoned);
        // a dead summoner: the queued summon then only logs (a test player has no connection for the messages)
        other.setHealth(0);
        var crystal = (com.github.alexthe666.iceandfire.item.ItemSummoningCrystal) IafItemRegistry.SUMMONING_CRYSTAL_FIRE.get();
        com.github.alexthe666.iceandfire.item.ItemSummoningCrystal.DELAYED_SUMMONS.put(summoned.getUUID(), new com.github.alexthe666.iceandfire.item.ItemSummoningCrystal.PendingSummon(crystal,
            summoned.getUUID(), base.offset(4, 0, -10), 0, other, net.minecraft.world.InteractionHand.MAIN_HAND, level, summoned.blockPosition(), new ItemStack(crystal), level.getGameTime()));
        int queued = server.getPendingTasksCount();
        summoned.onAddedToServerLevel();
        boolean waiting = server.getPendingTasksCount() == queued + 1 && !com.github.alexthe666.iceandfire.item.ItemSummoningCrystal.DELAYED_SUMMONS.containsKey(summoned.getUUID());
        com.github.alexthe666.iceandfire.item.ItemSummoningCrystal.DELAYED_SUMMONS.remove(summoned.getUUID());
        check("a crystal summon waits for the next tick", waiting, "tasks " + queued + " -> " + server.getPendingTasksCount());

        // world data: each dimension keeps its own structures (a static list carried world A's into world B), and a check
        // that adds nothing leaves the data clean (every autosave rewrote all entries)
        ServerLevel nether = server.getLevel(net.minecraft.world.level.Level.NETHER);
        var overworldData = com.github.alexthe666.iceandfire.world.IafWorldData.get(level);
        var netherData = nether == null ? null : com.github.alexthe666.iceandfire.world.IafWorldData.get(nether);
        boolean separate = netherData != null && netherData != overworldData;
        if (separate) {
            netherData.check(com.github.alexthe666.iceandfire.world.IafWorldData.FeatureType.OCEAN, new BlockPos(900_000, 64, 900_000), "selftest_dim");
        }
        // as the autosave: encode, then mark clean
        separate &= !overworldData.save(new CompoundTag(), level.registryAccess()).toString().contains("selftest_dim");
        overworldData.setDirty(false);
        com.github.alexthe666.iceandfire.world.IafWorldData.get(level);
        boolean clean = !overworldData.isDirty();
        check("world data per dimension, clean after a read", separate && clean, "own nether data " + separate + ", clean after get " + clean);

        auditThird(level, y, made);
    }

    /** Searches that read fewer blocks and entities: worms, wild dragons, myrmex goals and the hive aggressors. */
    private static void auditThird(ServerLevel level, int y, List<Entity> made) {
        // in the forced chunks x 0..31, z -176..-145, away from the other checks
        BlockPos at = new BlockPos(20, y, -170);

        // death worm: random probes find the sand, and a tame worm's far home loads no chunk (the cube around it did)
        BlockPos sandFloor = at.below(2);
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                level.setBlock(sandFloor.offset(dx, 0, dz), net.minecraft.world.level.block.Blocks.SAND.defaultBlockState(), 2);
            }
        }
        try {
            var worm = IafEntityRegistry.DEATH_WORM.get().create(level);
            worm.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            var find = new com.github.alexthe666.iceandfire.entity.ai.DeathWormAIFindSandTarget(worm, 8);
            int hits = 0;
            boolean allSand = true;
            for (int i = 0; i < 10; i++) {
                BlockPos sand = find.findSandTarget();
                if (sand != null) {
                    hits++;
                    allSand &= level.getBlockState(sand).is(net.minecraft.tags.BlockTags.SAND) && sand.distManhattan(at) <= 24;
                }
            }
            var tame = IafEntityRegistry.DEATH_WORM.get().create(level);
            tame.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            tame.setTame(true, false);
            BlockPos farHome = new BlockPos(300_000, 64, 300_000);
            tame.setWormHome(farHome);
            BlockPos farSand = new com.github.alexthe666.iceandfire.entity.ai.DeathWormAIFindSandTarget(tame, 8).findSandTarget();
            boolean farLoaded = level.getChunkSource().getChunkNow(farHome.getX() >> 4, farHome.getZ() >> 4) != null;
            check("death worm finds sand by probes, loads no chunk", hits > 0 && allSand && farSand == null && !farLoaded,
                hits + " of 10 found, all sand " + allSand + ", far home " + farSand + ", far chunk loaded " + farLoaded);
        } finally {
            for (int dx = -8; dx <= 8; dx++) {
                for (int dz = -8; dz <= 8; dz++) {
                    level.setBlock(sandFloor.offset(dx, 0, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }

        // wild dragon on the ground: a mob 50 blocks below is not searched (the box was the whole follow range high), a
        // mob nearby still is
        EntityDragonBase dragon = IafEntityRegistry.FIRE_DRAGON.get().create(level);
        dragon.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        level.addFreshEntity(dragon);
        made.add(dragon);
        var below = EntityType.PIG.create(level);
        below.setPos(at.getX() + 2.5, at.getY() - 50, at.getZ() + 0.5);
        level.addFreshEntity(below);
        made.add(below);
        var near = EntityType.PIG.create(level);
        var goal = new com.github.alexthe666.iceandfire.entity.ai.DragonAITargetNonTamed<net.minecraft.world.entity.LivingEntity>(dragon, net.minecraft.world.entity.LivingEntity.class, false, e -> e == below || e == near) {
            net.minecraft.world.entity.LivingEntity search() {
                this.target = null;
                this.findTarget();
                return this.target;
            }
        };
        var deep = goal.search();
        near.setPos(at.getX() + 4.5, at.getY() - 6, at.getZ() + 0.5);
        level.addFreshEntity(near);
        made.add(near);
        var close = goal.search();
        check("wild dragon searches mobs 32 blocks up and down", deep == null && close == near, "below " + deep + ", near " + close + ", entity ticking " + level.isPositionEntityTicking(at));

        // myrmex: a target in an unloaded chunk is used as it is (grounding it loaded the chunk on the server thread)
        var worker = IafEntityRegistry.MYRMEX_WORKER.get().create(level);
        worker.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        BlockPos farRoom = new BlockPos(-300_000, 40, 300_000);
        boolean asIs = worker.groundedPos(farRoom).equals(farRoom);
        boolean roomLoaded = level.getChunkSource().getChunkNow(farRoom.getX() >> 4, farRoom.getZ() >> 4) != null;
        check("myrmex goals load no chunk for a far room", asIs && !roomLoaded, "kept " + asIs + ", chunk loaded " + roomLoaded);

        // hive aggressors: distinct attackers are capped (every member reads the list every other tick)
        var hive = new com.github.alexthe666.iceandfire.entity.util.MyrmexHive();
        for (int i = 0; i < 100; i++) {
            hive.addOrRenewAgressor(EntityType.PIG.create(level), 1);
        }
        int aggressors;
        try {
            var field = com.github.alexthe666.iceandfire.entity.util.MyrmexHive.class.getDeclaredField("villageAgressors");
            field.setAccessible(true);
            aggressors = ((List<?>) field.get(hive)).size();
        } catch (ReflectiveOperationException e) {
            aggressors = -1;
        }
        check("hive aggressors capped", aggressors > 0 && aggressors <= 64, aggressors + " of 100 remembered");
    }

    private static com.github.alexthe666.iceandfire.message.MessageDragonControl control(Entity rider, double dx) {
        return new com.github.alexthe666.iceandfire.message.MessageDragonControl(rider.getId(), (byte) 0, rider.getX() + dx, rider.getY(), rider.getZ());
    }

    private static boolean chainedTo(Entity mob, Entity holder) {
        return EntityDataProvider.getExisting(mob).map(data -> data.chainData.isChainedTo(holder)).orElse(false);
    }

    private static boolean saves(Runnable save) {
        try {
            save.run();
            return true;
        } catch (RuntimeException e) {
            IceAndFire.LOGGER.error("[selftest] save failed", e);
            return false;
        }
    }

    /** A staff edit of the hive from the client that adds {@code count} food rooms near the player; returns its food rooms (all rooms count the center too). */
    private static int applyRooms(com.github.alexthe666.iceandfire.entity.util.MyrmexHive real, net.minecraft.world.entity.player.Player player, BlockPos base, int count) {
        CompoundTag edit = real.toNBT();
        net.minecraft.nbt.ListTag rooms = new net.minecraft.nbt.ListTag();
        for (int i = 0; i < count; i++) {
            CompoundTag room = new CompoundTag();
            room.putInt("X", base.getX() + i % 10);
            room.putInt("Y", base.getY() - 2 - i / 100);
            room.putInt("Z", base.getZ() + (i / 10) % 10);
            rooms.add(room);
        }
        edit.put("FoodRooms", rooms);
        real.applyStaffEdits(com.github.alexthe666.iceandfire.entity.util.MyrmexHive.fromNBT(edit), player);
        return real.getRooms(com.github.alexthe666.iceandfire.world.gen.WorldGenMyrmexHive.RoomType.FOOD).size();
    }

    /** Hives and the separation of dangerous structures are written by the worldgen threads, read and saved by the server thread. */
    private static void worldDataThreads(ServerLevel level) {
        var data = com.github.alexthe666.iceandfire.world.IafWorldData.get(level);
        var hives = com.github.alexthe666.iceandfire.world.MyrmexWorldData.get(level);
        int before = hives.getHivelist().size();
        List<Throwable> errors = java.util.Collections.synchronizedList(new ArrayList<>());
        List<com.github.alexthe666.iceandfire.entity.util.MyrmexHive> added = java.util.Collections.synchronizedList(new ArrayList<>());
        var pool = java.util.concurrent.Executors.newFixedThreadPool(4);
        for (int t = 0; t < 4; t++) {
            final int thread = t;
            pool.execute(() -> {
                try {
                    for (int i = 0; i < 1500; i++) {
                        // far away: the structures of this world do not depend on these entries
                        data.check(com.github.alexthe666.iceandfire.world.IafWorldData.FeatureType.OCEAN, new BlockPos(29_000_000, 0, 29_000_000), "selftest_" + thread + "_" + i);
                        if (i % 15 == 0) {
                            var hive = new com.github.alexthe666.iceandfire.entity.util.MyrmexHive(level, new BlockPos(29_000_000, 0, i), 100);
                            added.add(hive);
                            com.github.alexthe666.iceandfire.world.MyrmexWorldData.addHive(level, hive);
                        }
                    }
                } catch (Throwable e) {
                    errors.add(e);
                }
            });
        }
        pool.shutdown();
        long deadline = System.nanoTime() + 30_000_000_000L;
        while (!pool.isTerminated() && System.nanoTime() < deadline) {
            try {
                data.save(new CompoundTag(), level.registryAccess());
                hives.getNearestHive(BlockPos.ZERO, 1);
                // as often as an autosave would dare: a save in a loop keeps the lock from the threads
                Thread.sleep(2);
            } catch (Throwable e) {
                errors.add(e);
            }
        }
        int count = hives.getHivelist().size();
        hives.getHivelist().removeAll(added);
        check("world data from worldgen threads", pool.isTerminated() && errors.isEmpty() && count == before + 400, "finished " + pool.isTerminated() + ", hives " + before + " + 400 -> " + count + ", errors " + errors.size() + (errors.isEmpty() ? "" : " first " + errors.get(0)));
    }

    /** Right-click with a myrmex staff: a queen without a hive (a spawn egg far from any hive) anywhere in the dimension threw. */
    private static void hiveQueenLookup(ServerLevel level) {
        var lone = IafEntityRegistry.MYRMEX_QUEEN.get().create(level);
        lone.moveTo(hive.getCenter().getX() + 0.5D, hive.getCenter().getY(), hive.getCenter().getZ() + 0.5D, 0, 0);
        level.addFreshEntity(lone);
        try {
            var found = hive.getQueen();
            check("hive finds its queen next to one without a hive", found == queen, found);
        } catch (RuntimeException e) {
            check("hive finds its queen next to one without a hive", false, e);
        } finally {
            lone.discard();
        }
    }

    /** A dragon that is gone for good has no last position: its crystal says so at once instead of loading that chunk for nothing. */
    private static void crystalDragonGone(ServerLevel level) {
        BlockPos top = HIVE_CHUNK.getMiddleBlockPosition(0);
        EntityDragonBase dragon = IafEntityRegistry.FIRE_DRAGON.get().create(level);
        dragon.moveTo(top.getX() + 0.5D, level.getHeight(Heightmap.Types.MOTION_BLOCKING, top.getX(), top.getZ()) + 2, top.getZ() + 0.5D, 0, 0);
        dragon.setCrystalBound(true);
        dragon.setNoAi(true);
        level.addFreshEntity(dragon);
        dragon.discard();
        BlockPos last = com.github.alexthe666.iceandfire.world.DragonPosWorldData.get(level).getDragonPos(dragon.getUUID());
        check("crystal forgets a dragon that is gone", last == null, last);
    }

    private static int crystalWait;
    private static final ChunkPos CRYSTAL_CHUNK = new ChunkPos(510, 510); // inside the generated area (a ticket counts only once the work on the chunk is over), far from the forced chunks

    /** A summon whose dragon never arrives (it moved, or a stale position): the chunk must not stay loaded until the restart. */
    private static void crystalTicketAdd(ServerLevel level) {
        level.getChunk(CRYSTAL_CHUNK.x, CRYSTAL_CHUNK.z);
        level.getChunkSource().addRegionTicket(com.github.alexthe666.iceandfire.item.ItemSummoningCrystal.CHUNK_TICKETS, CRYSTAL_CHUNK, 2, CRYSTAL_CHUNK);
        check("crystal ticket loads the chunk", level.hasChunk(CRYSTAL_CHUNK.x, CRYSTAL_CHUNK.z), CRYSTAL_CHUNK);
    }

    private static void sprint(MinecraftServer server) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "tick sprint 3500");
    }

    private static void crystalTicketExpired(ServerLevel level) {
        check("crystal ticket expires", !level.hasChunk(CRYSTAL_CHUNK.x, CRYSTAL_CHUNK.z), CRYSTAL_CHUNK);
    }

    /** Infinity keeps dragonbone arrows, the macuahuitl disables shields, a hopper takes pixie dust out of a jar */
    private static void checkItemHooks(ServerLevel level, BlockPos pos) {
        var skeleton = EntityType.SKELETON.create(level);
        skeleton.moveTo(pos.getX() + 0.5, pos.getY() + 3, pos.getZ() + 0.5);
        ItemStack bow = new ItemStack(net.minecraft.world.item.Items.BOW);
        ItemStack plainBow = bow.copy();
        bow.enchant(level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.INFINITY), 1);
        int kept = -1;
        int used = -1;
        try {
            java.lang.reflect.Method useAmmo = net.minecraft.world.item.ProjectileWeaponItem.class.getDeclaredMethod("useAmmo", ItemStack.class, ItemStack.class,
                net.minecraft.world.entity.LivingEntity.class, boolean.class);
            useAmmo.setAccessible(true);
            ItemStack arrows = new ItemStack(IafItemRegistry.DRAGONBONE_ARROW.get(), 5);
            useAmmo.invoke(null, bow, arrows, skeleton, false);
            kept = arrows.getCount();
            ItemStack plain = new ItemStack(IafItemRegistry.DRAGONBONE_ARROW.get(), 5);
            useAmmo.invoke(null, plainBow, plain, skeleton, false);
            used = plain.getCount();
        } catch (ReflectiveOperationException e) {
            IceAndFire.LOGGER.error("self-test: useAmmo", e);
        }
        check("Infinity keeps dragonbone arrows", kept == 5 && used == 4, "with Infinity 5 -> " + kept + ", without 5 -> " + used);

        skeleton.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(IafItemRegistry.AMPHITHERE_MACUAHUITL.get()));
        boolean macuahuitl = skeleton.canDisableShield();
        skeleton.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
        boolean sword = skeleton.canDisableShield();
        check("amphithere macuahuitl disables shields", macuahuitl && !sword, "macuahuitl " + macuahuitl + ", iron sword " + sword);

        BlockPos jarPos = pos.above();
        level.setBlock(pos, net.minecraft.world.level.block.Blocks.HOPPER.defaultBlockState(), 2);
        level.setBlock(jarPos, com.github.alexthe666.iceandfire.block.IafBlockRegistry.JAR_PIXIE_0.get().defaultBlockState(), 2);
        boolean took = false;
        boolean emptied = false;
        if (level.getBlockEntity(jarPos) instanceof com.github.alexthe666.iceandfire.entity.tile.TileEntityJar jar
            && level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.HopperBlockEntity hopper) {
            jar.hasProduced = true;
            net.minecraft.world.level.block.entity.HopperBlockEntity.suckInItems(level, hopper);
            for (int i = 0; i < hopper.getContainerSize(); i++) {
                took |= hopper.getItem(i).is(IafItemRegistry.PIXIE_DUST.get());
            }
            emptied = !jar.hasProduced;
            hopper.clearContent();
        }
        level.setBlock(jarPos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
        level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
        check("hopper takes pixie dust out of a jar", took && emptied, "dust in hopper " + took + ", jar emptied " + emptied);
    }

    private static void checkSwitchedOff(ServerLevel level, BlockPos pos) {
        var c = com.github.alexthe666.iceandfire.IafConfig.class;
        String[][] switches = {
            {"generateDragonCaves", "generateDragonDenChance"}, {"generateDragonRoosts", "generateDragonRoostChance"},
            {"generatePixieVillages", "spawnPixiesChance"}, {"generateCyclopsCaves", "spawnCyclopsCaveChance"},
            {"spawnWanderingCyclops", "spawnWanderingCyclopsChance"}, {"generateSirenIslands", "generateSirenChance"},
            {"spawnDeathWorms", "deathWormSpawnRate"}, {"spawnStymphalianBirds", "stymphalianBirdSpawnChance"},
            {"generateMyrmexColonies", "myrmexColonyGenChance"}, {"spawnSeaSerpents", "seaSerpentSpawnChance"},
            {"spawnHippocampi", "hippocampusSpawnChance"}, {"generateHydraCaves", "generateHydraChance"}};
        Class<?>[] features = {
            com.github.alexthe666.iceandfire.world.gen.WorldGenDragonCave.class, com.github.alexthe666.iceandfire.world.gen.WorldGenDragonRoosts.class,
            com.github.alexthe666.iceandfire.world.gen.WorldGenPixieVillage.class, com.github.alexthe666.iceandfire.world.gen.WorldGenCyclopsCave.class,
            com.github.alexthe666.iceandfire.world.feature.SpawnWanderingCyclops.class, com.github.alexthe666.iceandfire.world.gen.WorldGenSirenIsland.class,
            com.github.alexthe666.iceandfire.world.feature.SpawnDeathWorm.class, com.github.alexthe666.iceandfire.world.feature.SpawnStymphalianBird.class,
            com.github.alexthe666.iceandfire.world.gen.WorldGenMyrmexHive.class, com.github.alexthe666.iceandfire.world.feature.SpawnSeaSerpent.class,
            com.github.alexthe666.iceandfire.world.feature.SpawnHippocampus.class, com.github.alexthe666.iceandfire.world.gen.WorldGenHydraCave.class};
        int[] chances = new int[switches.length];
        List<String> placed = new ArrayList<>();
        java.util.Set<Class<?>> seen = new java.util.HashSet<>();
        int entitiesBefore = level.getEntitiesOfClass(Entity.class, new net.minecraft.world.phys.AABB(pos).inflate(48)).size();
        try {
            for (int i = 0; i < switches.length; i++) {
                c.getField(switches[i][0]).setBoolean(null, false);
                chances[i] = c.getField(switches[i][1]).getInt(null);
                c.getField(switches[i][1]).setInt(null, 1);
            }
            for (var feature : net.minecraft.core.registries.BuiltInRegistries.FEATURE) {
                for (Class<?> type : features) {
                    if (type.isInstance(feature)) {
                        seen.add(type);
                        @SuppressWarnings("unchecked")
                        var f = (net.minecraft.world.level.levelgen.feature.Feature<net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration>) feature;
                        boolean did = f.place(new net.minecraft.world.level.levelgen.feature.FeaturePlaceContext<>(java.util.Optional.empty(), level,
                            level.getChunkSource().getGenerator(), net.minecraft.util.RandomSource.create(1), pos,
                            net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration.INSTANCE));
                        if (did) {
                            placed.add(net.minecraft.core.registries.BuiltInRegistries.FEATURE.getKey(feature).toString());
                        }
                    }
                }
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            placed.add(e.toString());
        } finally {
            try {
                for (int i = 0; i < switches.length; i++) {
                    c.getField(switches[i][0]).setBoolean(null, true);
                    c.getField(switches[i][1]).setInt(null, chances[i]);
                }
            } catch (ReflectiveOperationException e) {
                placed.add("restore: " + e);
            }
        }
        int entitiesAfter = level.getEntitiesOfClass(Entity.class, new net.minecraft.world.phys.AABB(pos).inflate(48)).size();
        check("switched-off creatures and structures place nothing", placed.isEmpty() && seen.size() == features.length && entitiesAfter == entitiesBefore,
            "features of " + seen.size() + "/" + features.length + " kinds, placed " + placed + ", entities " + entitiesBefore + " -> " + entitiesAfter);
    }

    private static void checkSpawned(ServerLevel level) {
        // 200 ticks of AI, pathfinding and multipart updates went by without crashing the server
        long alive = SPAWNED.stream().filter(Entity::isAlive).count();
        long mobs = SPAWNED.stream().filter(e -> e instanceof Mob).count();
        check("entities ticked 200 ticks", alive > 0, alive + " alive of " + SPAWNED.size() + " (" + mobs + " mobs)");
        long dragons = SPAWNED.stream().filter(e -> e instanceof EntityDragonBase && e.isAlive()).count();
        // a dragon gone: which one and what got it (once 2 of 3 on 26.1.2 NeoForge with nothing in the log)
        String gone = SPAWNED.stream().filter(e -> e instanceof EntityDragonBase && !e.isAlive()).map(e -> {
            net.minecraft.world.damagesource.DamageSource last = ((EntityDragonBase) e).getLastDamageSource();
            return e.getClass().getSimpleName() + " removed " + e.getRemovalReason() + " health " + ((EntityDragonBase) e).getHealth()
                + " last damage " + (last == null ? "none" : last.getMsgId() + " by " + (last.getEntity() == null ? "-" : last.getEntity().getClass().getSimpleName()));
        }).collect(java.util.stream.Collectors.joining("; "));
        // every mob of the mod stands side by side here: a dragon that lost a fight is not one that died or vanished by itself
        long fallen = SPAWNED.stream().filter(e -> e instanceof EntityDragonBase dragon && dragon.getRemovalReason() == Entity.RemovalReason.KILLED
            && dragon.getLastDamageSource() != null && dragon.getLastDamageSource().getEntity() instanceof Mob killer && killer != dragon).count();
        check("dragons alive", dragons + fallen == 3, dragons + (gone.isEmpty() ? "" : " (" + gone + ")"));

        // Entity data attachment survives saving (frozen state)
        Zombie zombie = EntityType.ZOMBIE.create(level);
        zombie.moveTo(0, 100, 0);
        EntityDataProvider.getCapability(zombie).ifPresent(data -> data.frozenData.setFrozen(zombie, 120));
        CompoundTag saved = zombie.saveWithoutId(new CompoundTag());
        Zombie loaded = EntityType.ZOMBIE.create(level);
        loaded.load(saved);
        int frozen = EntityDataProvider.getCapability(loaded).map(data -> data.frozenData.frozenTicks).orElse(-1);
        check("entity data saved", frozen == 120, frozen);

        // Every creature dies once: death events, drops and loot tables (a null loot table crashes 1.21)
        List<String> deathFailed = new ArrayList<>();
        for (Entity entity : SPAWNED) {
            if (entity instanceof net.minecraft.world.entity.LivingEntity living && living.isAlive()) {
                try {
                    living.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
                } catch (Throwable throwable) {
                    deathFailed.add(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath() + ": " + throwable);
                    IceAndFire.LOGGER.error("[selftest] death of {}", entity, throwable);
                }
            }
        }
        check("every creature can die", deathFailed.isEmpty(), deathFailed);

        SPAWNED.forEach(e -> level.setChunkForced(e.chunkPosition().x, e.chunkPosition().z, false));
        SPAWNED.forEach(Entity::discard);
        SPAWNED.clear();
    }

    private static void items(ServerLevel level) {
        // An item of a 1.20.1 world: the world upgrade moves its NBT into minecraft:custom_data with the same keys
        ItemStack statue = new ItemStack(IafItemRegistry.STONE_STATUE.get());
        CompoundTag old = new CompoundTag();
        old.putBoolean("IAFStoneStatuePlayerEntity", false);
        old.putString("IAFStoneStatueEntityID", "minecraft:zombie");
        statue.set(DataComponents.CUSTOM_DATA, CustomData.of(old));
        check("old item data readable", "minecraft:zombie".equals(ItemNbt.view(statue).getString("IAFStoneStatueEntityID")), ItemNbt.view(statue));

        ItemNbt.update(statue, tag -> tag.putInt("Test", 3));
        check("item data update", ItemNbt.view(statue).getInt("Test") == 3 && ItemNbt.view(statue).contains("IAFStoneStatueEntityID"), ItemNbt.view(statue));

        ItemStack copy = ItemStack.parseOptional(level.registryAccess(), (CompoundTag) statue.save(level.registryAccess()));
        check("item data saved", ItemStack.isSameItemSameComponents(copy, statue), copy);

        // Every tool and armor can be repaired: a repair ingredient made of a tag nobody fills (forge:ingots/silver of
        // 1.20.1) matches nothing
        List<String> noRepair = new ArrayList<>();
        for (net.minecraft.world.item.Item item : BuiltInRegistries.ITEM) {
            if (!BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(IceAndFire.MODID)) {
                continue;
            }
            net.minecraft.world.item.crafting.Ingredient repair = null;
            if (item instanceof net.minecraft.world.item.TieredItem tiered) {
                repair = tiered.getTier().getRepairIngredient();
            } else if (item instanceof net.minecraft.world.item.ArmorItem armor) {
                repair = armor.getMaterial().value().repairIngredient().get();
            }
            if (repair != null && repair != net.minecraft.world.item.crafting.Ingredient.EMPTY && repair.isEmpty()) {
                noRepair.add(BuiltInRegistries.ITEM.getKey(item).getPath());
            }
        }
        check("repair ingredients not empty", noRepair.isEmpty(), noRepair);
    }

    private static final int GEN_RADIUS = 20;
    private static int genIndex = -1;

    /**
     * Real world generation of 40 x 40 chunks far from spawn, 16 chunks per tick: the features of the mod are placed by
     * the biome modifier as in a normal world (placing them in a finished world logs "Unprimed heightmap").
     */
    private static void features(MinecraftServer server, ServerLevel level) {
        genIndex = 0;
    }

    private static final net.minecraft.server.level.TicketType<ChunkPos> GEN_TICKETS =
        net.minecraft.server.level.TicketType.create("iceandfire:selftest_generation", java.util.Comparator.comparingLong(ChunkPos::toLong));
    /** Chunks ordered ahead of the one waited for */
    private static final int GEN_AHEAD = 48;
    private static final long GEN_LIMIT_NANOS = 420_000_000_000L;
    private static int genOrdered;
    private static long genStart;

    private static ChunkPos genChunk(int index) {
        int side = GEN_RADIUS * 2;
        return new ChunkPos(500 + index % side - GEN_RADIUS, 500 + index / side - GEN_RADIUS);
    }

    /**
     * Orders the chunks with tickets and waits for them across ticks. A blocking getChunk held the server thread for the
     * whole surroundings of the first far chunk: over 60 s on a busy machine, and the watchdog stopped the server.
     */
    private static void generateStep(ServerLevel level) {
        int total = GEN_RADIUS * 2 * GEN_RADIUS * 2;
        if (genIndex == 0 && genOrdered == 0) {
            genStart = System.nanoTime();
        }
        for (; genOrdered < total && genOrdered < genIndex + GEN_AHEAD; genOrdered++) {
            ChunkPos pos = genChunk(genOrdered);
            level.getChunkSource().addRegionTicket(GEN_TICKETS, pos, 0, pos);
        }
        while (genIndex < total) {
            ChunkPos pos = genChunk(genIndex);
            if (level.getChunkSource().getChunkNow(pos.x, pos.z) == null) {
                break;
            }
            level.getChunkSource().removeRegionTicket(GEN_TICKETS, pos, 0, pos);
            genIndex++;
            if (genIndex % 200 == 0 || genIndex == 1) {
                // a growing log tells the hang watchdog of the script that the run is alive
                IceAndFire.LOGGER.info("[selftest] generated {} of {} chunks", genIndex, total);
            }
        }
        long nanos = System.nanoTime() - genStart;
        if (genIndex >= total || nanos > GEN_LIMIT_NANOS) {
            check("world generation " + total + " chunks", genIndex >= total, genIndex + " chunks in " + nanos / 1_000_000_000L + " s");
            for (int i = genIndex; i < genOrdered; i++) {
                level.getChunkSource().removeRegionTicket(GEN_TICKETS, genChunk(i), 0, genChunk(i));
            }
            genIndex = -1;
        }
    }

    /** Locates every structure of the mod (this runs their biome checks) and places it there. */
    private static void structures(MinecraftServer server, ServerLevel level) {
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        CommandSourceStack source = server.createCommandSourceStack().withSuppressedOutput().withPermission(4);
        for (String name : List.of("gorgon_temple", "graveyard", "mausoleum")) {
            var holder = registry.getHolderOrThrow(ResourceKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath(IceAndFire.MODID, name)));
            var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, net.minecraft.core.HolderSet.direct(holder), new BlockPos(0, 64, 0), 150, false);
            if (found == null) {
                check("structure " + name + " located", false, "none within 150 chunks");
                continue;
            }
            BlockPos pos = found.getFirst();
            String biome = level.getBiome(pos.atY(level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, pos.getX(), pos.getZ()))).unwrapKey().map(k -> k.location().toString()).orElse("?");
            check("structure " + name + " located", true, pos + " in " + biome);
        }
    }

    /** Inside the area generated by the world generation check: entity ticking right after the ticket. */
    private static final ChunkPos PARTS_CHUNK = new ChunkPos(500, 500);
    private static int partsWait;
    private static final java.util.Map<UUID, String> STATUES = new java.util.LinkedHashMap<>();
    private static UUID partsDragon;
    private static EntityDragonPart movedPart;
    private static EntityDragonPart oldWorldPart;

    private static void partsLoadChunk(ServerLevel level, boolean load) {
        level.setChunkForced(PARTS_CHUNK.x, PARTS_CHUNK.z, load);
    }

    private static List<EntityDragonPart> parts(ServerLevel level, Entity dragon) {
        return level.getEntitiesOfClass(EntityDragonPart.class, dragon.getBoundingBox().inflate(48), part -> part.getParent() == dragon);
    }

    /** An adult dragon in a chunk without players, parts of #5089 / #5360. */
    private static void partsSpawn(ServerLevel level) {
        BlockPos pos = PARTS_CHUNK.getMiddleBlockPosition(0);
        check("parts chunk entity ticking", level.isPositionEntityTicking(pos), PARTS_CHUNK);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) + 2;
        EntityDragonBase dragon = IafEntityRegistry.FIRE_DRAGON.get().create(level);
        dragon.moveTo(pos.getX() + 0.5, y, pos.getZ() + 0.5, 0, 0);
        dragon.setAgeInDays(75);
        dragon.setNoAi(true);
        dragon.setPersistenceRequired();
        level.addFreshEntity(dragon);
        dragon.setCrystalBound(true);
        partsDragon = dragon.getUUID();

        // A part saved with the chunk by 1.20.1: loaded without its owner
        oldWorldPart = IafEntityRegistry.DRAGON_MULTIPART.get().create(level);
        oldWorldPart.moveTo(pos.getX() + 0.5, y, pos.getZ() + 0.5, 0, 0);
        level.addFreshEntity(oldWorldPart);

        // Stone statues saved with the chunk and loaded again (CurseForge report 2026-11-01: a world with statues
        // would not load); a troll's own, a gorgon's victims
        STATUES.clear();
        int k = 0;
        for (EntityType<?> type : List.of(net.minecraft.world.entity.EntityType.ZOMBIE, net.minecraft.world.entity.EntityType.VILLAGER, IafEntityRegistry.TROLL.get(), IafEntityRegistry.GORGON.get())) {
            Entity source = type.create(level);
            source.moveTo(pos.getX() + 0.5 - 6 + k++ * 3, y, pos.getZ() + 4.5, 0, 0);
            com.github.alexthe666.iceandfire.entity.EntityStoneStatue statue = com.github.alexthe666.iceandfire.entity.EntityStoneStatue.buildStatueEntity((net.minecraft.world.entity.LivingEntity) source);
            statue.absMoveTo(source.getX(), source.getY(), source.getZ(), 0, 0);
            level.addFreshEntity(statue);
            STATUES.put(statue.getUUID(), statue.getTrappedEntityTypeString());
        }
    }

    private static void partsAdded(ServerLevel level) {
        Entity dragon = level.getEntity(partsDragon);
        List<EntityDragonPart> parts = dragon == null ? List.of() : parts(level, dragon);
        check("dragon parts added", parts.size() == 10, parts.size());
        check("part of an old world removed", oldWorldPart.isRemoved(), oldWorldPart.getRemovalReason());
        if (!parts.isEmpty()) {
            // Pushed into a section without entity access: before the fix the dragon re-added it every tick
            movedPart = parts.get(0);
            movedPart.setPos(movedPart.getX() + 160, movedPart.getY(), movedPart.getZ());
        }
    }

    private static void partsRestored(ServerLevel level) {
        Entity dragon = level.getEntity(partsDragon);
        boolean back = dragon != null && movedPart != null && level.getEntity(movedPart.getUUID()) == movedPart && movedPart.distanceTo(dragon) < 32;
        check("part in a hidden section comes back", back, movedPart == null ? null : movedPart.position());
    }

    private static void partsUnloaded(ServerLevel level) {
        check("dragon chunk unloaded", level.getEntity(partsDragon) == null, PARTS_CHUNK);
        check("crystal remembers an unloaded dragon", com.github.alexthe666.iceandfire.world.DragonPosWorldData.get(level).getDragonPos(partsDragon) != null, partsDragon);
        check("statues unloaded", STATUES.keySet().stream().allMatch(id -> level.getEntity(id) == null), STATUES.values());
        level.setChunkForced(PARTS_CHUNK.x, PARTS_CHUNK.z, true);
    }

    private static void partsReloaded(ServerLevel level) {
        Entity dragon = level.getEntity(partsDragon);
        List<EntityDragonPart> parts = dragon == null ? List.of() : parts(level, dragon);
        long all = dragon == null ? 0 : level.getEntitiesOfClass(EntityDragonPart.class, dragon.getBoundingBox().inflate(48)).size();
        check("dragon parts after chunk reload", dragon != null && parts.size() == 10 && all == 10, parts.size() + " owned, " + all + " near");
        List<String> statues = new ArrayList<>();
        STATUES.forEach((id, type) -> {
            if (level.getEntity(id) instanceof com.github.alexthe666.iceandfire.entity.EntityStoneStatue statue
                && statue.getTrappedEntityTypeString().equals(type) && !statue.getTrappedTag().isEmpty()) {
                statues.add(type);
            }
        });
        check("statues after chunk reload", statues.size() == STATUES.size(), statues + " of " + STATUES.values());
        level.setChunkForced(PARTS_CHUNK.x, PARTS_CHUNK.z, false);
    }

    /** Hive of #5197: the queen dug a new nest and left her hive whenever she "saw the sky", also through water. */
    private static final ChunkPos HIVE_CHUNK = new ChunkPos(490, 490);
    private static com.github.alexthe666.iceandfire.entity.util.MyrmexHive hive;
    private static com.github.alexthe666.iceandfire.entity.EntityMyrmexQueen queen;
    private static int hivesBefore;

    private static void hiveArea(ServerLevel level, boolean load) {
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                level.setChunkForced(HIVE_CHUNK.x + x, HIVE_CHUNK.z + z, load);
            }
        }
    }

    private static void hivePlace(ServerLevel level) {
        hiveArea(level, true);
        BlockPos top = HIVE_CHUNK.getMiddleBlockPosition(0);
        int surface = level.getHeight(Heightmap.Types.WORLD_SURFACE, top.getX(), top.getZ());
        BlockPos center = new BlockPos(top.getX(), Math.min(surface, level.getSeaLevel()) - 25, top.getZ());
        // Built in a finished world as a queen digs it (small: the surface heightmaps of the world, not of worldgen),
        // the queen placed as the worldgen does
        var gen = new com.github.alexthe666.iceandfire.world.gen.WorldGenMyrmexHive(true, false, net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration.CODEC);
        gen.placeSmallGen(level, level.random, center);
        hive = gen.hive;
        var newQueen = IafEntityRegistry.MYRMEX_QUEEN.get().create(level);
        BlockPos ground = com.github.alexthe666.iceandfire.entity.util.MyrmexHive.getGroundedPos(level, center);
        newQueen.finalizeSpawn(level, level.getCurrentDifficultyAt(ground), MobSpawnType.CHUNK_GENERATION, null);
        newQueen.setHive(hive);
        newQueen.moveTo(ground.getX() + 0.5D, ground.getY() + 1D, ground.getZ() + 0.5D, 0, 0);
        level.addFreshEntity(newQueen);
        hivesBefore = hivesNear(level);
        IceAndFire.LOGGER.info("[selftest] hive at {} (surface {})", center, surface);
    }

    private static com.github.alexthe666.iceandfire.entity.EntityMyrmexQueen findQueen(ServerLevel level) {
        return level.getEntitiesOfClass(com.github.alexthe666.iceandfire.entity.EntityMyrmexQueen.class, new net.minecraft.world.phys.AABB(hive.getCenter()).inflate(64))
            .stream().filter(q -> q.getHive() == hive).findFirst().orElse(null);
    }

    /** Only near the test's hive: the world generates hives of its own meanwhile */
    private static int hivesNear(ServerLevel level) {
        return (int) com.github.alexthe666.iceandfire.world.MyrmexWorldData.get(level).getHivelist().stream()
            .filter(h -> h.getCenter().distSqr(hive.getCenter()) < 100 * 100).count();
    }

    private static String queenState(ServerLevel level) {
        if (queen == null) {
            return "no queen";
        }
        return "alive " + queen.isAlive() + ", own hive " + (queen.getHive() == hive) + ", " + String.format("%.1f", Math.sqrt(queen.distanceToSqr(hive.getCenter().getCenter())))
            + " blocks from the center, hives " + hivesBefore + " -> " + hivesNear(level) + ", sees the sky " + queen.canSeeSky();
    }

    private static void hiveSettled(ServerLevel level) {
        queen = findQueen(level);
        check("myrmex queen in her hive", queen != null && queen.getHive() == hive && queen.distanceToSqr(hive.getCenter().getCenter()) < 20 * 20, queenState(level));
    }

    /** A water entrance: a shaft from the queen up, wider than she is, water to the sea level, open sky above. */
    private static void hiveFlood(ServerLevel level) {
        if (queen == null) {
            return;
        }
        BlockPos base = queen.blockPosition();
        // the water must reach her: a block to the side the shaft's wall holds her down and the check passes by luck
        queen.moveTo(base.getX() + 0.5D, queen.getY(), base.getZ() + 0.5D, 0, 0);
        for (int y = base.getY() + 1; y < level.getMaxBuildHeight(); y++) {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    BlockPos pos = new BlockPos(base.getX() + x, y, base.getZ() + z);
                    boolean water = y >= base.getY() + 5 && y < level.getSeaLevel();
                    level.setBlock(pos, water ? net.minecraft.world.level.block.Blocks.WATER.defaultBlockState() : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        IceAndFire.LOGGER.info("[selftest] water shaft above the queen: {}", queenState(level));
    }

    private static void hiveAfterFlood(ServerLevel level) {
        check("myrmex queen stays in her hive under a water entrance (#5197)", queen != null && queen.isAlive() && queen.getHive() == hive
            && queen.distanceToSqr(hive.getCenter().getCenter()) < 20 * 20 && hivesNear(level) == hivesBefore, queenState(level));
        if (queen != null) {
            BlockPos center = hive.getCenter();
            // as on a mountain above the hive: 90 blocks up, the way home counts only sideways
            int y = Math.max(center.getY() + 90, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, center.getX() + 10, center.getZ()));
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 3; z++) {
                    level.setBlock(center.offset(10 + x, y - center.getY(), z), net.minecraft.world.level.block.Blocks.BEDROCK.defaultBlockState(), 2);
                }
            }
            queen.moveTo(center.getX() + 10.5D, y + 1, center.getZ() + 0.5D, 0, 0);
            IceAndFire.LOGGER.info("[selftest] queen put on the surface: {}", queenState(level));
        }
    }

    /** She came home, although the way to the entrance is often too narrow for her. */
    private static void hiveReturned(ServerLevel level) {
        check("myrmex queen left outside returns to her hive", queen != null && queen.isAlive() && queen.isInHive() && hivesNear(level) == hivesBefore, queenState(level));
        hiveArea(level, false);
    }

    private static void finish(MinecraftServer server) {
        IceAndFire.LOGGER.info("[selftest] DONE ok={} fail={}", ok, fail);
        tick = -1;
        server.halt(false);
    }
}
