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
import me.purpurcof.modularvanish.api.VanishAPI
import me.purpurcof.modularvanish.internal.paper.command.suggest
import me.purpurcof.modularvanish.paper.api.ModularVanishPaperAPI.Companion.cachedVanishUser
import org.bukkit.Bukkit
import org.bukkit.OfflinePlayer
import org.bukkit.entity.Player
import java.util.UUID

class OfflinePlayerArgumentParser(
    private val notFoundMessage: () -> String,
) {

    fun argument(name: String): CustomArgument<OfflinePlayer, String> = CustomArgument(StringArgument(name)) { info ->
        val player = lookup(info.input())
        if (player.hasPlayedBefore() || player.isOnline) {
            player
        } else {
            throw CustomArgument.CustomArgumentException.fromString(notFoundMessage())
        }
    }.suggest { suggestion ->
        val input = suggestion.currentArg().lowercase()
        val viewer = (suggestion.sender() as? Player)?.cachedVanishUser()
        Bukkit.getOfflinePlayers()
            .asSequence()
            .filter { player -> player.name?.startsWith(input, ignoreCase = true) == true }
            .filter { player ->
                val target = player.cachedVanishUser() ?: return@filter true
                VanishAPI.get().canSee(viewer, target)
            }
            .mapNotNull { it.name }
            .take(30)
            .toList()
    }

    private fun lookup(input: String): OfflinePlayer = runCatching {
        Bukkit.getOfflinePlayer(UUID.fromString(input))
    }.getOrElse {
        Bukkit.getOfflinePlayer(input)
    }
}
