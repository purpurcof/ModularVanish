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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import me.purpurcof.modularvanish.internal.core.messaging.MessageMeta
import me.purpurcof.modularvanish.internal.core.messaging.PayloadBehaviour
import me.purpurcof.modularvanish.internal.core.messaging.PayloadWrapper
import me.purpurcof.modularvanish.internal.core.messaging.PayloadWrapper.Companion.asJson
import me.purpurcof.modularvanish.internal.core.messaging.PayloadWrapper.Companion.asPayloadWrapper
import me.purpurcof.modularvanish.internal.core.messaging.PayloadWrapper.Companion.typedPayload
import me.purpurcof.modularvanish.internal.core.messaging.Publisher
import me.purpurcof.modularvanish.internal.core.messaging.Subscriber
import me.purpurcof.modularvanish.internal.core.utils.CoroutineUtils
import me.purpurcof.modularvanish.internal.core.utils.CoroutineUtils.awaitWithTimeout
import redis.clients.jedis.JedisPubSub
import redis.clients.jedis.exceptions.JedisConnectionException
import java.util.*
import java.util.logging.Logger

@OptIn(ExperimentalCoroutinesApi::class)
abstract class RedisSubscriber<P : Any, R : Any>(
    messageMeta: MessageMeta<P, R>,
    val connectionMeta: RedisConnectionMeta,
    val logger: Logger,
) : Subscriber<P, R>(messageMeta) {

    init {
        val pubSub = object : JedisPubSub() {
            override fun onMessage(channel: String, message: String) {
                if (channel != messageMeta.id()) return
                val payloadWrapper = try {
                    message.asPayloadWrapper<P>()
                } catch (e: Exception) {
                    logger.warning("Dropped an invalid Redis message: ${e.message}")
                    return
                }
                if (payloadWrapper.channel != null && payloadWrapper.channel != channel) return

                when (payloadWrapper.behaviour) {
                    PayloadBehaviour.FORWARD_PROXY -> {
                        if (!isVelocity) return

                        CoroutineUtils.launch(connectionMeta.dispatcher) {
                            val result =
                                (HANDLER_LIST.find { it.messageMeta.id() == messageMeta.id() } as Subscriber<P, R>)
                                    .onSubscribe(payloadWrapper.typedPayload(messageMeta.payloadType))
                            result.await()
                            publishWithTimeout(
                                PayloadWrapper(
                                    payloadWrapper.uniqueId,
                                    result.getCompleted(),
                                    PayloadBehaviour.RESPONSE,
                                    payloadWrapper.source,
                                ),
                            )
                        }
                    }

                    PayloadBehaviour.FORWARD -> {
                        if (payloadWrapper.excludeSource && isSource(payloadWrapper.uniqueId)) return
                        CoroutineUtils.launch(connectionMeta.dispatcher) {
                            val result =
                                (HANDLER_LIST.find { it.messageMeta.id() == messageMeta.id() } as? Subscriber<P, R>)?.onSubscribe(
                                    payloadWrapper.typedPayload(messageMeta.payloadType),
                                )
                            if (payloadWrapper.target == "PROCESSED") return@launch
                            publishWithTimeout(
                                PayloadWrapper(
                                    payloadWrapper.uniqueId,
                                    result?.getCompleted() ?: payloadWrapper.payload,
                                    if (result != null) PayloadBehaviour.RESPONSE else payloadWrapper.behaviour,
                                    payloadWrapper.source,
                                    "PROCESSED",
                                ),
                            )
                        }
                    }

                    else -> { }
                }
            }
        }
        Thread({
            while (!Thread.currentThread().isInterrupted) {
                try {
                    connectionMeta.pool.resource.use { jedis ->
                        jedis.subscribe(pubSub, messageMeta.id())
                    }
                    logger.warning("Redis subscription for channel ${messageMeta.id()} ended. Retrying in ${connectionMeta.timeoutMillis} milliseconds...")
                } catch (e: JedisConnectionException) {
                    logger.severe("Redis connection lost for channel ${messageMeta.id()}: ${e.message}. Retrying in ${connectionMeta.timeoutMillis} milliseconds...")
                } catch (e: Exception) {
                    logger.severe("Unexpected error in RedisSubscriber: ${e.message}")
                }

                try {
                    Thread.sleep(connectionMeta.timeoutMillis)
                } catch (e: InterruptedException) {
                    Thread.currentThread().interrupt()
                    break
                }
            }
        }, "redis-sub-sub-thread-${messageMeta.id()}-${UUID.randomUUID().toString().split("-").first()}").apply { isDaemon = true }.start()
    }

    private suspend fun publishWithTimeout(payload: PayloadWrapper<*>) {
        val deferred = CompletableDeferred<Unit>()
        CoroutineUtils.launch(connectionMeta.dispatcher) {
            connectionMeta.pool.resource.publish(messageMeta.id().toByteArray(), payload.asJson(messageMeta.id()).toByteArray())
            deferred.complete(Unit)
        }
        deferred.awaitWithTimeout(connectionMeta.timeoutMillis) {
            logger.warning("failed to publish payload `$payload` within ${connectionMeta.timeoutMillis}ms.")
        }
    }

    fun isSource(uniqueId: UUID): Boolean = Publisher.HANDLER_LIST.any { publisher -> publisher.payloads.containsKey(uniqueId) }
}
