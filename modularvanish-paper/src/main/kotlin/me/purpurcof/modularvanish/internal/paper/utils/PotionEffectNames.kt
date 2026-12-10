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

import java.util.Locale

/**
 * Maps potion effect names from configs written before Minecraft 1.20.5 to their current names.
 */
internal object PotionEffectNames {

    private val legacyAliases = mapOf(
        "SLOW" to "SLOWNESS",
        "FAST_DIGGING" to "HASTE",
        "SLOW_DIGGING" to "MINING_FATIGUE",
        "INCREASE_DAMAGE" to "STRENGTH",
        "HEAL" to "INSTANT_HEALTH",
        "HARM" to "INSTANT_DAMAGE",
        "JUMP" to "JUMP_BOOST",
        "CONFUSION" to "NAUSEA",
        "DAMAGE_RESISTANCE" to "RESISTANCE",
    )

    fun resolve(name: String): String = legacyAliases[name.trim().uppercase(Locale.ROOT)] ?: name
}
