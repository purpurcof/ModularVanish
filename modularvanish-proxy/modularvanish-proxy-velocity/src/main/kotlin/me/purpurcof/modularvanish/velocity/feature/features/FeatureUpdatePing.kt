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
package me.purpurcof.modularvanish.velocity.feature.features

import com.charleskorn.kaml.YamlComment
import com.velocitypowered.api.event.Subscribe
import com.velocitypowered.api.event.proxy.ProxyPingEvent
import com.velocitypowered.api.proxy.server.ServerPing
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import me.purpurcof.modularvanish.api.VanishAPI
import me.purpurcof.modularvanish.api.feature.Configurable
import me.purpurcof.modularvanish.api.feature.RegisteredFeature
import me.purpurcof.modularvanish.velocity.feature.ListenedFeature
import kotlin.jvm.optionals.getOrNull

@RegisteredFeature
@Serializable
@SerialName("update_ping")
class FeatureUpdatePing(
    @YamlComment(
        "The servers whose players are counted toward the online player count.",
        "If the list is empty, players from all servers are counted.",
    )
    @Configurable val servers: List<String> = emptyList(),
) : ListenedFeature() {

    @Transient override val id = "update_ping"

    @Subscribe
    fun onProxyPing(event: ProxyPingEvent) {
        if (!isActive()) return
        val pingPlayers = event.ping.players.getOrNull() ?: return
        val vanishUsers = VanishAPI.get().getCacheService().getVanishUsers()
        val vanishedOnlineUsers = vanishUsers.values.filter { vanishUser ->
            vanishUser.isVanished && vanishUser.isOnline && (servers.isEmpty() || vanishUser.serverId in servers)
        }
        val vanishedOnlineNames = vanishedOnlineUsers.map { it.username }.toSet()
        val nonVanishedPlayersCount = if (servers.isEmpty()) {
            (pingPlayers.online - vanishedOnlineUsers.size).coerceAtLeast(0)
        } else {
            VanishAPI.get().getCacheService().getUsers().getOnline().count { user ->
                user.serverId in servers && user.username !in vanishedOnlineNames
            }
        }
        val nonVanishedPlayersSample = pingPlayers.sample.filter { it.name !in vanishedOnlineNames }
        event.ping = event.ping
            .asBuilder()
            .onlinePlayers(nonVanishedPlayersCount)
            .samplePlayers(*nonVanishedPlayersSample.map { ServerPing.SamplePlayer(it.name, it.id) }.toTypedArray())
            .build()
    }
}
