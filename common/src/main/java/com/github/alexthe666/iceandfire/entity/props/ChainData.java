package com.github.alexthe666.iceandfire.entity.props;
import net.minecraft.core.UUIDUtil;

import com.github.alexthe666.iceandfire.entity.EntityChainTie;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class ChainData {
    public @Nullable List<Entity> chainedTo;

    // Chains whose other end is not loaded here yet: by id on the client, by UUID on the server. A knot often stands in
    // another chunk than its mob, which loads later (or, on the client, comes into view later): looked up once, the chain
    // was lost with the world's next start, and not drawn after a walk away and back
    private @Nullable List<Integer> chainedToIds;
    private @Nullable List<UUID> chainedToUUIDs;
    private int lookUpTicks;

    // Fresh data has nothing saved to look up: only deserialize (a save or a sync) leaves ids for the first tick. The port
    // makes the data on first use, so a chain, charm or target set on fresh data was dropped by that first tick (the
    // original gave every mob its data at spawn, long before)
    private boolean isInitialized = true;
    private boolean triggerClientUpdate;

    /** How often the ends not loaded yet are looked up, and for how long on the server (a knot removed meanwhile never comes) */
    private static final int LOOK_UP_INTERVAL = 10;
    private static final int LOOK_UP_TIME = 1200;

    public void tickChain(final LivingEntity entity) {
        if (!isInitialized) {
            chainedTo = null;
            isInitialized = true;
            lookUpTicks = 0;
            triggerClientUpdate |= chainedToUUIDs != null && !entity.level().isClientSide();
        }

        if (chainedToIds != null || chainedToUUIDs != null) {
            if (lookUpTicks++ % LOOK_UP_INTERVAL == 0) {
                lookUp(entity.level());
            }
        }

        if (chainedTo == null) {
            return;
        }

        for (int i = chainedTo.size() - 1; i >= 0; i--) {
            Entity chain = chainedTo.get(i);

            if (chain.isRemoved() && isUnloaded(chain, entity.level())) {
                lookUpLater(chain, entity.level());
                chainedTo.remove(i);
                continue;
            }

            double distance = chain.distanceTo(entity);

            if (distance > 7) {
                double x = (chain.getX() - entity.getX()) / distance;
                double y = (chain.getY() - entity.getY()) / distance;
                double z = (chain.getZ() - entity.getZ()) / distance;
                entity.setDeltaMovement(entity.getDeltaMovement().add(x * Math.abs(x) * 0.4D, y * Math.abs(y) * 0.2D, z * Math.abs(z) * 0.4D));
            }
        }

        if (chainedTo.isEmpty()) {
            chainedTo = null;
        }
    }

    /** Chained to a wall or to the ground, not only to a player or a mob */
    public boolean isTied() {
        if (chainedTo != null) {
            for (int i = 0; i < chainedTo.size(); i++) {
                if (chainedTo.get(i) instanceof EntityChainTie) {
                    return true;
                }
            }
        }

        // still being looked up: a mob does not get away while its knot loads
        return chainedToUUIDs != null;
    }

    public List<Entity> getChainedTo() {
        return Objects.requireNonNullElse(chainedTo, Collections.emptyList());
    }

    public void clearChains() {
        if (chainedTo == null && chainedToUUIDs == null) {
            return;
        }

        chainedTo = null;
        chainedToUUIDs = null;
        triggerClientUpdate = true;
    }

    public void attachChain(final Entity chain) {
        if (chainedTo == null) {
            chainedTo = new ArrayList<>();
        } else if (chainedTo.contains(chain)) {
            return;
        }

        chainedTo.add(chain);
        triggerClientUpdate = true;
    }

    public void removeChain(final Entity chain) {
        if (chainedTo == null) {
            return;
        }

        chainedTo.remove(chain);
        triggerClientUpdate = true;

        if (chainedTo.isEmpty()) {
            chainedTo = null;
        }
    }

    public boolean isChainedTo(final Entity toCheck) {
        if (chainedTo == null || chainedTo.isEmpty()) {
            return false;
        }

        return chainedTo.contains(toCheck);
    }

    public void serialize(final CompoundTag tag) {
        CompoundTag chainedData = new CompoundTag();
        ListTag uuids = new ListTag();

        // also the ones not found yet: a chunk is saved before its mobs ticked too
        if (chainedToUUIDs != null) {
            for (UUID uuid : chainedToUUIDs) {
                uuids.add(new net.minecraft.nbt.IntArrayTag(UUIDUtil.uuidToIntArray(uuid)));
            }

            chainedData.put("chainedToUUIDs", uuids);
        }

        if (chainedTo != null) {
            int[] ids = new int[chainedTo.size()];

            for (int i = 0; i < chainedTo.size(); i++) {
                Entity entity = chainedTo.get(i);

                ids[i] = entity.getId();
                uuids.add(new net.minecraft.nbt.IntArrayTag(UUIDUtil.uuidToIntArray(entity.getUUID())));
            }

            chainedData.putIntArray("chainedToIds", ids);
            chainedData.put("chainedToUUIDs", uuids);
        }

        tag.put("chainedData", chainedData);
    }

    public void deserialize(final CompoundTag tag) {
        CompoundTag chainedData = tag.getCompoundOrEmpty("chainedData");
        int[] loadedChainedToIds = chainedData.getIntArray("chainedToIds").orElse(new int[0]);
        ListTag uuids = chainedData.getListOrEmpty("chainedToUUIDs");

        isInitialized = false;

        if (loadedChainedToIds.length > 0) {
            chainedToIds = new ArrayList<>();

            for (int loadedChainedToId : loadedChainedToIds) {
                chainedToIds.add(loadedChainedToId);
            }
        } else {
            chainedToIds = null;
        }

        if (!uuids.isEmpty()) {
            chainedToUUIDs = new ArrayList<>();

            for (Tag uuid : uuids) {
                chainedToUUIDs.add(UUIDUtil.uuidFromIntArray(((net.minecraft.nbt.IntArrayTag) uuid).getAsIntArray()));
            }
        } else {
            chainedToUUIDs = null;
        }
    }

    public boolean doesClientNeedUpdate() {
        if (triggerClientUpdate) {
            triggerClientUpdate = false;
            return true;
        }

        return false;
    }

    private void lookUp(final Level level) {
        if (level instanceof ServerLevel serverLevel) {
            chainedToIds = null;

            if (chainedToUUIDs == null) {
                return;
            }

            for (int i = chainedToUUIDs.size() - 1; i >= 0; i--) {
                Entity entity = serverLevel.getEntity(chainedToUUIDs.get(i));

                if (entity != null) {
                    chainedToUUIDs.remove(i);
                    // the client gets the new entity ids
                    attachChain(entity);
                }
            }

            if (chainedToUUIDs.isEmpty() || lookUpTicks > LOOK_UP_TIME) {
                chainedToUUIDs = null;
            }
        } else {
            chainedToUUIDs = null;

            if (chainedToIds == null) {
                return;
            }

            for (int i = chainedToIds.size() - 1; i >= 0; i--) {
                Entity entity = level.getEntity(chainedToIds.get(i));

                if (entity != null) {
                    chainedToIds.remove(i);
                    attachChain(entity);
                }
            }

            if (chainedToIds.isEmpty()) {
                chainedToIds = null;
            }
        }
    }

    /** Gone with its chunk (on the client: out of view), not for good */
    private static boolean isUnloaded(final Entity chain, final Level level) {
        return level.isClientSide() || chain.getRemovalReason() == Entity.RemovalReason.UNLOADED_TO_CHUNK;
    }

    private void lookUpLater(final Entity chain, final Level level) {
        lookUpTicks = 1;

        if (level.isClientSide()) {
            if (chainedToIds == null) {
                chainedToIds = new ArrayList<>();
            }

            chainedToIds.add(chain.getId());
        } else {
            if (chainedToUUIDs == null) {
                chainedToUUIDs = new ArrayList<>();
            }

            chainedToUUIDs.add(chain.getUUID());
        }
    }
}
