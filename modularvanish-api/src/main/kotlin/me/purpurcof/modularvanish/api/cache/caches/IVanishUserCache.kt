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
package me.purpurcof.modularvanish.api.cache.caches

import me.purpurcof.modularvanish.api.VanishUser
import me.purpurcof.modularvanish.api.cache.ICache
import java.util.*

interface IVanishUserCache : ICache<UUID, VanishUser> {
    fun getVanishUser(uniqueId: UUID): VanishUser?
    fun hasVanishUser(uniqueId: UUID): Boolean
    fun getOnline(): List<VanishUser>
    fun getByServer(serverId: String): List<VanishUser>
    fun getCountByServer(serverId: String): Int
    fun getOnlineCountByServer(serverId: String): Int
    fun getOnlineCount(): Int
    fun getCount(): Int
    fun getOnlineUsersByServerId(serverId: String): List<VanishUser>
    fun getOnlineCountByServerId(serverId: String): Int
    fun getVanished(): List<VanishUser>
    fun getOnlineVanished(): List<VanishUser>
    fun getVanishedCount(): Int
    fun getOnlineVanishedCount(): Int
}
