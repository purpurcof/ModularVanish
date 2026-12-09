/*
 * This file is part of SayanVanish, licensed under the GNU General Public License v3.0.
 *
 * Copyright (c) 2026 Sayan Development and contributors
 *
 * SayanVanish is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * SayanVanish is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package org.sayandev.sayanvanish.internal.core.messaging.redis

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.sayandev.sayanvanish.internal.core.messaging.MessageMeta
import org.sayandev.sayanvanish.internal.core.messaging.PayloadBehaviour
import org.sayandev.sayanvanish.internal.core.messaging.PayloadWrapper
import org.sayandev.sayanvanish.internal.core.messaging.PayloadWrapper.Companion.asJson
import org.sayandev.sayanvanish.internal.core.messaging.PayloadWrapper.Companion.asPayloadWrapper
import org.sayandev.sayanvanish.internal.core.messaging.PayloadWrapper.Companion.typedPayload
import org.sayandev.sayanvanish.internal.core.messaging.Publisher
import org.sayandev.sayanvanish.internal.core.messaging.Subscriber
import org.sayandev.sayanvanish.internal.core.utils.CoroutineUtils
import org.sayandev.sayanvanish.internal.core.utils.CoroutineUtils.awaitWithTimeout
import redis.clients.jedis.JedisPubSub
import redis.clients.jedis.exceptions.JedisConnectionException
import java.util.*
import java.util.logging.Logger

@OptIn(ExperimentalCoroutinesApi::class)
abstract class RedisSubscriber<P : Any, R : Any>(
    messageMeta: MessageMeta<P, R>,
    val connectionMeta: RedisConnectionMeta,
    val logger: Logger
) : Subscriber<P, R>(messageMeta) {

    init {
        val pubSub = object : JedisPubSub() {
            override fun onMessage(channel: String, message: String) {
                if (channel != messageMeta.id()) return
                val payloadWrapper = message.asPayloadWrapper<P>()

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
                                    payloadWrapper.source
                                )
                            )
                        }
                    }
                    PayloadBehaviour.FORWARD -> {
                        if (payloadWrapper.excludeSource && isSource(payloadWrapper.uniqueId)) return
                        CoroutineUtils.launch(connectionMeta.dispatcher) {
                            val result =
                                (HANDLER_LIST.find { it.messageMeta.id() == messageMeta.id() } as? Subscriber<P, R>)?.onSubscribe(
                                    payloadWrapper.typedPayload(messageMeta.payloadType)
                                )
                            if (payloadWrapper.target == "PROCESSED") return@launch;
                            publishWithTimeout(
                                PayloadWrapper(
                                    payloadWrapper.uniqueId,
                                    result?.getCompleted() ?: payloadWrapper.payload,
                                    if (result != null) PayloadBehaviour.RESPONSE else payloadWrapper.behaviour,
                                    payloadWrapper.source,
                                    "PROCESSED"
                                )
                            )
                        }
                    }
                    else -> { }
                }
            }
        }
        Thread({
            while (true) {
                try {
                    connectionMeta.pool.resource.use { jedis ->
                        jedis.subscribe(pubSub, messageMeta.id())
                    }
                } catch (e: JedisConnectionException) {
                    logger.severe("Redis connection lost for channel ${messageMeta.id()}: ${e.message}. Retrying in ${connectionMeta.timeoutMillis} milliseconds...")
                    Thread.sleep(connectionMeta.timeoutMillis)
                } catch (e: Exception) {
                    logger.severe("Unexpected error in RedisSubscriber: ${e.message}")
                    Thread.sleep(connectionMeta.timeoutMillis)
                }
            }
        }, "redis-sub-sub-thread-${messageMeta.id()}-${UUID.randomUUID().toString().split("-").first()}").start()
    }

    private suspend fun publishWithTimeout(payload: PayloadWrapper<*>) {
        val deferred = CompletableDeferred<Unit>()
        CoroutineUtils.launch(connectionMeta.dispatcher) {
            connectionMeta.pool.resource.publish(messageMeta.id().toByteArray(), payload.asJson().toByteArray())
            deferred.complete(Unit)
        }
        deferred.awaitWithTimeout(connectionMeta.timeoutMillis) {
            logger.warning("failed to publish payload `${payload}` within ${connectionMeta.timeoutMillis}ms.")
        }
    }

    fun isSource(uniqueId: UUID): Boolean {
        return Publisher.HANDLER_LIST.any { publisher -> publisher.payloads.containsKey(uniqueId) }
    }
}
