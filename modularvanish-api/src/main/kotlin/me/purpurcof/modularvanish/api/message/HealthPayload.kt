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
package me.purpurcof.modularvanish.api.message

import me.purpurcof.modularvanish.api.health.HealthReport

/**
 * A health check request or a health report broadcast over the messaging service.
 *
 * A payload without a [report] asks every other server to publish its own report.
 * Received reports are stored in [me.purpurcof.modularvanish.api.health.HealthService].
 */
data class HealthPayload(
    val report: HealthReport? = null,
) {
    companion object {
        const val RESPONSE_WINDOW_MS = 750L
    }
}
