package com.hycolonies.hytale.permission;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.SiteOriginType;
import com.hycolonies.core.eventlog.ColonyEventCategory;
import com.hycolonies.core.eventlog.ColonyEventEntry;
import com.hycolonies.core.eventlog.ColonyEventLog;
import com.hycolonies.core.eventlog.ColonyEventObserver;
import com.hycolonies.core.permission.ColonyAction;
import com.hycolonies.core.permission.ColonyPermissions;
import com.hycolonies.core.permission.ColonyRank;
import com.hycolonies.core.permission.PermissionService;
import com.hycolonies.hytale.HyColoniesPlugin;
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.PlayerRef;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Command logic for Town Hall permissions ({@code /hycolonies perms ...}) and the event log
 * ({@code /hycolonies log ...}), plus actor-aware enforcement for the existing management commands.
 */
public final class ColonyGovernanceCommands {

    private final HyColoniesPlugin plugin;

    public ColonyGovernanceCommands(HyColoniesPlugin plugin) {
        this.plugin = plugin;
    }

    private ColonyWorldRegistry registry() {
        return plugin.getCoordinator().getRegistry();
    }

    public Optional<ColonySite> resolveColony(String query) {
        ColonyWorldRegistry reg = registry();
        if (query == null || query.isBlank()) {
            return reg.getSites().stream()
                    .filter(s -> s.getOriginType() == SiteOriginType.PLAYER_COLONY)
                    .findFirst()
                    .or(() -> reg.getSites().stream().findFirst());
        }
        return reg.findSite(query).or(() -> reg.getSites().stream()
                .filter(s -> s.getName().equalsIgnoreCase(query))
                .findFirst());
    }

    /** Checks an action for a command actor; returns a denial message or null when allowed. */
    public String denyMessage(PermissionService.Actor actor, String colonyQuery, ColonyAction action) {
        Optional<ColonySite> opt = resolveColony(colonyQuery);
        if (opt.isEmpty()) {
            return null;
        }
        PermissionService.Decision d = PermissionService.check(opt.get(), actor, action);
        return d.allowed() ? null : "[HyColonies] " + d.reason();
    }

    /** Records the founder of a newly created player colony as OWNER. */
    public void recordFounder(String colonyName, PermissionService.Actor actor) {
        if (actor == null || actor.console() || actor.uuid() == null) {
            return;
        }
        registry().findSite(colonyName).ifPresent(site -> {
            if (site.getOriginType() == SiteOriginType.PLAYER_COLONY && !site.getPermissions().hasOwner()) {
                site.getPermissions().setOwner(actor.uuid(), actor.name());
                site.getEventLog().add(registry().getCurrentDay(), ColonyEventCategory.PERMISSION,
                        actor.displayName() + " fundou a colônia e se tornou Dono.",
                        actor.uuid().toString(), actor.name());
            }
        });
    }

    public void observe() {
        try {
            ColonyEventObserver.get().observe(registry());
        } catch (RuntimeException ignored) {
            // never break commands because of logging
        }
    }

    // ------------------------------------------------------------------ perms

    public String list(PermissionService.Actor actor, String colonyQuery) {
        Optional<ColonySite> opt = resolveColony(colonyQuery);
        if (opt.isEmpty()) {
            return "[HyColonies] Colônia não encontrada: " + colonyQuery;
        }
        ColonySite site = opt.get();
        ColonyPermissions p = site.getPermissions();
        StringBuilder sb = new StringBuilder("[HyColonies] Permissões de ").append(site.getName())
                .append(" (").append(site.getId()).append(")");
        if (!PermissionService.isEnabled()) {
            sb.append("\n Permissões DESLIGADAS na configuracao (permissionsEnabled=false).");
        }
        if (site.getOriginType() != SiteOriginType.PLAYER_COLONY) {
            sb.append("\n Assentamento de NPCs: permissões de jogador não se aplicam.");
        }
        sb.append("\n Dono: ").append(p.hasOwner()
                ? (p.getOwnerName() != null ? p.getOwnerName() : "") + " [" + p.getOwnerUuid() + "]"
                : "nenhum (colônia aberta ate um dono ser definido)");
        if (actor != null && !actor.console()) {
            sb.append("\n Seu cargo: ").append(p.rankLabel(p.rankIdOf(actor.uuid())));
        }
        sb.append("\n Jogadores:");
        if (p.getPlayers().isEmpty()) {
            sb.append(" nenhum registrado (todos sao ").append(p.rankLabel(ColonyRank.NEUTRAL)).append(")");
        }
        for (ColonyPermissions.PlayerEntry e : p.getPlayers().values()) {
            sb.append("\n  - ").append(e.getName() != null ? e.getName() : "?").append(" [").append(e.getUuid())
                    .append("] = ").append(p.rankLabel(e.getRankId()));
        }
        sb.append("\n Cargos:");
        for (String line : p.describeRanks()) {
            sb.append("\n  - ").append(line);
        }
        return sb.toString();
    }

    private String requireManage(PermissionService.Actor actor, ColonySite site) {
        PermissionService.Decision d = PermissionService.check(site, actor, ColonyAction.MANAGE_PERMISSIONS);
        if (d.allowed()) {
            return null;
        }
        // A colony without an owner can be claimed by the console only; players cannot manage it.
        return "[HyColonies] " + d.reason();
    }

    private record ResolvedPlayer(UUID uuid, String name) {
    }

    private ResolvedPlayer resolvePlayer(ColonyPermissions perms, String nameOrUuid) {
        if (nameOrUuid == null || nameOrUuid.isBlank()) {
            return null;
        }
        String q = nameOrUuid.trim();
        try {
            UUID u = UUID.fromString(q);
            String name = perms.findPlayer(q).map(ColonyPermissions.PlayerEntry::getName).orElse(null);
            PlayerRef online = onlineByUuid(u);
            if (online != null) {
                name = online.getUsername();
            }
            return new ResolvedPlayer(u, name);
        } catch (IllegalArgumentException ignored) {
            // not a UUID: look up by name
        }
        PlayerRef online = onlineByName(q);
        if (online != null) {
            return new ResolvedPlayer(online.getUuid(), online.getUsername());
        }
        Optional<ColonyPermissions.PlayerEntry> known = perms.findPlayer(q);
        if (known.isPresent()) {
            try {
                return new ResolvedPlayer(UUID.fromString(known.get().getUuid()), known.get().getName());
            } catch (IllegalArgumentException ignored) {
                return null;
            }
        }
        return null;
    }

    private static PlayerRef onlineByName(String name) {
        try {
            Universe u = Universe.get();
            if (u == null) {
                return null;
            }
            for (PlayerRef p : u.getPlayers()) {
                if (p != null && p.getUsername() != null && p.getUsername().equalsIgnoreCase(name)) {
                    return p;
                }
            }
        } catch (RuntimeException ignored) {
            // Universe not available (tests)
        }
        return null;
    }

    private static PlayerRef onlineByUuid(UUID uuid) {
        try {
            Universe u = Universe.get();
            return u != null ? u.getPlayer(uuid) : null;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    public String setRank(PermissionService.Actor actor, String colonyQuery, String player, String rank, boolean add) {
        Optional<ColonySite> opt = resolveColony(colonyQuery);
        if (opt.isEmpty()) {
            return "[HyColonies] Colônia não encontrada: " + colonyQuery;
        }
        ColonySite site = opt.get();
        String deny = requireManage(actor, site);
        if (deny != null) {
            return deny;
        }
        if (player == null || rank == null) {
            return "[HyColonies] Uso: /hycolonies perms " + (add ? "add" : "set") + " --colony <id> --player <nome|uuid> --rank <cargo>";
        }
        ColonyPermissions p = site.getPermissions();
        ResolvedPlayer rp = resolvePlayer(p, player);
        if (rp == null) {
            return "[HyColonies] Jogador não encontrado: " + player
                    + ". Use o UUID se ele nunca entrou ou não está online.";
        }
        if (add && p.getPlayers().containsKey(rp.uuid().toString()) && !p.isOwner(rp.uuid())) {
            return "[HyColonies] " + (rp.name() != null ? rp.name() : rp.uuid()) + " já está nas permissões como "
                    + p.rankLabel(p.getPlayers().get(rp.uuid().toString()).getRankId()) + ". Use 'perms set' para mudar.";
        }
        ColonyPermissions.ChangeResult res = p.setPlayerRank(rp.uuid(), rp.name(), rank);
        if (res.success()) {
            logPermission(site, actor, "Permissões: " + res.message());
            plugin.saveRegistryQuietly();
        }
        return "[HyColonies] " + res.message();
    }

    public String remove(PermissionService.Actor actor, String colonyQuery, String player) {
        Optional<ColonySite> opt = resolveColony(colonyQuery);
        if (opt.isEmpty()) {
            return "[HyColonies] Colônia não encontrada: " + colonyQuery;
        }
        ColonySite site = opt.get();
        String deny = requireManage(actor, site);
        if (deny != null) {
            return deny;
        }
        if (player == null) {
            return "[HyColonies] Uso: /hycolonies perms remove --colony <id> --player <nome|uuid>";
        }
        ColonyPermissions.ChangeResult res = site.getPermissions().removePlayer(player);
        if (res.success()) {
            logPermission(site, actor, "Permissões: " + res.message());
            plugin.saveRegistryQuietly();
        }
        return "[HyColonies] " + res.message();
    }

    public String rankAction(PermissionService.Actor actor, String colonyQuery, String rank, String action, String allow) {
        Optional<ColonySite> opt = resolveColony(colonyQuery);
        if (opt.isEmpty()) {
            return "[HyColonies] Colônia não encontrada: " + colonyQuery;
        }
        ColonySite site = opt.get();
        String deny = requireManage(actor, site);
        if (deny != null) {
            return deny;
        }
        if (rank == null || action == null || allow == null) {
            return "[HyColonies] Uso: /hycolonies perms rank --colony <id> --rank <cargo> --action <acao> --allow true|false";
        }
        Optional<ColonyAction> act = ColonyAction.parse(action);
        if (act.isEmpty()) {
            List<String> names = new ArrayList<>();
            for (ColonyAction a : ColonyAction.values()) {
                names.add(a.name());
            }
            return "[HyColonies] Acao desconhecida: " + action + ". Acoes: " + String.join(", ", names);
        }
        String a = allow.trim().toLowerCase(Locale.ROOT);
        boolean allowFlag;
        if (a.equals("true") || a.equals("sim") || a.equals("yes") || a.equals("1")) {
            allowFlag = true;
        } else if (a.equals("false") || a.equals("não") || a.equals("não") || a.equals("no") || a.equals("0")) {
            allowFlag = false;
        } else {
            return "[HyColonies] --allow deve ser true ou false.";
        }
        ColonyPermissions.ChangeResult res = site.getPermissions().setRankAction(rank, act.get(), allowFlag);
        if (res.success()) {
            logPermission(site, actor, "Permissões: " + res.message());
            plugin.saveRegistryQuietly();
        }
        return "[HyColonies] " + res.message();
    }

    public String addRank(PermissionService.Actor actor, String colonyQuery, String rank) {
        Optional<ColonySite> opt = resolveColony(colonyQuery);
        if (opt.isEmpty()) {
            return "[HyColonies] Colônia não encontrada: " + colonyQuery;
        }
        ColonySite site = opt.get();
        String deny = requireManage(actor, site);
        if (deny != null) {
            return deny;
        }
        ColonyPermissions.ChangeResult res = site.getPermissions().addCustomRank(rank);
        if (res.success()) {
            logPermission(site, actor, "Permissões: " + res.message());
            plugin.saveRegistryQuietly();
        }
        return "[HyColonies] " + res.message();
    }

    public String removeRank(PermissionService.Actor actor, String colonyQuery, String rank) {
        Optional<ColonySite> opt = resolveColony(colonyQuery);
        if (opt.isEmpty()) {
            return "[HyColonies] Colônia não encontrada: " + colonyQuery;
        }
        ColonySite site = opt.get();
        String deny = requireManage(actor, site);
        if (deny != null) {
            return deny;
        }
        ColonyPermissions.ChangeResult res = site.getPermissions().removeCustomRank(rank);
        if (res.success()) {
            logPermission(site, actor, "Permissões: " + res.message());
            plugin.saveRegistryQuietly();
        }
        return "[HyColonies] " + res.message();
    }

    private void logPermission(ColonySite site, PermissionService.Actor actor, String message) {
        String uuid = actor != null && !actor.console() && actor.uuid() != null ? actor.uuid().toString() : null;
        site.getEventLog().add(registry().getCurrentDay(), ColonyEventCategory.PERMISSION, message,
                uuid, actor != null ? actor.displayName() : null);
    }

    // ------------------------------------------------------------------ log

    public String log(PermissionService.Actor actor, String colonyQuery, String category, Integer page) {
        Optional<ColonySite> opt = resolveColony(colonyQuery);
        if (opt.isEmpty()) {
            return "[HyColonies] Colônia não encontrada: " + colonyQuery;
        }
        ColonySite site = opt.get();
        String deny = denyMessage(actor, site.getId(), ColonyAction.ACCESS_UI);
        if (deny != null) {
            return deny;
        }
        observe();
        ColonyEventCategory cat = null;
        if (category != null && !category.isBlank()) {
            Optional<ColonyEventCategory> parsed = ColonyEventCategory.parse(category);
            if (parsed.isEmpty()) {
                List<String> names = new ArrayList<>();
                for (ColonyEventCategory c : ColonyEventCategory.values()) {
                    names.add(c.name());
                }
                return "[HyColonies] Categoria desconhecida: " + category + ". Categorias: " + String.join(", ", names);
            }
            cat = parsed.get();
        }
        return formatLog(site, cat, page != null ? page : 1);
    }

    public static String formatLog(ColonySite site, ColonyEventCategory cat, int page) {
        ColonyEventLog log = site.getEventLog();
        List<ColonyEventEntry> filtered = log.filter(cat);
        int pages = ColonyEventLog.pageCount(filtered.size(), ColonyEventLog.PAGE_SIZE);
        int p = Math.max(1, Math.min(page, pages));
        StringBuilder sb = new StringBuilder("[HyColonies] Registro de eventos de ").append(site.getName())
                .append(cat != null ? " [" + cat.getDisplayName() + "]" : "")
                .append(" - pagina ").append(p).append("/").append(pages)
                .append(" (").append(filtered.size()).append(" registro(s), limite ").append(ColonyEventLog.getMaxEntries()).append(")");
        List<ColonyEventEntry> entries = log.page(cat, p, ColonyEventLog.PAGE_SIZE);
        if (entries.isEmpty()) {
            sb.append("\n Nenhum evento registrado ainda.");
        }
        for (ColonyEventEntry e : entries) {
            sb.append("\n ").append(e.formatLine());
        }
        return sb.toString();
    }
}
