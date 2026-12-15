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
package me.purpurcof.modularvanish.paper.utils

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import me.purpurcof.modularvanish.api.Platform
import me.purpurcof.modularvanish.api.VanishAPI
import me.purpurcof.modularvanish.api.feature.Features
import me.purpurcof.modularvanish.api.health.HealthReport
import me.purpurcof.modularvanish.api.health.HealthService
import me.purpurcof.modularvanish.api.storage.DatabaseType
import me.purpurcof.modularvanish.api.storage.StorageConfig
import me.purpurcof.modularvanish.internal.paper.onlinePlayers
import me.purpurcof.modularvanish.internal.paper.plugin
import me.purpurcof.modularvanish.internal.paper.server
import me.purpurcof.modularvanish.paper.config.Settings
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.bukkit.plugin.Plugin
import java.lang.management.ManagementFactory
import java.time.Instant

object ServerUtils {

    val gson: Gson = GsonBuilder().setPrettyPrinting().create()

    private val totalSystemMemory: Long? by lazy {
        runCatching {
            (ManagementFactory.getOperatingSystemMXBean() as? com.sun.management.OperatingSystemMXBean)?.totalMemorySize
        }.getOrNull()?.takeIf { it > 0 }
    }

    fun getHealthReport(): HealthReport {
        val features = Features.features()
        val vanished = VanishAPI.get().getCacheService().getVanishUsers().values.count { user -> user.isVanished && user.isOnline }
        val databaseTypes = VanishAPI.get().getDatabase().types
        val usesSql = DatabaseType.SQL in databaseTypes

        return HealthReport(
            serverId = Platform.get().serverId,
            platform = server.name,
            pluginVersion = plugin.pluginMeta.version,
            serverVersion = server.version,
            onlinePlayers = onlinePlayers.size,
            vanishedPlayers = vanished,
            // Hooks whose plugin is missing are enabled but not active; counting
            // them as enabled made every setup report a healthy 30/30.
            featuresEnabled = features.count { feature -> feature.isActive() },
            featuresTotal = features.size,
            database = databaseTypes.sortedBy { it.name }.joinToString("+") { it.name }.ifEmpty { "unknown" },
            sqlMethod = if (usesSql) StorageConfig.get().sql.method.name else "",
            proxyMode = Settings.get().general.proxyMode,
            messaging = HealthService.messagingStatus(),
            uptimeMillis = HealthService.uptimeMillis(),
            createdAt = System.currentTimeMillis(),
        )
    }

    suspend fun getServerData(additionalData: Map<String, String> = emptyMap()): String {
        val jsonObject = JsonObject()
        jsonObject.add(
            "paste-info",
            JsonObject().apply {
                this.addProperty("instant", Instant.now().toString())
            },
        )

        jsonObject.add(
            "machine",
            JsonObject().apply {
                this.addProperty("operating-system", System.getProperty("os.name"))
                this.addProperty("processor", System.getenv("PROCESSOR_IDENTIFIER") ?: System.getProperty("os.arch"))
                this.addProperty("available-processors", Runtime.getRuntime().availableProcessors())
                this.addProperty("free-memory", Runtime.getRuntime().freeMemory() / 1024)
                val maxMemory = Runtime.getRuntime().maxMemory()
                this.addProperty("max-memory", if (maxMemory == Long.MAX_VALUE) -1 else (maxMemory / 1024))
                this.addProperty("system-memory", totalSystemMemory?.let { it / 1024 } ?: -1)
            },
        )

        jsonObject.add(
            "server",
            JsonObject().apply {
                this.addProperty("name", server.name)
                this.addProperty("version", server.version)
                this.addProperty("bukkit-version", server.bukkitVersion)
                this.addProperty("motd", PlainTextComponentSerializer.plainText().serialize(server.motd()))
                this.addProperty("online-mode", server.onlineMode)
                this.addProperty("port", server.port)
                this.addProperty("players", onlinePlayers.joinToString(", ") { it.name })
                this.addProperty("operators", server.operators.filter { it.player != null }.joinToString(", ") { it.name ?: it.uniqueId.toString() })
                this.addProperty("plugins", server.pluginManager.plugins.joinToString(", ") { it.name })
            },
        )

        jsonObject.add(
            "vanished-users",
            JsonArray().apply {
                VanishAPI.get().getDatabase().getVanishUsers().await().map { it.username }.forEach(this::add)
            },
        )

        jsonObject.add("plugin", serializePlugin(plugin))

        jsonObject.add(
            "plugins",
            JsonArray().apply {
                server.pluginManager.plugins.filter { it != plugin }.forEach { serverPlugin ->
                    this.add(serializePlugin(serverPlugin))
                }
            },
        )

        jsonObject.add(
            "additional-data",
            JsonObject().apply {
                additionalData.forEach { (key, value) -> this.addProperty(key, value) }
            },
        )

        return gson.toJson(jsonObject)
    }

    fun serializePlugin(plugin: Plugin): JsonObject {
        val meta = plugin.pluginMeta
        return JsonObject().apply {
            this.add(
                meta.name,
                JsonObject().apply {
                    this.addProperty("version", meta.version)
                    this.addProperty("api-version", meta.apiVersion)
                    this.addProperty("depend", meta.pluginDependencies.joinToString(", "))
                    this.addProperty("soft-depend", meta.pluginSoftDependencies.joinToString(", "))
                },
            )
        }
    }
}
