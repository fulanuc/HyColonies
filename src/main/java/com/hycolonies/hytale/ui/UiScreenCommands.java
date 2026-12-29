package com.hycolonies.hytale.ui;

import com.hycolonies.core.permission.ColonyAction;
import com.hycolonies.hytale.HyColoniesPlugin;
import com.hycolonies.hytale.map.ColonyIdentityRuntime;
import com.hycolonies.hytale.map.MapFlagCommands;
import com.hycolonies.hytale.permission.GovernanceCommandSupport;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.arguments.system.OptionalArg;
import com.hypixel.hytale.server.core.command.system.arguments.types.ArgTypes;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractPlayerCommand;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.entity.entities.player.pages.CustomUIPage;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

/** Player subcommands that open the Direction B screens: warehouse ui, flag ui, cane. */
public final class UiScreenCommands {

    private UiScreenCommands() {
    }

    public enum Screen { WAREHOUSE, FLAG, CANE }

    public static final class Open extends AbstractPlayerCommand {
        private final HyColoniesPlugin plugin;
        private final Screen screen;
        private final OptionalArg<String> colonyArg;

        public Open(HyColoniesPlugin plugin, String name, String description, Screen screen) {
            super(name, description);
            this.plugin = plugin;
            this.screen = screen;
            this.colonyArg = withOptionalArg("colony", "Colony id or name", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext context, Store<EntityStore> store, Ref<EntityStore> ref,
                               PlayerRef playerRef, World world) {
            String colony = colonyArg.provided(context) ? colonyArg.get(context) : null;
            MapFlagCommands cmds = ColonyIdentityRuntime.commands();
            var site = cmds != null ? cmds.resolveColony(colony)
                    : plugin.getCoordinator().getRegistry().findSite(colony == null ? "" : colony);
            if (site.isEmpty() && screen == Screen.CANE) {
                site = ColonyTabs.activeColony(plugin);
            }
            String id = site.map(s -> s.getId()).orElse(null);
            if (id == null && screen != Screen.CANE) {
                context.sendMessage(Message.raw("[HyColonies] Colônia não encontrada: " + colony));
                return;
            }
            if (id != null) {
                String denied = GovernanceCommandSupport.deny(playerRef, id, ColonyAction.ACCESS_UI);
                if (denied != null) {
                    context.sendMessage(Message.raw(denied));
                    return;
                }
            }
            if (screen == Screen.CANE
                    && com.hycolonies.hytale.preview.CityCanePlanningTracker.readHeldCityCane(ref, store).isEmpty()) {
                context.sendMessage(Message.raw("[HyColonies] Segure o City Cane para abrir o menu."));
                return;
            }
            Player player = store.getComponent(ref, Player.getComponentType());
            if (player == null) {
                context.sendMessage(Message.raw("[HyColonies] Não foi possivel abrir a tela."));
                return;
            }
            CustomUIPage page = switch (screen) {
                case WAREHOUSE -> new WarehousePage(playerRef, plugin, world, id);
                case FLAG -> new FlagEditorPage(playerRef, plugin, world, id);
                case CANE -> new CityCaneMenuPage(playerRef, plugin, world, id);
            };
            player.getPageManager().openCustomPage(ref, store, page);
        }
    }
}
