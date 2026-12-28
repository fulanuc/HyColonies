package com.hycolonies.hytale;

import com.hycolonies.core.ColonySite;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.CombinedItemContainer;
import com.hypixel.hytale.server.core.inventory.transaction.ItemStackTransaction;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.arguments.system.DefaultArg;
import com.hypixel.hytale.server.core.command.system.arguments.system.OptionalArg;
import com.hypixel.hytale.server.core.command.system.arguments.system.RequiredArg;
import com.hypixel.hytale.server.core.command.system.arguments.types.ArgTypes;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractCommandCollection;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractPlayerCommand;
import com.hypixel.hytale.server.core.command.system.basecommands.CommandBase;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.entity.teleport.Teleport;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.joml.Vector3d;

import java.util.Optional;

/**
 * Hytale 0.8.x command tree for /hycolonies (alias /hyc).
 */
public class HyColoniesCommand extends AbstractCommandCollection {

    public HyColoniesCommand(HyColoniesPlugin plugin, HyColoniesCommandHandler handler) {
        super("hycolonies", "Manage and inspect the HyColonies living-world simulation.");
        addAliases("hyc");

        addSubCommand(new StatusSubCommand(handler));
        addSubCommand(new ListSubCommand(handler));
        addSubCommand(new InspectSubCommand(handler));
        addSubCommand(new CitizensSubCommand(handler));
        addSubCommand(new CitizenSubCommand(handler));
        addSubCommand(new TickSubCommand(handler));
        addSubCommand(new CaravansSubCommand(handler));
        addSubCommand(new DiplomacySubCommand(handler));
        addSubCommand(new FoundSubCommand(plugin, handler));
        addSubCommand(new UiSubCommand(plugin));
        addSubCommand(new TeleportSubCommand(plugin));
        addSubCommand(new BuildSubCommand(plugin));
        addSubCommand(new PlaceSubCommand(plugin));
        addSubCommand(new CancelSubCommand(plugin));
        addSubCommand(new CameraSubCommand(plugin));
        addSubCommand(new CaneSubCommand());
    }

    private static final class StatusSubCommand extends CommandBase {
        private final HyColoniesCommandHandler handler;

        StatusSubCommand(HyColoniesCommandHandler handler) {
            super("status", "Show HyColonies world simulation status.");
            this.handler = handler;
        }

        @Override
        protected void executeSync(CommandContext context) {
            context.sendMessage(Message.raw(handler.handleStatus()));
        }
    }

    private static final class ListSubCommand extends CommandBase {
        private final HyColoniesCommandHandler handler;

        ListSubCommand(HyColoniesCommandHandler handler) {
            super("list", "List all registered ruins and living colonies.");
            this.handler = handler;
        }

        @Override
        protected void executeSync(CommandContext context) {
            context.sendMessage(Message.raw(handler.handleList()));
        }
    }

    private static final class InspectSubCommand extends CommandBase {
        private final HyColoniesCommandHandler handler;
        private final RequiredArg<String> idArg;

        InspectSubCommand(HyColoniesCommandHandler handler) {
            super("inspect", "Inspect detailed economy and defense metrics of a colony.");
            this.handler = handler;
            this.idArg = withRequiredArg("id", "Colony or site ID", ArgTypes.STRING);
        }

        @Override
        protected void executeSync(CommandContext context) {
            context.sendMessage(Message.raw(handler.handleInspect(context.get(idArg))));
        }
    }

    private static final class CitizensSubCommand extends CommandBase {
        private final HyColoniesCommandHandler handler;
        private final OptionalArg<String> colonyArg;

        CitizensSubCommand(HyColoniesCommandHandler handler) {
            super("citizens", "List individual colonists and their RPG levels.");
            addAliases("colonists");
            this.handler = handler;
            this.colonyArg = withOptionalArg("colony", "Optional colony ID or name", ArgTypes.STRING);
        }

        @Override
        protected void executeSync(CommandContext context) {
            String colony = context.provided(colonyArg) ? context.get(colonyArg) : null;
            context.sendMessage(Message.raw(handler.handleCitizens(colony)));
        }
    }

    private static final class CitizenSubCommand extends CommandBase {
        private final HyColoniesCommandHandler handler;
        private final RequiredArg<String> idArg;

        CitizenSubCommand(HyColoniesCommandHandler handler) {
            super("citizen", "Inspect all 11 skills and stats of an individual colonist.");
            this.handler = handler;
            this.idArg = withRequiredArg("id", "Colonist ID or name", ArgTypes.STRING);
        }

        @Override
        protected void executeSync(CommandContext context) {
            context.sendMessage(Message.raw(handler.handleCitizenInspect(context.get(idArg))));
        }
    }

    private static final class TickSubCommand extends CommandBase {
        private final HyColoniesCommandHandler handler;
        private final DefaultArg<Integer> daysArg;

        TickSubCommand(HyColoniesCommandHandler handler) {
            super("tick", "Advance the living-world simulation by N days.");
            this.handler = handler;
            this.daysArg = withDefaultArg("days", "Number of days to simulate", ArgTypes.INTEGER, 1, "1");
        }

        @Override
        protected void executeSync(CommandContext context) {
            Integer days = context.get(daysArg);
            context.sendMessage(Message.raw(handler.handleTick(days != null ? days : 1)));
        }
    }

    private static final class CaravansSubCommand extends CommandBase {
        private final HyColoniesCommandHandler handler;

        CaravansSubCommand(HyColoniesCommandHandler handler) {
            super("caravans", "Show recent and active inter-colony trade caravans.");
            this.handler = handler;
        }

        @Override
        protected void executeSync(CommandContext context) {
            context.sendMessage(Message.raw(handler.handleCaravans()));
        }
    }

    private static final class DiplomacySubCommand extends CommandBase {
        private final HyColoniesCommandHandler handler;

        DiplomacySubCommand(HyColoniesCommandHandler handler) {
            super("diplomacy", "Show pairwise diplomatic reputation between colonies.");
            this.handler = handler;
        }

        @Override
        protected void executeSync(CommandContext context) {
            context.sendMessage(Message.raw(handler.handleDiplomacy()));
        }
    }

    private static final class FoundSubCommand extends AbstractPlayerCommand {
        private final HyColoniesPlugin plugin;
        private final HyColoniesCommandHandler handler;
        private final RequiredArg<String> nameArg;
        private final OptionalArg<String> specArg;

        FoundSubCommand(HyColoniesPlugin plugin, HyColoniesCommandHandler handler) {
            super("found", "Found a new player colony at your current coordinates and build it immediately.");
            this.plugin = plugin;
            this.handler = handler;
            this.nameArg = withRequiredArg("name", "Name of the new colony", ArgTypes.STRING);
            this.specArg = withOptionalArg("specialization", "FARMING|MINING|LOGGING|SMITHING|TRADE_HUB|MIXED", ArgTypes.STRING);
        }

        @Override
        protected void execute(
                CommandContext context,
                Store<EntityStore> store,
                Ref<EntityStore> ref,
                PlayerRef playerRef,
                World world
        ) {
            String name = context.get(nameArg);
            String spec = context.provided(specArg) ? context.get(specArg) : null;
            TransformComponent tc = store.getComponent(ref, TransformComponent.getComponentType());
            int px = tc != null ? (int) Math.floor(tc.getPosition().x()) : 0;
            int py = tc != null ? (int) Math.floor(tc.getPosition().y()) : 64;
            int pz = tc != null ? (int) Math.floor(tc.getPosition().z()) : 0;

            String msg = handler.handleFound(name, spec, px, py, pz);
            Optional<ColonySite> created = plugin.getCoordinator().getRegistry().findSite(name);
            if (created.isPresent()) {
                int blocks = plugin.materializeColonyNow(world, created.get(), false);
                msg += " Construindo " + blocks + " blocos e populando NPCs...";
            }
            context.sendMessage(Message.raw(msg));
        }
    }

    private static final class UiSubCommand extends AbstractPlayerCommand {
        private final HyColoniesPlugin plugin;

        UiSubCommand(HyColoniesPlugin plugin) {
            super("ui", "Open the native HyColonies in-game management panel.");
            this.plugin = plugin;
        }

        @Override
        protected void execute(
                CommandContext context,
                Store<EntityStore> store,
                Ref<EntityStore> ref,
                PlayerRef playerRef,
                World world
        ) {
            Player player = store.getComponent(ref, Player.getComponentType());
            if (player == null) {
                context.sendMessage(Message.raw("[HyColonies] Unable to resolve Player component for UI."));
                return;
            }
            player.getPageManager().openCustomPage(ref, store, new HyColoniesOverviewPage(playerRef, plugin, world));
        }
    }

    private static final class TeleportSubCommand extends AbstractPlayerCommand {
        private final HyColoniesPlugin plugin;
        private final RequiredArg<String> idArg;

        TeleportSubCommand(HyColoniesPlugin plugin) {
            super("tp", "Teleport to a registered colony or ruin site.");
            this.plugin = plugin;
            this.idArg = withRequiredArg("id", "Colony or site ID", ArgTypes.STRING);
        }

        @Override
        protected void execute(
                CommandContext context,
                Store<EntityStore> store,
                Ref<EntityStore> ref,
                PlayerRef playerRef,
                World world
        ) {
            String id = context.get(idArg);
            Optional<ColonySite> opt = plugin.getCoordinator().getRegistry().findSite(id);
            if (opt.isEmpty()) {
                context.sendMessage(Message.raw("[HyColonies] Colony not found: " + id));
                return;
            }
            ColonySite site = opt.get();
            int surfaceY = SettlementBuilder.resolveSurfaceY(world, site.getX(), site.getZ(), site.getY());
            Teleport tp = Teleport.createForPlayer(
                    world,
                    new Vector3d(site.getX() + 0.5, surfaceY + 1.5, site.getZ() + 0.5),
                    Rotation3f.ZERO
            );
            store.putComponent(ref, Teleport.getComponentType(), tp);
            context.sendMessage(Message.raw(
                    "[HyColonies] Teleportado para " + site.getName() + " (" + site.getX() + ", " + surfaceY + ", " + site.getZ() + ")."
            ));
        }
    }

    private static final class BuildSubCommand extends AbstractPlayerCommand {
        private final HyColoniesPlugin plugin;
        private final RequiredArg<String> idArg;

        BuildSubCommand(HyColoniesPlugin plugin) {
            super("build", "Materialize or rebuild a colony's physical structures at its coordinates.");
            this.plugin = plugin;
            this.idArg = withRequiredArg("id", "Colony or site ID", ArgTypes.STRING);
        }

        @Override
        protected void execute(
                CommandContext context,
                Store<EntityStore> store,
                Ref<EntityStore> ref,
                PlayerRef playerRef,
                World world
        ) {
            String id = context.get(idArg);
            Optional<ColonySite> opt = plugin.getCoordinator().getRegistry().findSite(id);
            if (opt.isEmpty()) {
                context.sendMessage(Message.raw("[HyColonies] Colony not found: " + id));
                return;
            }
            ColonySite site = opt.get();
            int blocks = plugin.materializeColonyNow(world, site, true);
            plugin.saveRegistryQuietly();
            context.sendMessage(Message.raw(
                    "[HyColonies] Construcao fisica disparada para " + site.getName()
                            + " (" + site.getStage() + ", " + blocks + " blocos)."
            ));
        }
    }

    private static final class PlaceSubCommand extends AbstractPlayerCommand {
        private final HyColoniesPlugin plugin;
        private final RequiredArg<String> nameArg;
        private final OptionalArg<String> specArg;

        PlaceSubCommand(HyColoniesPlugin plugin) {
            super("place", "Enter bird's-eye grid placement view with live wireframe preview and UI controls.");
            this.plugin = plugin;
            this.nameArg = withRequiredArg("name", "Name of the new colony", ArgTypes.STRING);
            this.specArg = withOptionalArg("specialization", "FARMING|MINING|LOGGING|SMITHING|TRADE_HUB|MIXED", ArgTypes.STRING);
        }

        @Override
        protected void execute(
                CommandContext context,
                Store<EntityStore> store,
                Ref<EntityStore> ref,
                PlayerRef playerRef,
                World world
        ) {
            String name = context.get(nameArg);
            String spec = context.provided(specArg) ? context.get(specArg) : null;
            plugin.getBirdEyePlacement().begin(playerRef, ref, store, world, name, spec);
        }
    }

    private static final class CancelSubCommand extends AbstractPlayerCommand {
        private final HyColoniesPlugin plugin;

        CancelSubCommand(HyColoniesPlugin plugin) {
            super("cancel", "Cancel bird's-eye colony placement and restore the normal camera.");
            this.plugin = plugin;
        }

        @Override
        protected void execute(
                CommandContext context,
                Store<EntityStore> store,
                Ref<EntityStore> ref,
                PlayerRef playerRef,
                World world
        ) {
            context.sendMessage(Message.raw(plugin.getBirdEyePlacement().cancel(playerRef, ref, store)));
        }
    }

    private static final class CameraSubCommand extends AbstractCommandCollection {
        CameraSubCommand(HyColoniesPlugin plugin) {
            super("camera", "HyColonies camera helpers.");
            addSubCommand(new CameraResetSubCommand(plugin));
        }
    }

    private static final class CameraResetSubCommand extends AbstractPlayerCommand {
        private final HyColoniesPlugin plugin;

        CameraResetSubCommand(HyColoniesPlugin plugin) {
            super("reset", "Leave bird's-eye placement and restore the normal camera.");
            this.plugin = plugin;
        }

        @Override
        protected void execute(
                CommandContext context,
                Store<EntityStore> store,
                Ref<EntityStore> ref,
                PlayerRef playerRef,
                World world
        ) {
            BirdEyePlacementController controller = plugin.getBirdEyePlacement();
            if (controller.getSessions().isPlacing(playerRef.getUuid())) {
                context.sendMessage(Message.raw(controller.cancel(playerRef, ref, store)));
                return;
            }
            BirdEyeWireframePreview.clear(playerRef);
            BirdEyeCameraRig.restoreNormal(playerRef, ref, store);
            context.sendMessage(Message.raw("[HyColonies] Camera normal restaurada."));
        }
    }

    private static final class CaneSubCommand extends AbstractPlayerCommand {
        private final OptionalArg<Integer> tierArg;

        CaneSubCommand() {
            super("cane", "Give yourself a City Cane (tier 1..4) for bird's-eye colony placement.");
            this.tierArg = withOptionalArg("tier", "City Cane tier: 1 (Emerald), 2 (Zephyr), 3 (Sapphire), or 4 (Ruby)", ArgTypes.INTEGER);
        }

        @Override
        protected void execute(
                CommandContext context,
                Store<EntityStore> store,
                Ref<EntityStore> ref,
                PlayerRef playerRef,
                World world
        ) {
            int requestedTier = context.provided(tierArg) ? context.get(tierArg) : 1;
            Optional<CityCaneTier> optTier = CityCaneTier.fromTierNumber(requestedTier);
            if (optTier.isEmpty()) {
                context.sendMessage(Message.raw(
                        "[HyColonies] Tier invalido: " + requestedTier + ". Use /hycolonies cane [1|2|3|4]."
                ));
                return;
            }
            CityCaneTier tier = optTier.get();
            ItemStack caneStack = new ItemStack(tier.getItemId(), 1);
            CombinedItemContainer combined = InventoryComponent.getCombined(
                    store,
                    ref,
                    InventoryComponent.Hotbar.getComponentType(),
                    InventoryComponent.Storage.getComponentType()
            );
            if (combined == null) {
                context.sendMessage(Message.raw("[HyColonies] Nao foi possivel acessar seu inventario."));
                return;
            }
            ItemStackTransaction tx = combined.addItemStack(caneStack);
            if (tx != null && tx.succeeded()) {
                context.sendMessage(Message.raw(
                        "[HyColonies] Voce recebeu " + tier.getDisplayName()
                                + " (" + tier.getItemId() + ") — raio " + tier.getMaxRadius()
                                + "m, altura maxima de camera " + tier.getMaxCameraHeight() + "m."
                ));
            } else {
                context.sendMessage(Message.raw(
                        "[HyColonies] Inventario cheio! Libere um espaco para receber " + tier.getDisplayName() + "."
                ));
            }
        }
    }
}
