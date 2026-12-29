package com.hycolonies.hytale;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.building.BuildingManager;
import com.hycolonies.core.building.StoredItemEntry;
import com.hycolonies.core.building.WarehouseStorageService;
import com.hycolonies.core.request.WarehouseChestAccessor;
import com.hypixel.hytale.component.Holder;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.util.ChunkUtil;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.SimpleItemContainer;
import com.hypixel.hytale.server.core.inventory.transaction.ItemStackTransaction;
import com.hypixel.hytale.server.core.modules.block.components.ItemContainerBlock;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.chunk.section.BlockComponentSection;
import com.hypixel.hytale.server.core.universe.world.storage.ChunkStore;
import org.bson.BsonDocument;

import java.util.ArrayList;
import java.util.List;

/**
 * Live Hytale 0.8.3 bridge between {@link WarehouseStorageService} and physical
 * {@link ItemContainerBlock} chest containers in the {@link World}.
 */
public final class HytaleWarehouseChestBridge {

    private HytaleWarehouseChestBridge() {
    }

    /**
     * Reads all items inside a container block at (x, y, z) without clearing it.
     */
    public static BuildingManager.ContainerReader createContainerReader(World world) {
        if (world == null) {
            return BuildingManager.EMPTY_CONTAINER_READER;
        }
        return (x, y, z) -> readContainer(world, x, y, z, false);
    }

    /**
     * Extracts AND clears all items inside a container block at (x, y, z) before breaking it,
     * ensuring nothing inside a player's chest is ever lost.
     */
    public static List<StoredItemEntry> extractAndClearContainer(World world, int x, int y, int z) {
        return readContainer(world, x, y, z, true);
    }

    /**
     * Creates a {@link WarehouseStorageService.ChestDepositSink} that deposits removed items into
     * physical Hytale Warehouse {@link ItemContainerBlock} chests, returning any overflow.
     */
    public static WarehouseStorageService.ChestDepositSink createDepositSink(World world) {
        if (world == null) {
            return null;
        }
        return (site, items) -> depositIntoWorldChests(world, site, items);
    }

    /**
     * Snapshots all items currently inside all physical Warehouse chests in {@code world}.
     */
    public static List<StoredItemEntry> snapshotWorldChests(World world, ColonySite site) {
        List<StoredItemEntry> all = new ArrayList<>();
        if (world == null || site == null) {
            return all;
        }
        for (int[] coord : WarehouseStorageService.getWarehouseChestWorldCoords(site)) {
            all.addAll(readContainer(world, coord[0], coord[1], coord[2], false));
        }
        return all;
    }

    /**
     * Withdraws up to {@code quantity} of {@code itemId} from real physical Warehouse chests.
     * @return actual quantity withdrawn.
     */
    public static int withdrawFromWorldChests(World world, ColonySite site, String itemId, int quantity) {
        if (world == null || site == null || itemId == null || itemId.isBlank() || quantity <= 0) {
            return 0;
        }
        int remaining = quantity;
        int withdrawn = 0;
        for (int[] coord : WarehouseStorageService.getWarehouseChestWorldCoords(site)) {
            if (remaining <= 0) {
                break;
            }
            SimpleItemContainer container = findItemContainer(world, coord[0], coord[1], coord[2]);
            if (container == null) {
                continue;
            }
            try {
                short cap = container.getCapacity();
                for (short s = 0; s < cap && remaining > 0; s++) {
                    ItemStack st = container.getItemStack(s);
                    if (st == null || st.isEmpty()) {
                        continue;
                    }
                    if (itemId.equalsIgnoreCase(st.getItemId())) {
                        int take = Math.min(st.getQuantity(), remaining);
                        int left = st.getQuantity() - take;
                        if (left <= 0) {
                            container.setItemStackForSlot(s, ItemStack.EMPTY);
                        } else {
                            container.setItemStackForSlot(s, new ItemStack(st.getItemId(), left, st.getMetadata()));
                        }
                        remaining -= take;
                        withdrawn += take;
                    }
                }
            } catch (RuntimeException ignored) {
                // Container may be unavailable
            }
        }
        return withdrawn;
    }

    /**
     * Creates a {@link WarehouseChestAccessor} backed by live Hytale Warehouse chests (source of truth near players),
     * falling back cleanly to {@link WarehouseChestAccessor#SIMULATION} if no live chest containers are loaded.
     */
    public static WarehouseChestAccessor createChestAccessor(World world) {
        if (world == null) {
            return WarehouseChestAccessor.SIMULATION;
        }
        return new WarehouseChestAccessor() {
            @Override
            public int countAvailable(ColonySite site, String itemId) {
                List<int[]> coords = WarehouseStorageService.getWarehouseChestWorldCoords(site);
                boolean anyLoaded = false;
                int total = 0;
                for (int[] c : coords) {
                    SimpleItemContainer cont = findItemContainer(world, c[0], c[1], c[2]);
                    if (cont == null) {
                        continue;
                    }
                    anyLoaded = true;
                    for (ItemStack st : snapshotStacks(cont)) {
                        if (itemId.equalsIgnoreCase(st.getItemId())) {
                            total += st.getQuantity();
                        }
                    }
                }
                return anyLoaded ? total : WarehouseStorageService.countStoredItem(site, itemId);
            }

            @Override
            public int withdraw(ColonySite site, String itemId, int quantity) {
                int live = withdrawFromWorldChests(world, site, itemId, quantity);
                if (live > 0) {
                    WarehouseStorageService.withdrawStoredItem(site, itemId, live);
                    return live;
                }
                return WarehouseStorageService.withdrawStoredItem(site, itemId, quantity);
            }

            @Override
            public List<StoredItemEntry> deposit(ColonySite site, List<StoredItemEntry> items) {
                WarehouseStorageService.DepositResult r =
                        WarehouseStorageService.storeItems(site, items, createDepositSink(world));
                return r.queuedInPending() > 0 ? site.getPendingWarehouseStorage() : List.of();
            }

            @Override
            public void syncToSite(ColonySite site) {
                List<int[]> coords = WarehouseStorageService.getWarehouseChestWorldCoords(site);
                boolean anyLoaded = false;
                List<StoredItemEntry> snap = new ArrayList<>();
                for (int[] c : coords) {
                    SimpleItemContainer cont = findItemContainer(world, c[0], c[1], c[2]);
                    if (cont == null) {
                        continue;
                    }
                    anyLoaded = true;
                    for (ItemStack st : snapshotStacks(cont)) {
                        String meta = st.getMetadata() != null ? st.getMetadata().toJson() : null;
                        snap.add(new StoredItemEntry(st.getItemId(), st.getQuantity(), meta));
                    }
                }
                if (anyLoaded) {
                    WarehouseStorageService.replaceStoredItemsFromWorldChests(site, snap);
                }
            }
        };
    }

    private static List<StoredItemEntry> readContainer(World world, int x, int y, int z, boolean clearAfterRead) {
        List<StoredItemEntry> out = new ArrayList<>();
        if (world == null) {
            return out;
        }
        try {
            SimpleItemContainer container = findItemContainer(world, x, y, z);
            if (container == null) {
                return out;
            }
            List<ItemStack> stacks = clearAfterRead ? container.removeAllItemStacks() : snapshotStacks(container);
            for (ItemStack stack : stacks) {
                if (stack == null || stack.isEmpty()) {
                    continue;
                }
                String meta = stack.getMetadata() != null ? stack.getMetadata().toJson() : null;
                out.add(new StoredItemEntry(stack.getItemId(), stack.getQuantity(), meta));
            }
        } catch (RuntimeException ignored) {
            // Chunk/section may not be resident
        }
        return out;
    }

    private static List<StoredItemEntry> depositIntoWorldChests(
            World world,
            ColonySite site,
            List<StoredItemEntry> items
    ) {
        if (world == null || site == null || items == null || items.isEmpty()) {
            return items != null ? items : List.of();
        }
        List<int[]> chestCoords = WarehouseStorageService.getWarehouseChestWorldCoords(site);
        if (chestCoords.isEmpty()) {
            return items;
        }

        List<StoredItemEntry> remaining = new ArrayList<>();
        for (StoredItemEntry e : items) {
            if (e != null && !e.isEmpty()) {
                remaining.add(e.copyWithQuantity(e.getQuantity()));
            }
        }

        for (int[] coord : chestCoords) {
            if (remaining.isEmpty()) {
                break;
            }
            SimpleItemContainer container = findItemContainer(world, coord[0], coord[1], coord[2]);
            if (container == null) {
                continue;
            }
            List<StoredItemEntry> nextRemaining = new ArrayList<>();
            for (StoredItemEntry entry : remaining) {
                ItemStack stack = toItemStack(entry);
                if (stack == null || stack.isEmpty()) {
                    continue;
                }
                try {
                    ItemStackTransaction tx = container.addItemStack(stack);
                    ItemStack rem = tx != null ? tx.getRemainder() : stack;
                    if (rem != null && !rem.isEmpty()) {
                        String meta = rem.getMetadata() != null ? rem.getMetadata().toJson() : entry.getMetadataJson();
                        nextRemaining.add(new StoredItemEntry(rem.getItemId(), rem.getQuantity(), meta));
                    }
                } catch (RuntimeException ignored) {
                    nextRemaining.add(entry);
                }
            }
            remaining = nextRemaining;
        }
        return remaining;
    }

    private static SimpleItemContainer findItemContainer(World world, int x, int y, int z) {
        try {
            ChunkStore chunkStore = world.getChunkStore();
            Ref<ChunkStore> sectionRef = chunkStore.getChunkSectionReferenceAtBlock(x, y, z);
            if (sectionRef == null || !sectionRef.isValid()) {
                return null;
            }
            Store<ChunkStore> store = chunkStore.getStore();
            BlockComponentSection bcs = store.getComponent(sectionRef, BlockComponentSection.getComponentType());
            if (bcs == null) {
                return null;
            }
            int localIndex = ChunkUtil.indexBlock(
                    x & ChunkUtil.SIZE_MASK,
                    y & ChunkUtil.SIZE_MASK,
                    z & ChunkUtil.SIZE_MASK
            );
            Ref<ChunkStore> blockRef = bcs.getBlockReference(localIndex);
            if (blockRef != null && blockRef.isValid()) {
                ItemContainerBlock icb = store.getComponent(blockRef, ItemContainerBlock.getComponentType());
                if (icb != null && icb.getItemContainer() != null) {
                    return icb.getItemContainer();
                }
            }
            Holder<ChunkStore> holder = bcs.getBlockHolder(localIndex);
            if (holder != null) {
                ItemContainerBlock icb = holder.getComponent(ItemContainerBlock.getComponentType());
                if (icb != null && icb.getItemContainer() != null) {
                    return icb.getItemContainer();
                }
            }
        } catch (RuntimeException ignored) {
            // Section or component unavailable
        }
        return null;
    }

    private static List<ItemStack> snapshotStacks(SimpleItemContainer container) {
        List<ItemStack> out = new ArrayList<>();
        short cap = container.getCapacity();
        for (short s = 0; s < cap; s++) {
            ItemStack st = container.getItemStack(s);
            if (st != null && !st.isEmpty()) {
                out.add(st);
            }
        }
        return out;
    }

    private static ItemStack toItemStack(StoredItemEntry entry) {
        if (entry == null || entry.isEmpty()) {
            return ItemStack.EMPTY;
        }
        try {
            if (entry.getMetadataJson() != null && !entry.getMetadataJson().isBlank()) {
                BsonDocument doc = BsonDocument.parse(entry.getMetadataJson());
                return new ItemStack(entry.getItemId(), entry.getQuantity(), doc);
            }
            return new ItemStack(entry.getItemId(), entry.getQuantity());
        } catch (RuntimeException ignored) {
            return new ItemStack(entry.getItemId(), entry.getQuantity());
        }
    }
}
