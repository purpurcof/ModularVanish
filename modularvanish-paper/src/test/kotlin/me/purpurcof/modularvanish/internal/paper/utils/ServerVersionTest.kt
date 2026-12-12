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
package me.purpurcof.modularvanish.internal.paper.utils

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ServerVersionTest {

    @Test
    fun `parses legacy versions into a monotonic key`() {
        assertEquals(listOf(0, 21, 11), serverVersionKey("1.21.11-R0.1-SNAPSHOT"))
        assertEquals(listOf(0, 21, 8), serverVersionKey("1.21.8-R0.1-SNAPSHOT"))
        assertEquals(listOf(0, 8, 9), serverVersionKey("1.8.9-R0.1-SNAPSHOT"))
    }

    @Test
    fun `parses calendar versions into a monotonic key`() {
        assertEquals(listOf(1, 26, 3), serverVersionKey("26.3-R0.1-SNAPSHOT"))
        assertEquals(listOf(1, 26, 1, 2), serverVersionKey("26.1.2-R0.1-SNAPSHOT"))
        assertEquals(listOf(1, 26), serverVersionKey("26"))
    }

    @Test
    fun `keeps calendar versions above legacy versions`() {
        assertTrue(compareVersionKeys(serverVersionKey("26.3"), serverVersionKey("1.21.11")) > 0)
        assertTrue(compareVersionKeys(serverVersionKey("26.1.2"), serverVersionKey("26.1")) > 0)
        assertTrue(compareVersionKeys(serverVersionKey("26.3"), serverVersionKey("26.1.2")) > 0)
    }

    @Test
    fun `treats missing components as zero`() {
        assertEquals(0, compareVersionKeys(serverVersionKey("1.21"), serverVersionKey("1.21.0")))
        assertEquals(0, compareVersionKeys(serverVersionKey("26.1"), serverVersionKey("26.1.0")))
    }

    @Test
    fun `supports checks the minor version`() {
        val legacy = serverVersionKey("1.21.11-R0.1-SNAPSHOT")
        assertTrue(supportsVersion(legacy, 9))
        assertTrue(supportsVersion(legacy, 21))
        assertFalse(supportsVersion(legacy, 22))

        val calendar = serverVersionKey("26.3-R0.1-SNAPSHOT")
        assertTrue(supportsVersion(calendar, 9))
        assertTrue(supportsVersion(calendar, 26))
        assertFalse(supportsVersion(calendar, 27))
    }

    @Test
    fun `isAtLeast checks the patch version`() {
        val version = serverVersionKey("1.21.11-R0.1-SNAPSHOT")
        assertTrue(isAtLeastVersion(version, 21, 11))
        assertFalse(isAtLeastVersion(version, 21, 12))
    }
}
