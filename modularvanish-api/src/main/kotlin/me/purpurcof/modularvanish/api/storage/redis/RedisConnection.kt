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

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import me.purpurcof.modularvanish.internal.core.coroutine.dispatcher.AsyncDispatcher
import redis.clients.jedis.DefaultJedisClientConfig
import redis.clients.jedis.RedisClient
import redis.clients.jedis.SslOptions

class RedisConnection(
    val config: RedisConfig,
    val dispatcher: AsyncDispatcher,
) {
    @Volatile
    var connected = false

    @Volatile
    private var closed = false

    @Volatile
    private var client: RedisClient? = null

    val redis: RedisClient
        get() = client ?: throw IllegalStateException("Redis connection has not been initialized")

    /**
     * Creates the client and verifies that the server is reachable. A failed ping
     * closes the client, resets the connection state and throws so the caller can run
     * its failure cleanup instead of continuing with a connection that was never established.
     */
    @Synchronized
    fun initialize(): Deferred<Boolean> {
        val existing = client
        if (existing != null && !closed) {
            if (connected) return CompletableDeferred(true)
            val failure = runCatching { existing.ping() }.exceptionOrNull()
            if (failure == null) {
                connected = true
                return CompletableDeferred(true)
            }
            closeClient(existing)
            throw IllegalStateException(
                "Could not connect to Redis at ${config.standalone.host}:${config.standalone.port}",
                failure,
            )
        }

        val created = when (config.type) {
            RedisConfig.RedisType.STANDALONE -> {
                RedisClient.builder().apply {
                    hostAndPort(config.standalone.host, config.standalone.port)
                    clientConfig(
                        DefaultJedisClientConfig.builder().apply {
                            if (config.standalone.user.isNotEmpty()) {
                                user(config.standalone.user)
                            }
                            if (config.standalone.password.isNotEmpty()) {
                                password(config.standalone.password)
                            }
                            if (config.standalone.ssl) {
                                sslOptions(SslOptions.defaults())
                            }
                        }.build(),
                    )
                }.build()
            }
        }
        try {
            created.ping()
        } catch (error: Exception) {
            runCatching { created.close() }
            connected = false
            throw IllegalStateException(
                "Could not connect to Redis at ${config.standalone.host}:${config.standalone.port}",
                error,
            )
        }
        client = created
        closed = false
        connected = true
        return CompletableDeferred(true)
    }

    @Synchronized
    fun connect(): Deferred<Boolean> {
        val existing = client
        if (existing == null || closed) return initialize()
        val failure = runCatching { existing.ping() }.exceptionOrNull()
        if (failure == null) {
            connected = true
            return CompletableDeferred(true)
        }
        closeClient(existing)
        return CompletableDeferred(false)
    }

    @Synchronized
    fun disconnect(): Deferred<Boolean> {
        connected = false
        val existing = client ?: return CompletableDeferred(true)
        closeClient(existing)
        return CompletableDeferred(true)
    }

    private fun closeClient(existing: RedisClient) {
        connected = false
        client = null
        closed = true
        runCatching { existing.close() }
    }
}
