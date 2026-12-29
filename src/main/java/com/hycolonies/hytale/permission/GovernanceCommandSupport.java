package com.hycolonies.hytale.permission;

import com.hycolonies.core.eventlog.ColonyEventObserver;
import com.hycolonies.core.permission.ColonyAction;
import com.hycolonies.core.permission.PermissionService;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.universe.PlayerRef;

import java.util.UUID;

/** Bridges Hytale command contexts to the permission checks and the event-log actor. */
public final class GovernanceCommandSupport {

    private static volatile ColonyGovernanceCommands commands;

    private GovernanceCommandSupport() {
    }

    public static void init(ColonyGovernanceCommands c) {
        commands = c;
    }

    public static ColonyGovernanceCommands commands() {
        return commands;
    }

    public static PermissionService.Actor actorOf(CommandContext context) {
        if (context == null) {
            return PermissionService.Actor.server();
        }
        try {
            if (context.isPlayer()) {
                UUID uuid = context.sender().getUuid();
                return PermissionService.Actor.player(uuid, context.sender().getUsername());
            }
        } catch (RuntimeException ignored) {
            // fall through to console
        }
        return PermissionService.Actor.server();
    }

    public static PermissionService.Actor actorOf(PlayerRef playerRef) {
        if (playerRef == null) {
            return PermissionService.Actor.server();
        }
        return PermissionService.Actor.player(playerRef.getUuid(), playerRef.getUsername());
    }

    /** Denial message if the actor may not perform the action in the colony, otherwise null. */
    public static String deny(CommandContext context, String colonyQuery, ColonyAction action) {
        ColonyGovernanceCommands c = commands;
        if (c == null) {
            return null;
        }
        return c.denyMessage(actorOf(context), colonyQuery, action);
    }

    public static String deny(PlayerRef playerRef, String colonyQuery, ColonyAction action) {
        ColonyGovernanceCommands c = commands;
        if (c == null) {
            return null;
        }
        return c.denyMessage(actorOf(playerRef), colonyQuery, action);
    }

    /** Marks the actor for event-log attribution during the following mutation. */
    public static void begin(CommandContext context) {
        ColonyEventObserver.get().setCurrentActor(actorOf(context));
    }

    public static void begin(PlayerRef playerRef) {
        ColonyEventObserver.get().setCurrentActor(actorOf(playerRef));
    }

    public static void end() {
        ColonyEventObserver.get().clearCurrentActor();
        ColonyGovernanceCommands c = commands;
        if (c != null) {
            c.observe();
        }
    }

    public static void recordFounder(String colonyName, PlayerRef playerRef) {
        ColonyGovernanceCommands c = commands;
        if (c != null) {
            c.recordFounder(colonyName, actorOf(playerRef));
            c.observe();
        }
    }
}
