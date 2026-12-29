package com.hycolonies.core.building;

import com.hycolonies.core.ColonySite;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure domain service managing colony Warehouse chest capacity, item deposits,
 * persistent pending-storage ledger (when no Warehouse exists or chests are full),
 * automatic flush when Warehouse space becomes available, and player-visible removal logs.
 *
 * <p>Guarantee: NO removed player block, furniture, decor, or chest item is ever destroyed.</p>
 */
public final class WarehouseStorageService {

    public static final int SLOTS_PER_CHEST = 27;
    public static final int MAX_STACK_SIZE = 64;
    public static final int MAX_REMOVAL_LOG_ENTRIES = 200;

    /**
     * Bridge for depositing items into live Hytale {@code ItemContainerBlock} chests in the world.
     */
    @FunctionalInterface
    public interface ChestDepositSink {
        /**
         * Attempts to deposit {@code items} into real Warehouse chests in the world.
         *
         * @return list of any remainder items that could NOT fit in the physical chests.
         */
        List<StoredItemEntry> depositIntoWorldChests(ColonySite site, List<StoredItemEntry> items);
    }

    public record DepositResult(
            int totalItemsAttempted,
            int storedInWarehouse,
            int queuedInPending,
            String playerNotice
    ) {
        public boolean hadPendingOverflow() {
            return queuedInPending > 0;
        }
    }

    private WarehouseStorageService() {
    }

    /**
     * Counts total physical chest blocks across all active (level >= 1) Warehouse buildings in {@code site}.
     */
    public static int countWarehouseChests(ColonySite site) {
        if (site == null) {
            return 0;
        }
        BlueprintRegistry reg = BlueprintRegistry.getInstance();
        int total = 0;
        for (ColonyBuilding b : site.getBuildings()) {
            if (b == null || b.getType() != BuildingType.WAREHOUSE || b.getLevel() <= 0) {
                continue;
            }
            BuildingBlueprint bp = reg.getBlueprint(b.getType(), b.getVariantId())
                    .orElse(reg.getDefault(b.getType()));
            BuildingBlueprint.LevelBlueprint lv = bp.getLevel(b.getLevel());
            if (lv == null) {
                continue;
            }
            for (BlueprintBlock block : lv.localBlocks()) {
                if (block.material() == BlueprintMaterial.CHEST) {
                    total++;
                }
            }
        }
        return total;
    }

    /**
     * Returns exact world coordinates (x, y, z) of every chest block belonging to active Warehouses.
     */
    public static List<int[]> getWarehouseChestWorldCoords(ColonySite site) {
        List<int[]> coords = new ArrayList<>();
        if (site == null) {
            return coords;
        }
        BlueprintRegistry reg = BlueprintRegistry.getInstance();
        for (ColonyBuilding b : site.getBuildings()) {
            if (b == null || b.getType() != BuildingType.WAREHOUSE || b.getLevel() <= 0) {
                continue;
            }
            BuildingBlueprint bp = reg.getBlueprint(b.getType(), b.getVariantId())
                    .orElse(reg.getDefault(b.getType()));
            for (BlueprintBlock block : bp.transformedBlocks(b.getLevel(), b.getRotationSteps(), b.isMirrored())) {
                if (block.material() == BlueprintMaterial.CHEST) {
                    coords.add(new int[]{
                            b.getAnchorX() + block.dx(),
                            b.getAnchorY() + block.dy(),
                            b.getAnchorZ() + block.dz()
                    });
                }
            }
        }
        return coords;
    }

    public static int totalSlotCapacity(ColonySite site) {
        return countWarehouseChests(site) * SLOTS_PER_CHEST;
    }

    public static int usedSlotCount(ColonySite site) {
        if (site == null) {
            return 0;
        }
        return site.getWarehouseStoredItems().size();
    }

    public static int freeSlotCount(ColonySite site) {
        return Math.max(0, totalSlotCapacity(site) - usedSlotCount(site));
    }

    public static int totalStoredQuantity(ColonySite site) {
        if (site == null) {
            return 0;
        }
        int sum = 0;
        for (StoredItemEntry e : site.getWarehouseStoredItems()) {
            if (e != null && !e.isEmpty()) {
                sum += e.getQuantity();
            }
        }
        return sum;
    }

    public static int totalPendingQuantity(ColonySite site) {
        if (site == null) {
            return 0;
        }
        int sum = 0;
        for (StoredItemEntry e : site.getPendingWarehouseStorage()) {
            if (e != null && !e.isEmpty()) {
                sum += e.getQuantity();
            }
        }
        return sum;
    }

    /**
     * Stores {@code items} into the colony's Warehouse chests (using {@code worldSink} when live
     * world chests are available, otherwise virtual slot-bounded Warehouse storage), queuing any
     * overflow into the persistent pending-storage ledger.
     */
    public static DepositResult storeItems(
            ColonySite site,
            List<StoredItemEntry> items,
            ChestDepositSink worldSink
    ) {
        if (site == null || items == null || items.isEmpty()) {
            return new DepositResult(0, 0, 0, "");
        }

        List<StoredItemEntry> clean = new ArrayList<>();
        int totalAttempted = 0;
        for (StoredItemEntry e : items) {
            if (e != null && !e.isEmpty()) {
                clean.add(e.copyWithQuantity(e.getQuantity()));
                totalAttempted += e.getQuantity();
            }
        }
        if (clean.isEmpty()) {
            return new DepositResult(0, 0, 0, "");
        }

        int chests = countWarehouseChests(site);
        List<StoredItemEntry> overflow;
        int stored = 0;

        if (chests <= 0) {
            overflow = clean;
        } else if (worldSink != null) {
            overflow = worldSink.depositIntoWorldChests(site, clean);
            if (overflow == null) {
                overflow = List.of();
            }
            int overflowQty = sumQuantity(overflow);
            stored = Math.max(0, totalAttempted - overflowQty);
            // Mirror stored items into core ledger up to capacity for consistent reporting
            int cap = totalSlotCapacity(site);
            List<StoredItemEntry> deposited = subtractItems(clean, overflow);
            insertIntoSlotList(site.getWarehouseStoredItems(), deposited, cap);
        } else {
            int cap = totalSlotCapacity(site);
            overflow = insertIntoSlotList(site.getWarehouseStoredItems(), clean, cap);
            stored = Math.max(0, totalAttempted - sumQuantity(overflow));
        }

        int queued = 0;
        if (!overflow.isEmpty()) {
            insertIntoSlotList(site.getPendingWarehouseStorage(), overflow, Integer.MAX_VALUE);
            queued = sumQuantity(overflow);
        }

        String notice = buildPlayerNotice(chests, stored, queued);
        return new DepositResult(totalAttempted, stored, queued, notice);
    }

    /**
     * Delivers as many items as possible from {@code site.getPendingWarehouseStorage()} into
     * available Warehouse chest space (e.g. when a Warehouse is built, upgraded, or visited).
     */
    public static DepositResult flushPendingStorage(ColonySite site, ChestDepositSink worldSink) {
        if (site == null) {
            return new DepositResult(0, 0, 0, "");
        }
        List<StoredItemEntry> pending = site.getPendingWarehouseStorage();
        if (pending.isEmpty() || countWarehouseChests(site) <= 0) {
            return new DepositResult(0, 0, totalPendingQuantity(site), "");
        }
        List<StoredItemEntry> snapshot = new ArrayList<>(pending);
        pending.clear();
        return storeItems(site, snapshot, worldSink);
    }

    /**
     * Removes a single world block (plus any extracted container contents) and routes every item
     * into the Warehouse (or pending ledger), recording a {@link RemovalLogEntry}.
     */
    public static DepositResult recordRemovedBlockAndStore(
            ColonySite site,
            long gameDay,
            ColonyBuilding building,
            int x,
            int y,
            int z,
            String blockId,
            String blockItemId,
            List<StoredItemEntry> containerContents,
            ChestDepositSink worldSink
    ) {
        List<StoredItemEntry> allItems = new ArrayList<>();
        String itemKey = (blockItemId != null && !blockItemId.isBlank()) ? blockItemId : blockId;
        if (itemKey != null && !itemKey.isBlank() && !"Empty".equalsIgnoreCase(itemKey) && !"Air".equalsIgnoreCase(itemKey)) {
            allItems.add(new StoredItemEntry(itemKey, 1));
        }
        List<StoredItemEntry> extractedCopy = new ArrayList<>();
        if (containerContents != null) {
            for (StoredItemEntry item : containerContents) {
                if (item != null && !item.isEmpty()) {
                    StoredItemEntry cp = item.copyWithQuantity(item.getQuantity());
                    allItems.add(cp);
                    extractedCopy.add(cp);
                }
            }
        }

        DepositResult res = storeItems(site, allItems, worldSink);
        if (site != null && !allItems.isEmpty()) {
            String bId = building != null ? building.getId() : "unknown";
            String bName = building != null ? building.getType().getDisplayName() : "Obra";
            site.appendRemovalLog(new RemovalLogEntry(
                    gameDay, bId, bName, x, y, z, blockId, extractedCopy,
                    res.storedInWarehouse(), res.queuedInPending()
            ), MAX_REMOVAL_LOG_ENTRIES);
        }
        return res;
    }

    private static List<StoredItemEntry> insertIntoSlotList(
            List<StoredItemEntry> slots,
            List<StoredItemEntry> incoming,
            int maxSlots
    ) {
        List<StoredItemEntry> remainder = new ArrayList<>();
        for (StoredItemEntry entry : incoming) {
            if (entry == null || entry.isEmpty()) {
                continue;
            }
            int remaining = entry.getQuantity();
            // 1. Merge into existing compatible partial stacks
            for (StoredItemEntry slot : slots) {
                if (remaining <= 0) {
                    break;
                }
                if (slot != null && slot.canStackWith(entry) && slot.getQuantity() < MAX_STACK_SIZE) {
                    int space = MAX_STACK_SIZE - slot.getQuantity();
                    int add = Math.min(space, remaining);
                    slot.setQuantity(slot.getQuantity() + add);
                    remaining -= add;
                }
            }
            // 2. Allocate new slots while capacity allows
            while (remaining > 0 && slots.size() < maxSlots) {
                int add = Math.min(MAX_STACK_SIZE, remaining);
                slots.add(entry.copyWithQuantity(add));
                remaining -= add;
            }
            if (remaining > 0) {
                remainder.add(entry.copyWithQuantity(remaining));
            }
        }
        return remainder;
    }

    private static List<StoredItemEntry> subtractItems(List<StoredItemEntry> original, List<StoredItemEntry> overflow) {
        if (overflow == null || overflow.isEmpty()) {
            return original;
        }
        List<StoredItemEntry> out = new ArrayList<>();
        List<StoredItemEntry> rem = new ArrayList<>();
        for (StoredItemEntry o : overflow) {
            if (o != null && !o.isEmpty()) {
                rem.add(o.copyWithQuantity(o.getQuantity()));
            }
        }
        for (StoredItemEntry orig : original) {
            int qty = orig.getQuantity();
            for (StoredItemEntry r : rem) {
                if (qty <= 0) {
                    break;
                }
                if (r.getQuantity() > 0 && orig.canStackWith(r)) {
                    int take = Math.min(qty, r.getQuantity());
                    qty -= take;
                    r.setQuantity(r.getQuantity() - take);
                }
            }
            if (qty > 0) {
                out.add(orig.copyWithQuantity(qty));
            }
        }
        return out;
    }

    private static int sumQuantity(List<StoredItemEntry> list) {
        int sum = 0;
        if (list == null) {
            return 0;
        }
        for (StoredItemEntry e : list) {
            if (e != null && !e.isEmpty()) {
                sum += e.getQuantity();
            }
        }
        return sum;
    }

    private static String buildPlayerNotice(int chests, int stored, int queued) {
        if (queued > 0 && chests <= 0) {
            return queued + " item(ns) removido(s) guardado(s) no estoque pendente da colonia (construa um Armazem para recebe-los nos baus).";
        }
        if (queued > 0) {
            return stored + " item(ns) guardado(s) no Armazem e " + queued + " no estoque pendente (baus do Armazem cheios; evolua ou construa outro Armazem).";
        }
        if (stored > 0) {
            return stored + " item(ns) removido(s) guardado(s) nos baus do Armazem.";
        }
        return "";
    }
    /**
     * Counts available quantity of {@code itemId} (case-insensitive) stored in the colony's Warehouse.
     */
    public static int countStoredItem(ColonySite site, String itemId) {
        if (site == null || itemId == null || itemId.isBlank()) {
            return 0;
        }
        int total = 0;
        for (StoredItemEntry e : site.getWarehouseStoredItems()) {
            if (e != null && !e.isEmpty() && itemId.equalsIgnoreCase(e.getItemId())) {
                total += e.getQuantity();
            }
        }
        return total;
    }

    /**
     * Withdraws up to {@code quantity} of {@code itemId} from the colony's Warehouse storage.
     * @return actual quantity withdrawn.
     */
    public static int withdrawStoredItem(ColonySite site, String itemId, int quantity) {
        if (site == null || itemId == null || itemId.isBlank() || quantity <= 0) {
            return 0;
        }
        int withdrawn = 0;
        java.util.Iterator<StoredItemEntry> it = site.getWarehouseStoredItems().iterator();
        while (it.hasNext() && withdrawn < quantity) {
            StoredItemEntry e = it.next();
            if (e == null || e.isEmpty()) {
                it.remove();
                continue;
            }
            if (itemId.equalsIgnoreCase(e.getItemId())) {
                int take = Math.min(e.getQuantity(), quantity - withdrawn);
                e.setQuantity(e.getQuantity() - take);
                withdrawn += take;
                if (e.getQuantity() <= 0) {
                    it.remove();
                }
            }
        }
        return withdrawn;
    }

    /**
     * Replaces {@code site.getWarehouseStoredItems()} with a live snapshot read from physical
     * Hytale Warehouse chests (so real chests act as the source of truth near players).
     */
    public static void replaceStoredItemsFromWorldChests(ColonySite site, List<StoredItemEntry> chestSnapshot) {
        if (site == null || chestSnapshot == null) {
            return;
        }
        site.getWarehouseStoredItems().clear();
        int cap = Math.max(SLOTS_PER_CHEST, totalSlotCapacity(site));
        insertIntoSlotList(site.getWarehouseStoredItems(), chestSnapshot, cap);
    }

}
