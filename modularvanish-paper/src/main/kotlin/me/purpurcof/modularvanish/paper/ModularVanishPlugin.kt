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
package me.purpurcof.modularvanish.paper

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import me.purpurcof.modularvanish.api.ModularVanishAPI
import me.purpurcof.modularvanish.api.Platform
import me.purpurcof.modularvanish.api.VanishAPI
import me.purpurcof.modularvanish.api.feature.Features
import me.purpurcof.modularvanish.api.health.HealthService
import me.purpurcof.modularvanish.api.storage.DatabaseType
import me.purpurcof.modularvanish.api.storage.StorageConfig
import me.purpurcof.modularvanish.api.storage.sql.SQLConfig
import me.purpurcof.modularvanish.internal.paper.PaperRuntime
import me.purpurcof.modularvanish.internal.paper.command.CommandApiLifecycle
import me.purpurcof.modularvanish.internal.paper.error
import me.purpurcof.modularvanish.internal.paper.launch
import me.purpurcof.modularvanish.paper.api.PaperVanishEventBridge
import me.purpurcof.modularvanish.paper.command.ModularVanishCommand
import me.purpurcof.modularvanish.paper.config.Settings
import me.purpurcof.modularvanish.paper.config.language
import me.purpurcof.modularvanish.paper.feature.PaperFeatures
import me.purpurcof.modularvanish.paper.utils.ServerUtils
import org.bukkit.Bukkit
import org.bukkit.plugin.java.JavaPlugin
import java.io.File
import java.util.logging.Level

class ModularVanishPlugin : JavaPlugin() {

    override fun onLoad() {
        PaperRuntime.init(this)
        CommandApiLifecycle.load(this)
    }

    override fun onEnable() {
        CommandApiLifecycle.enable()
        setInstance(this)
        PaperFeatures.register()

        if (!Platform.setAndRegister(PaperPlatform())) {
            Bukkit.getPluginManager().disablePlugin(this)
            return
        }

        Settings.reload()
        ModularVanishAPI.initialize(Settings.get().general.proxyMode)

        if (Settings.get().general.proxyMode && StorageConfig.get().method == DatabaseType.SQL && StorageConfig.get().sql.method == SQLConfig.SQLMethod.SQLITE) {
            error("The `proxy-mode` is enabled, but the database method is set to SQLite, which might lead to unexpected results. If you're using a proxy such as Velocity, make sure to use a different database method, such as MySQL or Redis.")
        }

        language

        HealthService.provide(ServerUtils::getHealthReport)

        @Suppress("UNUSED_EXPRESSION")
        VanishManager
        PaperVanishEventBridge.register()

        ModularVanishCommand()

        if (Settings.get().general.proxyMode) {
            launch {
                delay(10_000)
                try {
                    val reports = VanishAPI.get().getMessagingService().healthCheck().await()
                    HealthService.logWarnings(reports)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    logger.warning("Health check failed: ${error.message}")
                }
            }
        }

        /*
        if (Settings.get().general.bstats) {
            Metrics(this, 23914).apply {
                this.addCustomChart(Metrics.SingleLineChart("vanished") {
                    VanishAPI.get().getDatabase().getVanishUsersBlocking().filter { it.isVanished }.size
                })
                this.addCustomChart(Metrics.SimplePie("proxied") {
                    if (Settings.get().general.proxyMode) "On Proxy" else "No Proxy"
                })
                this.addCustomChart(Metrics.SimplePie("database_method") {
                    StorageConfig.get().method.name
                })
            }
        }
         */
    }

    override fun onDisable() {
        runBlocking {
            runCatching {
                Features.features().forEach { feature -> feature.disable(true) }
                Features.clearFeatures()
            }.onFailure {
                logger.log(Level.SEVERE, "Failed to disable ModularVanish features cleanly", it)
            }
            runCatching { PaperVanishEventBridge.unregister() }.onFailure {
                logger.log(Level.SEVERE, "Failed to unregister the vanish event bridge", it)
            }
            runCatching { VanishAPI.shutdown() }.onFailure {
                logger.log(Level.SEVERE, "Failed to shut down ModularVanish API cleanly", it)
            }
            runCatching { Platform.get().unregister() }.onFailure {
                logger.log(Level.SEVERE, "Failed to unregister ModularVanish platform cleanly", it)
            }
        }
        CommandApiLifecycle.disable()
        PaperRuntime.shutdown()
    }

    fun pluginFile(): File = this.file

    companion object {
        private lateinit var instance: ModularVanishPlugin

        fun getInstance(): ModularVanishPlugin = instance

        private fun setInstance(plugin: ModularVanishPlugin) {
            instance = plugin
        }
    }
}
