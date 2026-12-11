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
package me.purpurcof.modularvanish.internal.core.messaging.websocket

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
import org.java_websocket.client.WebSocketClient
import org.java_websocket.handshake.ServerHandshake
import java.util.UUID
import java.util.logging.Logger

@OptIn(ExperimentalCoroutinesApi::class)
abstract class WebSocketSubscriber<P : Any, R : Any>(
    messageMeta: MessageMeta<P, R>,
    val connectionMeta: WebSocketConnectionMeta,
    val logger: Logger,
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
        val payloadWrapper = try {
            message.asPayloadWrapper<P>()
        } catch (e: Exception) {
            logger.warning("Dropped an invalid WebSocket message: ${e.message}")
            return
        }
        if (payloadWrapper.channel != null && payloadWrapper.channel != messageMeta.id()) return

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

    private suspend fun publishWithTimeout(payload: PayloadWrapper<*>) {
        val deferred = CompletableDeferred<Unit>()
        CoroutineUtils.launch(connectionMeta.dispatcher) {
            client.send(payload.asJson(messageMeta.id()))
            deferred.complete(Unit)
        }
        deferred.awaitWithTimeout(TIMEOUT_SECONDS * 1000L) {
            logger.warning("failed to publish payload `$payload` within $TIMEOUT_SECONDS seconds.")
        }
    }

    fun isSource(uniqueId: UUID): Boolean = Publisher.HANDLER_LIST.any { publisher -> publisher.payloads.containsKey(uniqueId) }

    companion object {
        const val TIMEOUT_SECONDS = 5L
    }
}
