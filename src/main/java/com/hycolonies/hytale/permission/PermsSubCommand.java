package com.hycolonies.hytale.permission;

import com.hycolonies.core.permission.PermissionService;
import com.hycolonies.hytale.HyColoniesPlugin;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.arguments.system.OptionalArg;
import com.hypixel.hytale.server.core.command.system.arguments.types.ArgTypes;
import com.hypixel.hytale.server.core.command.system.basecommands.CommandBase;

/**
 * /hycolonies perms [--colony] lists ranks and players. Subcommands: add, set, remove, rank,
 * addrank, removerank. Changes require MANAGE_PERMISSIONS (Owner by default) or the console.
 */
public final class PermsSubCommand extends CommandBase {

    private final OptionalArg<String> colonyArg;

    public PermsSubCommand(HyColoniesPlugin plugin) {
        super("perms", "Town Hall permissions: list ranks/players, add/set/remove players, edit rank actions.");
        GovernanceCommandSupport.init(new ColonyGovernanceCommands(plugin));
        this.colonyArg = withOptionalArg("colony", "Colony id or name", ArgTypes.STRING);
        addSubCommand(new AddOrSet(false));
        addSubCommand(new AddOrSet(true));
        addSubCommand(new Remove());
        addSubCommand(new RankAction());
        addSubCommand(new AddRank());
        addSubCommand(new RemoveRank());
    }

    private static ColonyGovernanceCommands gov() {
        return GovernanceCommandSupport.commands();
    }

    private static String opt(OptionalArg<String> arg, CommandContext ctx) {
        return arg.provided(ctx) ? arg.get(ctx) : null;
    }

    @Override
    protected void executeSync(CommandContext context) {
        PermissionService.Actor actor = GovernanceCommandSupport.actorOf(context);
        context.sendMessage(Message.raw(gov().list(actor, opt(colonyArg, context))));
    }

    private static final class AddOrSet extends CommandBase {
        private final boolean add;
        private final OptionalArg<String> colonyArg;
        private final OptionalArg<String> playerArg;
        private final OptionalArg<String> rankArg;

        AddOrSet(boolean add) {
            super(add ? "add" : "set", add
                    ? "Add a player to the colony permissions with a rank."
                    : "Set the rank of a player in the colony permissions.");
            this.add = add;
            this.colonyArg = withOptionalArg("colony", "Colony id or name", ArgTypes.STRING);
            this.playerArg = withOptionalArg("player", "Player name or UUID", ArgTypes.STRING);
            this.rankArg = withOptionalArg("rank", "OWNER|OFFICER|FRIEND|NEUTRAL|HOSTILE|custom", ArgTypes.STRING);
        }

        @Override
        protected void executeSync(CommandContext context) {
            context.sendMessage(Message.raw(gov().setRank(GovernanceCommandSupport.actorOf(context),
                    opt(colonyArg, context), opt(playerArg, context), opt(rankArg, context), add)));
        }
    }

    private static final class Remove extends CommandBase {
        private final OptionalArg<String> colonyArg;
        private final OptionalArg<String> playerArg;

        Remove() {
            super("remove", "Remove a player from the colony permissions (back to Neutral).");
            this.colonyArg = withOptionalArg("colony", "Colony id or name", ArgTypes.STRING);
            this.playerArg = withOptionalArg("player", "Player name or UUID", ArgTypes.STRING);
        }

        @Override
        protected void executeSync(CommandContext context) {
            context.sendMessage(Message.raw(gov().remove(GovernanceCommandSupport.actorOf(context),
                    opt(colonyArg, context), opt(playerArg, context))));
        }
    }

    private static final class RankAction extends CommandBase {
        private final OptionalArg<String> colonyArg;
        private final OptionalArg<String> rankArg;
        private final OptionalArg<String> actionArg;
        private final OptionalArg<String> allowArg;

        RankAction() {
            super("rank", "Allow or deny an action for a rank.");
            this.colonyArg = withOptionalArg("colony", "Colony id or name", ArgTypes.STRING);
            this.rankArg = withOptionalArg("rank", "Rank id", ArgTypes.STRING);
            this.actionArg = withOptionalArg("action", "Action id, e.g. PLACE_BLOCKS", ArgTypes.STRING);
            this.allowArg = withOptionalArg("allow", "true or false", ArgTypes.STRING);
        }

        @Override
        protected void executeSync(CommandContext context) {
            context.sendMessage(Message.raw(gov().rankAction(GovernanceCommandSupport.actorOf(context),
                    opt(colonyArg, context), opt(rankArg, context), opt(actionArg, context), opt(allowArg, context))));
        }
    }

    private static final class AddRank extends CommandBase {
        private final OptionalArg<String> colonyArg;
        private final OptionalArg<String> rankArg;

        AddRank() {
            super("addrank", "Create a custom rank (starts with Neutral permissions).");
            this.colonyArg = withOptionalArg("colony", "Colony id or name", ArgTypes.STRING);
            this.rankArg = withOptionalArg("rank", "New rank name", ArgTypes.STRING);
        }

        @Override
        protected void executeSync(CommandContext context) {
            String rank = opt(rankArg, context);
            if (rank == null) {
                context.sendMessage(Message.raw("[HyColonies] Uso: /hycolonies perms addrank --colony <id> --rank <nome>"));
                return;
            }
            context.sendMessage(Message.raw(gov().addRank(GovernanceCommandSupport.actorOf(context), opt(colonyArg, context), rank)));
        }
    }

    private static final class RemoveRank extends CommandBase {
        private final OptionalArg<String> colonyArg;
        private final OptionalArg<String> rankArg;

        RemoveRank() {
            super("removerank", "Delete a custom rank.");
            this.colonyArg = withOptionalArg("colony", "Colony id or name", ArgTypes.STRING);
            this.rankArg = withOptionalArg("rank", "Custom rank name", ArgTypes.STRING);
        }

        @Override
        protected void executeSync(CommandContext context) {
            String rank = opt(rankArg, context);
            if (rank == null) {
                context.sendMessage(Message.raw("[HyColonies] Uso: /hycolonies perms removerank --colony <id> --rank <nome>"));
                return;
            }
            context.sendMessage(Message.raw(gov().removeRank(GovernanceCommandSupport.actorOf(context), opt(colonyArg, context), rank)));
        }
    }
}
