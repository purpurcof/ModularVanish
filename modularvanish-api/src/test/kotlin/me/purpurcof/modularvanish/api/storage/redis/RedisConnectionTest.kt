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
package me.purpurcof.modularvanish.api.storage.redis

import kotlinx.coroutines.runBlocking
import me.purpurcof.modularvanish.internal.core.coroutine.dispatcher.AsyncDispatcher
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.net.ServerSocket

class RedisConnectionTest {

    @Test
    fun `initialize fails and resets state when Redis is unreachable`() {
        val port = ServerSocket(0).use { it.localPort }
        val dispatcher = AsyncDispatcher("test-redis-connection", 1)
        val connection = RedisConnection(
            RedisConfig(
                threadCount = 1,
                standalone = RedisConfig.Standalone(host = "127.0.0.1", port = port),
            ),
            dispatcher,
        )
        try {
            assertThrows(IllegalStateException::class.java) {
                connection.initialize()
            }
            assertFalse(connection.connected)
            assertThrows(IllegalStateException::class.java) {
                connection.redis
            }

            runBlocking {
                assertTrue(connection.disconnect().await())
            }
            assertFalse(connection.connected)
        } finally {
            dispatcher.close()
        }
    }

    @Test
    fun `disconnect before initialize succeeds without a client`() {
        val dispatcher = AsyncDispatcher("test-redis-disconnect", 1)
        val connection = RedisConnection(RedisConfig(threadCount = 1), dispatcher)
        try {
            runBlocking {
                assertTrue(connection.disconnect().await())
            }
            assertFalse(connection.connected)
        } finally {
            dispatcher.close()
        }
    }
}
