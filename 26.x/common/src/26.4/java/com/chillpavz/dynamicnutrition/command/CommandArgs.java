package com.chillpavz.dynamicnutrition.command;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.util.function.Predicate;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestLiteralString;

/**
 * The command's argument types. Its own class per band because 26.4 refuses Brigadier's bare types
 * when it builds the command tree (the world then fails to load): it wants Minecraft's own wrappers,
 * which return the same Brigadier types, so NutritionCommands is the same on every band.
 */
final class CommandArgs {

    private CommandArgs() {
    }

    static ArgumentType<String> word() {
        return StringArgument.word();
    }

    static ArgumentType<Integer> integer(int min, int max) {
        return IntegerArgument.integer(min, max);
    }

    static String getString(CommandContext<?> ctx, String name) {
        return StringArgument.getString(ctx, name);
    }

    static int getInteger(CommandContext<?> ctx, String name) {
        return IntegerArgument.getInteger(ctx, name);
    }

    /** Completions from a fixed list of words: 26.4 refuses a bare provider lambda. */
    static SuggestionProvider<CommandSourceStack> literals(String... values) {
        return SuggestLiteralString.suggestLiteral(values);
    }

    /**
     * Gamemasters only (permission level 2), the check every changing subcommand carries. 26.4
     * refuses any predicate that is not its own PermissionProviderCheck.
     */
    static Predicate<CommandSourceStack> gamemaster() {
        return Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER));
    }
}
