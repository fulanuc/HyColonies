package com.hycolonies.hytale;

import com.hycolonies.core.ColonySite;
import com.hycolonies.hytale.preview.CityCanePlanningTracker;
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
import com.hypixel.hytale.server.core.command.system.arguments.system.FlagArg;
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
        addSubCommand(new DebugGrowthSubCommand(handler));
        addSubCommand(new BuildingsSubCommand(handler));
        addSubCommand(new PlaceBuildingSubCommand(plugin, handler));
        addSubCommand(new UpgradeBuildingSubCommand(handler));
        addSubCommand(new HireSubCommand(handler));
        addSubCommand(new FireSubCommand(handler));
        addSubCommand(new HouseSubCommand(handler));
        addSubCommand(new UnhouseSubCommand(handler));
        addSubCommand(new WarehouseSubCommand(handler, plugin));
        addSubCommand(new DebugSpeedSubCommand(plugin));
        addSubCommand(new DebugBuildSubCommand(plugin));
        addSubCommand(new RequestsSubCommand(handler));
        addSubCommand(new ClipboardSubCommand(handler));
        addSubCommand(new FulfillSubCommand(handler));
        addSubCommand(new CouriersSubCommand(handler));
        addSubCommand(new MinStockSubCommand(handler));
        addSubCommand(new RepairSubCommand(handler));
        addSubCommand(new DeconstructSubCommand(handler));
        addSubCommand(new com.hycolonies.hytale.permission.PermsSubCommand(plugin));
        addSubCommand(new com.hycolonies.hytale.permission.LogSubCommand(plugin));
        addSubCommand(new com.hycolonies.hytale.map.MapSubCommand(plugin));
        addSubCommand(new com.hycolonies.hytale.map.FlagSubCommand(plugin));
        addSubCommand(new com.hycolonies.hytale.ui.UiScreenCommands.Open(plugin, "menu", "Open the City Cane quick menu.", com.hycolonies.hytale.ui.UiScreenCommands.Screen.CANE));
    }

    /** Admin debug command: instantly build/upgrade buildings with real diagram blocks and roof rotations. */
    private static final class DebugBuildSubCommand extends CommandBase {
        private final HyColoniesPlugin plugin;
        private final OptionalArg<String> colonyArg;
        private final OptionalArg<String> buildingArg;
        private final FlagArg allArg;
        private final OptionalArg<Integer> levelArg;

        DebugBuildSubCommand(HyColoniesPlugin plugin) {
            super("debugbuild", "Admin debug: instantly complete/upgrade colony buildings with real diagram blocks.");
            this.plugin = plugin;
            this.colonyArg = withOptionalArg("colony", "Colony id or name", ArgTypes.STRING);
            this.buildingArg = withOptionalArg("building", "Building id or type (e.g. town_hall)", ArgTypes.STRING);
            this.allArg = withFlagArg("all", "Build/upgrade all buildings in the colony");
            this.levelArg = withOptionalArg("level", "Target building level (1..5)", ArgTypes.INTEGER);
            requirePermission("hycolonies.admin.debugbuild");
        }

        @Override
        protected void executeSync(CommandContext context) {
            String colony = colonyArg.provided(context) ? colonyArg.get(context) : null;
            String building = buildingArg.provided(context) ? buildingArg.get(context) : null;
            boolean all = allArg.provided(context);
            Integer level = levelArg.provided(context) ? levelArg.get(context) : null;
            var reg = plugin.getCoordinator().getRegistry();
            var res = com.hycolonies.core.building.DebugBuildService.execute(
                    reg, colony, building, all, level, reg.getCurrentDay());
            if (!res.success()) {
                context.sendMessage(Message.raw(res.message()));
                return;
            }
            World world = resolveWorld(context);
            if (world != null) {
                world.execute(() -> {
                    int totalBlocks = 0;
                    for (var entry : res.built()) {
                        totalBlocks += plugin.getSettlementBuilder().materializeBuildingOnWorldThread(
                                world, entry.building(), entry.blueprint(), entry.targetLevel());
                    }
                    if (res.site() != null) {
                        com.hycolonies.core.housing.HousingRegistry.reconcile(res.site());
                        com.hycolonies.core.housing.HousingRegistry.autoAssign(res.site());
                    }
                    var banners = com.hycolonies.hytale.map.ColonyIdentityRuntime.banners();
                    if (banners != null && res.site() != null) {
                        banners.update(world, res.site());
                    }
                    plugin.saveRegistryQuietly();
                    context.sendMessage(Message.raw(res.message() + " [" + totalBlocks + " blocos colocados]"));
                });
            } else {
                if (res.site() != null) {
                    com.hycolonies.core.housing.HousingRegistry.reconcile(res.site());
                    com.hycolonies.core.housing.HousingRegistry.autoAssign(res.site());
                }
                plugin.saveRegistryQuietly();
                context.sendMessage(Message.raw(res.message() + " [sem mundo ativo; salvo no registro]"));
            }
        }

        private static World resolveWorld(CommandContext context) {
            if (context.isPlayer()) {
                try {
                    com.hypixel.hytale.component.Ref<com.hypixel.hytale.server.core.universe.world.storage.EntityStore> ref = context.senderAsPlayerRef();
                    if (ref != null && ref.isValid()) {
                        return ref.getStore().getExternalData().getWorld();
                    }
                } catch (RuntimeException ignored) {
                    // fall through to default world
                }
            }
            return com.hycolonies.hytale.map.MapFlagCommands.defaultWorld();
        }
    }

    /** Admin debug build speed multiplier (physical and simulated construction). */
    private static final class DebugSpeedSubCommand extends CommandBase {
        private final HyColoniesPlugin plugin;
        private final OptionalArg<String> multiplierArg;

        DebugSpeedSubCommand(HyColoniesPlugin plugin) {
            super("debugspeed", "Admin debug: multiply builder speed (physical and simulated). 1 = normal.");
            this.plugin = plugin;
            this.multiplierArg = withOptionalArg("multiplier", "Speed multiplier, e.g. 50", ArgTypes.STRING);
            requirePermission("hycolonies.admin.debugspeed");
        }

        @Override
        protected void executeSync(CommandContext context) {
            String raw = multiplierArg.provided(context) ? multiplierArg.get(context) : null;
            context.sendMessage(Message.raw(plugin.applyDebugSpeed(raw)));
        }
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
            String denied = com.hycolonies.hytale.permission.GovernanceCommandSupport.deny(context, colony, com.hycolonies.core.permission.ColonyAction.ACCESS_UI);
            if (denied != null) {
                context.sendMessage(Message.raw(denied));
                return;
            }
            com.hycolonies.hytale.permission.GovernanceCommandSupport.begin(context);
            context.sendMessage(Message.raw(handler.handleCitizens(colony)));
            com.hycolonies.hytale.permission.GovernanceCommandSupport.end();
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

    /** Hidden admin-only debug view of the NPC growth governor. */
    private static final class DebugGrowthSubCommand extends CommandBase {
        private final HyColoniesCommandHandler handler;

        DebugGrowthSubCommand(HyColoniesCommandHandler handler) {
            super("debuggrowth", "Admin debug: hidden NPC city growth governor state.");
            this.handler = handler;
            requirePermission("hycolonies.admin.debuggrowth");
        }

        @Override
        protected void executeSync(CommandContext context) {
            context.sendMessage(Message.raw(handler.handleDebugGrowth()));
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
            super("found", "Found a new player colony at your current coordinates; the Builder raises the Town Hall and Builder's Hut from diagramas.");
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
            com.hycolonies.hytale.permission.GovernanceCommandSupport.recordFounder(name, playerRef);
            Optional<ColonySite> created = plugin.getCoordinator().getRegistry().findSite(name);
            if (created.isPresent()) {
                msg += " " + plugin.foundColonyByBlueprints(world, created.get());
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
            int[] spot = com.hycolonies.core.movement.ColonistGroundResolver.pickSpawnSpot(site, 0, 1);
            int standY = SettlementBuilder.resolveWalkableGroundY(world, site, spot[0], spot[2], spot[1] - 1);
            Teleport tp = Teleport.createForPlayer(
                    world,
                    new Vector3d(spot[0] + 0.5, standY + 0.5, spot[2] + 0.5),
                    Rotation3f.ZERO
            );
            store.putComponent(ref, Teleport.getComponentType(), tp);
            context.sendMessage(Message.raw(
                    "[HyColonies] Teleportado para " + site.getName() + " (" + spot[0] + ", " + standY + ", " + spot[2] + ")."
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
            // Blueprint path: same as /hycolonies debugbuild <id> --all (no procedural blocks).
            var reg = plugin.getCoordinator().getRegistry();
            var res = com.hycolonies.core.building.DebugBuildService.execute(
                    reg, site.getId(), null, true, null, reg.getCurrentDay());
            if (!res.success()) {
                context.sendMessage(Message.raw(res.message()));
                return;
            }
            world.execute(() -> {
                int totalBlocks = 0;
                for (var entry : res.built()) {
                    totalBlocks += plugin.getSettlementBuilder().materializeBuildingOnWorldThread(
                            world, entry.building(), entry.blueprint(), entry.targetLevel());
                }
                if (res.site() != null) {
                    com.hycolonies.core.housing.HousingRegistry.reconcile(res.site());
                    com.hycolonies.core.housing.HousingRegistry.autoAssign(res.site());
                }
                var banners = com.hycolonies.hytale.map.ColonyIdentityRuntime.banners();
                if (banners != null) {
                    banners.update(world, res.site());
                }
                plugin.saveRegistryQuietly();
                context.sendMessage(Message.raw(res.message() + " [" + totalBlocks + " blocos colocados]"));
            });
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
                        "[HyColonies] Tier inválido: " + requestedTier + ". Use /hycolonies cane [1|2|3|4]."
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
                context.sendMessage(Message.raw("[HyColonies] Não foi possivel acessar seu inventario."));
                return;
            }
            ItemStackTransaction tx = combined.addItemStack(caneStack);
            if (tx != null && tx.succeeded()) {
                context.sendMessage(Message.raw(
                        "[HyColonies] Você recebeu " + tier.getDisplayName()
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

    private static final class BuildingsSubCommand extends CommandBase {
        private final HyColoniesCommandHandler handler;
        private final OptionalArg<String> colonyArg;

        BuildingsSubCommand(HyColoniesCommandHandler handler) {
            super("buildings", "List buildings and active build orders in a colony.");
            this.handler = handler;
            this.colonyArg = withOptionalArg("colony", "Colony id or name", ArgTypes.STRING);
        }

        @Override
        protected void executeSync(CommandContext context) {
            String colony = colonyArg.provided(context) ? colonyArg.get(context) : null;
            String denied = com.hycolonies.hytale.permission.GovernanceCommandSupport.deny(context, colony, com.hycolonies.core.permission.ColonyAction.ACCESS_UI);
            if (denied != null) {
                context.sendMessage(Message.raw(denied));
                return;
            }
            com.hycolonies.hytale.permission.GovernanceCommandSupport.begin(context);
            context.sendMessage(Message.raw(handler.handleBuildings(colony)));
            com.hycolonies.hytale.permission.GovernanceCommandSupport.end();
        }
    }

    private static final class PlaceBuildingSubCommand extends AbstractPlayerCommand {
        private final HyColoniesPlugin plugin;
        private final HyColoniesCommandHandler handler;
        private final RequiredArg<String> colonyArg;
        private final RequiredArg<String> typeArg;
        private final OptionalArg<String> variantArg;

        PlaceBuildingSubCommand(HyColoniesPlugin plugin, HyColoniesCommandHandler handler) {
            super("placebuilding", "Place a new building diagrama at your current location.");
            this.plugin = plugin;
            this.handler = handler;
            this.colonyArg = withRequiredArg("colony", "Colony id or name", ArgTypes.STRING);
            this.typeArg = withRequiredArg("type", "TOWN_HALL|HOUSE|BUILDER_HUT|FARM|LUMBER_CAMP|WAREHOUSE", ArgTypes.STRING);
            this.variantArg = withOptionalArg("variant", "Diagrama variant id", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext context, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef playerRef, World world) {
            TransformComponent tc = store.getComponent(ref, TransformComponent.getComponentType());
            int x = tc != null ? (int) Math.floor(tc.getPosition().x()) : 0;
            int y = tc != null ? (int) Math.floor(tc.getPosition().y()) : 64;
            int z = tc != null ? (int) Math.floor(tc.getPosition().z()) : 0;
            y = SettlementBuilder.resolveSurfaceY(world, x, z, y);
            String variant = variantArg.provided(context) ? variantArg.get(context) : null;
            String denied = com.hycolonies.hytale.permission.GovernanceCommandSupport.deny(playerRef, colonyArg.get(context), com.hycolonies.core.permission.ColonyAction.PLACE_BUILDING);
            if (denied != null) {
                context.sendMessage(Message.raw(denied));
                return;
            }
            var placeBp = com.hycolonies.core.building.BuildingType.parse(typeArg.get(context)).flatMap(t -> {
                var reg = com.hycolonies.core.building.BlueprintRegistry.getInstance();
                String v = variantArg.provided(context) ? variantArg.get(context) : null;
                return reg.getBlueprint(t, v).or(() -> java.util.Optional.ofNullable(reg.getDefault(t)));
            });
            if (placeBp.isPresent() && plugin.getSettlementBuilder().isMostlyDeepWater(world, placeBp.get().footprintBounds(x, y, z, 0), y)) {
                context.sendMessage(Message.raw("[HyColonies] Colocação bloqueada: a maior parte do footprint está em água profunda."));
                return;
            }
            com.hycolonies.hytale.permission.GovernanceCommandSupport.begin(playerRef);
            context.sendMessage(Message.raw(handler.handlePlaceBuilding(
                    colonyArg.get(context), typeArg.get(context), variant, x, y, z, 0, false
            )));
            com.hycolonies.hytale.permission.GovernanceCommandSupport.end();
        }
    }

    private static final class UpgradeBuildingSubCommand extends AbstractPlayerCommand {
        private final HyColoniesCommandHandler handler;
        private final RequiredArg<String> colonyArg;
        private final RequiredArg<String> buildingArg;

        UpgradeBuildingSubCommand(HyColoniesCommandHandler handler) {
            super("upgrade", "Request an upgrade for a colony building (Town Hall requires matching City Cane tier).");
            this.handler = handler;
            this.colonyArg = withRequiredArg("colony", "Colony id or name", ArgTypes.STRING);
            this.buildingArg = withRequiredArg("building", "Building id", ArgTypes.STRING);
        }

        @Override
        protected void execute(CommandContext context, Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef playerRef, World world) {
            int heldTier = CityCanePlanningTracker.readHeldCityCane(ref, store)
                    .map(CityCaneTier::getTier)
                    .orElse(0);
            String denied = com.hycolonies.hytale.permission.GovernanceCommandSupport.deny(playerRef, colonyArg.get(context), com.hycolonies.core.permission.ColonyAction.UPGRADE_BUILDING);
            if (denied != null) {
                context.sendMessage(Message.raw(denied));
                return;
            }
            com.hycolonies.hytale.permission.GovernanceCommandSupport.begin(playerRef);
            context.sendMessage(Message.raw(handler.handleUpgradeBuilding(
                    colonyArg.get(context),
                    buildingArg.get(context),
                    heldTier,
                    SettlementBuilder.createWorldBlockReader(world),
                    HytaleWarehouseChestBridge.createContainerReader(world)
            )));
        }
    }

    private static final class HireSubCommand extends CommandBase {
        private final HyColoniesCommandHandler handler;
        private final RequiredArg<String> colonyArg;
        private final RequiredArg<String> buildingArg;
        private final RequiredArg<String> colonistArg;

        HireSubCommand(HyColoniesCommandHandler handler) {
            super("hire", "Assign a colonist to work at a building.");
            this.handler = handler;
            this.colonyArg = withRequiredArg("colony", "Colony id or name", ArgTypes.STRING);
            this.buildingArg = withRequiredArg("building", "Building id", ArgTypes.STRING);
            this.colonistArg = withRequiredArg("colonist", "Colonist id or name", ArgTypes.STRING);
        }

        @Override
        protected void executeSync(CommandContext context) {
            String denied = com.hycolonies.hytale.permission.GovernanceCommandSupport.deny(
                    context, colonyArg.get(context), com.hycolonies.core.permission.ColonyAction.HIRE_FIRE);
            if (denied != null) {
                context.sendMessage(Message.raw(denied));
                return;
            }
            com.hycolonies.hytale.permission.GovernanceCommandSupport.begin(context);
            context.sendMessage(Message.raw(handler.handleHire(
                    colonyArg.get(context), buildingArg.get(context), colonistArg.get(context))));
        }
    }

    private static final class FireSubCommand extends CommandBase {
        private final HyColoniesCommandHandler handler;
        private final RequiredArg<String> colonyArg;
        private final RequiredArg<String> colonistArg;

        FireSubCommand(HyColoniesCommandHandler handler) {
            super("fire", "Unassign a colonist from their workplace.");
            this.handler = handler;
            this.colonyArg = withRequiredArg("colony", "Colony id or name", ArgTypes.STRING);
            this.colonistArg = withRequiredArg("colonist", "Colonist id or name", ArgTypes.STRING);
        }

        @Override
        protected void executeSync(CommandContext context) {
            String denied = com.hycolonies.hytale.permission.GovernanceCommandSupport.deny(
                    context, colonyArg.get(context), com.hycolonies.core.permission.ColonyAction.HIRE_FIRE);
            if (denied != null) {
                context.sendMessage(Message.raw(denied));
                return;
            }
            com.hycolonies.hytale.permission.GovernanceCommandSupport.begin(context);
            context.sendMessage(Message.raw(handler.handleFire(
                    colonyArg.get(context), colonistArg.get(context))));
        }
    }

    private static final class HouseSubCommand extends CommandBase {
        private final HyColoniesCommandHandler handler;
        private final RequiredArg<String> colonyArg;
        private final RequiredArg<String> buildingArg;
        private final RequiredArg<String> colonistArg;

        HouseSubCommand(HyColoniesCommandHandler handler) {
            super("house", "Assign a colonist to live in a residential building.");
            this.handler = handler;
            this.colonyArg = withRequiredArg("colony", "Colony id or name", ArgTypes.STRING);
            this.buildingArg = withRequiredArg("building", "Building id", ArgTypes.STRING);
            this.colonistArg = withRequiredArg("colonist", "Colonist id or name", ArgTypes.STRING);
        }

        @Override
        protected void executeSync(CommandContext context) {
            String denied = com.hycolonies.hytale.permission.GovernanceCommandSupport.deny(
                    context, colonyArg.get(context), com.hycolonies.core.permission.ColonyAction.HIRE_FIRE);
            if (denied != null) {
                context.sendMessage(Message.raw(denied));
                return;
            }
            com.hycolonies.hytale.permission.GovernanceCommandSupport.begin(context);
            context.sendMessage(Message.raw(handler.handleHouse(
                    colonyArg.get(context), buildingArg.get(context), colonistArg.get(context))));
        }
    }

    private static final class UnhouseSubCommand extends CommandBase {
        private final HyColoniesCommandHandler handler;
        private final RequiredArg<String> colonyArg;
        private final RequiredArg<String> colonistArg;

        UnhouseSubCommand(HyColoniesCommandHandler handler) {
            super("unhouse", "Remove a colonist from their house.");
            this.handler = handler;
            this.colonyArg = withRequiredArg("colony", "Colony id or name", ArgTypes.STRING);
            this.colonistArg = withRequiredArg("colonist", "Colonist id or name", ArgTypes.STRING);
        }

        @Override
        protected void executeSync(CommandContext context) {
            String denied = com.hycolonies.hytale.permission.GovernanceCommandSupport.deny(
                    context, colonyArg.get(context), com.hycolonies.core.permission.ColonyAction.HIRE_FIRE);
            if (denied != null) {
                context.sendMessage(Message.raw(denied));
                return;
            }
            com.hycolonies.hytale.permission.GovernanceCommandSupport.begin(context);
            context.sendMessage(Message.raw(handler.handleUnhouse(
                    colonyArg.get(context), colonistArg.get(context))));
        }
    }

    private static final class WarehouseSubCommand extends CommandBase {
        private final HyColoniesCommandHandler handler;
        private final OptionalArg<String> colonyArg;

        WarehouseSubCommand(HyColoniesCommandHandler handler, HyColoniesPlugin plugin) {
            super("warehouse", "Show Warehouse storage and pending items (use 'warehouse ui' for screen).");
            this.handler = handler;
            this.colonyArg = withOptionalArg("colony", "Colony id or name", ArgTypes.STRING);
            addSubCommand(new com.hycolonies.hytale.ui.UiScreenCommands.Open(
                    plugin, "ui", "Open the Warehouse screen (Armazém).",
                    com.hycolonies.hytale.ui.UiScreenCommands.Screen.WAREHOUSE));
        }

        @Override
        protected void executeSync(CommandContext context) {
            String colony = colonyArg.provided(context) ? colonyArg.get(context) : null;
            String denied = com.hycolonies.hytale.permission.GovernanceCommandSupport.deny(
                    context, colony, com.hycolonies.core.permission.ColonyAction.OPEN_CONTAINERS);
            if (denied != null) {
                context.sendMessage(Message.raw(denied));
                return;
            }
            context.sendMessage(Message.raw(handler.handleWarehouse(colony)));
        }
    }

    private static final class RequestsSubCommand extends CommandBase {
        private final HyColoniesCommandHandler handler;
        private final OptionalArg<String> colonyArg;

        RequestsSubCommand(HyColoniesCommandHandler handler) {
            super("requests", "List open material and tool requests for a colony.");
            this.handler = handler;
            this.colonyArg = withOptionalArg("colony", "Colony id or name", ArgTypes.STRING);
        }

        @Override
        protected void executeSync(CommandContext context) {
            String colony = colonyArg.provided(context) ? colonyArg.get(context) : null;
            context.sendMessage(Message.raw(handler.handleRequests(colony)));
        }
    }

    private static final class ClipboardSubCommand extends CommandBase {
        private final HyColoniesCommandHandler handler;
        private final OptionalArg<String> colonyArg;

        ClipboardSubCommand(HyColoniesCommandHandler handler) {
            super("clipboard", "Show the MineColonies-style Clipboard summary of open requests.");
            this.handler = handler;
            this.colonyArg = withOptionalArg("colony", "Colony id or name", ArgTypes.STRING);
        }

        @Override
        protected void executeSync(CommandContext context) {
            String colony = colonyArg.provided(context) ? colonyArg.get(context) : null;
            context.sendMessage(Message.raw(handler.handleClipboard(colony)));
        }
    }

    private static final class FulfillSubCommand extends CommandBase {
        private final HyColoniesCommandHandler handler;
        private final RequiredArg<String> colonyArg;
        private final RequiredArg<String> requestArg;
        private final OptionalArg<Integer> qtyArg;

        FulfillSubCommand(HyColoniesCommandHandler handler) {
            super("fulfill", "Fulfill an open colony request from player/admin supply.");
            this.handler = handler;
            this.colonyArg = withRequiredArg("colony", "Colony id or name", ArgTypes.STRING);
            this.requestArg = withRequiredArg("request", "Request id", ArgTypes.STRING);
            this.qtyArg = withOptionalArg("qty", "Quantity to deliver", ArgTypes.INTEGER);
        }

        @Override
        protected void executeSync(CommandContext context) {
            String denied = com.hycolonies.hytale.permission.GovernanceCommandSupport.deny(
                    context, colonyArg.get(context), com.hycolonies.core.permission.ColonyAction.MANAGE_REQUESTS);
            if (denied != null) {
                context.sendMessage(Message.raw(denied));
                return;
            }
            com.hycolonies.hytale.permission.GovernanceCommandSupport.begin(context);
            int qty = qtyArg.provided(context) ? qtyArg.get(context) : 64;
            context.sendMessage(Message.raw(handler.handleFulfill(
                    colonyArg.get(context), requestArg.get(context), qty)));
        }
    }

    private static final class CouriersSubCommand extends CommandBase {
        private final HyColoniesCommandHandler handler;
        private final OptionalArg<String> colonyArg;

        CouriersSubCommand(HyColoniesCommandHandler handler) {
            super("couriers", "Show Courier Hut delivery tasks for a colony.");
            this.handler = handler;
            this.colonyArg = withOptionalArg("colony", "Colony id or name", ArgTypes.STRING);
        }

        @Override
        protected void executeSync(CommandContext context) {
            String colony = colonyArg.provided(context) ? colonyArg.get(context) : null;
            context.sendMessage(Message.raw(handler.handleCouriers(colony)));
        }
    }

    private static final class MinStockSubCommand extends CommandBase {
        private final HyColoniesCommandHandler handler;
        private final RequiredArg<String> colonyArg;
        private final RequiredArg<String> buildingArg;
        private final OptionalArg<String> itemArg;
        private final OptionalArg<Integer> qtyArg;

        MinStockSubCommand(HyColoniesCommandHandler handler) {
            super("minstock", "View or set minimum stock rules for a building.");
            this.handler = handler;
            this.colonyArg = withRequiredArg("colony", "Colony id or name", ArgTypes.STRING);
            this.buildingArg = withRequiredArg("building", "Building id", ArgTypes.STRING);
            this.itemArg = withOptionalArg("item", "Item id", ArgTypes.STRING);
            this.qtyArg = withOptionalArg("qty", "Minimum quantity (0 to remove)", ArgTypes.INTEGER);
        }

        @Override
        protected void executeSync(CommandContext context) {
            String denied = com.hycolonies.hytale.permission.GovernanceCommandSupport.deny(
                    context, colonyArg.get(context), com.hycolonies.core.permission.ColonyAction.OPEN_CONTAINERS);
            if (denied != null) {
                context.sendMessage(Message.raw(denied));
                return;
            }
            com.hycolonies.hytale.permission.GovernanceCommandSupport.begin(context);
            String item = itemArg.provided(context) ? itemArg.get(context) : null;
            Integer qty = qtyArg.provided(context) ? qtyArg.get(context) : null;
            context.sendMessage(Message.raw(handler.handleMinStock(
                    colonyArg.get(context), buildingArg.get(context), item, qty)));
        }
    }

    private static final class RepairSubCommand extends CommandBase {
        private final HyColoniesCommandHandler handler;
        private final RequiredArg<String> colonyArg;
        private final RequiredArg<String> buildingArg;

        RepairSubCommand(HyColoniesCommandHandler handler) {
            super("repair", "Queue a Builder repair order for an existing building.");
            this.handler = handler;
            this.colonyArg = withRequiredArg("colony", "Colony id or name", ArgTypes.STRING);
            this.buildingArg = withRequiredArg("building", "Building id", ArgTypes.STRING);
        }

        @Override
        protected void executeSync(CommandContext context) {
            String denied = com.hycolonies.hytale.permission.GovernanceCommandSupport.deny(
                    context, colonyArg.get(context), com.hycolonies.core.permission.ColonyAction.REPAIR_BUILDING);
            if (denied != null) {
                context.sendMessage(Message.raw(denied));
                return;
            }
            com.hycolonies.hytale.permission.GovernanceCommandSupport.begin(context);
            context.sendMessage(Message.raw(handler.handleRepair(
                    colonyArg.get(context), buildingArg.get(context))));
        }
    }

    private static final class DeconstructSubCommand extends CommandBase {
        private final HyColoniesCommandHandler handler;
        private final RequiredArg<String> colonyArg;
        private final RequiredArg<String> buildingArg;

        DeconstructSubCommand(HyColoniesCommandHandler handler) {
            super("deconstruct", "Queue a Builder deconstruction order (stores recovered blocks in Warehouse).");
            this.handler = handler;
            this.colonyArg = withRequiredArg("colony", "Colony id or name", ArgTypes.STRING);
            this.buildingArg = withRequiredArg("building", "Building id", ArgTypes.STRING);
        }

        @Override
        protected void executeSync(CommandContext context) {
            String denied = com.hycolonies.hytale.permission.GovernanceCommandSupport.deny(
                    context, colonyArg.get(context), com.hycolonies.core.permission.ColonyAction.DECONSTRUCT_BUILDING);
            if (denied != null) {
                context.sendMessage(Message.raw(denied));
                return;
            }
            com.hycolonies.hytale.permission.GovernanceCommandSupport.begin(context);
            context.sendMessage(Message.raw(handler.handleDeconstruct(
                    colonyArg.get(context), buildingArg.get(context))));
        }
    }
}
