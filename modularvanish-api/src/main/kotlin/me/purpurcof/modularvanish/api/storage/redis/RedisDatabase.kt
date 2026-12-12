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
import me.purpurcof.modularvanish.api.storage.StorageConfig
import me.purpurcof.modularvanish.api.utils.Gson
import me.purpurcof.modularvanish.internal.core.coroutine.dispatcher.AsyncDispatcher
import redis.clients.jedis.Jedis
import redis.clients.jedis.JedisPool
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

    override val dispatcher = connection.dispatcher

    lateinit var redis: JedisPool

    override suspend fun initialize(): Deferred<Boolean> {
        connection.initialize().await()
        redis = connection.redis
        connected = connection.connected
        return CompletableDeferred(connected)
    }

    override suspend fun connect(): Deferred<Boolean> = CompletableDeferred(connected)

    override suspend fun disconnect(): Deferred<Boolean> {
        redis.close()
        connected = false
        return CompletableDeferred(connected)
    }

    override suspend fun getVanishUser(uniqueId: UUID): Deferred<VanishUser?> = async {
        redis.resource.use { connection ->
            connection.hget("vanish_users", uniqueId.toString())
                ?.let { json ->
                    Gson.get().fromJson(JsonParser.parseString(json), VanishUser::class.java)
                }
                ?.adapt()
        }
    }

    override suspend fun getVanishUsers(): Deferred<List<VanishUser>> = async {
        redis.resource.use { connection ->
            connection.hgetAll("vanish_users")
                .map { entry ->
                    Gson.get().fromJson(JsonParser.parseString(entry.value), VanishUser::class.java).adapt()
                }
        }
    }

    override suspend fun getUser(uniqueId: UUID): Deferred<User?> = async {
        redis.resource.use { connection ->
            connection
                .hget("users", uniqueId.toString())
                ?.let { json ->
                    Gson.get().fromJson(JsonParser.parseString(json), User::class.java)
                }
        }
    }

    override suspend fun getUsers(): Deferred<List<User>> = async {
        redis.resource.use { connection ->
            connection
                .hgetAll("users")
                .map { entry -> Gson.get().fromJson(JsonParser.parseString(entry.value), User::class.java) }
        }
    }

    override suspend fun saveVanishUser(user: VanishUser): Deferred<Boolean> = async {
        redis.resource.use {
            val resolvedServerId = resolveServerId(it, user.uniqueId, runCatching { user.serverId }.getOrNull())
            val payload = VanishUser.Generic(
                uniqueId = user.uniqueId,
                username = user.username,
                serverId = resolvedServerId,
                isVanished = user.isVanished,
                isOnline = user.isOnline,
                vanishLevel = user.vanishLevel,
                currentOptions = user.currentOptions,
            )
            it.hset("vanish_users", user.uniqueId.toString(), Gson.get().toJson(payload)) != 0L
        }
    }

    override suspend fun hasVanishUser(uniqueId: UUID): Deferred<Boolean> = async {
        redis.resource.use {
            it.hexists("vanish_users", uniqueId.toString())
        }
    }

    override suspend fun saveUser(user: User): Deferred<Boolean> = async {
        redis.resource.use {
            val resolvedServerId = resolveServerId(it, user.uniqueId, runCatching { user.serverId }.getOrNull())
            val payload = User.Generic(
                uniqueId = user.uniqueId,
                username = user.username,
                isOnline = user.isOnline,
                serverId = resolvedServerId,
            )
            it.hset("users", user.uniqueId.toString(), Gson.get().toJson(payload)) != 0L
        }
    }

    override suspend fun hasUser(uniqueId: UUID): Deferred<Boolean> = async {
        redis.resource.use {
            it.hexists("users", uniqueId.toString())
        }
    }

    override suspend fun removeVanishUser(uniqueId: UUID): Deferred<Boolean> = async {
        redis.resource.use {
            it.hdel("vanish_users", uniqueId.toString()) != 0L
        }
    }

    override suspend fun removeUser(uniqueId: UUID): Deferred<Boolean> = async {
        redis.resource.use {
            it.hdel("users", uniqueId.toString()) != 0L
        }
    }

    override suspend fun updateVanishUser(user: VanishUser): Deferred<Boolean> = saveVanishUser(user)

    override suspend fun updateUser(user: User): Deferred<Boolean> = saveUser(user)

    override suspend fun purgeAllTables(): Deferred<Boolean> = async {
        redis.resource.use { it.del("vanish_users") }
        redis.resource.use { it.del("users") }
        true
    }

    override suspend fun purgeUsers(): Deferred<Boolean> = async {
        redis.resource.use { it.del("users") }
        true
    }

    override suspend fun purgeUsers(serverId: String): Deferred<Boolean> = async {
        redis.resource.use { resource ->
            val uniqueIds = resource.hgetAll("users")
                .filterValues { payload -> parseServerId(payload) == serverId }
                .keys
                .toList()

            if (uniqueIds.isEmpty()) return@use true

            var removed = false
            uniqueIds.chunked(PURGE_CHUNK_SIZE).forEach { chunk ->
                val fields = chunk.toTypedArray()
                removed = resource.hdel("users", *fields) > 0L || removed
                removed = resource.hdel("vanish_users", *fields) > 0L || removed
            }

            removed
        }
    }

    override suspend fun markUsersOffline(serverId: String): Deferred<Boolean> = async {
        redis.resource.use { resource ->
            val offlineUsers = resource.hgetAll("users")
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

            if (offlineUsers.isNotEmpty()) resource.hset("users", offlineUsers)
        }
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

    private fun resolveServerId(resource: Jedis, uniqueId: UUID, serverId: String?): String = serverId
        ?: readServerId(resource, "users", uniqueId)
        ?: readServerId(resource, "vanish_users", uniqueId)
        ?: Platform.get().serverId

    private fun readServerId(resource: Jedis, key: String, uniqueId: UUID): String? = resource.hget(key, uniqueId.toString())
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
