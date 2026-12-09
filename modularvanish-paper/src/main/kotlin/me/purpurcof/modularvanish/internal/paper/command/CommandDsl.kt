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
package me.purpurcof.modularvanish.internal.paper.command

import dev.jorel.commandapi.CommandAPICommand
import dev.jorel.commandapi.arguments.Argument
import dev.jorel.commandapi.executors.CommandArguments
import org.bukkit.command.CommandSender
import me.purpurcof.modularvanish.internal.paper.plugin

class CommandDsl internal constructor(private val command: CommandAPICommand) {

    fun permission(permission: String) {
        command.withPermission(permission)
    }

    fun arguments(vararg arguments: Argument<*>) {
        command.withArguments(*arguments)
    }

    fun optionalArguments(vararg arguments: Argument<*>) {
        command.withOptionalArguments(*arguments)
    }

    fun executes(handler: (CommandSender, CommandArguments) -> Unit) {
        command.executesCommand(handler)
    }

    fun executesSuspend(handler: suspend (CommandSender, CommandArguments) -> Unit) {
        command.executesSuspending(handler)
    }

    fun subcommand(name: String, permission: String? = null, build: CommandDsl.() -> Unit = {}) {
        val subcommand = CommandAPICommand(name).dsl {
            permission?.let(::permission)
            build()
        }
        command.withSubcommand(subcommand)
    }

    fun subcommand(subcommand: CommandAPICommand) {
        command.withSubcommand(subcommand)
    }
}

fun CommandAPICommand.dsl(build: CommandDsl.() -> Unit): CommandAPICommand {
    CommandDsl(this).build()
    return this
}

fun command(name: String, vararg aliases: String, build: CommandDsl.() -> Unit): CommandAPICommand {
    return CommandAPICommand(name)
        .withAliases(*aliases)
        .dsl(build)
}

fun commandsUsePermission(): String {
    return "${plugin.name.lowercase()}.commands.use"
}

fun commandNodePermission(commandRoot: String, vararg nodes: String): String {
    val path = buildList {
        add(commandRoot.lowercase())
        nodes.forEach { add(it.lowercase()) }
    }
    return "${plugin.name.lowercase()}.commands.${path.joinToString(".")}"
}

fun CommandDsl.withUsePermission() {
    permission(commandsUsePermission())
}

fun CommandDsl.withGeneratedPermission(commandRoot: String, vararg nodes: String) {
    permission(commandNodePermission(commandRoot, *nodes))
}
