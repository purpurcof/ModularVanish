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

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import me.purpurcof.modularvanish.internal.core.messaging.MessageMeta
import me.purpurcof.modularvanish.internal.core.messaging.MessageSigner
import me.purpurcof.modularvanish.internal.core.messaging.PayloadBehaviour
import me.purpurcof.modularvanish.internal.core.messaging.PayloadWrapper
import me.purpurcof.modularvanish.internal.core.messaging.PayloadWrapper.Companion.asJson
import me.purpurcof.modularvanish.internal.core.messaging.PayloadWrapper.Companion.asPayloadWrapper
import me.purpurcof.modularvanish.internal.core.messaging.PayloadWrapper.Companion.typedPayload
import me.purpurcof.modularvanish.internal.core.messaging.Publisher
import me.purpurcof.modularvanish.internal.core.utils.CoroutineUtils.launch
import org.java_websocket.WebSocket
import org.java_websocket.client.WebSocketClient
import org.java_websocket.drafts.Draft
import org.java_websocket.drafts.Draft_6455
import org.java_websocket.exceptions.InvalidHandshakeException
import org.java_websocket.extensions.DefaultExtension
import org.java_websocket.handshake.ClientHandshake
import org.java_websocket.handshake.ServerHandshake
import org.java_websocket.handshake.ServerHandshakeBuilder
import org.java_websocket.server.WebSocketServer
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.logging.Logger
import kotlin.math.min

open class WebSocketPublisher<P : Any, R : Any>(
    messageMeta: MessageMeta<P, R>,
    connectionMeta: WebSocketConnectionMeta,
    logger: Logger,
) : Publisher<WebSocketConnectionMeta, P, R>(messageMeta, connectionMeta, logger) {

    private val endpoint = acquireEndpoint()

    @Volatile private var closed = false

    companion object {
        private const val LOG_WINDOW_MS = 3000L
        private const val RETRY_COOLDOWN_MS = 5000L

        /**
         * Upper bound for a single WebSocket frame. Java-WebSocket defaults to
         * [Int.MAX_VALUE], which lets a misbehaving peer allocate up to 2 GiB.
         * Payloads are small JSON documents, so 4 MiB is already generous.
         */
        private const val MAX_FRAME_BYTES = 4 * 1024 * 1024

        private fun newDraft(): Draft_6455 = Draft_6455(listOf(DefaultExtension()), MAX_FRAME_BYTES)

        private data class EndpointKey(
            val uri: URI,
            val autoHostOnPort: Boolean,
            val hostWhenAutoHosting: String,
            val secret: String?,
        )

        private data class ServerLease(
            val server: WebSocketServer,
            val owners: AtomicInteger = AtomicInteger(1),
        )

        private class SharedEndpoint(
            val key: EndpointKey,
            val dispatcher: CoroutineDispatcher,
            val logger: Logger,
        ) {
            @Volatile var client: WebSocketClient? = null
            val connectLock = Any()

            @Volatile var openSignal: CompletableDeferred<Unit>? = null

            @Volatile var shuttingDown = false

            @Volatile var suppressReconnectEvents = false

            @Volatile var waitingForServer = false

            @Volatile var autoHostAnnounced = false

            @Volatile var leasedServerPort: Int? = null

            @Volatile var lastConnLog = 0L

            @Volatile var nextRetryAt = 0L
            val reconnectScheduled = AtomicBoolean(false)
            val owners = AtomicInteger(1)
            val publishers: MutableSet<WebSocketPublisher<*, *>> = ConcurrentHashMap.newKeySet()

            @Volatile var usingFallback = false

            @Volatile var nextFallbackRetryAt = 0L
        }

        // One shared client per URI/options inside this JVM.
        private val ENDPOINT_REGISTRY = ConcurrentHashMap<EndpointKey, SharedEndpoint>()

        // Single embedded server per port inside this JVM.
        private val SERVER_REGISTRY = ConcurrentHashMap<Int, ServerLease>()

        // Improved port check: try active connect; if no listener, try bind with SO_REUSEADDR.
        private fun isPortFree(bindHost: String, port: Int): Boolean {
            try {
                Socket("127.0.0.1", port).use { return false }
            } catch (_: Exception) { }
            return try {
                ServerSocket().use { s ->
                    s.reuseAddress = true
                    s.bind(InetSocketAddress(bindHost, port))
                    true
                }
            } catch (_: Exception) {
                false
            }
        }
    }

    init {
        // Connecting can take several seconds (retries, embedded server startup).
        // Never block the thread that enables the plugin: publish() connects on
        // the messaging dispatcher when the first payload is sent.
        launch(connectionMeta.dispatcher) {
            connectOrStartServerBlocking(endpoint)
        }
    }

    private fun acquireEndpoint(): SharedEndpoint {
        val key = EndpointKey(
            uri = connectionMeta.uri,
            autoHostOnPort = connectionMeta.autoHostOnPort,
            hostWhenAutoHosting = connectionMeta.hostWhenAutoHosting,
            secret = connectionMeta.secret,
        )

        return ENDPOINT_REGISTRY.compute(key) { _, existing ->
            if (existing != null) {
                existing.owners.incrementAndGet()
                existing.publishers.add(this)
                existing
            } else {
                SharedEndpoint(key, connectionMeta.dispatcher, logger).apply {
                    publishers.add(this@WebSocketPublisher)
                }
            }
        }!!
    }

    private fun releaseEndpoint() {
        endpoint.publishers.remove(this)
        if (endpoint.owners.decrementAndGet() > 0) return

        endpoint.shuttingDown = true
        endpoint.reconnectScheduled.set(false)
        endpoint.waitingForServer = false
        endpoint.openSignal?.cancel()
        endpoint.openSignal = null
        try {
            endpoint.client?.let {
                endpoint.suppressReconnectEvents = true
                try {
                    if (it.isOpen || it.isClosing) it.closeBlocking() else it.close()
                } catch (_: Exception) {} finally {
                    endpoint.suppressReconnectEvents = false
                }
            }
        } finally {
            endpoint.client = null
        }

        releaseServerLease(endpoint)
        ENDPOINT_REGISTRY.remove(endpoint.key, endpoint)
    }

    private fun infoRateLimited(endpoint: SharedEndpoint, msg: String) {
        val now = System.currentTimeMillis()
        if (now - endpoint.lastConnLog >= LOG_WINDOW_MS) {
            endpoint.lastConnLog = now
            endpoint.logger.info(msg)
        }
    }

    private fun warnRateLimited(endpoint: SharedEndpoint, msg: String) {
        val now = System.currentTimeMillis()
        if (now - endpoint.lastConnLog >= LOG_WINDOW_MS) {
            endpoint.lastConnLog = now
            endpoint.logger.warning(msg)
        }
    }

    private fun isConnectionRefused(ex: Exception): Boolean {
        var current: Throwable? = ex
        while (current != null) {
            val message = current.message?.lowercase().orEmpty()
            if ("connection refused" in message) {
                return true
            }
            current = current.cause
        }
        return false
    }

    private fun authHeaders(secret: String?): Map<String, String> = if (secret.isNullOrEmpty()) emptyMap() else mapOf("Authorization" to "Bearer $secret")

    private fun isLoopback(host: String): Boolean = when (host.trim().lowercase()) {
        "localhost", "127.0.0.1", "::1", "0:0:0:0:0:0:0:1" -> true
        else -> false
    }

    private fun dispatchInbound(endpoint: SharedEndpoint, message: String) {
        endpoint.publishers.forEach { it.handleMessage(message) }
    }

    private fun buildClient(endpoint: SharedEndpoint, uri: URI): WebSocketClient {
        val signal = CompletableDeferred<Unit>().also { endpoint.openSignal = it }
        val headers = authHeaders(endpoint.key.secret)
        return object : WebSocketClient(uri, newDraft(), headers, 0) {
            override fun onOpen(handshakedata: ServerHandshake?) {
                if (!signal.isCompleted) signal.complete(Unit)
                this.connectionLostTimeout = 10
                endpoint.waitingForServer = false
                endpoint.autoHostAnnounced = false
                infoRateLimited(endpoint, "Connected to WebSocket server ${uri.host}:${uri.port}")
            }

            override fun onMessage(message: String?) {
                if (message != null) dispatchInbound(endpoint, message)
            }

            override fun onClose(code: Int, reason: String?, remote: Boolean) {
                if (!endpoint.shuttingDown) {
                    if (!endpoint.waitingForServer) {
                        endpoint.logger.info("WebSocket disconnected from ${uri.host}:${uri.port}; reconnecting...")
                    }
                    endpoint.waitingForServer = true
                    scheduleReconnect(endpoint)
                }
            }

            override fun onError(ex: Exception) {
                if (!endpoint.shuttingDown) {
                    if (isConnectionRefused(ex)) {
                        endpoint.waitingForServer = true
                    } else {
                        warnRateLimited(endpoint, "WebSocket error (${uri.host}:${uri.port}): ${ex.message}")
                    }
                    scheduleReconnect(endpoint)
                }
            }
        }
    }

    private fun scheduleReconnect(endpoint: SharedEndpoint) {
        if (endpoint.shuttingDown || endpoint.suppressReconnectEvents) return
        if (!endpoint.reconnectScheduled.compareAndSet(false, true)) return

        launch(endpoint.dispatcher) {
            try {
                connectOrStartServerBlocking(endpoint)
            } finally {
                endpoint.reconnectScheduled.set(false)
            }
        }
    }

    // Start/reuse embedded server on the configured port.
    private fun startServer(endpoint: SharedEndpoint, bindHost: String, port: Int) {
        if (endpoint.shuttingDown) return
        if (endpoint.leasedServerPort == port) return

        synchronized(SERVER_REGISTRY) {
            SERVER_REGISTRY[port]?.let { lease ->
                lease.owners.incrementAndGet()
                endpoint.leasedServerPort = port
                return
            }

            if (!isPortFree(bindHost, port)) {
                return
            }

            val srv = object : WebSocketServer(InetSocketAddress(bindHost, port), listOf(newDraft())) {
                override fun onWebsocketHandshakeReceivedAsServer(
                    conn: WebSocket,
                    draft: Draft,
                    request: ClientHandshake,
                ): ServerHandshakeBuilder {
                    val secret = endpoint.key.secret
                    if (!secret.isNullOrEmpty() && !MessageSigner.matches("Bearer $secret", request.getFieldValue("Authorization"))) {
                        throw InvalidHandshakeException("Unauthorized")
                    }
                    return super.onWebsocketHandshakeReceivedAsServer(conn, draft, request)
                }

                override fun onOpen(conn: WebSocket, handshake: ClientHandshake?) {}
                override fun onClose(conn: WebSocket, code: Int, reason: String?, remote: Boolean) {}
                override fun onMessage(conn: WebSocket, message: String?) {
                    if (message == null) return
                    if (message.toByteArray().size > MAX_FRAME_BYTES) {
                        warnRateLimited(endpoint, "Dropped an oversized WebSocket message from ${conn.remoteSocketAddress}")
                        return
                    }
                    broadcast(message)
                }
                override fun onError(conn: WebSocket?, ex: Exception) {
                    if (endpoint.shuttingDown) return
                    endpoint.logger.warning("WS server error: ${ex.message}")
                }
                override fun onStart() {
                    if (endpoint.shuttingDown) return
                    endpoint.logger.info("WS server started on $address")
                }
            }.apply {
                @Suppress("DEPRECATION")
                this.isReuseAddr = true
            }

            try {
                srv.start()
                SERVER_REGISTRY[port] = ServerLease(srv)
                endpoint.leasedServerPort = port
            } catch (e: Exception) {
                endpoint.logger.warning("Failed to start WS server on $bindHost:$port: ${e.message}")
            }
        }
    }

    private fun releaseServerLease(endpoint: SharedEndpoint) {
        val port = endpoint.leasedServerPort ?: return
        synchronized(SERVER_REGISTRY) {
            val lease = SERVER_REGISTRY[port]
            endpoint.leasedServerPort = null
            if (lease == null) return
            if (lease.owners.decrementAndGet() > 0) return

            SERVER_REGISTRY.remove(port, lease)
            try {
                lease.server.stop(1000)
            } catch (_: Exception) {
                // ignored
            }
        }
    }

    private fun replaceClient(endpoint: SharedEndpoint, newUri: URI): Boolean {
        if (endpoint.shuttingDown) return false
        endpoint.client?.let {
            endpoint.suppressReconnectEvents = true
            try {
                if (it.isOpen || it.isClosing) it.closeBlocking() else it.close()
            } catch (_: Exception) {} finally {
                endpoint.suppressReconnectEvents = false
            }
        }

        val newClient = buildClient(endpoint, newUri)
        endpoint.client = newClient
        return try {
            newClient.connectBlocking(1500, TimeUnit.MILLISECONDS)
        } catch (_: Exception) {
            false
        }
    }

    // Retry connect with exponential backoff; optionally wait for onOpen.
    private fun connectWithRetry(
        endpoint: SharedEndpoint,
        uri: URI,
        maxAttempts: Int = 6,
        maxBackoffMs: Long = 2000,
    ): Boolean {
        var attempt = 0
        while (attempt < maxAttempts) {
            if (endpoint.shuttingDown) return false
            attempt++
            if (replaceClient(endpoint, uri)) {
                val ok = runCatching {
                    val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(500)
                    while (System.nanoTime() < deadline && !endpoint.shuttingDown) {
                        if (endpoint.client?.isOpen == true) return@runCatching true
                        Thread.sleep(5)
                    }
                    endpoint.client?.isOpen == true
                }.getOrDefault(false)
                if (ok) return true
            }
            val delayMs = min(150L * (1 shl (attempt - 1)), maxBackoffMs)
            try {
                Thread.sleep(delayMs)
            } catch (_: InterruptedException) {}
        }
        return false
    }

    // Probe a remote endpoint without disturbing the currently open connection.
    private fun canConnect(uri: URI, secret: String?): Boolean {
        val probe = object : WebSocketClient(uri, newDraft(), authHeaders(secret), 0) {
            override fun onOpen(handshakedata: ServerHandshake?) {}
            override fun onMessage(message: String?) {}
            override fun onClose(code: Int, reason: String?, remote: Boolean) {}
            override fun onError(ex: Exception) {}
        }
        return try {
            probe.connectBlocking(1000, TimeUnit.MILLISECONDS)
        } catch (_: Exception) {
            false
        } finally {
            runCatching {
                if (probe.isOpen || probe.isClosing) probe.closeBlocking() else probe.close()
            }
        }
    }

    // Connect to existing server first; if unavailable, optionally auto-host on port.
    private fun connectOrStartServerBlocking(endpoint: SharedEndpoint): Boolean {
        if (endpoint.shuttingDown) return false
        val now = System.currentTimeMillis()
        if (now < endpoint.nextRetryAt) return false

        val targetUri = endpoint.key.uri
        synchronized(endpoint.connectLock) {
            if (endpoint.shuttingDown) return false
            endpoint.client?.let {
                if (it.isOpen) {
                    // The node may be connected to its own fallback server because
                    // the configured host was down. Keep checking the real target
                    // and switch back as soon as it is reachable again.
                    if (endpoint.usingFallback && now >= endpoint.nextFallbackRetryAt) {
                        endpoint.nextFallbackRetryAt = now + RETRY_COOLDOWN_MS
                        if (canConnect(targetUri, endpoint.key.secret) && connectWithRetry(endpoint, targetUri, maxAttempts = 2)) {
                            endpoint.usingFallback = false
                            endpoint.nextFallbackRetryAt = 0
                            releaseServerLease(endpoint)
                            endpoint.logger.info("Reconnected to the configured WebSocket server ${targetUri.host}:${targetUri.port}; stopped the local fallback.")
                        }
                    }
                    endpoint.nextRetryAt = 0
                    return true
                }
            }

            if (connectWithRetry(endpoint, targetUri)) {
                endpoint.nextRetryAt = 0
                return true
            }

            if (!endpoint.key.autoHostOnPort) {
                endpoint.nextRetryAt = System.currentTimeMillis() + RETRY_COOLDOWN_MS
                return false
            }

            val requestedHost = endpoint.key.hostWhenAutoHosting
            val insecureBind = endpoint.key.secret.isNullOrEmpty() && !isLoopback(requestedHost)
            val bindHost = if (insecureBind) "127.0.0.1" else requestedHost

            if (!endpoint.autoHostAnnounced) {
                endpoint.autoHostAnnounced = true
                if (insecureBind) {
                    endpoint.logger.warning(
                        "Refusing to host an unauthenticated WebSocket server on $requestedHost; binding to 127.0.0.1 instead. " +
                            "Set `signing-secret` in message.yml to allow remote connections.",
                    )
                }
                endpoint.logger.info(
                    "No active WebSocket server on ${targetUri.host}:${targetUri.port}. " +
                        "Attempting to auto-host on $bindHost:${targetUri.port}.",
                )
            }

            startServer(endpoint, bindHost, targetUri.port)
            try {
                Thread.sleep(200)
            } catch (_: InterruptedException) {}
            val localFallback = URI("${targetUri.scheme}://127.0.0.1:${targetUri.port}${targetUri.rawPath ?: ""}")
            val connected = connectWithRetry(endpoint, localFallback)
            if (connected) {
                endpoint.usingFallback = true
                endpoint.nextFallbackRetryAt = System.currentTimeMillis() + RETRY_COOLDOWN_MS
            }
            endpoint.nextRetryAt = if (connected) 0 else System.currentTimeMillis() + RETRY_COOLDOWN_MS
            return connected
        }
    }

    private fun handleMessage(message: String) {
        val result = try {
            message.asPayloadWrapper<R>()
        } catch (e: Exception) {
            warnRateLimited(endpoint, "Dropped an invalid WebSocket message: ${e.message}")
            return
        }
        if (result.channel != null && result.channel != messageMeta.id()) return

        when (result.behaviour) {
            PayloadBehaviour.FORWARD -> {
                val wrappedPayload = try {
                    message.asPayloadWrapper<P>()
                } catch (e: Exception) {
                    warnRateLimited(endpoint, "Dropped an invalid WebSocket message: ${e.message}")
                    return
                }
                if (wrappedPayload.excludeSource && isSource(wrappedPayload.uniqueId)) return
                // handle() suspends until the payload has been applied to the cache and
                // the database, so the RESPONSE is only sent once the receiver is in sync.
                launch(connectionMeta.dispatcher) {
                    val payloadResult = handle(wrappedPayload.typedPayload(messageMeta.payloadType)) ?: return@launch

                    endpoint.client?.takeIf { it.isOpen }?.send(
                        PayloadWrapper(
                            wrappedPayload.uniqueId,
                            payloadResult,
                            PayloadBehaviour.RESPONSE,
                            wrappedPayload.source,
                            wrappedPayload.target,
                            wrappedPayload.excludeSource,
                        ).asJson(messageMeta.id()),
                    )
                }
            }

            PayloadBehaviour.RESPONSE -> {
                for (publisher in HANDLER_LIST.filterIsInstance<WebSocketPublisher<P, R>>()) {
                    if (publisher.messageMeta.id() == messageMeta.id()) {
                        publisher.payloads[result.uniqueId]?.apply {
                            complete(result.typedPayload(messageMeta.resultType))
                            publisher.payloads.remove(result.uniqueId)
                        }
                    }
                }
            }

            PayloadBehaviour.FORWARD_PROXY -> {}
        }
    }

    override suspend fun publish(payload: PayloadWrapper<P>): CompletableDeferred<R> {
        if (closed || endpoint.shuttingDown) {
            throw IllegalStateException("Publisher with id ${messageMeta.id()} is shut down")
        }
        if (!HANDLER_LIST.contains(this)) {
            throw IllegalStateException("Publisher with id ${messageMeta.id()} is not registered")
        }

        val result = super.publish(payload)

        launch(this@WebSocketPublisher.connectionMeta.dispatcher) {
            delay(connectionMeta.timeoutMillis)
            if (result.isActive) {
                result.completeExceptionally(
                    IllegalStateException(
                        "Sent payload has not been responded in ${connectionMeta.timeoutMillis}ms. Payload: $payload (id: ${messageMeta.id()})",
                    ),
                )
            }
            payloads.remove(payload.uniqueId)
        }

        launch(this@WebSocketPublisher.connectionMeta.dispatcher) {
            if (closed || endpoint.shuttingDown) {
                result.completeExceptionally(
                    IllegalStateException("WebSocket publisher is shutting down. Payload not sent."),
                )
                payloads.remove(payload.uniqueId)
                return@launch
            }
            val connected = connectOrStartServerBlocking(endpoint)
            val ws = endpoint.client
            if (!connected || ws == null || !ws.isOpen) {
                result.completeExceptionally(
                    IllegalStateException("WebSocket is not connected to ${connectionMeta.uri}. Payload not sent."),
                )
                payloads.remove(payload.uniqueId)
                return@launch
            }

            try {
                withTimeoutOrNull(500) { endpoint.openSignal?.await() }
                ws.send(payload.asJson(messageMeta.id()))
            } catch (e: Exception) {
                result.completeExceptionally(e)
                payloads.remove(payload.uniqueId)
            }
        }

        return result
    }

    override suspend fun publishOneWay(payload: PayloadWrapper<P>) {
        if (closed || endpoint.shuttingDown) {
            throw IllegalStateException("Publisher with id ${messageMeta.id()} is shut down")
        }
        if (!HANDLER_LIST.contains(this)) {
            throw IllegalStateException("Publisher with id ${messageMeta.id()} is not registered")
        }

        launch(this@WebSocketPublisher.connectionMeta.dispatcher) {
            if (closed || endpoint.shuttingDown) return@launch
            val connected = connectOrStartServerBlocking(endpoint)
            val ws = endpoint.client
            if (!connected || ws == null || !ws.isOpen) {
                logger.warning("WebSocket is not connected to ${connectionMeta.uri}. Payload not sent (id: ${messageMeta.id()}).")
                return@launch
            }

            try {
                withTimeoutOrNull(500) { endpoint.openSignal?.await() }
                ws.send(payload.asJson(messageMeta.id()))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.warning("Failed to publish payload (id: ${messageMeta.id()}): ${e.message}")
            }
        }
    }

    private fun closeQuietly() {
        if (closed) return
        closed = true
        payloads.values.forEach { deferred ->
            if (deferred.isActive) {
                deferred.completeExceptionally(IllegalStateException("WebSocket publisher is shutting down"))
            }
        }
        payloads.clear()
        releaseEndpoint()
    }

    open fun shutdown() {
        closeQuietly()
        unregister()
    }
}
