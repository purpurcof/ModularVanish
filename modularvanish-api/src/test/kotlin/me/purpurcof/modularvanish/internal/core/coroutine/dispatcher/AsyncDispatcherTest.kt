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

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.EmptyCoroutineContext

class AsyncDispatcherTest {

    @Test
    fun `runs tasks and rejects new ones after close`() {
        val dispatcher = AsyncDispatcher("test-dispatcher", 1)
        val latch = CountDownLatch(1)

        dispatcher.dispatch(EmptyCoroutineContext) { latch.countDown() }
        assertTrue(latch.await(5, TimeUnit.SECONDS), "task should run on the pool")

        dispatcher.close()

        assertThrows(RejectedExecutionException::class.java) {
            dispatcher.dispatch(EmptyCoroutineContext) { }
        }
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
