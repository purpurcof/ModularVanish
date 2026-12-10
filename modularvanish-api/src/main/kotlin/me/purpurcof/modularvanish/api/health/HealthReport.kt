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
package me.purpurcof.modularvanish.api.health

/**
 * A point in time snapshot describing the state of one server in the network.
 *
 * Reports are exchanged through the messaging service so that a single server can
 * inspect the state of every other server without direct access to them.
 */
data class HealthReport(
    val serverId: String,
    val platform: String,
    val pluginVersion: String,
    val serverVersion: String,
    val onlinePlayers: Int,
    val vanishedPlayers: Int,
    val featuresEnabled: Int,
    val featuresTotal: Int,
    val database: String,
    val sqlMethod: String,
    val proxyMode: Boolean,
    val messaging: String,
    val uptimeMillis: Long,
    val createdAt: Long,
    val responseMillis: Long = 0,
) {
    fun uptimeText(): String {
        val totalSeconds = uptimeMillis / 1000
        val days = totalSeconds / 86_400
        val hours = (totalSeconds % 86_400) / 3_600
        val minutes = (totalSeconds % 3_600) / 60
        val seconds = totalSeconds % 60

        return buildString {
            if (days > 0) append("${days}d ")
            if (days > 0 || hours > 0) append("${hours}h ")
            if (days > 0 || hours > 0 || minutes > 0) append("${minutes}m ")
            append("${seconds}s")
        }.trim()
    }

    fun responseText(): String = if (responseMillis > 0) "${responseMillis}ms" else "-"
}
