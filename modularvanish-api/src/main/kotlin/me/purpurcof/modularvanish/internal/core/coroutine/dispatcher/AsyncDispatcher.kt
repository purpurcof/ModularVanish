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
package me.purpurcof.modularvanish.internal.core.coroutine.dispatcher

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadFactory
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.CoroutineContext

class AsyncDispatcher(
    threadPrefix: String,
    threads: Int,
) : CoroutineDispatcher() {

    private val threadCounter = AtomicInteger(0)

    private val threadFactory = ThreadFactory { runnable ->
        Thread(runnable, "$threadPrefix-${threadCounter.getAndIncrement()}").apply {
            isDaemon = true
        }
    }

    private val threadPool: ExecutorService = Executors.newFixedThreadPool(
        threads.coerceAtLeast(1),
        threadFactory,
    )

    override fun dispatch(context: CoroutineContext, block: Runnable) {
        try {
            threadPool.execute(block)
        } catch (_: RejectedExecutionException) {
            // The dispatcher was closed while this task was being scheduled; drop it.
        }
    }

    fun close() {
        // Give queued work (for example quit-time saves) a chance to finish before
        // interrupting it; shutdownNow() alone can discard the last persistence step.
        threadPool.shutdown()
        val finished = runCatching {
            threadPool.awaitTermination(SHUTDOWN_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        }.getOrDefault(false)
        if (!finished) {
            threadPool.shutdownNow()
        }
    }

    val isClosed: Boolean
        get() = threadPool.isShutdown

    private companion object {
        private const val SHUTDOWN_TIMEOUT_SECONDS = 5L
    }
}
