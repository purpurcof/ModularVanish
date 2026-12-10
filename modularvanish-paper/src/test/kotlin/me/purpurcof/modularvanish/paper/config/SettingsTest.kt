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
package me.purpurcof.modularvanish.paper.config

import me.purpurcof.modularvanish.api.Platform
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SettingsTest {

    @Test
    fun `command defaults`() {
        val command = Settings.Command()

        assertEquals("vanish", command.name)
        assertEquals(listOf("v", "modularvanish", "sv"), command.aliases)
    }

    @Test
    fun `general defaults`() {
        val general = Settings.General()

        assertEquals(LanguageConfig.Language.EN_US.id, general.language)
        assertTrue(general.includePrefixInMessages)
        assertTrue(general.bstats)
        assertFalse(general.proxyMode)
        assertTrue(general.serverId.startsWith("${Platform.get().id}-"))
    }

    @Test
    fun `a generated server id is unique`() {
        assertTrue(Settings.General().serverId != Settings.General().serverId)
    }
}
