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
package me.purpurcof.modularvanish.internal.core.utils

import kotlinx.coroutines.*
import me.purpurcof.modularvanish.internal.core.coroutine.dispatcher.AsyncDispatcher
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.CoroutineContext

object CoroutineUtils {
    suspend fun <T> Deferred<T>.awaitWithTimeout(timeout: Long, onTimeout: (TimeoutCancellationException) -> Unit = {}): T? = try {
        withTimeout(timeout) {
            await()
        }
    } catch (e: TimeoutCancellationException) {
        onTimeout(e)
        null
    }

    private fun CoroutineContext.isClosed(): Boolean = (this[ContinuationInterceptor] as? AsyncDispatcher)?.isClosed == true || this[Job]?.isActive == false

    fun launch(
        dispatcher: CoroutineContext,
        start: CoroutineStart = CoroutineStart.DEFAULT,
        block: suspend CoroutineScope.() -> Unit,
    ): Job {
        if (dispatcher.isClosed()) {
            return Job().apply { cancel() }
        }

        val session = CoroutineScope(dispatcher)
        return session.launch(dispatcher, start, block)
    }

    fun <T> async(
        dispatcher: CoroutineContext,
        start: CoroutineStart = CoroutineStart.DEFAULT,
        block: suspend CoroutineScope.() -> T,
    ): Deferred<T> {
        if (dispatcher.isClosed()) {
            return CompletableDeferred<T>().apply { cancel() }
        }

        val session = CoroutineScope(dispatcher)
        return session.async(dispatcher, start, block)
    }
}

fun launch(
    dispatcher: CoroutineContext,
    start: CoroutineStart = CoroutineStart.DEFAULT,
    block: suspend CoroutineScope.() -> Unit,
): Job = CoroutineUtils.launch(dispatcher, start, block)

fun <T> async(
    dispatcher: CoroutineContext,
    start: CoroutineStart = CoroutineStart.DEFAULT,
    block: suspend CoroutineScope.() -> T,
): Deferred<T> = CoroutineUtils.async(dispatcher, start, block)
