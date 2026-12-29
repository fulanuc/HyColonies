package com.hycolonies.hytale.permission;

import com.hycolonies.hytale.HyColoniesPlugin;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.arguments.system.FlagArg;
import com.hypixel.hytale.server.core.command.system.arguments.system.OptionalArg;
import com.hypixel.hytale.server.core.command.system.arguments.types.ArgTypes;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractPlayerCommand;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.core.command.system.basecommands.CommandBase;

/** /hycolonies log [--colony] [--category] [--page] : Town Hall event log (Registro de eventos). */
public final class LogSubCommand extends CommandBase {

    private final HyColoniesPlugin plugin;
    private final OptionalArg<String> colonyArg;
    private final OptionalArg<String> categoryArg;
    private final OptionalArg<Integer> pageArg;
    private final FlagArg textArg;

    public LogSubCommand(HyColoniesPlugin plugin) {
        super("log", "Open the colony event log UI (or show text with --text).");
        GovernanceCommandSupport.init(new ColonyGovernanceCommands(plugin));
        this.plugin = plugin;
        this.colonyArg = withOptionalArg("colony", "Colony id or name", ArgTypes.STRING);
        this.categoryArg = withOptionalArg("category", "BUILDING|COLONIST|RAID|TRADE|REQUEST|WAREHOUSE|PERMISSION|GATHERING|GROWTH|SYSTEM", ArgTypes.STRING);
        this.pageArg = withOptionalArg("page", "Page number (1 = newest)", ArgTypes.INTEGER);
        this.textArg = withFlagArg("text", "Print event log as chat text instead of opening the UI.");
        addSubCommand(new Ui(plugin));
    }

    @Override
    protected void executeSync(CommandContext context) {
        String colony = colonyArg.provided(context) ? colonyArg.get(context) : null;
        String category = categoryArg.provided(context) ? categoryArg.get(context) : null;
        Integer page = pageArg.provided(context) ? pageArg.get(context) : null;
        if (context.isPlayer() && !textArg.provided(context) && category == null && page == null) {
            var site = GovernanceCommandSupport.commands().resolveColony(colony);
            if (site.isEmpty()) {
                context.sendMessage(Message.raw("[HyColonies] Colonia nao encontrada: " + colony));
                return;
            }
            String siteId = site.get().getId();
            String denied = GovernanceCommandSupport.deny(context, siteId,
                    com.hycolonies.core.permission.ColonyAction.ACCESS_UI);
            if (denied != null) {
                context.sendMessage(Message.raw(denied));
                return;
            }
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
                                new com.hycolonies.hytale.ui.EventLogPage(playerRef, plugin, world, siteId));
                    }
                });
                return;
            }
        }
        context.sendMessage(Message.raw(GovernanceCommandSupport.commands().log(
                GovernanceCommandSupport.actorOf(context), colony, category, page)));
    }

    /** /hycolonies log ui [--colony]: opens the Town Hall event log page. */
    static final class Ui extends AbstractPlayerCommand {
        private final HyColoniesPlugin plugin;
        private final OptionalArg<String> colonyArg;

        Ui(HyColoniesPlugin plugin) {
            super("ui", "Open the Town Hall event log page (Registro de eventos).");
            this.plugin = plugin;
            this.colonyArg = withOptionalArg("colony", "Colony id or name", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext context, Store<EntityStore> store, Ref<EntityStore> ref,
                               PlayerRef playerRef, World world) {
            String colony = colonyArg.provided(context) ? colonyArg.get(context) : null;
            var site = GovernanceCommandSupport.commands().resolveColony(colony);
            if (site.isEmpty()) {
                context.sendMessage(Message.raw("[HyColonies] Colonia nao encontrada: " + colony));
                return;
            }
            String denied = GovernanceCommandSupport.deny(playerRef, site.get().getId(),
                    com.hycolonies.core.permission.ColonyAction.ACCESS_UI);
            if (denied != null) {
                context.sendMessage(Message.raw(denied));
                return;
            }
            Player player = store.getComponent(ref, Player.getComponentType());
            if (player == null) {
                context.sendMessage(Message.raw("[HyColonies] Nao foi possivel abrir a tela."));
                return;
            }
            player.getPageManager().openCustomPage(ref, store,
                    new com.hycolonies.hytale.ui.EventLogPage(playerRef, plugin, world, site.get().getId()));
        }
    }
}
