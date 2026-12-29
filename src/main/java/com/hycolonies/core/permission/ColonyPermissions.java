package com.hycolonies.core.permission;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Per-colony permission table persisted on {@code ColonySite}: ranks (built-in + custom) and the
 * rank of each known player, keyed by the player's UUID, with the last-known name for display.
 */
public class ColonyPermissions {

    /** A player known to the colony and the rank assigned to them. */
    public static class PlayerEntry {
        private String uuid;
        private String name;
        private String rankId;
        private long updatedEpochMillis;

        public PlayerEntry() {
        }

        public PlayerEntry(String uuid, String name, String rankId) {
            this.uuid = uuid;
            this.name = name;
            this.rankId = rankId;
            this.updatedEpochMillis = System.currentTimeMillis();
        }

        public String getUuid() { return uuid; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getRankId() { return rankId; }
        public void setRankId(String rankId) {
            this.rankId = rankId;
            this.updatedEpochMillis = System.currentTimeMillis();
        }
        public long getUpdatedEpochMillis() { return updatedEpochMillis; }
    }

    /** Result of a permission mutation. */
    public record ChangeResult(boolean success, String message) {
        public static ChangeResult ok(String m) { return new ChangeResult(true, m); }
        public static ChangeResult fail(String m) { return new ChangeResult(false, m); }
    }

    private String ownerUuid;
    private String ownerName;
    private Map<String, ColonyRank> ranks = new LinkedHashMap<>();
    private Map<String, PlayerEntry> players = new LinkedHashMap<>();

    public ColonyPermissions() {
    }

    public void ensureInitialized() {
        if (ranks == null) {
            ranks = new LinkedHashMap<>();
        }
        if (players == null) {
            players = new LinkedHashMap<>();
        }
        Map<String, ColonyRank> defaults = defaultRanks();
        for (Map.Entry<String, ColonyRank> e : defaults.entrySet()) {
            ranks.putIfAbsent(e.getKey(), e.getValue());
        }
        for (ColonyRank r : ranks.values()) {
            if (r != null) {
                r.ensureInitialized();
            }
        }
        // The owner can never lose permission management, otherwise the colony could be locked.
        ranks.get(ColonyRank.OWNER).setAllowed(ColonyAction.MANAGE_PERMISSIONS, true);
    }

    public static Map<String, ColonyRank> defaultRanks() {
        Map<String, ColonyRank> m = new LinkedHashMap<>();
        m.put(ColonyRank.OWNER, new ColonyRank(ColonyRank.OWNER, "Dono", true, false,
                EnumSet.allOf(ColonyAction.class)));
        EnumSet<ColonyAction> officer = EnumSet.allOf(ColonyAction.class);
        officer.remove(ColonyAction.MANAGE_PERMISSIONS);
        m.put(ColonyRank.OFFICER, new ColonyRank(ColonyRank.OFFICER, "Oficial", true, false, officer));
        m.put(ColonyRank.FRIEND, new ColonyRank(ColonyRank.FRIEND, "Amigo", true, false, EnumSet.of(
                ColonyAction.PLACE_BLOCKS, ColonyAction.BREAK_BLOCKS, ColonyAction.OPEN_CONTAINERS,
                ColonyAction.USE_CITY_CANE, ColonyAction.MANAGE_REQUESTS, ColonyAction.ACCESS_UI)));
        m.put(ColonyRank.NEUTRAL, new ColonyRank(ColonyRank.NEUTRAL, "Neutro", true, false, EnumSet.of(
                ColonyAction.ACCESS_UI)));
        m.put(ColonyRank.HOSTILE, new ColonyRank(ColonyRank.HOSTILE, "Hostil", true, true, EnumSet.of(
                ColonyAction.ATTACK_COLONISTS)));
        return m;
    }

    // ---------------------------------------------------------------- owner

    public String getOwnerUuid() {
        return ownerUuid;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public boolean hasOwner() {
        return ownerUuid != null && !ownerUuid.isBlank();
    }

    /** Sets the founder as OWNER. */
    public void setOwner(UUID uuid, String name) {
        ensureInitialized();
        if (uuid == null) {
            return;
        }
        this.ownerUuid = uuid.toString();
        this.ownerName = name;
        players.put(ownerUuid, new PlayerEntry(ownerUuid, name, ColonyRank.OWNER));
    }

    public boolean isOwner(UUID uuid) {
        return uuid != null && ownerUuid != null && ownerUuid.equalsIgnoreCase(uuid.toString());
    }

    // ---------------------------------------------------------------- queries

    public ColonyRank getRank(String rankId) {
        ensureInitialized();
        return rankId == null ? null : ranks.get(ColonyRank.normalizeId(rankId));
    }

    public Map<String, ColonyRank> getRanks() {
        ensureInitialized();
        return ranks;
    }

    public Map<String, PlayerEntry> getPlayers() {
        ensureInitialized();
        return players;
    }

    /** Rank id of a player; NEUTRAL when unknown. The owner is always OWNER. */
    public String rankIdOf(UUID uuid) {
        ensureInitialized();
        if (uuid == null) {
            return ColonyRank.NEUTRAL;
        }
        if (isOwner(uuid)) {
            return ColonyRank.OWNER;
        }
        PlayerEntry e = players.get(uuid.toString());
        if (e == null || e.getRankId() == null || !ranks.containsKey(e.getRankId())) {
            return ColonyRank.NEUTRAL;
        }
        return e.getRankId();
    }

    public ColonyRank rankOf(UUID uuid) {
        return getRank(rankIdOf(uuid));
    }

    public boolean isAllowed(UUID uuid, ColonyAction action) {
        ColonyRank r = rankOf(uuid);
        return r != null && r.isAllowed(action);
    }

    public boolean isHostile(UUID uuid) {
        ColonyRank r = rankOf(uuid);
        return r != null && r.isHostile();
    }

    /** Remembers the latest name of a known player (called when they act in the colony). */
    public void rememberName(UUID uuid, String name) {
        if (uuid == null || name == null || name.isBlank()) {
            return;
        }
        ensureInitialized();
        PlayerEntry e = players.get(uuid.toString());
        if (e != null && !name.equals(e.getName())) {
            e.setName(name);
        }
        if (isOwner(uuid) && !name.equals(ownerName)) {
            ownerName = name;
        }
    }

    /** Finds a known player by UUID or last-known name. */
    public Optional<PlayerEntry> findPlayer(String nameOrUuid) {
        ensureInitialized();
        if (nameOrUuid == null || nameOrUuid.isBlank()) {
            return Optional.empty();
        }
        String q = nameOrUuid.trim();
        PlayerEntry direct = players.get(q.toLowerCase(Locale.ROOT));
        if (direct != null) {
            return Optional.of(direct);
        }
        for (PlayerEntry e : players.values()) {
            if (e.getUuid() != null && e.getUuid().equalsIgnoreCase(q)) {
                return Optional.of(e);
            }
        }
        for (PlayerEntry e : players.values()) {
            if (e.getName() != null && e.getName().equalsIgnoreCase(q)) {
                return Optional.of(e);
            }
        }
        return Optional.empty();
    }

    // ---------------------------------------------------------------- mutations

    public ChangeResult setPlayerRank(UUID uuid, String name, String rankId) {
        ensureInitialized();
        if (uuid == null) {
            return ChangeResult.fail("Jogador invalido.");
        }
        ColonyRank rank = getRank(rankId);
        if (rank == null) {
            return ChangeResult.fail("Cargo desconhecido: " + rankId + ". Cargos: " + String.join(", ", ranks.keySet()));
        }
        String key = uuid.toString();
        if (isOwner(uuid) && !ColonyRank.OWNER.equals(rank.getId())) {
            return ChangeResult.fail("O dono da colonia nao pode ser rebaixado por aqui.");
        }
        if (ColonyRank.OWNER.equals(rank.getId()) && hasOwner() && !isOwner(uuid)) {
            return ChangeResult.fail("A colonia ja tem dono (" + (ownerName != null ? ownerName : ownerUuid)
                    + "). Transferir a posse ainda nao esta disponivel.");
        }
        PlayerEntry e = players.get(key);
        String before = e != null ? e.getRankId() : ColonyRank.NEUTRAL;
        if (e == null) {
            e = new PlayerEntry(key, name, rank.getId());
            players.put(key, e);
        } else {
            e.setRankId(rank.getId());
            if (name != null && !name.isBlank()) {
                e.setName(name);
            }
        }
        if (ColonyRank.OWNER.equals(rank.getId()) && !hasOwner()) {
            ownerUuid = key;
            ownerName = e.getName();
        }
        String who = e.getName() != null ? e.getName() : key;
        return ChangeResult.ok(who + ": " + rankLabel(before) + " -> " + rankLabel(rank.getId()) + ".");
    }

    public ChangeResult removePlayer(String nameOrUuid) {
        ensureInitialized();
        Optional<PlayerEntry> opt = findPlayer(nameOrUuid);
        if (opt.isEmpty()) {
            return ChangeResult.fail("Jogador nao encontrado nas permissoes: " + nameOrUuid);
        }
        PlayerEntry e = opt.get();
        if (ownerUuid != null && ownerUuid.equalsIgnoreCase(e.getUuid())) {
            return ChangeResult.fail("O dono da colonia nao pode ser removido.");
        }
        players.remove(e.getUuid());
        String who = e.getName() != null ? e.getName() : e.getUuid();
        return ChangeResult.ok(who + " removido das permissoes (volta a ser " + rankLabel(ColonyRank.NEUTRAL) + ").");
    }

    public ChangeResult setRankAction(String rankId, ColonyAction action, boolean allow) {
        ensureInitialized();
        ColonyRank rank = getRank(rankId);
        if (rank == null) {
            return ChangeResult.fail("Cargo desconhecido: " + rankId);
        }
        if (action == null) {
            return ChangeResult.fail("Acao desconhecida.");
        }
        if (ColonyRank.OWNER.equals(rank.getId()) && action == ColonyAction.MANAGE_PERMISSIONS && !allow) {
            return ChangeResult.fail("O Dono sempre pode gerenciar permissoes.");
        }
        rank.setAllowed(action, allow);
        return ChangeResult.ok("Cargo " + rankLabel(rank.getId()) + ": " + action.getDisplayName()
                + " = " + (allow ? "permitido" : "negado") + ".");
    }

    /** Creates a custom rank (starts with the Neutral permissions). */
    public ChangeResult addCustomRank(String rankId) {
        ensureInitialized();
        String id = ColonyRank.normalizeId(rankId);
        if (id == null || id.isBlank() || !id.matches("[A-Z0-9_]{2,24}")) {
            return ChangeResult.fail("Nome de cargo invalido (use 2-24 letras, numeros ou _).");
        }
        if (ranks.containsKey(id)) {
            return ChangeResult.fail("O cargo " + id + " ja existe.");
        }
        ColonyRank neutral = ranks.get(ColonyRank.NEUTRAL);
        ColonyRank custom = new ColonyRank(id, rankId.trim(), false, false,
                neutral != null ? neutral.getAllowedActions() : Set.of());
        ranks.put(id, custom);
        return ChangeResult.ok("Cargo personalizado " + id + " criado (comeca com as permissoes de Neutro).");
    }

    public ChangeResult removeCustomRank(String rankId) {
        ensureInitialized();
        ColonyRank rank = getRank(rankId);
        if (rank == null) {
            return ChangeResult.fail("Cargo desconhecido: " + rankId);
        }
        if (rank.isBuiltIn()) {
            return ChangeResult.fail("Cargos padrao nao podem ser removidos.");
        }
        ranks.remove(rank.getId());
        for (PlayerEntry e : players.values()) {
            if (rank.getId().equals(e.getRankId())) {
                e.setRankId(ColonyRank.NEUTRAL);
            }
        }
        return ChangeResult.ok("Cargo personalizado " + rank.getId() + " removido.");
    }

    public String rankLabel(String rankId) {
        ColonyRank r = getRank(rankId);
        return r == null ? String.valueOf(rankId) : r.getDisplayName();
    }

    public List<String> describeRanks() {
        ensureInitialized();
        List<String> out = new ArrayList<>();
        for (ColonyRank r : ranks.values()) {
            StringBuilder sb = new StringBuilder(r.getId()).append(" (").append(r.getDisplayName()).append(")");
            if (r.isHostile()) {
                sb.append(" [hostil: guardas atacam]");
            }
            sb.append(": ");
            Set<ColonyAction> allowed = r.getAllowedActions();
            if (allowed.isEmpty()) {
                sb.append("nada");
            } else {
                List<String> names = new ArrayList<>();
                for (ColonyAction a : allowed) {
                    names.add(a.name());
                }
                sb.append(String.join(", ", names));
            }
            out.add(sb.toString());
        }
        return out;
    }
}
