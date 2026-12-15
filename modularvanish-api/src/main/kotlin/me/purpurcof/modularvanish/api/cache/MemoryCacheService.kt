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
package me.purpurcof.modularvanish.api.cache

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import me.purpurcof.modularvanish.api.User
import me.purpurcof.modularvanish.api.VanishUser
import me.purpurcof.modularvanish.api.cache.caches.IUserCache
import me.purpurcof.modularvanish.api.cache.caches.IVanishUserCache
import me.purpurcof.modularvanish.api.cache.caches.UserCache
import me.purpurcof.modularvanish.api.cache.caches.VanishUserCache
import me.purpurcof.modularvanish.api.storage.Database

class MemoryCacheService : CacheService {
    private val users: IUserCache = UserCache()
    private val vanishUsers: IVanishUserCache = VanishUserCache()

    override suspend fun initialize(database: Database): Deferred<Boolean> {
        users.clear()
        vanishUsers.clear()

        users.putAll(database.getUsers().await().filter { it.isOnline }.associateBy(User::uniqueId))
        vanishUsers.putAll(database.getVanishUsers().await().associateBy(VanishUser::uniqueId))
        return CompletableDeferred(true)
    }

    override suspend fun clear(): Deferred<Boolean> {
        users.clear()
        vanishUsers.clear()
        return CompletableDeferred(true)
    }

    override fun getUsers() = users
    override fun getVanishUsers() = vanishUsers
}
