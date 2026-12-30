package com.hycolonies.hytale;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.building.StoredItemEntry;
import com.hycolonies.core.permission.ColonyAction;
import com.hycolonies.core.request.WarehouseChestAccessor;
import com.hycolonies.core.tavern.TavernVisitors;
import com.hycolonies.hytale.permission.GovernanceCommandSupport;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.CombinedItemContainer;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import java.util.ArrayList;
import java.util.List;

/** Bridge from the tavern inspector to warehouse chests and the player's inventory. */
public final class TavernRecruitment {
    private TavernRecruitment() {
    }

    public static TavernVisitors.Result recruit(HyColoniesPlugin plugin, PlayerRef playerRef, World world,
                                                Ref<EntityStore> ref, Store<EntityStore> store,
                                                ColonySite site, String tavernId, String visitorId) {
        String denied = GovernanceCommandSupport.deny(playerRef, site.getId(), ColonyAction.HIRE_FIRE);
        if (denied != null) {
            return new TavernVisitors.Result(false, denied, null);
        }
        boolean present = TavernVisitors.visitorsOf(site, tavernId).stream()
                .anyMatch(v -> v.getId().equals(visitorId));
        if (!present) {
            return new TavernVisitors.Result(false, "Este visitante não está mais nesta taverna.", null);
        }

        WarehouseChestAccessor warehouse = HytaleWarehouseChestBridge.createChestAccessor(world);
        if (!site.getPendingFoodWithdrawals().isEmpty()) {
            for (var fw : new ArrayList<>(site.getPendingFoodWithdrawals().entrySet())) {
                if (fw.getValue() != null && fw.getValue() > 0) {
                    warehouse.withdraw(site, fw.getKey(), fw.getValue());
                }
            }
            site.getPendingFoodWithdrawals().clear();
        }
        warehouse.syncToSite(site);

        List<TavernVisitors.FoodSource> sources = new ArrayList<>();
        TavernVisitors.FoodSource warehouseFood = new TavernVisitors.FoodSource() {
            @Override public int count(String id) { return warehouse.countAvailable(site, id); }
            @Override public int withdraw(String id, int n) { return warehouse.withdraw(site, id, n); }
            @Override public void refund(String id, int n) { warehouse.deposit(site, List.of(new StoredItemEntry(id, n))); }
        };
        sources.add(warehouseFood);

        CombinedItemContainer inventory = ref == null || store == null ? null : InventoryComponent.getCombined(
                store, ref,
                InventoryComponent.Hotbar.getComponentType(),
                InventoryComponent.Storage.getComponentType());
        if (inventory != null) {
            List<ItemStack> taken = new ArrayList<>();
            sources.add(new TavernVisitors.FoodSource() {
                @Override public int count(String id) {
                    int total = 0;
                    for (short s = 0; s < inventory.getCapacity(); s++) {
                        ItemStack st = inventory.getItemStack(s);
                        if (st != null && !st.isEmpty() && id.equalsIgnoreCase(st.getItemId())) {
                            total += st.getQuantity();
                        }
                    }
                    return total;
                }

                @Override public int withdraw(String id, int n) {
                    int got = 0;
                    for (short s = 0; s < inventory.getCapacity() && got < n; s++) {
                        ItemStack st = inventory.getItemStack(s);
                        if (st == null || st.isEmpty() || !id.equalsIgnoreCase(st.getItemId())) continue;
                        int take = Math.min(n - got, st.getQuantity());
                        int left = st.getQuantity() - take;
                        inventory.setItemStackForSlot(s, left <= 0 ? ItemStack.EMPTY
                                : new ItemStack(st.getItemId(), left, st.getMetadata()));
                        taken.add(new ItemStack(st.getItemId(), take, st.getMetadata()));
                        got += take;
                    }
                    return got;
                }

                @Override public void refund(String id, int n) {
                    int remaining = n;
                    for (int i = 0; i < taken.size() && remaining > 0; ) {
                        ItemStack st = taken.get(i);
                        if (!id.equalsIgnoreCase(st.getItemId()) || st.getQuantity() > remaining) {
                            i++;
                            continue;
                        }
                        taken.remove(i);
                        var tx = inventory.addItemStack(st);
                        if (tx == null || !tx.succeeded()) {
                            warehouseFood.refund(id, st.getQuantity());
                        }
                        remaining -= st.getQuantity();
                    }
                    if (remaining > 0) warehouseFood.refund(id, remaining);
                }
            });
        }

        var registry = plugin.getCoordinator().getRegistry();
        TavernVisitors.Result result = TavernVisitors.recruit(site, visitorId, registry.getCurrentDay(),
                registry.getWorldSeed(), sources);
        if (result.success()) {
            plugin.saveRegistryQuietly();
        }
        return result;
    }
}
