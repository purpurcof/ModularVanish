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

import org.bukkit.Bukkit

object ServerVersion {

    private val versionParts: Pair<Int, Int> = run {
        val raw = Bukkit.getBukkitVersion().substringBefore('-')
        val parts = raw.split(".")
        val minor = parts.getOrNull(1)?.toIntOrNull() ?: 0
        val patch = parts.getOrNull(2)?.toIntOrNull() ?: 0
        minor to patch
    }

    /**
     * @return The server's version without "1.", That would be an integer. Example return: 1.19 -> 19
     */
    @JvmStatic
    fun version() = versionParts.first

    /**
     * @return The server's patch number. Example return: 1.19.3 -> 3
     */
    @JvmStatic
    fun patchNumber() = versionParts.second

    /**
     * Checks whether the server version is equal or greater than the given version.
     * @param version the version to compare the server version with
     * @return true if the version is equal or newer, otherwise false
     */
    @JvmStatic
    fun supports(version: Int) = version() >= version

    /**
     * Checks whether the server version is equal to the given version and patch or newer.
     * @param version the version to compare the server version with
     * @param patchNumber the patch number to compare the server version with
     * @return true if the version and patch are equal or newer, otherwise false
     */
    @JvmStatic
    fun isAtLeast(version: Int, patchNumber: Int): Boolean {
        return if (version() == version) {
            patchNumber() >= patchNumber
        } else {
            version() > version
        }
    }
}
