package com.hycolonies.hytale.map;

import com.hycolonies.core.permission.ColonyAction;
import com.hycolonies.hytale.HyColoniesPlugin;
import com.hycolonies.hytale.permission.GovernanceCommandSupport;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.command.system.arguments.system.FlagArg;
import com.hypixel.hytale.server.core.command.system.arguments.system.OptionalArg;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.core.command.system.arguments.types.ArgTypes;
import com.hypixel.hytale.server.core.command.system.basecommands.CommandBase;

/**
 * /hycolonies flag [--colony] : shows the colony flag.
 * /hycolonies flag color --colony=<c> --color=<cor>
 * /hycolonies flag emblem --colony=<c> --pattern=<padrao> --primary=<cor> --secondary=<cor>
 */
public final class FlagSubCommand extends CommandBase {

    private final HyColoniesPlugin plugin;
    private final OptionalArg<String> colonyArg;
    private final FlagArg textArg;

    public FlagSubCommand(HyColoniesPlugin plugin) {
        super("flag", "Open the colony flag editor (or show text with --text).");
        addAliases("bandeira");
        this.plugin = plugin;
        this.colonyArg = withOptionalArg("colony", "Colony id or name", ArgTypes.STRING);
        this.textArg = withFlagArg("text", "Print flag details as chat text instead of opening the UI.");
        addSubCommand(new Color());
        addSubCommand(new Emblem());
        addSubCommand(new com.hycolonies.hytale.ui.UiScreenCommands.Open(plugin, "ui", "Open the colony flag editor (Bandeira da Colonia).", com.hycolonies.hytale.ui.UiScreenCommands.Screen.FLAG));
    }

    @Override
    protected void executeSync(CommandContext context) {
        String colony = colonyArg.provided(context) ? colonyArg.get(context) : null;
        String denied = GovernanceCommandSupport.deny(context, colony, ColonyAction.ACCESS_UI);
        if (denied != null) {
            context.sendMessage(Message.raw(denied));
            return;
        }
        MapFlagCommands c = ColonyIdentityRuntime.commands();
        if (context.isPlayer() && !textArg.provided(context)) {
            var site = c != null ? c.resolveColony(colony) : plugin.getCoordinator().getRegistry().findSite(colony == null ? "" : colony);
            if (site.isEmpty()) {
                context.sendMessage(Message.raw("[HyColonies] Colonia nao encontrada: " + colony));
                return;
            }
            String siteId = site.get().getId();
            Ref<EntityStore> ref = context.senderAsPlayerRef();
            if (ref != null && ref.isValid()) {
                Store<EntityStore> store = ref.getStore();
                World world = store.getExternalData().getWorld();
                world.execute(() -> {
                    if (!ref.isValid()) {
                        return;
                    }
                    PlayerRef playerRef = store.getComponent(ref, PlayerRef.getComponentType());
                    Player player = store.getComponent(ref, Player.getComponentType());
                    if (playerRef != null && player != null) {
                        player.getPageManager().openCustomPage(ref, store,
                                new com.hycolonies.hytale.ui.FlagEditorPage(playerRef, plugin, world, siteId));
                    }
                });
                return;
            }
        }
        context.sendMessage(Message.raw(c == null ? "[HyColonies] Bandeira indisponivel." : c.flagShow(colony)));
    }

    static final class Color extends CommandBase {
        private final OptionalArg<String> colonyArg;
        private final OptionalArg<String> colorArg;

        Color() {
            super("color", "Set the colony colour (owner or officer).");
            addAliases("cor");
            this.colonyArg = withOptionalArg("colony", "Colony id or name", ArgTypes.STRING);
            this.colorArg = withOptionalArg("color", "Colour name, e.g. blue, vermelho", ArgTypes.STRING);
        }

        @Override
        protected void executeSync(CommandContext context) {
            MapFlagCommands c = ColonyIdentityRuntime.commands();
            if (c == null) {
                context.sendMessage(Message.raw("[HyColonies] Bandeira indisponivel."));
                return;
            }
            String colony = colonyArg.provided(context) ? colonyArg.get(context) : null;
            String color = colorArg.provided(context) ? colorArg.get(context) : null;
            context.sendMessage(Message.raw(c.flagColor(GovernanceCommandSupport.actorOf(context), colony, color)));
        }
    }

    static final class Emblem extends CommandBase {
        private final OptionalArg<String> colonyArg;
        private final OptionalArg<String> patternArg;
        private final OptionalArg<String> primaryArg;
        private final OptionalArg<String> secondaryArg;

        Emblem() {
            super("emblem", "Set the colony emblem pattern and colours (owner or officer).");
            addAliases("emblema");
            this.colonyArg = withOptionalArg("colony", "Colony id or name", ArgTypes.STRING);
            this.patternArg = withOptionalArg("pattern", "Pattern id, e.g. cross", ArgTypes.STRING);
            this.primaryArg = withOptionalArg("primary", "Primary colour", ArgTypes.STRING);
            this.secondaryArg = withOptionalArg("secondary", "Secondary colour", ArgTypes.STRING);
        }

        @Override
        protected void executeSync(CommandContext context) {
            MapFlagCommands c = ColonyIdentityRuntime.commands();
            if (c == null) {
                context.sendMessage(Message.raw("[HyColonies] Bandeira indisponivel."));
                return;
            }
            String colony = colonyArg.provided(context) ? colonyArg.get(context) : null;
            String pattern = patternArg.provided(context) ? patternArg.get(context) : null;
            String primary = primaryArg.provided(context) ? primaryArg.get(context) : null;
            String secondary = secondaryArg.provided(context) ? secondaryArg.get(context) : null;
            context.sendMessage(Message.raw(c.flagEmblem(GovernanceCommandSupport.actorOf(context), colony,
                    pattern, primary, secondary)));
        }
    }
}
