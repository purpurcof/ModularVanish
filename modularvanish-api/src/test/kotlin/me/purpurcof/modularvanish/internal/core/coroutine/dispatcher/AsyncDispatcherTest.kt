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

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import me.purpurcof.modularvanish.internal.core.utils.async
import me.purpurcof.modularvanish.internal.core.utils.launch
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.EmptyCoroutineContext

class AsyncDispatcherTest {

    @Test
    fun `runs tasks and drops new ones after close`() {
        val dispatcher = AsyncDispatcher("test-dispatcher", 1)
        val latch = CountDownLatch(1)

        dispatcher.dispatch(EmptyCoroutineContext) { latch.countDown() }
        assertTrue(latch.await(5, TimeUnit.SECONDS), "task should run on the pool")

        dispatcher.close()

        val ran = AtomicBoolean(false)
        dispatcher.dispatch(EmptyCoroutineContext) { ran.set(true) }
        assertFalse(ran.get(), "task submitted after close must not run")
    }

    @Test
    fun `launch and async return cancelled handles after close`() {
        val dispatcher = AsyncDispatcher("test-dispatcher-closed-launch", 1)
        dispatcher.close()

        val ran = AtomicBoolean(false)
        val job = launch(dispatcher) { ran.set(true) }
        val deferred = async(dispatcher) {
            ran.set(true)
            true
        }

        assertTrue(job.isCancelled, "launch should return a cancelled job")
        assertTrue(deferred.isCancelled, "async should return a cancelled deferred")
        runBlocking {
            val result = runCatching { deferred.await() }
            assertTrue(result.exceptionOrNull() is CancellationException)
        }
        assertFalse(ran.get(), "body must not run on a closed dispatcher")
    }

    @Test
    fun `finishes queued tasks before closing`() {
        val dispatcher = AsyncDispatcher("test-dispatcher-drain", 1)
        val completed = CountDownLatch(1)

        dispatcher.dispatch(EmptyCoroutineContext) {
            Thread.sleep(100)
            completed.countDown()
        }
        dispatcher.close()

        assertEquals(0L, completed.count, "queued task should finish before close returns")
    }
}
