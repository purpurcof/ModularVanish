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
package me.purpurcof.modularvanish.internal.core.messaging.redis

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import me.purpurcof.modularvanish.internal.core.messaging.MessageMeta
import me.purpurcof.modularvanish.internal.core.messaging.PayloadBehaviour
import me.purpurcof.modularvanish.internal.core.messaging.PayloadWrapper
import me.purpurcof.modularvanish.internal.core.messaging.PayloadWrapper.Companion.asJson
import me.purpurcof.modularvanish.internal.core.messaging.PayloadWrapper.Companion.asPayloadWrapper
import me.purpurcof.modularvanish.internal.core.messaging.PayloadWrapper.Companion.typedPayload
import me.purpurcof.modularvanish.internal.core.messaging.Publisher
import me.purpurcof.modularvanish.internal.core.utils.CoroutineUtils
import redis.clients.jedis.JedisPubSub
import redis.clients.jedis.exceptions.JedisConnectionException
import java.util.*
import java.util.logging.Logger

open class RedisPublisher<P : Any, S : Any>(
    messageMeta: MessageMeta<P, S>,
    connectionMeta: RedisConnectionMeta,
    logger: Logger,
) : Publisher<RedisConnectionMeta, P, S>(
    messageMeta,
    connectionMeta,
    logger,
) {

    @Volatile
    private var running = true

    private val pubSub = object : JedisPubSub() {
        override fun onMessage(channel: String, message: String) {
            if (channel != this@RedisPublisher.messageMeta.id()) return
            val result = try {
                message.asPayloadWrapper<S>()
            } catch (e: Exception) {
                logger.warning("Dropped an invalid Redis message: ${e.message}")
                return
            }
            if (result.channel != null && result.channel != channel) return
            when (result.behaviour) {
                PayloadBehaviour.FORWARD -> {
                    val wrappedPayload = message.asPayloadWrapper<P>()
                    if (wrappedPayload.excludeSource && isSource(wrappedPayload.uniqueId)) return
                    CoroutineUtils.launch(connectionMeta.dispatcher) {
                        val payloadResult = handle(wrappedPayload.typedPayload(messageMeta.payloadType)) ?: return@launch
                        connectionMeta.pool.resource.use { redis ->
                            redis.publish(
                                channel.toByteArray(),
                                PayloadWrapper(
                                    wrappedPayload.uniqueId,
                                    payloadResult,
                                    PayloadBehaviour.RESPONSE,
                                    wrappedPayload.source,
                                    wrappedPayload.target,
                                    wrappedPayload.excludeSource,
                                ).asJson(channel).toByteArray(),
                            )
                        }
                    }
                }

                PayloadBehaviour.RESPONSE -> {
                    for (publisher in HANDLER_LIST.filterIsInstance<RedisPublisher<P, S>>()) {
                        if (publisher.messageMeta.id() == channel) {
                            publisher.payloads[result.uniqueId]?.apply {
                                this.complete(result.typedPayload(messageMeta.resultType))
                                publisher.payloads.remove(result.uniqueId)
                            }
                        }
                    }
                }

                else -> { }
            }
        }
    }

    init {
        Thread({
            while (running) {
                try {
                    connectionMeta.pool.resource.use { jedis ->
                        jedis.subscribe(pubSub, messageMeta.id())
                    }
                } catch (e: JedisConnectionException) {
                    if (!running) break
                    logger.severe("Redis connection lost for channel ${messageMeta.id()}: ${e.message}. Retrying in ${connectionMeta.timeoutMillis} milliseconds...")
                    Thread.sleep(connectionMeta.timeoutMillis)
                } catch (e: Exception) {
                    if (!running) break
                    logger.severe("Unexpected error in RedisPublisher: ${e.message}")
                    Thread.sleep(connectionMeta.timeoutMillis)
                }
            }
        }, "redis-pub-sub-thread-${messageMeta.id()}-${UUID.randomUUID().toString().split("-").first()}").start()
    }

    override suspend fun publish(payload: PayloadWrapper<P>): CompletableDeferred<S> {
        if (!HANDLER_LIST.contains(this)) {
            throw IllegalStateException("Publisher with id ${messageMeta.id()} is not registered")
        }

        val result = super.publish(payload)

        CoroutineUtils.launch(connectionMeta.dispatcher) {
            delay(connectionMeta.timeoutMillis)
            if (result.isActive) {
                result.completeExceptionally(IllegalStateException("Sent payload has not been responded in ${connectionMeta.timeoutMillis}ms. Payload: $payload (id: ${messageMeta.id()})"))
            }
            payloads.remove(payload.uniqueId)
        }

        CoroutineUtils.launch(connectionMeta.dispatcher) {
            connectionMeta.pool.resource.use { redis ->
                redis.publish(messageMeta.id().toByteArray(), payload.asJson(messageMeta.id()).toByteArray())
            }
        }

        return result
    }

    override suspend fun publishOneWay(payload: PayloadWrapper<P>) {
        if (!HANDLER_LIST.contains(this)) {
            throw IllegalStateException("Publisher with id ${messageMeta.id()} is not registered")
        }

        connectionMeta.pool.resource.use { redis ->
            redis.publish(messageMeta.id().toByteArray(), payload.asJson(messageMeta.id()).toByteArray())
        }
    }

    open fun shutdown() {
        running = false
        runCatching { pubSub.unsubscribe() }
        unregister()
    }
}
