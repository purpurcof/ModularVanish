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
package me.purpurcof.modularvanish.velocity

import com.velocitypowered.api.event.Subscribe
import com.velocitypowered.api.event.connection.DisconnectEvent
import com.velocitypowered.api.event.player.ServerPostConnectEvent
import kotlinx.coroutines.awaitAll
import me.purpurcof.modularvanish.api.VanishAPI
import me.purpurcof.modularvanish.internal.velocity.launch
import me.purpurcof.modularvanish.internal.velocity.server
import me.purpurcof.modularvanish.velocity.api.ModularVanishVelocityAPI.Companion.getOrCreateVanishUser
import me.purpurcof.modularvanish.velocity.api.VelocityVanishUser.Companion.getVanishUser
import me.purpurcof.modularvanish.velocity.api.VelocityVanishUser.Companion.velocityAdapt
import me.purpurcof.modularvanish.velocity.event.VelocityUserUnVanishEvent
import me.purpurcof.modularvanish.velocity.event.VelocityUserVanishEvent
import kotlin.jvm.optionals.getOrNull

object VanishManager {

    @Subscribe
    private fun onPostLogin(event: ServerPostConnectEvent) {
        val player = event.player ?: return
        launch {
            val user = player.getOrCreateVanishUser().velocityAdapt()
            player.currentServer.getOrNull()?.serverInfo?.name?.takeUnless { it.isEmpty() }?.let { serverName ->
                user.serverId = serverName
            }
            user.isOnline = true
            user.saveAndSync().awaitAll()

            val joinOptions = user.currentOptions.copy(isOnJoin = true)
            if (user.isVanished) {
                server.eventManager.fireAndForget(VelocityUserVanishEvent(user, joinOptions))
            } else {
                server.eventManager.fireAndForget(VelocityUserUnVanishEvent(user, joinOptions))
            }
        }
    }

    @Subscribe
    private fun onDisconnect(event: DisconnectEvent) {
        val player = event.player ?: return
        launch {
            player.getVanishUser()?.velocityAdapt()?.let { user ->
                user.isOnline = false
                user.saveAndSync().awaitAll()
                if (user.isVanished) {
                    server.eventManager.fireAndForget(VelocityUserUnVanishEvent(user, user.currentOptions.copy(isOnQuit = true)))
                }
            }
            VanishAPI.get().getDatabase().removeUser(player.uniqueId).await()
        }
    }
}
