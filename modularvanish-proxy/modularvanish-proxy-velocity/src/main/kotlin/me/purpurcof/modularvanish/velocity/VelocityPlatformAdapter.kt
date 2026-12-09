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

import me.purpurcof.modularvanish.api.Platform
import me.purpurcof.modularvanish.api.PlatformAdapter
import me.purpurcof.modularvanish.api.User
import me.purpurcof.modularvanish.api.VanishUser
import me.purpurcof.modularvanish.velocity.api.VelocityUser
import me.purpurcof.modularvanish.velocity.api.VelocityVanishUser
import me.purpurcof.modularvanish.internal.velocity.VelocityRuntime
import java.util.UUID
import kotlin.jvm.optionals.getOrNull

object VelocityPlatformAdapter : PlatformAdapter<VelocityUser, VelocityVanishUser> {
    override fun adapt(user: User): VelocityUser {
        val serverId = resolveServerId(user.uniqueId, runCatching { user.serverId }.getOrNull())
        return VelocityUser(user.uniqueId, user.username, user.isOnline, serverId)
    }

    override fun adapt(vanishUser: VanishUser): VelocityVanishUser {
        return VelocityVanishUser(vanishUser.uniqueId, vanishUser.username).also {
            it.currentOptions = vanishUser.currentOptions
            it.isVanished = vanishUser.isVanished
            it.vanishLevel = vanishUser.vanishLevel
        }
    }

    fun get(): VelocityPlatformAdapter {
        return this
    }

    private fun resolveServerId(uniqueId: UUID, serverId: String?): String {
        return serverId
            ?: VelocityRuntime.getPlayer(uniqueId)?.currentServer?.getOrNull()?.serverInfo?.name?.takeUnless { it.isEmpty() }
            ?: Platform.get().serverId
    }
}
