package com.hycolonies.core.request;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.colonist.ColonistBubble;
import com.hycolonies.core.colonist.ColonistRecord;

import java.util.List;

/**
 * Computes and updates visual request/interaction bubbles ({@link ColonistBubble})
 * for every colonist in a {@link ColonySite}, surfaced above NPC heads via Hytale {@code Nameplate}
 * and listed in the Clipboard / {@code /hycolonies requests} UI.
 */
public final class ColonistBubbleService {

    private ColonistBubbleService() {
    }

    public static void refreshBubbles(ColonySite site) {
        if (site == null) {
            return;
        }
        List<ColonyRequest> open = RequestManager.getOpenRequests(site);

        for (ColonistRecord colonist : site.getColonists()) {
            if (colonist == null) {
                continue;
            }
            // 1. Check if this colonist is a Courier currently carrying a delivery
            CourierTaskState courierTask = site.findCourierTask(colonist.getId()).orElse(null);
            if (courierTask != null && courierTask.isBusy()) {
                if (courierTask.getPhase() == CourierTaskState.Phase.WALKING_TO_REQUESTER
                        && courierTask.getCarryingQuantity() > 0) {
                    colonist.setActiveBubble(new ColonistBubble(
                            ColonistBubble.Kind.CARRYING_DELIVERY,
                            "Levando " + courierTask.getCarryingQuantity() + "x " + courierTask.getCarryingItemId(),
                            courierTask.getRequestId()
                    ));
                    continue;
                }
                if (courierTask.getPhase() == CourierTaskState.Phase.WALKING_TO_WAREHOUSE) {
                    colonist.setActiveBubble(new ColonistBubble(
                            ColonistBubble.Kind.CARRYING_DELIVERY,
                            "Buscando no Armazem",
                            courierTask.getRequestId()
                    ));
                    continue;
                }
            }

            // 2. Find highest-priority open request tied to this colonist
            ColonyRequest top = null;
            for (ColonyRequest req : open) {
                if (colonist.getId().equals(req.getRequesterColonistId())) {
                    top = req;
                    break;
                }
            }

            if (top != null) {
                ColonistBubble.Kind kind = classifyBubbleKind(top);
                String text = formatBubbleText(top, kind);
                colonist.setActiveBubble(new ColonistBubble(kind, text, top.getId()));
                continue;
            }

            // 3. Fallback hunger bubble if very hungry even before request opened
            if (colonist.getSaturation() <= 4.0) {
                colonist.setActiveBubble(new ColonistBubble(ColonistBubble.Kind.HUNGRY, "Com fome", null));
            } else {
                colonist.setActiveBubble(ColonistBubble.none());
            }
        }
    }

    private static ColonistBubble.Kind classifyBubbleKind(ColonyRequest req) {
        if (req.getResolverType() == ResolverType.WAREHOUSE || req.getState() == RequestState.IN_PROGRESS) {
            return ColonistBubble.Kind.WAITING_DELIVERY;
        }
        return switch (req.getCategory()) {
            case FOOD -> ColonistBubble.Kind.HUNGRY;
            case TOOL -> ColonistBubble.Kind.MISSING_TOOL;
            default -> ColonistBubble.Kind.MISSING_MATERIAL;
        };
    }

    private static String formatBubbleText(ColonyRequest req, ColonistBubble.Kind kind) {
        int rem = req.getRemainingQuantity();
        return switch (kind) {
            case HUNGRY -> "Com fome (" + rem + "x " + req.getItemId() + ")";
            case MISSING_TOOL -> "Sem ferramenta: " + req.getItemId();
            case WAITING_DELIVERY -> "Aguardando " + rem + "x " + req.getItemId();
            case MISSING_MATERIAL -> "Falta " + rem + "x " + req.getItemId();
            default -> rem + "x " + req.getItemId();
        };
    }
}
