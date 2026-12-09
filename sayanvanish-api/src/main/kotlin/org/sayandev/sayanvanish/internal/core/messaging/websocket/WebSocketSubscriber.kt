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
package org.sayandev.sayanvanish.internal.core.messaging.websocket

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.java_websocket.client.WebSocketClient
import org.java_websocket.handshake.ServerHandshake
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
import java.util.UUID
import java.util.logging.Logger

@OptIn(ExperimentalCoroutinesApi::class)
abstract class WebSocketSubscriber<P : Any, R : Any>(
    messageMeta: MessageMeta<P, R>,
    val connectionMeta: WebSocketConnectionMeta,
    val logger: Logger
) : Subscriber<P, R>(messageMeta) {

    private val client: WebSocketClient

    init {
        client = object : WebSocketClient(connectionMeta.uri) {
            override fun onOpen(handshakedata: ServerHandshake?) {
            }

            override fun onMessage(message: String) {
                handleMessage(message)
            }

            override fun onClose(code: Int, reason: String?, remote: Boolean) {
                logger.info("WebSocket connection closed: $reason")
            }

            override fun onError(ex: Exception?) {
                logger.severe("WebSocket error: ${ex?.message}")
            }
        }
        client.connect()
    }

    private fun handleMessage(message: String) {
        val payloadWrapper = message.asPayloadWrapper<P>()

        when (payloadWrapper.behaviour) {
            PayloadBehaviour.FORWARD_PROXY -> {
                if (!isVelocity) return

                CoroutineUtils.launch(connectionMeta.dispatcher) {
                    val result = (HANDLER_LIST.find { it.messageMeta.id() == messageMeta.id() } as Subscriber<P, R>)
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
                    if (payloadWrapper.target == "PROCESSED") return@launch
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

    private suspend fun publishWithTimeout(payload: PayloadWrapper<*>) {
        val deferred = CompletableDeferred<Unit>()
        CoroutineUtils.launch(connectionMeta.dispatcher) {
            client.send(payload.asJson())
            deferred.complete(Unit)
        }
        deferred.awaitWithTimeout(TIMEOUT_SECONDS * 1000L) {
            logger.warning("failed to publish payload `${payload}` within $TIMEOUT_SECONDS seconds.")
        }
    }

    fun isSource(uniqueId: UUID): Boolean {
        return Publisher.HANDLER_LIST.any { publisher -> publisher.payloads.containsKey(uniqueId) }
    }

    companion object {
        const val TIMEOUT_SECONDS = 5L
    }
}
