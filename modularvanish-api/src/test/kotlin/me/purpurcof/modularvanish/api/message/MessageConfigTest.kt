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
package me.purpurcof.modularvanish.api.message

import kotlinx.serialization.decodeFromString
import me.purpurcof.modularvanish.api.Platform
import me.purpurcof.modularvanish.internal.core.configuration.Config
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class MessageConfigTest {

    @Test
    fun `decodes the messaging transport`() {
        val config = Config.yaml.decodeFromString<MessageConfig>("type: REDIS")

        assertEquals(MessagingTypes.REDIS, config.type)
    }

    @Test
    fun `defaults to WebSocket`() {
        val config = Config.yaml.decodeFromString<MessageConfig>("thread-count: 5")

        assertEquals(MessagingTypes.WEBSOCKET, config.type)
    }

    @Test
    fun `decodes the enabled categories`() {
        val config = Config.yaml.decodeFromString<MessageConfig>(
            """
            category-types:
              - "HEALTH_CHECK"
            """.trimIndent(),
        )

        assertEquals(listOf(MessagingCategoryTypes.HEALTH_CHECK), config.categoryTypes)
    }

    @Test
    fun `reload keeps the previous config and the file when message yml cannot be read`(@TempDir directory: Path) {
        val original = MessageConfig.get()
        val platform = Platform.get()
        val previousRoot = platform.rootDirectory
        try {
            platform.rootDirectory = directory.toFile()
            val file = directory.resolve("message.yml").toFile()
            file.writeText("signing-secret: hunter2")
            MessageConfig.reload()
            assertEquals("hunter2", MessageConfig.get().signingSecret)

            val broken = "signing-secret: hunter2\ntype: NOT_A_TRANSPORT"
            file.writeText(broken)
            MessageConfig.reload()

            // Falling back to defaults here would silently disable message signing.
            assertEquals("hunter2", MessageConfig.get().signingSecret)
            assertEquals(broken, file.readText())
        } finally {
            platform.rootDirectory = previousRoot
            MessageConfig.set(original)
        }
    }

    @Test
    fun `reload writes defaults when message yml does not exist`(@TempDir directory: Path) {
        val original = MessageConfig.get()
        val platform = Platform.get()
        val previousRoot = platform.rootDirectory
        try {
            platform.rootDirectory = directory.toFile()
            MessageConfig.reload()

            assertTrue(directory.resolve("message.yml").toFile().exists())
            assertEquals("", MessageConfig.get().signingSecret)
        } finally {
            platform.rootDirectory = previousRoot
            MessageConfig.set(original)
        }
    }
}
