package com.hycolonies.hytale.map;

import com.hycolonies.core.permission.ColonyAction;
import com.hycolonies.hytale.HyColoniesPlugin;
import com.hycolonies.hytale.permission.GovernanceCommandSupport;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.arguments.system.OptionalArg;
import com.hypixel.hytale.server.core.command.system.arguments.types.ArgTypes;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractPlayerCommand;
import com.hypixel.hytale.server.core.command.system.basecommands.CommandBase;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

/** /hycolonies map [--colony] : ASCII "Planta da cidade"; subcommands ui and markers. */
public final class MapSubCommand extends CommandBase {

    private final OptionalArg<String> colonyArg;

    public MapSubCommand(HyColoniesPlugin plugin) {
        super("map", "Show the colony city plan (Planta da cidade) as text.");
        addAliases("planta");
        this.colonyArg = withOptionalArg("colony", "Colony id or name", ArgTypes.STRING);
        addSubCommand(new Ui(plugin));
        addSubCommand(new Markers());
    }

    static MapFlagCommands cmds(HyColoniesPlugin plugin) {
        MapFlagCommands c = ColonyIdentityRuntime.commands();
        if (c == null) {
            c = new MapFlagCommands(plugin);
            ColonyIdentityRuntime.set(ColonyIdentityRuntime.banners(), c);
        }
        return c;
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
        if (c == null) {
            context.sendMessage(Message.raw("[HyColonies] Mapa indisponivel."));
            return;
        }
        context.sendMessage(Message.raw(c.map(colony, MapFlagCommands.defaultWorld())));
    }

    /** /hycolonies map ui [--colony]: opens the Town Hall "Planta da cidade" page. */
    static final class Ui extends AbstractPlayerCommand {
        private final HyColoniesPlugin plugin;
        private final OptionalArg<String> colonyArg;

        Ui(HyColoniesPlugin plugin) {
            super("ui", "Open the Town Hall city plan page (Planta da cidade).");
            this.plugin = plugin;
            this.colonyArg = withOptionalArg("colony", "Colony id or name", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext context, Store<EntityStore> store, Ref<EntityStore> ref,
                               PlayerRef playerRef, World world) {
            String colony = colonyArg.provided(context) ? colonyArg.get(context) : null;
            var site = cmds(plugin).resolveColony(colony);
            if (site.isEmpty()) {
                context.sendMessage(Message.raw("[HyColonies] Colônia não encontrada: " + colony));
                return;
            }
            String denied = GovernanceCommandSupport.deny(playerRef, site.get().getId(), ColonyAction.ACCESS_UI);
            if (denied != null) {
                context.sendMessage(Message.raw(denied));
                return;
            }
            Player player = store.getComponent(ref, Player.getComponentType());
            if (player == null) {
                context.sendMessage(Message.raw("[HyColonies] Não foi possivel abrir a tela."));
                return;
            }
            player.getPageManager().openCustomPage(ref, store,
                    new com.hycolonies.hytale.ui.ColonyMapPage(playerRef, plugin, world, site.get().getId()));
        }
    }

    /** /hycolonies map markers [--colony]: lists the native world-map markers of the colony. */
    static final class Markers extends CommandBase {
        private final OptionalArg<String> colonyArg;

        Markers() {
            super("markers", "List the colony markers shown on the native world map.");
            this.colonyArg = withOptionalArg("colony", "Colony id or name", ArgTypes.STRING);
        }

        @Override
        protected void executeSync(CommandContext context) {
            String colony = colonyArg.provided(context) ? colonyArg.get(context) : null;
            MapFlagCommands c = ColonyIdentityRuntime.commands();
            if (c == null) {
                context.sendMessage(Message.raw("[HyColonies] Mapa indisponivel."));
                return;
            }
            context.sendMessage(Message.raw(c.markers(colony, GovernanceCommandSupport.actorOf(context))));
        }
    }
}
