package com.aliahmed.stones;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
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
                .then(Commands.argument("stone", StringArgumentType.word())
                        .suggests((ctx, b) -> SharedSuggestionProvider.suggest(
                                List.of("red", "yellow", "green", "black", "blue", "purple"), b))
                        .then(Commands.argument("meteors", IntegerArgumentType.integer(1, 64))
                                .then(Commands.argument("waves", IntegerArgumentType.integer(1, 6))
                                        .then(Commands.argument("stoneWave", StringArgumentType.word())
                                                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(
                                                        List.of("1", "2", "3", "4", "5", "6",
                                                                "rand3om", "random3om", "rand1on", "rand1oom"), b))
                                                .executes(ctx -> {
                                                    CommandSourceStack src = ctx.getSource();
                                                    ServerPlayer p = src.getPlayer();
                                                    if (!allowed(p)) {
                                                        src.sendFailure(Component.literal("ما تقدر تستخدم هذا الأمر."));
                                                        return 0;
                                                    }
                                                    StoneItem stone = ModItems.find(StringArgumentType.getString(ctx, "stone"));
                                                    if (stone == null) {
                                                        src.sendFailure(Component.literal("حجر غير معروف."));
                                                        return 0;
                                                    }
                                                    int meteors = IntegerArgumentType.getInteger(ctx, "meteors");
                                                    int waves = IntegerArgumentType.getInteger(ctx, "waves");
                                                    String waveText = StringArgumentType.getString(ctx, "stoneWave");
                                                    int stoneWave = MeteorEvent.chooseStoneWave(waveText, new java.util.Random(), waves);
                                                    if (stoneWave < 1) {
                                                        src.sendFailure(Component.literal(
                                                                "موجة الحجر يجب أن تكون من 1 إلى " + waves
                                                                        + " أو rand3om أو rand1on."));
                                                        return 0;
                                                    }
                                                    if (!MeteorEvent.start(src.getServer(), stone, meteors, waves, stoneWave)) {
                                                        src.sendFailure(Component.literal("في حدث نيازك شغال حالياً."));
                                                        return 0;
                                                    }
                                                    src.sendSuccess(() -> Component.literal(
                                                            "بدأت " + waves + " موجات، " + meteors
                                                                    + " نيزك لكل لاعب، والحجر في الموجة " + stoneWave + "."), true);
                                                    return 1;
                                                }))))));

        dispatcher.register(Commands.literal("fake-drop")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.argument("waves", IntegerArgumentType.integer(1, 6))
                        .then(Commands.argument("meteors", IntegerArgumentType.integer(1, 64))
                                .executes(ctx -> {
                                    CommandSourceStack src = ctx.getSource();
                                    ServerPlayer p = src.getPlayer();
                                    if (!allowed(p)) {
                                        src.sendFailure(Component.literal("ما تقدر تستخدم هذا الأمر."));
                                        return 0;
                                    }
                                    int waves = IntegerArgumentType.getInteger(ctx, "waves");
                                    int meteors = IntegerArgumentType.getInteger(ctx, "meteors");
                                    if (!MeteorEvent.startFake(src.getServer(), meteors, waves)) {
                                        src.sendFailure(Component.literal("في حدث نيازك شغال حالياً."));
                                        return 0;
                                    }
                                    src.sendSuccess(() -> Component.literal(
                                            "بدأت زخة وهمية: " + waves + " موجات، " + meteors + " نيزك لكل لاعب."), true);
                                    return 1;
                                }))));
    }

    private static boolean allowed(ServerPlayer p) {
        return p != null && p.getName().getString().equals(ALLOWED_NAME);
    }
}
