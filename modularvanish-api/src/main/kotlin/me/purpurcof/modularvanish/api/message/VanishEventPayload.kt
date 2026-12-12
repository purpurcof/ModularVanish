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
package me.purpurcof.modularvanish.api.message

import me.purpurcof.modularvanish.api.VanishOptions
import me.purpurcof.modularvanish.api.VanishUser
import me.purpurcof.modularvanish.api.event.UserUnVanishEvent
import me.purpurcof.modularvanish.api.event.UserVanishEvent
import me.purpurcof.modularvanish.api.event.VanishEvent
import java.util.UUID

data class VanishEventPayload(
    val uniqueId: UUID,
    val username: String,
    val serverId: String,
    val vanishLevel: Int,
    val isVanished: Boolean,
    val options: VanishOptions,
) {
    fun toEvent(remote: Boolean): VanishEvent {
        val user = VanishUser.Generic(uniqueId, username, serverId, isVanished, vanishLevel = vanishLevel, currentOptions = options)
        return if (isVanished) {
            UserVanishEvent(user, options, remote)
        } else {
            UserUnVanishEvent(user, options, remote)
        }
    }

    companion object {
        @JvmStatic
        fun from(user: VanishUser, isVanished: Boolean, options: VanishOptions): VanishEventPayload = VanishEventPayload(
            user.uniqueId,
            user.username,
            user.serverId,
            user.vanishLevel,
            isVanished,
            options,
        )
    }
}
