package com.hycolonies.core.request;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.building.BlueprintRegistry;
import com.hycolonies.core.building.BuildOrder;
import com.hycolonies.core.building.BuildingBlueprint;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.NativeVillageDevelopment;
import com.hycolonies.core.colonist.ColonistRecord;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Clipboard / Resource Scroll view combining all open logistics requests, active colonist bubbles,
 * and the material checklist for the colony's current build order.
 */
public record ClipboardSnapshot(
        String colonyId,
        String colonyName,
        List<RequestEntry> openRequests,
        List<BubbleEntry> activeBubbles,
        BuildMaterialsView currentBuild
) {

    public record RequestEntry(
            String id,
            String category,
            String itemId,
            int requested,
            int delivered,
            int remaining,
            String state,
            String resolver,
            String requesterId,
            String note
    ) {
    }

    public record BubbleEntry(
            String colonistId,
            String colonistName,
            String role,
            String indicator
    ) {
    }

    public record MaterialLine(
            String itemId,
            int required,
            int delivered,
            int remaining,
            int inWarehouse
    ) {
    }

    public record BuildMaterialsView(
            String orderId,
            String buildingId,
            String buildingType,
            String orderType,
            int toLevel,
            String stage,
            int blocksPlaced,
            int totalBlocks,
            List<MaterialLine> materials
    ) {
    }

    public static ClipboardSnapshot build(ColonySite site, WarehouseChestAccessor chestAccessor) {
        WarehouseChestAccessor accessor = chestAccessor != null ? chestAccessor : WarehouseChestAccessor.SIMULATION;
        ColonistBubbleService.refreshBubbles(site);

        List<RequestEntry> reqEntries = new ArrayList<>();
        for (ColonyRequest r : RequestManager.getOpenRequests(site)) {
            reqEntries.add(new RequestEntry(
                    r.getId(),
                    r.getCategory().name(),
                    r.getItemId(),
                    r.getQuantityRequested(),
                    r.getQuantityDelivered(),
                    r.getRemainingQuantity(),
                    r.getState().name(),
                    r.getResolverType().name(),
                    r.getRequesterId(),
                    r.getNote() != null ? r.getNote() : ""
            ));
        }

        List<BubbleEntry> bubbles = new ArrayList<>();
        for (ColonistRecord c : site.getColonists()) {
            if (c.getActiveBubble().isActive()) {
                bubbles.add(new BubbleEntry(
                        c.getId(),
                        c.getName(),
                        ColonistRecord.roleDisplayName(c.getRole()),
                        c.getActiveBubble().formatIndicator()
                ));
            }
        }

        BuildMaterialsView buildView = null;
        Optional<BuildOrder> optOrder = NativeVillageDevelopment.nextWorkableOrder(site);
        if (optOrder.isPresent()) {
            BuildOrder order = optOrder.get();
            Optional<ColonyBuilding> optB = site.findBuilding(order.getBuildingId());
            if (optB.isPresent()) {
                ColonyBuilding b = optB.get();
                Map<String, Integer> reqMats = order.getRequiredMaterials();
                if (reqMats.isEmpty() && order.getOrderType() != BuildOrder.OrderType.DECONSTRUCT) {
                    BlueprintRegistry reg = BlueprintRegistry.getInstance();
                    BuildingBlueprint bp = reg.getBlueprint(b.getType(), b.getVariantId())
                            .orElse(reg.getDefault(b.getType()));
                    reqMats = BuilderMaterialRequestService.computePlanMaterials(b, bp, order.getToLevel());
                } else {
                    reqMats = new LinkedHashMap<>(reqMats);
                }
                List<MaterialLine> lines = new ArrayList<>();
                for (Map.Entry<String, Integer> e : reqMats.entrySet()) {
                    String itemId = e.getKey();
                    int reqQty = e.getValue();
                    int delQty = order.getDeliveredMaterial(itemId);
                    int remQty = Math.max(0, reqQty - delQty);
                    int whQty = accessor.countAvailable(site, itemId);
                    lines.add(new MaterialLine(itemId, reqQty, delQty, remQty, whQty));
                }
                buildView = new BuildMaterialsView(
                        order.getId(),
                        b.getId(),
                        b.getType().getDisplayName(),
                        order.getOrderType().name(),
                        order.getToLevel(),
                        order.getStage().name(),
                        order.getBlocksPlaced(),
                        order.getTotalBlocks(),
                        lines
                );
            }
        }

        return new ClipboardSnapshot(site.getId(), site.getName(), reqEntries, bubbles, buildView);
    }

    public String formatText() {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.US, "=== Prancheta & Pergaminho de Recursos: %s (%s) ===%n", colonyName, colonyId));
        sb.append(String.format(Locale.US, "Pedidos abertos: %d | Baloes ativos: %d%n", openRequests.size(), activeBubbles.size()));

        if (!openRequests.isEmpty()) {
            sb.append("\n[Pedidos Abertos]\n");
            for (RequestEntry r : openRequests) {
                sb.append(String.format(Locale.US,
                        " - %s [%s/%s] %dx %s (entregue %d/%d) | %s | %s%n",
                        r.id(), r.state(), r.resolver(), r.remaining(), r.itemId(),
                        r.delivered(), r.requested(), r.category(), r.note()));
            }
        } else {
            sb.append("Nenhum pedido aberto.\n");
        }

        if (!activeBubbles.isEmpty()) {
            sb.append("\n[Baloes dos Colonos]\n");
            for (BubbleEntry b : activeBubbles) {
                sb.append(String.format(Locale.US, " - %s (%s): %s%n", b.colonistName(), b.role(), b.indicator()));
            }
        }

        if (currentBuild != null) {
            sb.append(String.format(Locale.US,
                    "%n[Obra Atual: %s (%s Nv %d) — %s %d/%d blocos]%n",
                    currentBuild.buildingType(), currentBuild.orderType(), currentBuild.toLevel(),
                    currentBuild.stage(), currentBuild.blocksPlaced(), currentBuild.totalBlocks()));
            if (currentBuild.materials().isEmpty()) {
                sb.append(" - Nenhum material pendente.\n");
            } else {
                for (MaterialLine m : currentBuild.materials()) {
                    sb.append(String.format(Locale.US,
                            " - %s: %d/%d entregues (faltam %d | Armazém: %d)%n",
                            m.itemId(), m.delivered(), m.required(), m.remaining(), m.inWarehouse()));
                }
            }
        } else {
            sb.append("\n[Obra Atual] Nenhuma ordem de construção ativa.\n");
        }
        return sb.toString().trim();
    }
}
