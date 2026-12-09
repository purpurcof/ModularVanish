/*
 * This file is derived from Syrent/SayanVanish (https://github.com/Syrent/SayanVanish),
 * which is licensed under the GNU General Public License v3.0.
 *
 * SayanVanish: Copyright (C) SayanVanish contributors.
 * ModularVanish modifications: Copyright (C) the ModularVanish project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY;
 * without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program.
 * If not, see <https://www.gnu.org/licenses/>.
 */
package me.purpurcof.modularvanish.internal.velocity.command

import com.velocitypowered.api.command.CommandSource
import dev.jorel.commandapi.CommandAPI
import dev.jorel.commandapi.CommandAPICommand
import dev.jorel.commandapi.SuggestionInfo
import dev.jorel.commandapi.arguments.ArgumentSuggestions
import dev.jorel.commandapi.arguments.StringArgument
import dev.jorel.commandapi.executors.CommandArguments
import dev.jorel.commandapi.executors.CommandExecutor
import me.purpurcof.modularvanish.internal.core.command.CommandExtension
import me.purpurcof.modularvanish.internal.velocity.launch
import me.purpurcof.modularvanish.internal.velocity.plugin

abstract class VelocityCommand(
    private val name: String,
    private vararg val aliases: String,
) : CommandExtension {

    final override fun register() {
        val command = CommandAPICommand(name)
            .withAliases(*aliases)

        build(command)
        command.register(plugin.instance)
    }

    final override fun unregister() {
        CommandAPI.unregister(name, true)
        aliases.forEach {
            CommandAPI.unregister(it, true)
        }
    }

    protected abstract fun build(command: CommandAPICommand)
}

fun CommandAPICommand.executesCommand(handler: (CommandSource, CommandArguments) -> Unit): CommandAPICommand {
    return executes(CommandExecutor { sender, arguments ->
        handler(sender, arguments)
    })
}

fun CommandAPICommand.executesSuspending(handler: suspend (CommandSource, CommandArguments) -> Unit): CommandAPICommand {
    return executes(CommandExecutor { sender, arguments ->
        launch {
            handler(sender, arguments)
        }
    })
}

fun StringArgument.suggest(values: Collection<String>): StringArgument {
    return replaceSuggestions(ArgumentSuggestions.strings(values)) as StringArgument
}

fun StringArgument.suggest(provider: (SuggestionInfo<CommandSource>) -> Collection<String>): StringArgument {
    return replaceSuggestions(ArgumentSuggestions.stringCollection(provider)) as StringArgument
}
