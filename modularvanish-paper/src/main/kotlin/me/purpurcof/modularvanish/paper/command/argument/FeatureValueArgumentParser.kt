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
package me.purpurcof.modularvanish.paper.command.argument

import dev.jorel.commandapi.arguments.CustomArgument
import dev.jorel.commandapi.arguments.GreedyStringArgument
import me.purpurcof.modularvanish.internal.paper.command.suggest

class FeatureValueArgumentParser(
    private val invalidOptionMessage: () -> String,
    private val invalidValueMessage: (String) -> String,
) {

    fun argument(name: String): CustomArgument<Any, String> {
        return CustomArgument(GreedyStringArgument(name)) { info ->
            val option = info.previousArgs().getByClass("option", FeatureOption::class.java)
                ?: throw CustomArgument.CustomArgumentException.fromString(invalidOptionMessage())
            parse(option.field.type, info.input())
        }.suggest { suggestion ->
            val option = suggestion.previousArgs().getByClass("option", FeatureOption::class.java) ?: return@suggest emptyList()
            suggestions(option.field.type)
        }
    }

    private fun parse(type: Class<*>, raw: String): Any = FeatureValueCodec.parse(type, raw) { expected -> invalid(expected) }

    private fun suggestions(type: Class<*>): Collection<String> = FeatureValueCodec.suggestions(type)

    private fun invalid(expected: String): Nothing = throw CustomArgument.CustomArgumentException.fromString(invalidValueMessage(expected))
}
