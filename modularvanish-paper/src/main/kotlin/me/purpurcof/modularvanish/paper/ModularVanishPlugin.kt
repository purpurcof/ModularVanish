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

import dev.faststats.ErrorTracker
import dev.faststats.FastStatsContext
import dev.faststats.bukkit.FastStatsBukkit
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
import java.util.concurrent.CompletableFuture
import java.util.logging.Level

class ModularVanishPlugin : JavaPlugin() {

    private var fastStats: FastStatsContext? = null
    private var errorTracker: ErrorTracker? = null

    @Volatile
    private var initialization: CompletableFuture<Boolean>? = null

    override fun onLoad() {
        PaperRuntime.init(this)
        CommandApiLifecycle.load(this)
    }

    override fun onEnable() {
        val tracker = ErrorTracker.contextAware()
        errorTracker = tracker
        fastStats = FastStatsBukkit.builder(this)
            .metrics { factory -> factory.create() }
            .errorTrackerService(tracker)
            .build()
        fastStats?.ready()

        CommandApiLifecycle.enable()
        setInstance(this)
        PaperFeatures.register()

        if (!Platform.setAndRegister(PaperPlatform())) {
            Bukkit.getPluginManager().disablePlugin(this)
            return
        }

        Settings.reload()
        Platform.get().serverId = Settings.get().general.serverId
        val proxyMode = Settings.get().general.proxyMode

        // Database, DDL and messaging setup can take seconds or time out entirely when
        // a remote host is unreachable. Keep it off the enable thread.
        initialization = ModularVanishAPI.initializeAsync(proxyMode)
        // Logins wait for initialization so nobody joins against an empty cache.
        Bukkit.getPluginManager().registerEvents(InitializationGate(initialization!!), this)
        initialization!!.whenComplete { _, error ->
            if (error != null) {
                logger.log(Level.SEVERE, "Failed to initialize ModularVanish", error)
                PaperRuntime.runSync {
                    Bukkit.getPluginManager().disablePlugin(this)
                }
                return@whenComplete
            }
            // Join handlers are skipped until the cache is ready. Record players who joined
            // during startup and apply the visibility rules again once it is ready.
            PaperRuntime.runSync {
                VanishManager.addUsersOnReady()
                Bukkit.getOnlinePlayers().forEach { player -> VanishManager.refreshVisibility(player) }
            }
        }

        val proxyUsesSqlite =
            proxyMode &&
                StorageConfig.get().type == DatabaseType.SQL &&
                StorageConfig.get().sql.method == SQLConfig.SQLMethod.SQLITE
        if (proxyUsesSqlite) {
            error("The `proxy-mode` is enabled, but the database method is set to SQLite, which might lead to unexpected results. If you're using a proxy such as Velocity, make sure to use a different database method, such as MySQL or Redis.")
        }

        language

        HealthService.provide(ServerUtils::getHealthReport)

        @Suppress("UNUSED_EXPRESSION")
        VanishManager
        PaperVanishEventBridge.register()

        ModularVanishCommand()

        if (proxyMode) {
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
    }

    override fun onDisable() {
        runCatching { fastStats?.shutdown() }.onFailure {
            logger.log(Level.SEVERE, "Failed to shut down FastStats", it)
        }
        // Detaching restores the server's uncaught exception handler, so a disabled
        // plugin stops tracking and does not leak its class loader after a reload.
        errorTracker?.detachErrorContext()
        // A slow initialization may still be running when the server shuts down.
        initialization?.let { future ->
            runCatching { future.join() }.onFailure {
                logger.log(Level.SEVERE, "ModularVanish initialization did not finish cleanly", it)
            }
        }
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
