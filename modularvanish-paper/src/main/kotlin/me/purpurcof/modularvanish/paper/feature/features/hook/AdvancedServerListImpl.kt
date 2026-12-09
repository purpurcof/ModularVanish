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
package me.purpurcof.modularvanish.paper.feature.features.hook

import ch.andre601.advancedserverlist.api.AdvancedServerListAPI
import ch.andre601.advancedserverlist.api.PlaceholderProvider
import ch.andre601.advancedserverlist.api.exceptions.InvalidPlaceholderProviderException
import ch.andre601.advancedserverlist.api.objects.GenericPlayer
import ch.andre601.advancedserverlist.api.objects.GenericServer
import me.purpurcof.modularvanish.api.ModularVanishAPI
import me.purpurcof.modularvanish.api.VanishAPI
import me.purpurcof.modularvanish.paper.api.ModularVanishPaperAPI.Companion.getCachedOrCreateVanishUser
import me.purpurcof.modularvanish.paper.config.language
import me.purpurcof.modularvanish.internal.paper.onlinePlayers

// TODO: we have so many placeholder providers, maybe we should create a common base class for them?
class AdvancedServerListImpl : PlaceholderProvider("modularvanish") {
    fun register() {
        try {
            AdvancedServerListAPI.get()
                .addPlaceholderProvider(this)
        } catch (_: InvalidPlaceholderProviderException) { }
    }

    override fun parsePlaceholder(
        placeholder: String,
        player: GenericPlayer?,
        server: GenericServer?
    ): String? {
        if (placeholder.equals("vanished", true)) {
            if (player == null) return "false"
            return if (player.uuid.getCachedOrCreateVanishUser().isVanished) "true" else "false"
        }

        if (placeholder.equals("level", true)) {
            if (player == null) return "0"
            return player.uuid.getCachedOrCreateVanishUser().vanishLevel.toString()
        }

        if (placeholder.equals("count", true)) {
            return VanishAPI.get().getCacheService().getVanishUsers().getVanishedCount().toString()
        }

        if (placeholder.equals("vanish_prefix", true)) {
            return if (player?.uuid?.getCachedOrCreateVanishUser()?.isVanished == true) language.vanish.placeholderPrefix else ""
        }

        if (placeholder.equals("vanish_suffix", true)) {
            return if (player?.uuid?.getCachedOrCreateVanishUser()?.isVanished == true) language.vanish.placeholderSuffix else ""
        }

        if (placeholder.startsWith("online_")) {
            val type = placeholder.substring(7)
            val vanishedOnlineUsers = VanishAPI.get().getCacheService().getVanishUsers().getOnlineVanished()
            val vanishedOnlineUserNames = vanishedOnlineUsers.map { vanishedOnlineUser -> vanishedOnlineUser.username }

            return if (type.equals("here", true)) {
                onlinePlayers.filter { onlinePlayer -> !vanishedOnlineUserNames.contains(onlinePlayer.name) }.size.toString()
            } else if (type.equals("total", true)) {
                ModularVanishAPI.get().getCacheService().getUsers().values.filter { user -> !vanishedOnlineUserNames.contains(user.username) }.size.toString()
            } else {
                VanishAPI.get().getCacheService().getUsers().getByServer(type).filter { it.isOnline && !vanishedOnlineUserNames.contains(it.username) }.size.toString()
            }
        }

        return null
    }
}