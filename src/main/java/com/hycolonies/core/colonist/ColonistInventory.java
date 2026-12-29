package com.hycolonies.core.colonist;

import com.hycolonies.core.building.StoredItemEntry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Persisted slot-based personal inventory for an individual {@link ColonistRecord}.
 * Used by Couriers carrying deliveries, Builders receiving blocks, and all colonists holding food and tools.
 */
public class ColonistInventory {

    public static final int DEFAULT_SLOT_CAPACITY = 18;
    public static final int MAX_STACK_SIZE = 64;

    private int slotCapacity = DEFAULT_SLOT_CAPACITY;
    private Map<String, StoredItemEntry> slotMap = new LinkedHashMap<>();

    public ColonistInventory() {
        this(DEFAULT_SLOT_CAPACITY);
    }

    public ColonistInventory(int slotCapacity) {
        this.slotCapacity = Math.max(1, slotCapacity);
        this.slotMap = new LinkedHashMap<>();
    }

    public void ensureInitialized() {
        if (slotCapacity <= 0) {
            slotCapacity = DEFAULT_SLOT_CAPACITY;
        }
        if (slotMap == null) {
            slotMap = new LinkedHashMap<>();
        }
        slotMap.entrySet().removeIf(e -> e.getValue() == null || e.getValue().isEmpty());
    }

    public int getSlotCapacity() {
        ensureInitialized();
        return slotCapacity;
    }

    public void setSlotCapacity(int slotCapacity) {
        this.slotCapacity = Math.max(1, slotCapacity);
    }

    public List<StoredItemEntry> getSlots() {
        ensureInitialized();
        return Collections.unmodifiableList(new ArrayList<>(slotMap.values()));
    }

    public int usedSlots() {
        ensureInitialized();
        return slotMap.size();
    }

    public int freeSlots() {
        ensureInitialized();
        return Math.max(0, slotCapacity - slotMap.size());
    }

    public boolean isEmpty() {
        ensureInitialized();
        return slotMap.isEmpty();
    }

    public int countItem(String itemId) {
        ensureInitialized();
        if (itemId == null || itemId.isBlank()) {
            return 0;
        }
        int total = 0;
        for (StoredItemEntry entry : slotMap.values()) {
            if (itemId.equalsIgnoreCase(entry.getItemId())) {
                total += entry.getQuantity();
            }
        }
        return total;
    }

    public boolean hasItem(String itemId, int quantity) {
        return quantity <= 0 || countItem(itemId) >= quantity;
    }

    public Optional<StoredItemEntry> findFirstMatching(Predicate<String> itemIdPredicate) {
        ensureInitialized();
        if (itemIdPredicate == null) {
            return Optional.empty();
        }
        for (StoredItemEntry entry : slotMap.values()) {
            if (entry.getItemId() != null && itemIdPredicate.test(entry.getItemId())) {
                return Optional.of(entry);
            }
        }
        return Optional.empty();
    }

    public boolean hasAnyMatching(Predicate<String> itemIdPredicate) {
        return findFirstMatching(itemIdPredicate).isPresent();
    }

    public int addItem(String itemId, int quantity) {
        return addItem(itemId, quantity, null);
    }

    public int addItem(String itemId, int quantity, String metadataJson) {
        ensureInitialized();
        if (itemId == null || itemId.isBlank() || quantity <= 0) {
            return 0;
        }
        int remaining = quantity;
        StoredItemEntry probe = new StoredItemEntry(itemId, 1, metadataJson);

        // First top up existing compatible stacks
        for (StoredItemEntry existing : slotMap.values()) {
            if (remaining <= 0) {
                break;
            }
            if (existing.canStackWith(probe) && existing.getQuantity() < MAX_STACK_SIZE) {
                int space = MAX_STACK_SIZE - existing.getQuantity();
                int add = Math.min(space, remaining);
                existing.setQuantity(existing.getQuantity() + add);
                remaining -= add;
            }
        }

        // Then allocate new slots up to slotCapacity
        while (remaining > 0 && slotMap.size() < slotCapacity) {
            String nextKey = findNextFreeSlotKey();
            if (nextKey == null) {
                break;
            }
            int add = Math.min(MAX_STACK_SIZE, remaining);
            slotMap.put(nextKey, new StoredItemEntry(itemId, add, metadataJson));
            remaining -= add;
        }
        return remaining;
    }

    private String findNextFreeSlotKey() {
        for (int i = 0; i < slotCapacity; i++) {
            String key = Integer.toString(i);
            if (!slotMap.containsKey(key)) {
                return key;
            }
        }
        return null;
    }

    public int removeItem(String itemId, int quantity) {
        ensureInitialized();
        if (itemId == null || itemId.isBlank() || quantity <= 0) {
            return 0;
        }
        int removed = 0;
        Iterator<Map.Entry<String, StoredItemEntry>> it = slotMap.entrySet().iterator();
        while (it.hasNext() && removed < quantity) {
            StoredItemEntry entry = it.next().getValue();
            if (itemId.equalsIgnoreCase(entry.getItemId())) {
                int take = Math.min(entry.getQuantity(), quantity - removed);
                entry.setQuantity(entry.getQuantity() - take);
                removed += take;
                if (entry.getQuantity() <= 0) {
                    it.remove();
                }
            }
        }
        return removed;
    }

    public int totalItemCount() {
        ensureInitialized();
        int total = 0;
        for (StoredItemEntry entry : slotMap.values()) {
            total += entry.getQuantity();
        }
        return total;
    }

    public void clear() {
        ensureInitialized();
        slotMap.clear();
    }

    public static boolean isFoodItemId(String itemId) {
        if (itemId == null || itemId.isBlank()) {
            return false;
        }
        String lower = itemId.toLowerCase(Locale.ROOT);
        return lower.contains("food") || lower.contains("bread") || lower.contains("apple")
                || lower.contains("meat") || lower.contains("berry") || lower.contains("stew")
                || lower.contains("ration") || lower.contains("fish") || lower.contains("carrot")
                || lower.contains("potato");
    }

    public static boolean isToolItemId(String itemId) {
        if (itemId == null || itemId.isBlank()) {
            return false;
        }
        String lower = itemId.toLowerCase(Locale.ROOT);
        return lower.contains("tool") || lower.contains("pickaxe") || lower.contains("axe")
                || lower.contains("shovel") || lower.contains("hoe") || lower.contains("hammer")
                || lower.contains("sword") || lower.contains("bow");
    }
}
