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
package me.purpurcof.modularvanish.api.storage

import kotlinx.coroutines.Deferred
import kotlinx.coroutines.future.asCompletableFuture
import kotlinx.coroutines.runBlocking
import me.purpurcof.modularvanish.api.User
import me.purpurcof.modularvanish.api.VanishUser
import me.purpurcof.modularvanish.internal.core.coroutine.dispatcher.AsyncDispatcher
import me.purpurcof.modularvanish.internal.core.utils.async
import java.util.*
import java.util.concurrent.CompletableFuture

interface Database {

    val dispatcher: AsyncDispatcher

    var connected: Boolean

    suspend fun initialize(): Deferred<Boolean>

    suspend fun connect(): Deferred<Boolean>

    suspend fun disconnect(): Deferred<Boolean>

    suspend fun saveVanishUser(vanishUser: VanishUser): Deferred<Boolean>

    fun saveVanishUserFuture(vanishUser: VanishUser): CompletableFuture<Boolean> = async(dispatcher) { saveVanishUser(vanishUser).await() }.asCompletableFuture()

    fun saveVanishUserBlocking(vanishUser: VanishUser): Boolean = runBlocking { saveVanishUser(vanishUser).await() }

    suspend fun hasVanishUser(uniqueId: UUID): Deferred<Boolean>

    fun hasVanishUserFuture(uniqueId: UUID): CompletableFuture<Boolean> = async(dispatcher) { hasVanishUser(uniqueId).await() }.asCompletableFuture()

    fun hasVanishUserBlocking(uniqueId: UUID): Boolean = runBlocking { hasVanishUser(uniqueId).await() }

    suspend fun updateVanishUser(vanishUser: VanishUser): Deferred<Boolean>

    fun updateVanishUserFuture(vanishUser: VanishUser): CompletableFuture<Boolean> = async(dispatcher) { updateVanishUser(vanishUser).await() }.asCompletableFuture()

    fun updateVanishUserBlocking(vanishUser: VanishUser): Boolean = runBlocking { updateVanishUser(vanishUser).await() }

    suspend fun removeVanishUser(uniqueId: UUID): Deferred<Boolean>

    fun removeVanishUserFuture(uniqueId: UUID): CompletableFuture<Boolean> = async(dispatcher) { removeVanishUser(uniqueId).await() }.asCompletableFuture()

    fun removeVanishUserBlocking(uniqueId: UUID): Boolean = runBlocking { removeVanishUser(uniqueId).await() }

    suspend fun getVanishUser(uniqueId: UUID): Deferred<VanishUser?>

    fun getVanishUserFuture(uniqueId: UUID): CompletableFuture<VanishUser?> = async(dispatcher) { getVanishUser(uniqueId).await() }.asCompletableFuture()

    fun getVanishUserBlocking(uniqueId: UUID): VanishUser? = runBlocking { getVanishUser(uniqueId).await() }

    suspend fun getVanishUsers(): Deferred<List<VanishUser>>

    fun getVanishUsersFuture(): CompletableFuture<List<VanishUser>> = async(dispatcher) { getVanishUsers().await() }.asCompletableFuture()

    fun getVanishUsersBlocking(): List<VanishUser> = runBlocking { getVanishUsers().await() }

    suspend fun getUser(uniqueId: UUID): Deferred<User?>

    fun getUserFuture(uniqueId: UUID): CompletableFuture<User?> = async(dispatcher) { getUser(uniqueId).await() }.asCompletableFuture()

    fun getUserBlocking(uniqueId: UUID): User? = runBlocking { getUser(uniqueId).await() }

    suspend fun getUsers(): Deferred<List<User>>

    fun getUsersFuture(): CompletableFuture<List<User>> = async(dispatcher) { getUsers().await() }.asCompletableFuture()

    fun getUsersBlocking(): List<User> = runBlocking { getUsers().await() }

    suspend fun saveUser(user: User): Deferred<Boolean>

    fun saveUserFuture(user: User): CompletableFuture<Boolean> = async(dispatcher) { saveUser(user).await() }.asCompletableFuture()

    fun saveUserBlocking(user: User): Boolean = runBlocking { saveUser(user).await() }

    suspend fun hasUser(uniqueId: UUID): Deferred<Boolean>

    fun hasUserFuture(uniqueId: UUID): CompletableFuture<Boolean> = async(dispatcher) { hasUser(uniqueId).await() }.asCompletableFuture()

    fun hasUserBlocking(uniqueId: UUID): Boolean = runBlocking { hasUser(uniqueId).await() }

    suspend fun updateUser(user: User): Deferred<Boolean>

    fun updateUserFuture(user: User): CompletableFuture<Boolean> = async(dispatcher) { updateUser(user).await() }.asCompletableFuture()

    fun updateUserBlocking(user: User): Boolean = runBlocking { updateUser(user).await() }

    suspend fun removeUser(uniqueId: UUID): Deferred<Boolean>

    fun removeUserFuture(uniqueId: UUID): CompletableFuture<Boolean> = async(dispatcher) { removeUser(uniqueId).await() }.asCompletableFuture()

    fun removeUserBlocking(uniqueId: UUID): Boolean = runBlocking { removeUser(uniqueId).await() }

    suspend fun purgeAllTables(): Deferred<Boolean>

    fun purgeAllTablesFuture(): CompletableFuture<Boolean> = async(dispatcher) { purgeAllTables().await() }.asCompletableFuture()

    suspend fun purgeUsers(): Deferred<Boolean>

    fun purgeUsersFuture(): CompletableFuture<Boolean> = async(dispatcher) { purgeUsers().await() }.asCompletableFuture()

    suspend fun purgeUsers(serverId: String): Deferred<Boolean>

    fun purgeUsersFuture(serverId: String): CompletableFuture<Boolean> = async(dispatcher) { purgeUsers(serverId).await() }.asCompletableFuture()

    /**
     * Marks every user registered to [serverId] as offline without deleting any
     * persisted user or vanish data.
     *
     * Platforms call this during startup to clear stale online flags left by a
     * previous session. Implementations should override it with a bulk update
     * when possible.
     */
    suspend fun markUsersOffline(serverId: String): Deferred<Boolean> = async(dispatcher) {
        getUsers().await()
            .filter { user -> user.serverId == serverId && user.isOnline }
            .forEach { user ->
                user.isOnline = false
                saveUser(user).await()
            }
        true
    }

    fun markUsersOfflineFuture(serverId: String): CompletableFuture<Boolean> = async(dispatcher) { markUsersOffline(serverId).await() }.asCompletableFuture()
}
