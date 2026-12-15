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
package me.purpurcof.modularvanish.internal.core.configuration

import kotlinx.serialization.Serializable
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class ConfigTest {

    @Serializable
    private data class Sample(
        val flag: Boolean = true,
        val name: String = "default",
    )

    @Serializable
    private data class Nested(
        val enabled: Boolean = true,
    )

    @Serializable
    private data class SampleWithNested(
        val name: String = "default",
        val nested: Nested = Nested(),
    )

    @Test
    fun `returns null when the file does not match the schema`(@TempDir directory: Path) {
        val file = directory.resolve("settings.yml").toFile()
        file.writeText("flag: not-a-boolean")

        assertNull(Config.fromFile<Sample>(file))
    }

    @Test
    fun `keeps a copy of the file that could not be read`(@TempDir directory: Path) {
        val file = directory.resolve("settings.yml").toFile()
        file.writeText("flag: not-a-boolean")

        Config.fromFile<Sample>(file)

        assertTrue(directory.resolve("settings.yml.broken").toFile().exists())
    }

    @Test
    fun `ignores unknown top-level and nested keys but keeps known values`(@TempDir directory: Path) {
        val file = directory.resolve("settings.yml").toFile()
        file.writeText(
            """
            name: custom
            unknown-key: value
            nested:
              enabled: false
              surprise: 1
            """.trimIndent(),
        )

        val loaded = Config.fromFile<SampleWithNested>(file)

        assertNotNull(loaded)
        assertEquals("custom", loaded!!.name)
        assertFalse(loaded.nested.enabled)
        val rewritten = file.readText()
        assertFalse(rewritten.contains("unknown-key"))
        assertFalse(rewritten.contains("surprise"))
    }
}
