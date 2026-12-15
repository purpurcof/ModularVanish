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

import kotlinx.coroutines.*
import me.purpurcof.modularvanish.api.Platform
import me.purpurcof.modularvanish.api.User
import me.purpurcof.modularvanish.api.VanishUser
import me.purpurcof.modularvanish.api.storage.redis.RedisDatabase
import me.purpurcof.modularvanish.api.storage.sql.SQLDatabase
import me.purpurcof.modularvanish.internal.core.coroutine.dispatcher.AsyncDispatcher
import java.util.*

class TransactionDatabase : Database {

    override var connected = false

    override val types: Set<DatabaseType> get() = databaseTypes.keys.toSet()

    override var dispatcher: AsyncDispatcher = newDispatcher()
        private set

    private fun newDispatcher() = AsyncDispatcher(
        "${Platform.get().pluginName.lowercase()}-transaction-thread",
        StorageConfig.get().transactionThreadCount,
    )

    val databaseTypes = mutableMapOf<DatabaseType, Database>()
    var databaseConnected: Boolean = true

    override suspend fun initialize(): Deferred<Boolean> {
        // shutdown() closes the dispatcher, but reinitialize() must be able to
        // start over with working threads.
        if (dispatcher.isClosed) {
            dispatcher = newDispatcher()
        }

        val method = StorageConfig.get().type
        val candidate: Database = when (method) {
            DatabaseType.SQL -> SQLDatabase(StorageConfig.get())
            DatabaseType.REDIS -> RedisDatabase(StorageConfig.get())
        }
        try {
            candidate.connect().await()
            candidate.initialize().await()
            databaseTypes[method] = candidate
        } catch (e: Exception) {
            try {
                candidate.disconnect().await()
            } catch (_: Exception) {
                // The candidate may have failed before it created any resources.
            }
            databaseConnected = false
            logDatabaseError()
            throw e
        }
        connected = databaseTypes.values.all { it.connected }
        return CompletableDeferred(connected)
    }

    inline fun <reified D : Database> getByType(): D = databaseTypes.values.filterIsInstance<D>().firstOrNull()
        ?: throw IllegalArgumentException("Received database with type `${D::class.simpleName}` but it isn't registered in the TransactionDatabase database types.")

    override suspend fun connect(): Deferred<Boolean> = CompletableDeferred(connected)

    override suspend fun disconnect(): Deferred<Boolean> {
        databaseTypes.values.forEach { database ->
            database.disconnect().await()
        }
        dispatcher.close()
        connected = false
        return CompletableDeferred(connected)
    }

    override suspend fun saveVanishUser(vanishUser: VanishUser): Deferred<Boolean> = database().saveVanishUser(vanishUser)

    override suspend fun hasVanishUser(uniqueId: UUID): Deferred<Boolean> = database().hasVanishUser(uniqueId)

    override suspend fun updateVanishUser(vanishUser: VanishUser): Deferred<Boolean> = database().updateVanishUser(vanishUser)

    override suspend fun removeVanishUser(uniqueId: UUID): Deferred<Boolean> = database().removeVanishUser(uniqueId)

    override suspend fun getVanishUser(uniqueId: UUID): Deferred<VanishUser?> = database().getVanishUser(uniqueId)

    override suspend fun getVanishUsers(): Deferred<List<VanishUser>> = database().getVanishUsers()

    override suspend fun getUser(uniqueId: UUID): Deferred<User?> = database().getUser(uniqueId)

    override suspend fun getUsers(): Deferred<List<User>> = database().getUsers()

    override suspend fun saveUser(user: User): Deferred<Boolean> = database().saveUser(user)

    override suspend fun hasUser(uniqueId: UUID): Deferred<Boolean> = database().hasUser(uniqueId)

    override suspend fun updateUser(user: User): Deferred<Boolean> = database().updateUser(user)

    override suspend fun removeUser(uniqueId: UUID): Deferred<Boolean> = database().removeUser(uniqueId)

    override suspend fun purgeAllTables(): Deferred<Boolean> {
        val results = databaseTypes.values.map { database ->
            async { database.purgeAllTables().await() }
        }.awaitAll()
        return CompletableDeferred(results.all { it })
    }

    override suspend fun purgeUsers(): Deferred<Boolean> {
        val results = databaseTypes.values.map { database ->
            async { database.purgeUsers().await() }
        }.awaitAll()
        return CompletableDeferred(results.all { it })
    }

    override suspend fun purgeUsers(serverId: String): Deferred<Boolean> {
        val results = databaseTypes.values.map { database ->
            async { database.purgeUsers(serverId).await() }
        }.awaitAll()
        return CompletableDeferred(results.all { it })
    }

    override suspend fun markUsersOffline(serverId: String): Deferred<Boolean> = database().markUsersOffline(serverId)

    fun database(): Database = databaseTypes.values.first()

    private fun logDatabaseError() {
        Platform.get().logger.severe("Database connection failed. Disabling the plugin...")
        Platform.get().logger.severe("Please check the following:")
        Platform.get().logger.severe("- Make sure your database server is not misconfigured.")
        Platform.get().logger.severe("- Make sure your database server is running.")
        Platform.get().logger.severe("Your active database types:")
        for (type in databaseTypes) {
            Platform.get().logger.severe("- ${type.key.name} (${type.value::class.simpleName})")
        }
        Platform.get().logger.severe("Here's the full error trace:")
    }

    fun <T> async(
        block: suspend CoroutineScope.() -> T,
    ): Deferred<T> {
        val session = CoroutineScope(dispatcher)
        if (!session.isActive) {
            return CompletableDeferred<T>().apply { cancel() }
        }

        return session.async(dispatcher, CoroutineStart.DEFAULT, block)
    }
}
