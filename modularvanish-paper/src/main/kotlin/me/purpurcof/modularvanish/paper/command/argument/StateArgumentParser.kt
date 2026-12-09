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
import dev.jorel.commandapi.arguments.StringArgument
import me.purpurcof.modularvanish.internal.paper.command.suggest

class StateArgumentParser(
    private val invalidStateMessage: () -> String,
    private val allowedStates: Set<String> = setOf("on", "off"),
) {

    fun argument(name: String): CustomArgument<String, String> {
        return CustomArgument(StringArgument(name)) { info ->
            val state = info.input().lowercase()
            if (state in allowedStates) {
                state
            } else {
                throw CustomArgument.CustomArgumentException.fromString(invalidStateMessage())
            }
        }.suggest(allowedStates.toList())
    }
}
