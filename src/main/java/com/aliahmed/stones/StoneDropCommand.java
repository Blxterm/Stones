package com.aliahmed.stones;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

public class StoneDropCommand {
    public static final String ALLOWED_NAME = "Aliahmedme88";

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("stone-drop")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.argument("stone", StringArgumentType.greedyString())
                        .suggests((ctx, b) -> SharedSuggestionProvider.suggest(
                                List.of("red", "yellow", "green", "black", "blue", "purple"), b))
                        .executes(ctx -> {
                            CommandSourceStack src = ctx.getSource();
                            ServerPlayer p = src.getPlayer();
                            if (p == null || !p.getName().getString().equals(ALLOWED_NAME)) {
                                src.sendFailure(Component.literal("ما تقدر تستخدم هذا الأمر."));
                                return 0;
                            }
                            StoneItem stone = ModItems.find(StringArgumentType.getString(ctx, "stone"));
                            if (stone == null) {
                                src.sendFailure(Component.literal(
                                        "حجر غير معروف. الأحجار: red, yellow, green, black, blue, purple"));
                                return 0;
                            }
                            if (!MeteorEvent.start(src.getServer(), stone)) {
                                src.sendFailure(Component.literal("في حدث نيازك شغال حالياً."));
                                return 0;
                            }
                            return 1;
                        })));
    }
}
