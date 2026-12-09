package com.chillpavz.dynamicnutrition.command;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.util.function.Predicate;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.permissions.Permissions;

/**
 * The command's argument types. Its own class per band because 26.4 refuses Brigadier's bare types
 * when it builds the command tree (the world then fails to load): it wants Minecraft's own wrappers,
 * which return the same Brigadier types, so NutritionCommands is the same on every band.
 */
final class CommandArgs {

    private CommandArgs() {
    }

    static ArgumentType<String> word() {
        return StringArgumentType.word();
    }

    static ArgumentType<Integer> integer(int min, int max) {
        return IntegerArgumentType.integer(min, max);
    }

    static String getString(CommandContext<?> ctx, String name) {
        return StringArgumentType.getString(ctx, name);
    }

    static int getInteger(CommandContext<?> ctx, String name) {
        return IntegerArgumentType.getInteger(ctx, name);
    }

    /** Completions from a fixed list of words. */
    static SuggestionProvider<CommandSourceStack> literals(String... values) {
        return (context, builder) -> {
            for (String value : values) {
                builder.suggest(value);
            }
            return builder.buildFuture();
        };
    }

    /** Gamemasters only (permission level 2), the check every changing subcommand carries. */
    static Predicate<CommandSourceStack> gamemaster() {
        return source -> source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }
}
