package com.hycolonies.core.tavern;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonyStage;
import com.hycolonies.core.DeterministicRandom;
import com.hycolonies.core.WorkerRole;
import com.hycolonies.core.building.BlueprintBlock;
import com.hycolonies.core.building.BlueprintMaterial;
import com.hycolonies.core.building.BlueprintRegistry;
import com.hycolonies.core.building.BuildingBlueprint;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.FurnitureFootprint;
import com.hycolonies.core.building.StoredItemEntry;
import com.hycolonies.core.colonist.ColonistFactory;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.colonist.ColonistSkin;
import com.hycolonies.core.colonist.SkillProgress;
import com.hycolonies.core.housing.HousingRegistry;
import com.hycolonies.core.housing.PopulationCap;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Temporary, recruitable tavern guests. Guests are never part of the colony roster or population. */
public final class TavernVisitors {
    public static final int STAY_DAYS = 4;
    public static final List<String> FOOD = List.of(
            "Food_Bread", "Food_Wildmeat_Cooked", "Food_Fish_Grilled", "Food_Vegetable_Cooked",
            "Food_Cheese", "Food_Kebab_Meat", "Food_Kebab_Vegetable", "Food_Kebab_Mushroom",
            "Food_Kebab_Fruit", "Food_Pie_Apple", "Food_Pie_Meat", "Food_Pie_Pumpkin");

    private static final String[] NAMES = {
            "Anselmo", "Beatriz", "Célia", "Duarte", "Elisa", "Fabiano", "Gustavo", "Helena",
            "Inês", "Joaquim", "Leonor", "Martim", "Nina", "Otávio", "Rafaela", "Tiago",
            "Úrsula", "Vicente", "Alice", "Bernardo", "Clara", "Heitor", "Lurdes", "Simão"
    };
    private static final String[] FAMILY = {
            "Almeida", "Barros", "Costa", "Duarte", "Ferreira", "Lima", "Melo", "Nogueira",
            "Pereira", "Ramos", "Silva", "Teixeira"
    };
    private static final WorkerRole[] ROLES = {
            WorkerRole.FARMER, WorkerRole.LOGGER, WorkerRole.BUILDER, WorkerRole.COURIER,
            WorkerRole.MINER, WorkerRole.MERCHANT
    };

    private TavernVisitors() {
    }

    /** Persisted on the colony. */
    public static final class State {
        private List<Visitor> visitors = new ArrayList<>();
        private Map<String, Long> nextArrivalDay = new LinkedHashMap<>();
        private List<String> retiredNpcUuids = new ArrayList<>();
        private int sequence;

        private void normalize() {
            if (visitors == null) visitors = new ArrayList<>();
            else visitors.removeIf(v -> v == null || v.id == null);
            if (!(nextArrivalDay instanceof LinkedHashMap)) {
                nextArrivalDay = nextArrivalDay == null ? new LinkedHashMap<>() : new LinkedHashMap<>(nextArrivalDay);
            }
            if (retiredNpcUuids == null) retiredNpcUuids = new ArrayList<>();
        }

        public List<String> retiredNpcUuids() {
            return retiredNpcUuids;
        }
    }

    public static final class Visitor {
        private String id;
        private String name;
        private String tavernId;
        private int level;
        private WorkerRole role;
        private int seat;
        private long arrivedDay;
        private long leaveDay;
        private String npcUuid;

        public Visitor() {
        }

        public String getId() { return id; }
        public String getName() { return name; }
        public String getTavernId() { return tavernId; }
        public int getLevel() { return Math.max(1, Math.min(4, level)); }
        public WorkerRole getRole() { return role == null ? WorkerRole.FARMER : role; }
        public int getSeat() { return seat; }
        public long getArrivedDay() { return arrivedDay; }
        public long getLeaveDay() { return leaveDay; }
        public String getNpcUuid() { return npcUuid; }
        public void setNpcUuid(String uuid) { npcUuid = uuid; }
        public int cost() { return foodCost(getLevel()); }
    }

    /** Same height as the chairs and benches used by the campfire gathering. */
    public static final double SEAT_HEIGHT = 0.4;

    public record Seat(int x, int y, int z, com.hycolonies.core.building.BlockFacing facing) {
        public Seat(int x, int y, int z) {
            this(x, y, z, com.hycolonies.core.building.BlockFacing.SOUTH);
        }

        public double sitX() { return x + 0.5; }
        public double sitY() { return y + SEAT_HEIGHT; }
        public double sitZ() { return z + 0.5; }

        public float yaw() {
            var f = facing == null ? com.hycolonies.core.building.BlockFacing.SOUTH : facing;
            return com.hycolonies.core.colonist.NightGatheringPlanner.yawFacing(0, 0, f.dx(), f.dz());
        }
    }

    /** Food inventory used for payment (warehouse or a player's inventory). */
    public interface FoodSource {
        int count(String itemId);
        int withdraw(String itemId, int quantity);
        void refund(String itemId, int quantity);
    }

    public record Result(boolean success, String message, ColonistRecord colonist) {
        static Result fail(String message) {
            return new Result(false, message, null);
        }
    }

    public static int visitorLimit(ColonyBuilding b) {
        if (b == null || b.getType() == null || !b.getType().isTavern() || b.getLevel() <= 0
                || b.getState() == ColonyBuilding.State.DECONSTRUCTING) {
            return 0;
        }
        return Math.min(4, Math.min(b.getLevel(), seats(b).size()));
    }

    /** Two meals per visitor level: 2, 4, 6 or 8. */
    public static int foodCost(int visitorLevel) {
        return 2 * Math.max(1, Math.min(4, visitorLevel));
    }

    public static List<Seat> seats(ColonyBuilding b) {
        List<Seat> out = new ArrayList<>();
        if (b == null || b.getType() == null || !b.getType().isTavern() || b.getLevel() <= 0) {
            return out;
        }
        BlueprintRegistry reg = BlueprintRegistry.getInstance();
        BuildingBlueprint bp = reg.getBlueprint(b.getType(), b.getVariantId())
                .orElseGet(() -> reg.getDefault(b.getType()));
        if (bp == null) return out;
        List<BlueprintBlock> found = new ArrayList<>();
        int lowest = Integer.MAX_VALUE;
        for (BlueprintBlock block : bp.transformedBlocks(b.getLevel(), b.getRotationSteps(), b.isMirrored())) {
            if (block.material() == BlueprintMaterial.STOOL || block.material() == BlueprintMaterial.CHAIR
                    || block.material() == BlueprintMaterial.TAVERN_BENCH) {
                found.add(block);
                lowest = Math.min(lowest, block.dy());
            }
        }
        // Only the ground-floor hall seats; the upper floor is the bedroom.
        for (BlueprintBlock block : found) {
            if (block.dy() == lowest) {
                var facing = block.facing() == null ? com.hycolonies.core.building.BlockFacing.SOUTH : block.facing();
                out.add(new Seat(b.getAnchorX() + block.dx(), b.getAnchorY() + block.dy(), b.getAnchorZ() + block.dz(), facing));
                if (block.material() == BlueprintMaterial.TAVERN_BENCH) {
                    // The vanilla tavern bench has two native seat points.
                    int[] second = FurnitureFootprint.rotate(-1, 0, facing);
                    out.add(new Seat(b.getAnchorX() + block.dx() + second[0], b.getAnchorY() + block.dy(),
                            b.getAnchorZ() + block.dz() + second[1], facing));
                }
            }
        }
        return out;
    }

    public static Seat seatOf(ColonySite site, Visitor v) {
        ColonyBuilding b = site.findBuilding(v.getTavernId()).orElse(null);
        List<Seat> seats = seats(b);
        return v.getSeat() >= 0 && v.getSeat() < seats.size() ? seats.get(v.getSeat()) : null;
    }

    private static State state(ColonySite site) {
        State s = site.getTavernState(true);
        s.normalize();
        return s;
    }

    public static List<Visitor> visitors(ColonySite site) {
        if (site == null || site.getTavernState(false) == null) return List.of();
        return Collections.unmodifiableList(new ArrayList<>(state(site).visitors));
    }

    public static List<Visitor> visitorsOf(ColonySite site, String tavernId) {
        List<Visitor> out = new ArrayList<>();
        for (Visitor v : visitors(site)) {
            if (v.getTavernId() != null && v.getTavernId().equals(tavernId)) out.add(v);
        }
        return out;
    }

    private static Visitor find(ColonySite site, String id) {
        if (site == null || id == null || site.getTavernState(false) == null) return null;
        for (Visitor v : state(site).visitors) {
            if (id.equals(v.id)) return v;
        }
        return null;
    }

    private static void remove(State s, Visitor v) {
        s.visitors.remove(v);
        if (v.npcUuid != null && !v.npcUuid.isBlank() && !s.retiredNpcUuids.contains(v.npcUuid)) {
            s.retiredNpcUuids.add(v.npcUuid);
        }
        v.npcUuid = null;
    }

    private static int roll(String key, int bound) {
        return DeterministicRandom.boundedInt(DeterministicRandom.mix64(ColonistSkin.seedOf(key)), bound);
    }

    private static boolean active(ColonySite site) {
        ColonyStage st = site.getStage();
        return st != null && (st.isActiveSettlement() || st == ColonyStage.PIONEERS_ARRIVED
                || st == ColonyStage.REBUILDING_HALL);
    }

    /** Daily visitor lifecycle. Returns true if the persisted state changed. */
    public static boolean tickDay(ColonySite site, long day) {
        if (site == null) return false;
        synchronized (site) {
            Set<String> taverns = new HashSet<>();
            for (ColonyBuilding b : site.getBuildings()) {
                if (b != null && b.getType() != null && b.getType().isTavern() && b.getLevel() > 0
                        && b.getState() != ColonyBuilding.State.DECONSTRUCTING && active(site)) {
                    taverns.add(b.getId());
                }
            }
            if (taverns.isEmpty() && site.getTavernState(false) == null) return false;
            State s = state(site);
            boolean changed = false;
            for (Visitor v : new ArrayList<>(s.visitors)) {
                if (!taverns.contains(v.tavernId) || day >= v.leaveDay) {
                    remove(s, v);
                    changed = true;
                }
            }
            changed |= s.nextArrivalDay.keySet().removeIf(id -> !taverns.contains(id));
            for (ColonyBuilding b : site.getBuildings()) {
                if (b == null || !taverns.contains(b.getId())) continue;
                List<Visitor> here = visitorsOf(site, b.getId());
                Set<Integer> used = new HashSet<>();
                for (Visitor v : here) used.add(v.seat);
                Long next = s.nextArrivalDay.get(b.getId());
                String key = site.getId() + ":" + b.getId() + ":" + day;
                if (next == null) {
                    // The tavern was completed since the previous day: this is its first arrival.
                    next = day;
                    s.nextArrivalDay.put(b.getId(), day);
                }
                int limit = visitorLimit(b);
                if (day < next || here.size() >= limit) continue;
                int seat = 0;
                while (used.contains(seat)) seat++;
                s.sequence++;
                Visitor v = new Visitor();
                v.id = site.getId() + "-v" + s.sequence;
                v.name = NAMES[roll(v.id + ":name", NAMES.length)] + " " + FAMILY[roll(v.id + ":family", FAMILY.length)];
                v.tavernId = b.getId();
                int maxLevel = Math.max(1, Math.min(4, b.getLevel()));
                v.level = Math.max(1, maxLevel - roll(v.id + ":level", Math.min(2, maxLevel)));
                v.role = ROLES[roll(v.id + ":role", ROLES.length)];
                v.seat = seat;
                v.arrivedDay = day;
                v.leaveDay = day + STAY_DAYS;
                s.visitors.add(v);
                // Visitors stay 4 days. With one arrival every 1-2 days a large tavern rarely holds 4.
                // Fill levels 3 and 4 daily, and return to the relaxed pace for smaller taverns.
                int gap = limit >= 3 ? 1 : 1 + roll(key + ":next", 2);
                s.nextArrivalDay.put(b.getId(), day + gap);
                changed = true;
            }
            return changed;
        }
    }

    /** Why this visitor cannot be recruited now, or null when recruiting is possible (food aside). */
    public static String blockedReason(ColonySite site, String visitorId, long day) {
        Visitor v = find(site, visitorId);
        if (v == null) return "Este visitante não está mais na taverna.";
        if (day >= v.leaveDay) return v.name + " já deixou a taverna.";
        ColonyBuilding tavern = site.findBuilding(v.tavernId).orElse(null);
        if (visitorLimit(tavern) <= 0) return "A taverna precisa estar concluída para recrutar visitantes.";
        if (PopulationCap.freeBeds(site) <= 0 || freeHome(site, tavern) == null) {
            return "Não é possível recrutar " + v.name + ": não há cama livre na colônia.";
        }
        int pop = PopulationCap.population(site);
        int cap = PopulationCap.of(site);
        if (pop >= cap) {
            return "Não é possível recrutar " + v.name + ": limite de população atingido (" + pop + "/" + cap + ").";
        }
        return null;
    }

    /** Compact reason for the visitor row; the row itself already names the visitor. */
    public static String shortBlockedReason(ColonySite site, String visitorId, long day) {
        String full = blockedReason(site, visitorId, day);
        if (full == null) return "";
        int colon = full.indexOf(": ");
        if (full.startsWith("Não é possível recrutar ") && colon >= 0) {
            String reason = full.substring(colon + 2);
            return "Bloqueado: " + reason;
        }
        return "Bloqueado: " + full;
    }

    private static ColonyBuilding freeHome(ColonySite site, ColonyBuilding preferred) {
        if (preferred != null && HousingRegistry.residentsOf(site, preferred).size() < HousingRegistry.capacity(preferred)) {
            return preferred;
        }
        for (ColonyBuilding h : HousingRegistry.houses(site)) {
            if (HousingRegistry.residentsOf(site, h).size() < HousingRegistry.capacity(h)) return h;
        }
        return null;
    }

    /** Recruit by paying from the sources in order (warehouse first, then player inventory). */
    public static Result recruit(ColonySite site, String visitorId, long day, long worldSeed, List<FoodSource> sources) {
        if (site == null) return Result.fail("Colônia não encontrada.");
        synchronized (site) {
            HousingRegistry.reconcile(site);
            String blocked = blockedReason(site, visitorId, day);
            if (blocked != null) return Result.fail(blocked);
            Visitor v = find(site, visitorId);
            int cost = v.cost();

            List<Payment> plan = new ArrayList<>();
            int remaining = cost;
            if (sources != null) {
                for (FoodSource source : sources) {
                    if (source == null) continue;
                    for (String item : FOOD) {
                        if (remaining <= 0) break;
                        int take = Math.min(remaining, Math.max(0, source.count(item)));
                        if (take > 0) {
                            plan.add(new Payment(source, item, take));
                            remaining -= take;
                        }
                    }
                }
            }
            if (remaining > 0) {
                return Result.fail("Comida insuficiente para recrutar " + v.name + ": precisa de " + cost
                        + " pães ou comidas cozidas no Armazém ou no seu inventário (disponível: "
                        + (cost - remaining) + ").");
            }

            List<Payment> paid = new ArrayList<>();
            boolean complete = true;
            for (Payment p : plan) {
                int got = Math.max(0, p.source.withdraw(p.item, p.quantity));
                if (got > 0) paid.add(new Payment(p.source, p.item, got));
                if (got < p.quantity) {
                    complete = false;
                    break;
                }
            }
            if (!complete) {
                for (Payment p : paid) p.source.refund(p.item, p.quantity);
                return Result.fail("Não foi possível retirar a comida. A comida retirada foi devolvida.");
            }

            // Preserve any population that has not yet received a roster entry.
            if (site.getColonists().size() < site.getEconomy().getTotalPopulation()) {
                ColonistFactory.syncRosterToPopulation(worldSeed, site, day);
            }
            if (PopulationCap.admit(site, 1, false) != 1) {
                for (Payment p : paid) p.source.refund(p.item, p.quantity);
                return Result.fail("Não é possível recrutar " + v.name + ": não há vaga na colônia.");
            }
            int seq = site.nextColonistSequence();
            while (site.findColonist(site.getId() + "-c" + seq).isPresent()) {
                seq = site.nextColonistSequence();
            }
            ColonyBuilding tavern = site.findBuilding(v.tavernId).orElseThrow();
            ColonistRecord c = ColonistFactory.createColonist(worldSeed, site, seq, v.getRole(),
                    tavern.getLevel(), tavern.getLevel(), day, false);
            c.setName(v.name);
            c.setAppearanceId(v.id);
            for (SkillProgress skill : c.getSkills().values()) {
                skill.setLevel(v.getLevel());
            }
            site.getColonists().add(c);
            HousingRegistry.reconcile(site);
            ColonyBuilding home = freeHome(site, tavern);
            if (home != null) HousingRegistry.assign(site, home.getId(), c.getId(), false);
            remove(state(site), v);
            return new Result(true, v.name + " foi recrutado por " + cost + " unidades de comida.", c);
        }
    }

    private record Payment(FoodSource source, String item, int quantity) {
    }

    public static FoodSource simulatedWarehouse(ColonySite site) {
        return new FoodSource() {
            @Override public int count(String id) {
                return com.hycolonies.core.building.WarehouseStorageService.countStoredItem(site, id);
            }
            @Override public int withdraw(String id, int n) {
                return com.hycolonies.core.building.WarehouseStorageService.withdrawStoredItem(site, id, n);
            }
            @Override public void refund(String id, int n) {
                com.hycolonies.core.building.WarehouseStorageService.storeItems(site, List.of(new StoredItemEntry(id, n)), null);
            }
        };
    }
}
