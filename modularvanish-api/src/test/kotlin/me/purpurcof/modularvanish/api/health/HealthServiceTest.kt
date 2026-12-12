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

import me.purpurcof.modularvanish.api.Platform
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HealthServiceTest {

    @AfterEach
    fun clearReports() {
        HealthService.clear()
    }

    @Test
    fun `the local server is not cached as a remote report`() {
        HealthService.record(report(Platform.get().serverId))

        assertTrue(HealthService.reports().isEmpty())
    }

    @Test
    fun `remote reports are cached`() {
        HealthService.record(report("lobby-2"))

        assertEquals(listOf("lobby-2"), HealthService.reports().map { it.serverId })
    }

    @Test
    fun `remote reports are capped`() {
        repeat(300) { HealthService.record(report("lobby-$it")) }

        assertEquals(256, HealthService.reports().size)
    }

    @Test
    fun `known reports can still be updated at the cap`() {
        repeat(256) { HealthService.record(report("lobby-$it")) }

        HealthService.record(report("lobby-0", pluginVersion = "9.9.9"))

        assertEquals("9.9.9", HealthService.reports().first { it.serverId == "lobby-0" }.pluginVersion)
    }

    @Test
    fun `overlong server ids are ignored`() {
        HealthService.record(report("l".repeat(257)))

        assertTrue(HealthService.reports().isEmpty())
    }

    @Test
    fun `a single report has no warnings`() {
        val warnings = HealthService.warnings(listOf(report("lobby-1")))

        assertTrue(warnings.isEmpty())
    }

    @Test
    fun `different plugin versions are reported`() {
        val warnings = HealthService.warnings(
            listOf(
                report("lobby-1", pluginVersion = "2.0.0"),
                report("lobby-2", pluginVersion = "2.1.0"),
            ),
        )

        assertTrue(warnings.any { it.contains("different plugin versions") })
    }

    @Test
    fun `sqlite is reported as a network database problem`() {
        val warnings = HealthService.warnings(
            listOf(
                report("lobby-1"),
                report("lobby-2"),
            ),
        )

        assertTrue(warnings.any { it.contains("SQLite") })
    }

    @Test
    fun `a shared database does not warn about the database`() {
        val warnings = HealthService.warnings(
            listOf(
                report("lobby-1", database = "SQL", sqlMethod = "MYSQL"),
                report("lobby-2", database = "SQL", sqlMethod = "MYSQL"),
            ),
        )

        assertTrue(warnings.none { it.contains("SQLite") || it.contains("different database") })
    }

    @Test
    fun `different database methods are reported`() {
        val warnings = HealthService.warnings(
            listOf(
                report("lobby-1", database = "SQL", sqlMethod = "MYSQL"),
                report("lobby-2", database = "REDIS", sqlMethod = ""),
            ),
        )

        assertTrue(warnings.any { it.contains("different database methods") })
    }

    @Test
    fun `proxy mode mismatches are reported`() {
        val warnings = HealthService.warnings(
            listOf(
                report("lobby-1", proxyMode = true),
                report("lobby-2", proxyMode = false),
            ),
        )

        assertTrue(warnings.any { it.contains("proxy-mode is disabled on lobby-2") })
    }

    @Test
    fun `the proxy is ignored when comparing proxy mode`() {
        val warnings = HealthService.warnings(
            listOf(
                report("proxy", platform = "Velocity", proxyMode = true),
                report("lobby-1", proxyMode = true),
                report("lobby-2", proxyMode = true),
            ),
        )

        assertTrue(warnings.none { it.contains("proxy-mode is disabled") })
    }

    @Test
    fun `disabled messaging is reported`() {
        val warnings = HealthService.warnings(
            listOf(
                report("lobby-1"),
                report("lobby-2", messaging = "disabled"),
            ),
        )

        assertTrue(warnings.any { it.contains("messaging service is not available on lobby-2") })
    }

    @Test
    fun `slow responses are reported`() {
        val warnings = HealthService.warnings(
            listOf(
                report("lobby-1"),
                report("lobby-2", responseMillis = 2_500),
            ),
        )

        assertTrue(warnings.any { it.contains("lobby-2 (2500ms)") })
    }

    @Test
    fun `uptime is formatted in days hours minutes and seconds`() {
        val millis = ((2 * 86_400L) + (3 * 3_600L) + (4 * 60L) + 5) * 1_000

        assertEquals("2d 3h 4m 5s", report("lobby-1", uptimeMillis = millis).uptimeText())
    }

    @Test
    fun `response time is formatted`() {
        assertEquals("-", report("lobby-1").responseText())
        assertEquals("250ms", report("lobby-1", responseMillis = 250).responseText())
    }

    private fun report(
        serverId: String,
        platform: String = "Paper",
        pluginVersion: String = "2.0.0",
        database: String = "SQL",
        sqlMethod: String = "SQLITE",
        proxyMode: Boolean = true,
        messaging: String = "websocket",
        uptimeMillis: Long = 0,
        responseMillis: Long = 0,
    ): HealthReport = HealthReport(
        serverId = serverId,
        platform = platform,
        pluginVersion = pluginVersion,
        serverVersion = "1.21.11",
        onlinePlayers = 0,
        vanishedPlayers = 0,
        featuresEnabled = 0,
        featuresTotal = 0,
        database = database,
        sqlMethod = sqlMethod,
        proxyMode = proxyMode,
        messaging = messaging,
        uptimeMillis = uptimeMillis,
        createdAt = 0,
        responseMillis = responseMillis,
    )
}
