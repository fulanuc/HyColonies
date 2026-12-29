package com.hycolonies.core.flag;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.SiteOriginType;
import com.hycolonies.core.eventlog.ColonyEventCategory;
import com.hycolonies.core.eventlog.ColonyEventEntry;
import com.hycolonies.core.permission.ColonyRank;
import com.hycolonies.core.permission.PermissionService;

import java.util.Optional;

/**
 * Flag rules: defaults for NPC settlements, validation of command input, owner/officer permission
 * and event-log entries. Pure logic, no Hytale types.
 */
public final class FlagService {

    private FlagService() {
    }

    public record Result(boolean success, String message) {
        public static Result ok(String m) { return new Result(true, m); }
        public static Result fail(String m) { return new Result(false, m); }
    }

    /** Deterministic default flag derived from the site id (and origin). */
    public static ColonyFlag defaultFlag(ColonySite site) {
        String key = site == null || site.getId() == null ? "colony" : site.getId();
        long h = 0xcbf29ce484222325L;
        for (int i = 0; i < key.length(); i++) {
            h ^= key.charAt(i);
            h *= 0x100000001b3L;
        }
        h ^= (h >>> 29);
        ColonyColor[] colors = ColonyColor.values();
        EmblemPattern[] patterns = EmblemPattern.values();
        ColonyColor color = colors[(int) Math.floorMod(h, colors.length)];
        EmblemPattern pattern = patterns[(int) Math.floorMod(h >>> 8, patterns.length)];
        if (site != null && site.getOriginType() == SiteOriginType.ABANDONED_RUIN) {
            color = ColonyColor.GRAY;
        }
        ColonyColor secondary = Math.floorMod(h >>> 16, 3) == 0 ? ColonyColor.BLACK : ColonyColor.WHITE;
        if (secondary == color) {
            secondary = ColonyColor.YELLOW;
        }
        return new ColonyFlag(color, pattern, color, secondary);
    }

    /** Returns the site flag, assigning the deterministic default when none is stored. */
    public static ColonyFlag flagOf(ColonySite site) {
        ColonyFlag f = site.getFlag();
        if (f == null) {
            f = defaultFlag(site);
            site.setFlag(f);
        }
        f.ensureInitialized();
        return f;
    }

    /** Only the owner and officers may change the flag (console always may; unenforced colonies are open). */
    public static Optional<String> denyManage(ColonySite site, PermissionService.Actor actor) {
        if (site == null || actor == null || actor.console() || !PermissionService.isEnabled()) {
            return Optional.empty();
        }
        if (site.getOriginType() != SiteOriginType.PLAYER_COLONY) {
            return Optional.empty();
        }
        var perms = site.getPermissions();
        if (!perms.hasOwner()) {
            return Optional.empty();
        }
        String rank = perms.rankIdOf(actor.uuid());
        if (ColonyRank.OWNER.equals(rank) || ColonyRank.OFFICER.equals(rank)) {
            return Optional.empty();
        }
        return Optional.of("Somente o dono ou um oficial pode mudar a bandeira de " + site.getName()
                + " (seu cargo: " + perms.rankLabel(rank) + ").");
    }

    public static Result setColor(ColonySite site, String rawColor, PermissionService.Actor actor, long day) {
        Optional<ColonyColor> c = ColonyColor.parse(rawColor);
        if (c.isEmpty()) {
            return Result.fail("Cor invalida: " + rawColor + ". Cores: " + ColonyColor.listNames());
        }
        ColonyFlag f = flagOf(site);
        ColonyColor before = f.getColor();
        f.setColor(c.get());
        f.setCustomized(true);
        log(site, day, actor, "Bandeira: cor da colonia mudou de " + before.getDisplayName()
                + " para " + c.get().getDisplayName() + ".");
        return Result.ok("Cor da colonia " + site.getName() + " agora e " + c.get().getDisplayName() + ".");
    }

    public static Result setEmblem(ColonySite site, String rawPattern, String rawPrimary, String rawSecondary,
                                   PermissionService.Actor actor, long day) {
        Optional<EmblemPattern> p = EmblemPattern.parse(rawPattern);
        if (p.isEmpty()) {
            return Result.fail("Padrao invalido: " + rawPattern + ". Padroes: " + EmblemPattern.listNames());
        }
        ColonyFlag f = flagOf(site);
        ColonyColor primary = f.getPrimary();
        if (rawPrimary != null && !rawPrimary.isBlank()) {
            Optional<ColonyColor> c = ColonyColor.parse(rawPrimary);
            if (c.isEmpty()) {
                return Result.fail("Cor primaria invalida: " + rawPrimary + ". Cores: " + ColonyColor.listNames());
            }
            primary = c.get();
        }
        ColonyColor secondary = f.getSecondary();
        if (rawSecondary != null && !rawSecondary.isBlank()) {
            Optional<ColonyColor> c = ColonyColor.parse(rawSecondary);
            if (c.isEmpty()) {
                return Result.fail("Cor secundaria invalida: " + rawSecondary + ". Cores: " + ColonyColor.listNames());
            }
            secondary = c.get();
        }
        f.setEmblem(p.get(), primary, secondary);
        f.setCustomized(true);
        log(site, day, actor, "Bandeira: emblema mudou para " + p.get().getDisplayName() + " ("
                + primary.getDisplayName() + " / " + secondary.getDisplayName() + ").");
        String msg = "Emblema de " + site.getName() + ": " + p.get().getDisplayName() + ", primaria "
                + primary.getDisplayName() + ", secundaria " + secondary.getDisplayName() + ".";
        if (primary == secondary) {
            msg += " Aviso: primaria e secundaria iguais; o desenho fica pouco visivel.";
        }
        return Result.ok(msg);
    }

    private static void log(ColonySite site, long day, PermissionService.Actor actor, String message) {
        try {
            String uuid = actor != null && actor.uuid() != null ? actor.uuid().toString() : null;
            String name = actor != null ? actor.displayName() : null;
            site.getEventLog().add(new ColonyEventEntry(day, System.currentTimeMillis(),
                    ColonyEventCategory.SYSTEM, message, uuid, name));
        } catch (RuntimeException ignored) {
            // logging must never break the command
        }
    }

    public static String describe(ColonySite site) {
        ColonyFlag f = flagOf(site);
        StringBuilder sb = new StringBuilder("[HyColonies] Bandeira de ").append(site.getName())
                .append(" (").append(site.getId()).append(")\n ")
                .append(f.describe());
        sb.append("\n Origem: ").append(f.isCustomized() ? "definida por jogador" : "padrao automatico");
        sb.append("\n Estandarte: bloco ").append(FlagAssets.bannerStateBlockId(f))
                .append(" | Textura: ").append(FlagAssets.bannerTexturePath(f))
                .append(" | Mascara do emblema: Blocks/HyColonies/Banners/masks/emblem_")
                .append(f.getPattern().id()).append("_32.png");
        sb.append("\n Uso: /hycolonies flag color --colony=").append(site.getId()).append(" --color=<cor>")
                .append(" | /hycolonies flag emblem --colony=").append(site.getId())
                .append(" --pattern=<padrao> --primary=<cor> --secondary=<cor>");
        return sb.toString();
    }
}
