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
import org.junit.jupiter.api.Test

class PotionEffectNamesTest {

    @Test
    fun `maps names used before Minecraft 1_20_5`() {
        assertEquals("SLOWNESS", PotionEffectNames.resolve("SLOW"))
        assertEquals("HASTE", PotionEffectNames.resolve("FAST_DIGGING"))
        assertEquals("MINING_FATIGUE", PotionEffectNames.resolve("SLOW_DIGGING"))
        assertEquals("STRENGTH", PotionEffectNames.resolve("INCREASE_DAMAGE"))
        assertEquals("INSTANT_HEALTH", PotionEffectNames.resolve("HEAL"))
        assertEquals("INSTANT_DAMAGE", PotionEffectNames.resolve("HARM"))
        assertEquals("JUMP_BOOST", PotionEffectNames.resolve("JUMP"))
        assertEquals("NAUSEA", PotionEffectNames.resolve("CONFUSION"))
        assertEquals("RESISTANCE", PotionEffectNames.resolve("DAMAGE_RESISTANCE"))
    }

    @Test
    fun `maps legacy names case insensitively`() {
        assertEquals("SLOWNESS", PotionEffectNames.resolve(" slow "))
        assertEquals("JUMP_BOOST", PotionEffectNames.resolve("jump"))
    }

    @Test
    fun `keeps current names untouched`() {
        assertEquals("NIGHT_VISION", PotionEffectNames.resolve("NIGHT_VISION"))
        assertEquals("night_vision", PotionEffectNames.resolve("night_vision"))
        assertEquals("minecraft:slowness", PotionEffectNames.resolve("minecraft:slowness"))
    }
}
