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

import kotlinx.coroutines.Deferred
import java.util.concurrent.CopyOnWriteArrayList

abstract class Subscriber<P : Any, R : Any>(
    val messageMeta: MessageMeta<P, R>,
) {

    abstract suspend fun onSubscribe(payload: P): Deferred<R>

    fun register() {
        register(this)
    }

    fun unregister() {
        unregister(this)
    }

    companion object {
        val HANDLER_LIST = CopyOnWriteArrayList<Subscriber<*, *>>()

        val isVelocity = runCatching { Class.forName("com.velocitypowered.api.proxy.ProxyServer") }.isSuccess

        fun <P : Any, R : Any> register(subscriber: Subscriber<P, R>) {
            HANDLER_LIST.add(subscriber)
        }

        fun <P : Any, R : Any> unregister(subscriber: Subscriber<P, R>) {
            HANDLER_LIST.remove(subscriber)
        }
    }

}
