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
package me.purpurcof.modularvanish.api.utils

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class VersionUtilsTest {

    @Test
    fun `compares numeric components instead of strings`() {
        assertTrue(VersionUtils.compare("1.21.11", "1.21.8") > 0)
        assertTrue(VersionUtils.compare("26.3", "26.1.2") > 0)
        assertTrue(VersionUtils.compare("26.1.2", "26.1") > 0)
    }

    @Test
    fun `treats missing components as zero`() {
        assertEquals(0, VersionUtils.compare("26.1", "26.1.0"))
        assertEquals(0, VersionUtils.compare("2", "2.0.0"))
    }

    @Test
    fun `ignores leading v prefix and build metadata`() {
        assertEquals(0, VersionUtils.compare("v2.0.0", "2.0.0"))
        assertEquals(0, VersionUtils.compare("1.0.0+build.5", "1.0.0"))
    }

    @Test
    fun `ignores trailing commit hash`() {
        assertEquals(0, VersionUtils.compare("1.2.3-48698c7", "1.2.3"))
        assertEquals(0, VersionUtils.compare("2.0.0-alpha.4-fea6dc5", "2.0.0-alpha.4"))
    }

    @Test
    fun `puts release above its pre-release`() {
        assertTrue(VersionUtils.compare("2.0.0", "2.0.0-alpha.4") > 0)
        assertTrue(VersionUtils.compare("2.0.0-alpha.4", "2.0.0") < 0)
    }

    @Test
    fun `compares numeric pre-release identifiers numerically`() {
        assertTrue(VersionUtils.compare("2.0.0-alpha.10", "2.0.0-alpha.4") > 0)
        assertTrue(VersionUtils.compare("2.0.0-rc.2", "2.0.0-beta.9") > 0)
    }

    @Test
    fun `falls back to case-insensitive comparison for unparseable versions`() {
        assertEquals(0, VersionUtils.compare("latest", "LATEST"))
        assertTrue(VersionUtils.compare("abc", "abd") < 0)
        assertTrue(VersionUtils.compare("", "1.0.0") < 0)
    }

    @Test
    fun `isNewer only reports strictly newer versions`() {
        assertTrue(VersionUtils.isNewer("1.21.11", "1.21.8"))
        assertFalse(VersionUtils.isNewer("1.21.8", "1.21.8"))
        assertFalse(VersionUtils.isNewer("1.21.8", "1.21.11"))
    }
}
