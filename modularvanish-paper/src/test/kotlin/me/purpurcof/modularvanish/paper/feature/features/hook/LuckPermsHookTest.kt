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
package me.purpurcof.modularvanish.paper.feature.features.hook

import me.purpurcof.modularvanish.api.Permissions
import me.purpurcof.modularvanish.api.feature.Feature
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LuckPermsHookTest {
    @Test
    fun `operator fallback does not disable vanish features`() {
        for (feature in listOf("bossbar", "effect")) {
            assertFalse(
                acceptsLuckPermsResult(Feature.perUserDisablePermission(feature), granted = true, hasMatchingNode = false),
            )
        }
    }

    @Test
    fun `a configured grant can disable a feature`() {
        assertTrue(
            acceptsLuckPermsResult(Feature.perUserDisablePermission("bossbar"), granted = true, hasMatchingNode = true),
        )
    }

    @Test
    fun `a configured denial does not disable a feature`() {
        assertFalse(
            acceptsLuckPermsResult(Feature.perUserDisablePermission("effect"), granted = false, hasMatchingNode = true),
        )
    }

    @Test
    fun `ordinary permissions still accept operator fallback`() {
        assertTrue(acceptsLuckPermsResult(Permissions.VANISH.permission(), granted = true, hasMatchingNode = false))
    }
}
