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
package me.purpurcof.modularvanish.paper

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.CompletableFuture
import kotlin.concurrent.thread

class InitializationGateTest {

    @Test
    fun `does not wait once initialization is done`() {
        val gate = InitializationGate(CompletableFuture.completedFuture(true), maxWaitMillis = 60_000)

        val started = System.nanoTime()
        gate.await()

        assertTrue((System.nanoTime() - started) / 1_000_000 < 5_000)
    }

    @Test
    fun `holds the login until initialization completes`() {
        val initialization = CompletableFuture<Boolean>()
        val gate = InitializationGate(initialization, maxWaitMillis = 30_000)
        thread {
            Thread.sleep(150)
            initialization.complete(true)
        }

        gate.await()

        assertTrue(initialization.isDone)
    }

    @Test
    fun `gives up after the maximum wait without failing the login`() {
        val initialization = CompletableFuture<Boolean>()
        val gate = InitializationGate(initialization, maxWaitMillis = 50)

        gate.await()

        assertFalse(initialization.isDone)
    }

    @Test
    fun `does not throw when initialization failed`() {
        val initialization = CompletableFuture<Boolean>()
        initialization.completeExceptionally(IllegalStateException("database unreachable"))

        InitializationGate(initialization).await()
    }
}
