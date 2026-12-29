package com.hycolonies.hytale;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.building.BuildingManager;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.farming.FarmerEngine;
import com.hypixel.hytale.assetstore.map.BlockTypeAssetMap;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.chunk.BlockOperations;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import java.util.UUID;

/**
 * Live Hytale 0.8.3 bridge for {@link FarmerEngine}: reads/places real soil and wheat crop blocks,
 * mirrors crop growth states, and walks the farmer NPC with {@link NativeColonistWalker}.
 */
public final class HytaleFarmerBridge implements FarmerEngine.FarmWorldAdapter {

    private final World world;
    private final SettlementBuilder settlementBuilder;
    private final NativeColonistWalker walker;
    private final BuildingManager.BlockReader reader;

    public HytaleFarmerBridge(World world, SettlementBuilder settlementBuilder, NativeColonistWalker walker) {
        this.world = world;
        this.settlementBuilder = settlementBuilder;
        this.walker = walker;
        this.reader = SettlementBuilder.createWorldBlockReader(world);
    }

    private boolean chunkLoaded(int x, int y, int z) {
        if (world == null) {
            return false;
        }
        try {
            Ref<ChunkStore> ref = world.getChunkStore().getChunkSectionReferenceAtBlock(x, y, z);
            return ref != null && ref.isValid();
        } catch (RuntimeException e) {
            return false;
        }
    }

    @Override
    public String getBlockId(int x, int y, int z) {
        if (!chunkLoaded(x, y, z)) {
            return null;
        }
        return reader.getBlockId(x, y, z);
    }

    @Override
    public boolean setBlock(int x, int y, int z, String blockId) {
        if (world == null || blockId == null) {
            return false;
        }
        if ("Empty".equals(blockId)) {
            return settlementBuilder.breakSingleBlock(world, x, y, z);
        }
        try {
            BlockTypeAssetMap<String, BlockType> assetMap = BlockType.getAssetMap();
            if (assetMap == null) {
                return false;
            }
            int idx = assetMap.getIndex(blockId);
            BlockType bt = idx > 0 ? assetMap.getAsset(idx) : null;
            if (bt == null) {
                return false;
            }
            ChunkStore chunkStore = world.getChunkStore();
            Ref<ChunkStore> sectionRef = chunkStore.getChunkSectionReferenceAtBlock(x, y, z);
            if (sectionRef == null || !sectionRef.isValid()) {
                return false;
            }
            return BlockOperations.setBlock(chunkStore, sectionRef, x, y, z, idx, bt, 0, 0, 0);
        } catch (RuntimeException e) {
            return false;
        }
    }

    @Override
    public boolean setBlockState(int x, int y, int z, String state) {
        if (world == null || state == null) {
            return false;
        }
        try {
            ChunkStore chunkStore = world.getChunkStore();
            Ref<ChunkStore> sectionRef = chunkStore.getChunkSectionReferenceAtBlock(x, y, z);
            if (sectionRef == null || !sectionRef.isValid()) {
                return false;
            }
            BlockTypeAssetMap<String, BlockType> assetMap = BlockType.getAssetMap();
            String currentId = reader.getBlockId(x, y, z);
            if (assetMap == null || currentId == null) {
                return false;
            }
            BlockType current = assetMap.getAsset(currentId);
            if (current == null) {
                return false;
            }
            BlockOperations.setBlockInteractionState(chunkStore, sectionRef, x, y, z, current, state, true);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private Ref<EntityStore> refOf(ColonistRecord farmer) {
        if (world == null || farmer == null || farmer.getNpcUuid() == null || farmer.getNpcUuid().isBlank()) {
            return null;
        }
        try {
            Ref<EntityStore> ref = world.getEntityStore().getRefFromUUID(UUID.fromString(farmer.getNpcUuid()));
            return ref != null && ref.isValid() ? ref : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    @Override
    public boolean isFarmerNpcLoaded(ColonySite site, ColonistRecord farmer) {
        return refOf(farmer) != null;
    }

    @Override
    public boolean moveFarmerTo(ColonySite site, ColonistRecord farmer, double x, double y, double z, double reach) {
        if (walker == null || farmer == null || farmer.getNpcUuid() == null) {
            return false;
        }
        return walker.walkTo(site, farmer.getNpcUuid(), x, y, z, reach) == NativeColonistWalker.WalkStatus.ARRIVED;
    }

    @Override
    public void faceAndSwing(ColonySite site, ColonistRecord farmer, int x, int y, int z) {
        Ref<EntityStore> ref = refOf(farmer);
        if (ref == null) {
            return;
        }
        try {
            var store = world.getEntityStore().getStore();
            com.hypixel.hytale.server.core.entity.AnimationUtils.playAnimation(ref,
                    com.hypixel.hytale.protocol.AnimationSlot.Action, "Swing", store);
        } catch (RuntimeException ignored) {
            // best effort
        }
    }
}
