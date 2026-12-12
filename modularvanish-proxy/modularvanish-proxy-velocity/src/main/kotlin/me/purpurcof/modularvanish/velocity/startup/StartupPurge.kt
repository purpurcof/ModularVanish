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
package me.purpurcof.modularvanish.velocity.startup

import com.velocitypowered.api.proxy.ProxyServer
import me.purpurcof.modularvanish.api.VanishAPI
import me.purpurcof.modularvanish.proxy.config.Settings

/**
 * Clears stale online state that a previous proxy session left in the database.
 */
object StartupPurge {

    suspend fun run(server: ProxyServer) {
        if (Settings.get().general.purgeOnlineHistoryOnStartup) {
            server.allServers.forEach { onlineServer ->
                VanishAPI.get().getDatabase().markUsersOffline(onlineServer.serverInfo.name).await()
            }
            VanishAPI.get().getDatabase().markUsersOffline(Settings.get().general.serverId).await()
        }

        if (Settings.get().general.purgeUsersOnStartup) {
            for (user in VanishAPI.get().getDatabase().getUsers().await()) {
                user.isOnline = false
                user.save().await()
            }
        }
    }
}
