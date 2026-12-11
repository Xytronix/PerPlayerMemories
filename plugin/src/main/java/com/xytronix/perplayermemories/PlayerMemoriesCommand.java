package com.xytronix.perplayermemories;

import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.arguments.system.OptionalArg;
import com.hypixel.hytale.server.core.command.system.arguments.system.RequiredArg;
import com.hypixel.hytale.server.core.command.system.arguments.types.ArgTypes;
import com.hypixel.hytale.server.core.command.system.basecommands.CommandBase;
import com.hypixel.hytale.server.core.permissions.HytalePermissions;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.world.World;
import com.xytronix.perplayermemories.early.PerPlayerMemories;
import java.awt.Color;
import java.util.UUID;

public class PlayerMemoriesCommand extends CommandBase {

    public PlayerMemoriesCommand() {
        super("playermemories", "Shows or resets the recorded memories of a player");
        this.requireNoPermission();
        this.addSubCommand(new StatusCommand());
        this.addSubCommand(new ResetCommand());
    }

    @Override
    protected void executeSync(CommandContext context) {
        context.sender()
                .sendMessage(
                        Message.raw("Usage: /playermemories <status|reset>").color(Color.WHITE));
    }

    private static String name(UUID player) {
        PlayerRef online = Universe.get().getPlayer(player);
        return online != null ? online.getUsername() + " " + player : player.toString();
    }

    private static class StatusCommand extends CommandBase {
        private final OptionalArg<UUID> playerArg;

        StatusCommand() {
            super("status", "Shows the recorded memories, floor and memories level of a player");
            this.playerArg = this.withOptionalArg("player", "player name or UUID", ArgTypes.PLAYER_UUID);
            this.requirePermission(HytalePermissions.fromCommand("perplayermemories.status"));
        }

        @Override
        protected void executeSync(CommandContext context) {
            UUID player = playerArg.get(context);
            if (player == null && context.sender() instanceof PlayerRef self) player = self.getUuid();
            if (player == null) {
                context.sender()
                        .sendMessage(Message.raw("Provide a player name or UUID, or run as a player")
                                .color(Color.RED));
                return;
            }
            World world = Universe.get().getDefaultWorld();
            PlayerRef online = Universe.get().getPlayer(player);
            if (online != null && online.getReference() != null) {
                world = online.getReference().getStore().getExternalData().getWorld();
            }
            int own = PerPlayerMemories.ownCount(player);
            int floor = PerPlayerMemories.floorCount();
            String level = world == null
                    ? "unknown"
                    : String.valueOf(PerPlayerMemories.level(player, world.getGameplayConfig()));
            context.sender()
                    .sendMessage(Message.raw(name(player) + ": " + own + " recorded memories, counted "
                                    + PerPlayerMemories.counted(player) + ", floor " + floor + ", level " + level)
                            .color(Color.CYAN));
        }
    }

    private static class ResetCommand extends CommandBase {
        private final RequiredArg<UUID> playerArg;

        ResetCommand() {
            super("reset", "Empties the recorded memories of a player");
            this.playerArg = this.withRequiredArg("player", "player name or UUID", ArgTypes.PLAYER_UUID);
            this.requirePermission(HytalePermissions.fromCommand("perplayermemories.reset"));
        }

        @Override
        protected void executeSync(CommandContext context) {
            UUID player = playerArg.get(context);
            int removed = PerPlayerMemories.reset(player);
            context.sender()
                    .sendMessage(Message.raw("Removed " + removed + " recorded memories of " + name(player)
                                    + ". The shared pool is unchanged.")
                            .color(Color.YELLOW));
        }
    }
}
