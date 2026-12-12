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

internal fun serverVersionKey(raw: String): List<Int> {
    val parts = raw.substringBefore('-').split(".").map { part -> part.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
    val major = parts.firstOrNull() ?: 1
    return if (major >= 2) listOf(1) + parts.take(3) else listOf(0) + parts.drop(1).take(2)
}

internal fun requestedVersionKey(serverVersion: List<Int>, version: Int, patchNumber: Int): List<Int> = if (serverVersion.firstOrNull() == 1) listOf(1, version, patchNumber) else listOf(0, version, patchNumber)

internal fun compareVersionKeys(first: List<Int>, second: List<Int>): Int {
    for (index in 0 until maxOf(first.size, second.size)) {
        val result = first.getOrElse(index) { 0 }.compareTo(second.getOrElse(index) { 0 })
        if (result != 0) return result
    }
    return 0
}

internal fun supportsVersion(serverVersion: List<Int>, version: Int): Boolean = compareVersionKeys(serverVersion, requestedVersionKey(serverVersion, version, 0)) >= 0

internal fun isAtLeastVersion(serverVersion: List<Int>, version: Int, patchNumber: Int): Boolean = compareVersionKeys(serverVersion, requestedVersionKey(serverVersion, version, patchNumber)) >= 0

object ServerVersion {

    private val serverVersion: List<Int> = serverVersionKey(Bukkit.getBukkitVersion())

    /**
     * @return The server's minor version, or its major version on calendar-versioned servers. Example return: 1.19 -> 19, 26.3 -> 26
     */
    @JvmStatic
    fun version() = serverVersion.getOrElse(1) { 0 }

    /**
     * @return The third component of the server version. Example return: 1.19.3 -> 3, 26.3 -> 3
     */
    @JvmStatic
    fun patchNumber() = serverVersion.getOrElse(2) { 0 }

    /**
     * Checks whether the server version is equal or greater than the given version.
     * @param version the version to compare the server version with
     * @return true if the version is equal or newer, otherwise false
     */
    @JvmStatic
    fun supports(version: Int) = supportsVersion(serverVersion, version)

    /**
     * Checks whether the server version is equal to the given version and patch or newer.
     * @param version the version to compare the server version with
     * @param patchNumber the patch number to compare the server version with
     * @return true if the version and patch are equal or newer, otherwise false
     */
    @JvmStatic
    fun isAtLeast(version: Int, patchNumber: Int): Boolean = isAtLeastVersion(serverVersion, version, patchNumber)
}
