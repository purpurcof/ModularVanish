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
import me.purpurcof.modularvanish.api.VanishAPI
import me.purpurcof.modularvanish.api.message.TypedMessagingService
import java.util.concurrent.ConcurrentHashMap

/**
 * Keeps the health reports received from other servers and builds the local report.
 *
 * Platforms register a [provide] callback once so the API can describe its own server
 * without depending on any platform specific class.
 */
object HealthService {

    private const val SLOW_RESPONSE_MILLIS = 1_000L

    private const val MAX_REMOTE_REPORTS = 256
    private const val MAX_SERVER_ID_LENGTH = 256

    private val remoteReports = ConcurrentHashMap<String, HealthReport>()

    private val respondedServers = ConcurrentHashMap.newKeySet<String>()

    @Volatile
    private var provider: (() -> HealthReport)? = null

    @Volatile
    private var requestStartedAt = 0L

    private val startedAt = System.currentTimeMillis()

    @JvmStatic
    fun provide(provider: () -> HealthReport) {
        this.provider = provider
    }

    @JvmStatic
    fun localReport(): HealthReport? = provider?.invoke()

    @JvmStatic
    fun beginRequest() {
        respondedServers.clear()
        requestStartedAt = System.currentTimeMillis()
    }

    @JvmStatic
    fun endRequest() {
        requestStartedAt = 0
    }

    @JvmStatic
    fun record(report: HealthReport) {
        if (report.serverId == Platform.get().serverId) return
        if (report.serverId.length > MAX_SERVER_ID_LENGTH) return
        if (!remoteReports.containsKey(report.serverId) && remoteReports.size >= MAX_REMOTE_REPORTS) return

        val startedAt = requestStartedAt
        val responseMillis = if (startedAt > 0) {
            respondedServers.add(report.serverId)
            (System.currentTimeMillis() - startedAt).coerceAtLeast(0)
        } else {
            report.responseMillis
        }
        remoteReports[report.serverId] = report.copy(responseMillis = responseMillis)
    }

    @JvmStatic
    fun reports(): List<HealthReport> {
        val reports = linkedMapOf<String, HealthReport>()
        localReport()?.let { reports[it.serverId] = it }
        reports.putAll(remoteReports)
        return reports.values.sortedBy { it.serverId }
    }

    /**
     * Reports received during the current request, including the local server.
     */
    @JvmStatic
    fun responses(): List<HealthReport> {
        val reports = linkedMapOf<String, HealthReport>()
        localReport()?.let { reports[it.serverId] = it }
        for ((serverId, report) in remoteReports) {
            if (respondedServers.contains(serverId)) {
                reports[serverId] = report
            }
        }
        return reports.values.sortedBy { it.serverId }
    }

    @JvmStatic
    fun clear() {
        remoteReports.clear()
        respondedServers.clear()
    }

    @JvmStatic
    fun uptimeMillis(): Long = System.currentTimeMillis() - startedAt

    @JvmStatic
    fun messagingStatus(): String {
        val messaging = VanishAPI.get().getMessagingService()
        if (messaging !is TypedMessagingService) {
            return messaging.javaClass.simpleName
        }
        if (!messaging.enabled) return "disabled"
        if (!messaging.messagingConnected) return "disconnected"

        val types = messaging.messageTypes.keys.map { it.id }.sorted()
        return if (types.isEmpty()) "disabled" else types.joinToString(",")
    }

    /**
     * Compares the reports of a network and returns human readable configuration problems.
     *
     * A network with a single report is considered healthy because it cannot be compared.
     */
    @JvmStatic
    fun warnings(reports: List<HealthReport>): List<String> {
        if (reports.size < 2) return emptyList()

        val warnings = mutableListOf<String>()

        val versions = reports.map { it.pluginVersion }.distinct()
        if (versions.size > 1) {
            warnings += "Servers are running different plugin versions (${versions.sorted().joinToString(", ")}). Update every server to the same version."
        }

        val databases = reports.map { it.database }.distinct()
        if (databases.size > 1) {
            warnings += "Servers are using different database methods (${databases.sorted().joinToString(", ")}). Every server in a network must use the same shared database."
        }

        val sqliteServers = reports.filter { it.database == "SQL" && it.sqlMethod == "SQLITE" }
        if (sqliteServers.isNotEmpty()) {
            warnings += "${sqliteServers.joinToString(", ") { it.serverId }} use(s) SQLite, which is local to a single server. Use MySQL, MariaDB or Redis to share vanish data between servers."
        }

        val backends = reports.filter { !it.platform.equals("Velocity", ignoreCase = true) }
        val proxyModes = backends.groupBy { it.proxyMode }
        if (proxyModes.size > 1) {
            val disabled = backends.filter { !it.proxyMode }.map { it.serverId }
            warnings += "proxy-mode is disabled on ${disabled.joinToString(", ")}. Enable it on every backend server so vanish data and events are synchronized."
        }

        val messagingDisabled = reports.filter { it.messaging == "disabled" || it.messaging == "disconnected" }
        if (messagingDisabled.isNotEmpty()) {
            warnings += "The messaging service is not available on ${messagingDisabled.joinToString(", ") { it.serverId }}. Multi-server synchronization will not work there."
        }

        val slowServers = reports.filter { it.responseMillis > SLOW_RESPONSE_MILLIS }
        if (slowServers.isNotEmpty()) {
            val slow = slowServers.joinToString(", ") { "${it.serverId} (${it.responseMillis}ms)" }
            warnings += "$slow responded slowly. Check the network and the messaging service."
        }

        return warnings
    }

    @JvmStatic
    fun logWarnings(reports: List<HealthReport>) {
        val warnings = warnings(reports)
        if (warnings.isEmpty()) return

        Platform.get().logger.warning("Detected ${warnings.size} possible configuration issue(s) in this network:")
        warnings.forEach { warning -> Platform.get().logger.warning("- $warning") }
    }
}
