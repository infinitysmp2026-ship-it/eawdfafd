package com.fourelements.command;

import com.fourelements.battle.BattleManager;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

public final class FourElementsCommand {
    private FourElementsCommand() {}

    public static void register(BattleManager manager) {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
                CommandManager.literal("four-elements")
                        .requires(CommandManager.requirePermissionLevel(CommandManager.GAMEMASTERS_CHECK))
                        .then(CommandManager.literal("attacker")
                                .then(CommandManager.argument("player", EntityArgumentType.player())
                                        .executes(c -> select(c, manager, true))))
                        .then(CommandManager.literal("defender")
                                .then(CommandManager.argument("player", EntityArgumentType.player())
                                        .executes(c -> select(c, manager, false))))
                        .then(CommandManager.literal("start").executes(c ->
                                reply(c, manager.start(c.getSource().getServer()), "Elemental Clash started!")))
                        .then(CommandManager.literal("stop").executes(c -> {
                            manager.stop(c.getSource().getServer());
                            return reply(c, null, "Battle stopped and cleaned up");
                        }))
                        .then(CommandManager.literal("reset").executes(c -> {
                            manager.reset(c.getSource().getServer());
                            return reply(c, null, "Fighters cleared and battle state reset");
                        }))
                        .then(CommandManager.literal("status").executes(c -> reply(c, null,
                                "Attacker: " + (manager.attacker() == null ? "-" : manager.attacker().name())
                                        + " | Defender: " + (manager.defender() == null ? "-" : manager.defender().name())
                                        + " | State: " + manager.state())))));
    }

    private static int select(CommandContext<ServerCommandSource> context, BattleManager manager, boolean attack)
            throws CommandSyntaxException {
        ServerPlayerEntity player = EntityArgumentType.getPlayer(context, "player");
        String error = attack ? manager.setAttacker(player) : manager.setDefender(player);
        return reply(context, error,
                player.getName().getString() + " is now the " + (attack ? "ATTACKER" : "DEFENDER"));
    }

    private static int reply(CommandContext<ServerCommandSource> context, String error, String success) {
        if (error != null) {
            context.getSource().sendError(Text.literal(error));
            return 0;
        }
        context.getSource().sendFeedback(() -> Text.literal(success), true);
        return 1;
    }
}
