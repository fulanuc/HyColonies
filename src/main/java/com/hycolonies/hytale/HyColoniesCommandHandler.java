package com.hycolonies.hytale;

import com.hycolonies.core.CaravanRecord;
import com.hycolonies.core.ColonyEconomyState;
import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyStage;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.Commodity;
import com.hycolonies.core.RelationTier;
import com.hycolonies.core.WorldTimeCoordinator;
import com.hycolonies.core.colonist.ColonistProgression;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.colonist.ColonistSkill;
import com.hycolonies.core.colonist.SkillProgress;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Pure, server-agnostic command logic backing the Hytale /hycolonies command suite.
 */
public class HyColoniesCommandHandler {

    private final WorldTimeCoordinator coordinator;
    private final Runnable onMutationSave;

    public HyColoniesCommandHandler(WorldTimeCoordinator coordinator) {
        this(coordinator, () -> {});
    }

    public HyColoniesCommandHandler(WorldTimeCoordinator coordinator, Runnable onMutationSave) {
        this.coordinator = Objects.requireNonNull(coordinator, "coordinator");
        this.onMutationSave = onMutationSave != null ? onMutationSave : () -> {};
    }

    public String handleStatus() {
        ColonyWorldRegistry reg = coordinator.getRegistry();
        long inTransit = reg.getCaravans().stream()
                .filter(c -> c.getStatus() == CaravanRecord.Status.IN_TRANSIT).count();
        long delivered = reg.getCaravans().stream()
                .filter(c -> c.getStatus() == CaravanRecord.Status.DELIVERED).count();
        return String.format(
                Locale.US,
                "[HyColonies] Day %d | Sites: %d (Thriving: %d, Reviving: %d, Failed: %d, Dormant: %d) | Caravans: %d active / %d delivered | Threats logged: %d",
                reg.getCurrentDay(),
                reg.getSites().size(),
                reg.countByStage(ColonyStage.THRIVING_COLONY),
                reg.countReviving(),
                reg.countByStage(ColonyStage.FAILED_RUIN),
                reg.countByStage(ColonyStage.DORMANT_RUIN),
                inTransit,
                delivered,
                reg.getRecentThreats().size()
        );
    }

    public String handleList() {
        ColonyWorldRegistry reg = coordinator.getRegistry();
        if (reg.getSites().isEmpty()) {
            return "[HyColonies] No registered colonies or ruins yet. Use /hycolonies found <name> [specialization].";
        }
        StringBuilder sb = new StringBuilder("[HyColonies] Registered Sites (Day ")
                .append(reg.getCurrentDay()).append("):");
        for (ColonySite site : reg.getSites()) {
            ColonyEconomyState eco = site.getEconomy();
            sb.append('\n').append(String.format(
                    Locale.US,
                    " - %s (%s) | %s | %s | %s | Pop: %dN/%dC | Treasury: %.1f HyCoins | Prosperity: %.1f",
                    site.getId(),
                    site.getName(),
                    site.getOriginType(),
                    site.getStage(),
                    site.getSpecialization(),
                    eco.getNativeResidents(),
                    eco.getColonists(),
                    eco.getTreasuryHyCoins(),
                    eco.getProsperityIndex()
            ));
        }
        return sb.toString();
    }

    public String handleInspect(String id) {
        if (id == null || id.isBlank()) {
            return "[HyColonies] Usage: /hycolonies inspect <id>";
        }
        Optional<ColonySite> opt = coordinator.getRegistry().findSite(id);
        if (opt.isEmpty()) {
            return "[HyColonies] Colony not found: " + id;
        }
        ColonySite site = opt.get();
        ColonyEconomyState eco = site.getEconomy();
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(
                Locale.US,
                "[HyColonies] %s (%s) @ (%d, %d, %d)",
                site.getName(), site.getId(), site.getX(), site.getY(), site.getZ()
        )).append('\n');
        sb.append(String.format(
                Locale.US,
                " Origin: %s | Stage: %s (progress %dd, cooldown %dd) | Spec: %s",
                site.getOriginType(), site.getStage(), site.getStageProgressDays(),
                site.getFailureCooldownDays(), site.getSpecialization()
        )).append('\n');
        sb.append(String.format(
                Locale.US,
                " Population: %d Native / %d Colonists (Total %d) | Treasury: %.2f HyCoins | Prosperity: %.1f | Defense: %.1f",
                eco.getNativeResidents(), eco.getColonists(), eco.getTotalPopulation(),
                eco.getTreasuryHyCoins(), eco.getProsperityIndex(), eco.getDefenseRating()
        )).append('\n');
        sb.append(" Stocks & Prices:");
        for (Commodity c : Commodity.values()) {
            sb.append(String.format(Locale.US, " %s=%.1f(@%.2f)", c.name(), eco.getStock(c), eco.getPrice(c)));
        }
        sb.append('\n').append(String.format(
                Locale.US,
                " Trade & Defense: Sent=%d Recv=%d | Raids Survived=%d Lost=%d",
                site.getTotalCaravansSent(), site.getTotalCaravansReceived(),
                site.getTotalRaidsSurvived(), site.getTotalRaidsLost()
        ));
        return sb.toString();
    }

    public String handleTick(int days) {
        int clamped = Math.max(1, Math.min(365, days));
        coordinator.advanceDays(clamped);
        onMutationSave.run();
        return String.format(
                Locale.US,
                "[HyColonies] Simulated %d day(s). %s",
                clamped,
                handleStatus()
        );
    }

    public String handleCaravans() {
        List<CaravanRecord> caravans = coordinator.getRegistry().getCaravans();
        if (caravans.isEmpty()) {
            return "[HyColonies] No caravans have been dispatched yet.";
        }
        StringBuilder sb = new StringBuilder("[HyColonies] Caravans (showing latest up to 15):");
        int start = Math.max(0, caravans.size() - 15);
        for (int i = start; i < caravans.size(); i++) {
            CaravanRecord c = caravans.get(i);
            sb.append('\n').append(String.format(
                    Locale.US,
                    " - %s: %s -> %s | %.1f %s @ %.2f | Day %d->%d | %s (Profit: %.1f)",
                    c.getId(), c.getOriginColonyId(), c.getDestinationColonyId(),
                    c.getQuantity(), c.getCommodity(), c.getUnitPrice(),
                    c.getDepartedDay(), c.getArrivalDay(), c.getStatus(), c.getProfitHyCoins()
            ));
        }
        return sb.toString();
    }

    public String handleDiplomacy() {
        Map<String, Integer> pairs = coordinator.getRegistry().getDiplomacy().getAllPairs();
        if (pairs.isEmpty()) {
            return "[HyColonies] No diplomatic relations recorded yet (all active colonies start NEUTRAL).";
        }
        StringBuilder sb = new StringBuilder("[HyColonies] Diplomatic Matrix:");
        for (Map.Entry<String, Integer> entry : pairs.entrySet()) {
            int rep = entry.getValue();
            sb.append('\n').append(String.format(
                    Locale.US,
                    " - %s : %+d (%s)",
                    entry.getKey().replace("::", " <-> "),
                    rep,
                    RelationTier.fromReputation(rep)
            ));
        }
        return sb.toString();
    }

    public String handleFound(String name, String rawSpecialization, int x, int y, int z) {
        if (name == null || name.isBlank()) {
            return "[HyColonies] Usage: /hycolonies found <name> [specialization]";
        }
        ColonySpecialization spec = ColonySpecialization.parseOrDefault(rawSpecialization, ColonySpecialization.MIXED);
        ColonyWorldRegistry reg = coordinator.getRegistry();
        String id = reg.generateSlugId(name);
        ColonySite created = reg.registerPlayerColony(id, name.trim(), x, y, z, spec);
        onMutationSave.run();
        return String.format(
                Locale.US,
                "[HyColonies] Founded player colony '%s' (id=%s, spec=%s) at (%d, %d, %d).",
                created.getName(), created.getId(), created.getSpecialization(), x, y, z
        );
    }

    public String handleCitizens(String colonyId) {
        ColonyWorldRegistry reg = coordinator.getRegistry();
        if (colonyId == null || colonyId.isBlank()) {
            if (reg.getSites().isEmpty()) {
                return "[HyColonies] No registered colonies yet.";
            }
            StringBuilder sb = new StringBuilder("[HyColonies] Colonists by Colony (Day ")
                    .append(reg.getCurrentDay()).append("):");
            for (ColonySite site : reg.getSites()) {
                List<ColonistRecord> roster = site.getColonists();
                double avgLvl = roster.isEmpty() ? 0.0
                        : roster.stream().mapToInt(ColonistRecord::getOverallLevel).average().orElse(0.0);
                sb.append('\n').append(String.format(
                        Locale.US,
                        " - %s (%s): %d colonists | Avg Role Lv: %.1f | Use /hycolonies citizens %s",
                        site.getId(), site.getName(), roster.size(), avgLvl, site.getId()
                ));
            }
            return sb.toString();
        }

        Optional<ColonySite> opt = reg.findSite(colonyId);
        if (opt.isEmpty()) {
            return "[HyColonies] Colony not found: " + colonyId;
        }
        ColonySite site = opt.get();
        List<ColonistRecord> roster = site.getColonists();
        if (roster.isEmpty()) {
            return "[HyColonies] Colony '" + site.getName() + "' has no individual colonists yet.";
        }
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(
                Locale.US,
                "[HyColonies] Colonists of %s (%s) — %d total (Day %d):",
                site.getName(), site.getId(), roster.size(), reg.getCurrentDay()
        ));
        for (ColonistRecord c : roster) {
            sb.append('\n').append(String.format(
                    Locale.US,
                    " - %s | %s | %s | Nv %d (Avg %.1f, Cap %d) | Fel %.1f | Sac %.0f/20",
                    c.getId(),
                    c.getName(),
                    ColonistRecord.roleDisplayName(c.getRole()),
                    c.getOverallLevel(),
                    c.getAverageSkillLevel(),
                    c.getSkillCap(),
                    c.getHappiness(),
                    c.getSaturation()
            ));
        }
        return sb.toString();
    }

    public String handleCitizenInspect(String colonistIdOrName) {
        if (colonistIdOrName == null || colonistIdOrName.isBlank()) {
            return "[HyColonies] Usage: /hycolonies citizen <colonistId>";
        }
        ColonyWorldRegistry reg = coordinator.getRegistry();
        Optional<ColonistRecord> cOpt = reg.findColonistById(colonistIdOrName);
        if (cOpt.isEmpty()) {
            return "[HyColonies] Colonist not found: " + colonistIdOrName;
        }
        ColonistRecord c = cOpt.get();
        String colonyName = reg.findSiteForColonist(c.getId()).map(ColonySite::getName).orElse("?");
        ColonistProgression.RoleSkillPair pair = ColonistProgression.jobSkills(c.getRole());
        int cap = c.getSkillCap();

        StringBuilder sb = new StringBuilder();
        sb.append(String.format(
                Locale.US,
                "[HyColonies] %s (%s) | %s @ %s | Nv %d (Avg %.2f) | Cap %d (Casa Nv %d, Trabalho Nv %d) | Fel %.1f | Sac %.1f/20",
                c.getName(),
                c.getId(),
                ColonistRecord.roleDisplayName(c.getRole()),
                colonyName,
                c.getOverallLevel(),
                c.getAverageSkillLevel(),
                cap,
                c.getHousingLevel(),
                c.getWorkBuildingLevel(),
                c.getHappiness(),
                c.getSaturation()
        ));
        for (ColonistSkill skill : ColonistSkill.values()) {
            SkillProgress prog = c.getSkill(skill);
            double needed = ColonistProgression.xpNeededForNext(prog.getLevel());
            String tag = skill == pair.primary() ? " [PRIM]"
                    : skill == pair.secondary() ? " [SEC]"
                    : "";
            sb.append('\n').append(String.format(
                    Locale.US,
                    " - %s%s: Nv %d/%d (%.1f/%.1f XP)",
                    skill.displayName(), tag, prog.getLevel(), cap, prog.getXp(), needed
            ));
        }
        return sb.toString();
    }

    public String execute(String... args) {
        if (args == null || args.length == 0) {
            return handleStatus();
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        return switch (sub) {
            case "status" -> handleStatus();
            case "list" -> handleList();
            case "inspect" -> handleInspect(args.length > 1 ? args[1] : null);
            case "tick" -> {
                int days = 1;
                if (args.length > 1) {
                    try {
                        days = Integer.parseInt(args[1]);
                    } catch (NumberFormatException ignored) {
                        yield "[HyColonies] Invalid day count: " + args[1];
                    }
                }
                yield handleTick(days);
            }
            case "caravans" -> handleCaravans();
            case "diplomacy" -> handleDiplomacy();
            case "citizens", "colonists" -> handleCitizens(args.length > 1 ? args[1] : null);
            case "citizen" -> handleCitizenInspect(args.length > 1 ? args[1] : null);
            case "found" -> handleFound(
                    args.length > 1 ? args[1] : null,
                    args.length > 2 ? args[2] : null,
                    0, 64, 0
            );
            default -> "[HyColonies] Unknown subcommand '" + sub
                    + "'. Available: status, list, inspect <id>, tick [days], caravans, diplomacy, citizens [colony], citizen <id>, found <name> [specialization]";
        };
    }
}
