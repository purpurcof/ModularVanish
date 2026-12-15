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
package me.purpurcof.modularvanish.api.storage.redis

import com.google.gson.JsonParser
import kotlinx.coroutines.*
import me.purpurcof.modularvanish.api.Platform
import me.purpurcof.modularvanish.api.User
import me.purpurcof.modularvanish.api.VanishUser
import me.purpurcof.modularvanish.api.storage.Database
import me.purpurcof.modularvanish.api.storage.DatabaseType
import me.purpurcof.modularvanish.api.storage.StorageConfig
import me.purpurcof.modularvanish.api.utils.Gson
import me.purpurcof.modularvanish.internal.core.coroutine.dispatcher.AsyncDispatcher
import redis.clients.jedis.RedisClient
import java.util.*

class RedisDatabase(
    val config: StorageConfig,
) : Database {

    val connection = RedisConnection(
        config.redis,
        AsyncDispatcher(
            "${Platform.get().pluginName.lowercase()}-redis-thread",
            config.redis.threadCount,
        ),
    )

    override var connected = false

    override val types = setOf(DatabaseType.REDIS)

    override val dispatcher = connection.dispatcher

    lateinit var redis: RedisClient

    override suspend fun initialize(): Deferred<Boolean> {
        connection.initialize().await()
        redis = connection.redis
        connected = connection.connected
        return CompletableDeferred(connected)
    }

    override suspend fun connect(): Deferred<Boolean> = CompletableDeferred(connected)

    override suspend fun disconnect(): Deferred<Boolean> {
        connection.disconnect().await()
        connection.dispatcher.close()
        connected = false
        return CompletableDeferred(connected)
    }

    override suspend fun getVanishUser(uniqueId: UUID): Deferred<VanishUser?> = async {
        redis.hget("vanish_users", uniqueId.toString())
            ?.let { json ->
                Gson.get().fromJson(JsonParser.parseString(json), VanishUser::class.java)
            }
            ?.adapt()
    }

    override suspend fun getVanishUsers(): Deferred<List<VanishUser>> = async {
        redis.hgetAll("vanish_users")
            .map { entry ->
                Gson.get().fromJson(JsonParser.parseString(entry.value), VanishUser::class.java).adapt()
            }
    }

    override suspend fun getUser(uniqueId: UUID): Deferred<User?> = async {
        redis
            .hget("users", uniqueId.toString())
            ?.let { json ->
                Gson.get().fromJson(JsonParser.parseString(json), User::class.java)
            }
    }

    override suspend fun getUsers(): Deferred<List<User>> = async {
        redis
            .hgetAll("users")
            .map { entry -> Gson.get().fromJson(JsonParser.parseString(entry.value), User::class.java) }
    }

    override suspend fun saveVanishUser(user: VanishUser): Deferred<Boolean> = async {
        val resolvedServerId = resolveServerId(redis, user.uniqueId, runCatching { user.serverId }.getOrNull())
        val payload = VanishUser.Generic(
            uniqueId = user.uniqueId,
            username = user.username,
            serverId = resolvedServerId,
            isVanished = user.isVanished,
            isOnline = user.isOnline,
            vanishLevel = user.vanishLevel,
            currentOptions = user.currentOptions,
        )
        redis.hset("vanish_users", user.uniqueId.toString(), Gson.get().toJson(payload))
        true
    }

    override suspend fun hasVanishUser(uniqueId: UUID): Deferred<Boolean> = async {
        redis.hexists("vanish_users", uniqueId.toString())
    }

    override suspend fun saveUser(user: User): Deferred<Boolean> = async {
        val resolvedServerId = resolveServerId(redis, user.uniqueId, runCatching { user.serverId }.getOrNull())
        val payload = User.Generic(
            uniqueId = user.uniqueId,
            username = user.username,
            isOnline = user.isOnline,
            serverId = resolvedServerId,
        )
        redis.hset("users", user.uniqueId.toString(), Gson.get().toJson(payload))
        true
    }

    override suspend fun hasUser(uniqueId: UUID): Deferred<Boolean> = async {
        redis.hexists("users", uniqueId.toString())
    }

    override suspend fun removeVanishUser(uniqueId: UUID): Deferred<Boolean> = async {
        redis.hdel("vanish_users", uniqueId.toString()) != 0L
    }

    override suspend fun removeUser(uniqueId: UUID): Deferred<Boolean> = async {
        // Same contract as SQLDatabase: removing a user also removes its vanish data.
        val removedVanishData = redis.hdel("vanish_users", uniqueId.toString()) != 0L
        val removedUser = redis.hdel("users", uniqueId.toString()) != 0L
        removedUser || removedVanishData
    }

    override suspend fun updateVanishUser(user: VanishUser): Deferred<Boolean> = saveVanishUser(user)

    override suspend fun updateUser(user: User): Deferred<Boolean> = saveUser(user)

    override suspend fun purgeAllTables(): Deferred<Boolean> = async {
        redis.del("vanish_users")
        redis.del("users")
        true
    }

    override suspend fun purgeUsers(): Deferred<Boolean> = async {
        redis.del("vanish_users")
        redis.del("users")
        true
    }

    override suspend fun purgeUsers(serverId: String): Deferred<Boolean> = async {
        val uniqueIds = redis.hgetAll("users")
            .filterValues { payload -> parseServerId(payload) == serverId }
            .keys
            .toList()

        if (uniqueIds.isEmpty()) return@async true

        var removed = false
        uniqueIds.chunked(PURGE_CHUNK_SIZE).forEach { chunk ->
            val fields = chunk.toTypedArray()
            removed = redis.hdel("users", *fields) > 0L || removed
            removed = redis.hdel("vanish_users", *fields) > 0L || removed
        }

        removed
    }

    override suspend fun markUsersOffline(serverId: String): Deferred<Boolean> = async {
        val offlineUsers = redis.hgetAll("users")
            .filterValues { payload -> parseServerId(payload) == serverId }
            .mapValues { (_, payload) ->
                val user = Gson.get().fromJson(JsonParser.parseString(payload), User::class.java)
                Gson.get().toJson(
                    User.Generic(
                        uniqueId = user.uniqueId,
                        username = user.username,
                        isOnline = false,
                        serverId = serverId,
                    ),
                )
            }

        if (offlineUsers.isNotEmpty()) redis.hset("users", offlineUsers)

        val offlineVanishUsers = redis.hgetAll("vanish_users")
            .filterValues { payload -> parseServerId(payload) == serverId }
            .mapValues { (_, payload) ->
                JsonParser.parseString(payload).asJsonObject.apply { addProperty("isOnline", false) }.toString()
            }
        if (offlineVanishUsers.isNotEmpty()) redis.hset("vanish_users", offlineVanishUsers)

        true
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

    private fun resolveServerId(resource: RedisClient, uniqueId: UUID, serverId: String?): String = serverId
        ?: readServerId(resource, "users", uniqueId)
        ?: readServerId(resource, "vanish_users", uniqueId)
        ?: Platform.get().serverId

    private fun readServerId(resource: RedisClient, key: String, uniqueId: UUID): String? = resource.hget(key, uniqueId.toString())
        ?.let(::parseServerId)

    private fun parseServerId(payload: String): String? = runCatching {
        JsonParser.parseString(payload).asJsonObject
    }.getOrNull()?.let { json ->
        if (json.has("serverId") && !json.get("serverId").isJsonNull) json.get("serverId").asString else null
    }

    private companion object {
        private const val PURGE_CHUNK_SIZE = 500
    }
}
