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
package me.purpurcof.modularvanish.internal.core.messaging

import kotlinx.coroutines.CompletableDeferred
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.logging.Logger

abstract class Publisher<M : ConnectionMeta, P : Any, R : Any>(
    val messageMeta: MessageMeta<P, R>,
    val connectionMeta: M,
    val logger: Logger,
) {

    val payloads: MutableMap<UUID, CompletableDeferred<R>> = ConcurrentHashMap()

    open suspend fun publish(payloadWrapper: PayloadWrapper<P>): CompletableDeferred<R> {
        val deferred = CompletableDeferred<R>()

        if (!registered()) {
            logger.warning("A payload has published without being registered but the publisher is not registered: $messageMeta")
            return deferred
        }

        payloads[payloadWrapper.uniqueId] = deferred

        return deferred
    }

    /**
     * Publishes a payload without waiting for a response.
     *
     * The default implementation falls back to [publish], which is safe because the
     * deferred result is simply ignored by the caller.
     */
    open suspend fun publishOneWay(payloadWrapper: PayloadWrapper<P>) {
        publish(payloadWrapper)
    }

    open suspend fun handle(payload: P): R? = null

    fun isSource(uniqueId: UUID): Boolean = HANDLER_LIST.any { publisher -> publisher.payloads.containsKey(uniqueId) }

    open fun register() {
        register(this)
    }

    open fun unregister() {
        unregister(this)
    }

    fun registered(): Boolean = HANDLER_LIST.contains(this)

    companion object {
        val HANDLER_LIST = CopyOnWriteArrayList<Publisher<out ConnectionMeta, *, *>>()

        fun <M : ConnectionMeta, P : Any, R : Any> register(publisher: Publisher<M, P, R>) {
            require(!HANDLER_LIST.contains(publisher)) { "Publisher with id ${publisher.messageMeta.id()} is already registered" }
            HANDLER_LIST.add(publisher)
        }

        fun <M : ConnectionMeta, P : Any, R : Any> unregister(publisher: Publisher<M, P, R>) {
            HANDLER_LIST.remove(publisher)
        }
    }
}
