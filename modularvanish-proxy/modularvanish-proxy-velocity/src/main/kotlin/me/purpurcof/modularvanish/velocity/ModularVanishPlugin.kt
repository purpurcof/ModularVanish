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
package me.purpurcof.modularvanish.velocity

import com.github.shynixn.mccoroutine.velocity.SuspendingPluginContainer
import com.google.inject.Inject
import com.velocitypowered.api.event.Subscribe
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent
import com.velocitypowered.api.event.proxy.ProxyShutdownEvent
import com.velocitypowered.api.plugin.annotation.DataDirectory
import com.velocitypowered.api.proxy.ProxyServer
import kotlinx.coroutines.delay
import me.purpurcof.modularvanish.api.ModularVanishAPI
import me.purpurcof.modularvanish.api.Platform
import me.purpurcof.modularvanish.api.VanishAPI
import me.purpurcof.modularvanish.api.health.HealthService
import me.purpurcof.modularvanish.internal.velocity.VelocityRuntime
import me.purpurcof.modularvanish.internal.velocity.command.CommandApiLifecycle
import me.purpurcof.modularvanish.internal.velocity.launch
import me.purpurcof.modularvanish.internal.velocity.registerListener
import me.purpurcof.modularvanish.proxy.config.Settings
import me.purpurcof.modularvanish.proxy.config.language
import me.purpurcof.modularvanish.velocity.api.ModularVanishVelocityAPI
import me.purpurcof.modularvanish.velocity.command.ModularVanishProxyCommandVelocity
import me.purpurcof.modularvanish.velocity.utils.HealthUtils
import org.slf4j.Logger
import java.io.File
import java.nio.file.Path

class ModularVanishPlugin @Inject constructor(
    val suspendingPluginContainer: SuspendingPluginContainer,
) {

    @Inject
    lateinit var server: ProxyServer

    @Inject
    lateinit var logger: Logger

    @Inject
    @DataDirectory lateinit var dataDirectory: Path

    @Subscribe
    fun onProxyInitialize(event: ProxyInitializeEvent) {
        VelocityRuntime.init(this, PLUGIN_ID, server, logger, dataDirectory)
        suspendingPluginContainer.initialize(this)
        setInstance(this)
        Platform.get().rootDirectory = dataDirectory.toFile()

        if (!Platform.setAndRegister(VelocityPlatform())) return

        CommandApiLifecycle.load(server, this)
        CommandApiLifecycle.enable()

        ModularVanishAPI.initialize()

        Settings.reload()
        language

        Platform.get().serverId = Settings.get().general.serverId

        HealthService.provide(HealthUtils::getHealthReport)

        ModularVanishProxyCommandVelocity()

        launch {
            delay(10_000)
            runCatching { VanishAPI.get().getMessagingService().healthCheck().await() }
                .onSuccess { reports -> HealthService.logWarnings(reports) }
                .onFailure { error -> logger.warn("Health check failed: ${error.message}") }
        }

        registerListener(VanishManager)

        // TODO: move this somewhere else. it's not something to be on main class and the main initialization method
        launch {
            if (Settings.get().general.purgeOnlineHistoryOnStartup) {
                for (onlineServer in server.allServers) {
                    VanishAPI.get().getDatabase().purgeUsers(onlineServer.serverInfo.name)
                }
                VanishAPI.get().getDatabase().purgeUsers(Settings.get().general.serverId)
            }

            if (Settings.get().general.purgeUsersOnStartup) {
                for (user in VanishAPI.get().getDatabase().getUsers().await()) {
                    user.isOnline = false
                    user.save()
                }
            }
        }
    }

    @Subscribe
    fun onProxyShutdown(event: ProxyShutdownEvent) {
        runCatching { VanishManager.unregisterEventBridge() }.onFailure {
            logger.error("Failed to unregister the vanish event bridge", it)
        }
        runCatching { VanishAPI.shutdown() }.onFailure {
            logger.error("Failed to shut down ModularVanish API cleanly", it)
        }
        runCatching { Platform.get().unregisterBlocking() }.onFailure {
            logger.error("Failed to unregister ModularVanish platform cleanly", it)
        }
        CommandApiLifecycle.disable()
    }

    fun pluginFile(): File? = dataDirectory.parent.toFile().listFiles().filter { it.isFile }.find { it.name.lowercase().contains("modularvanish") && it.extension == "jar" }

    companion object {
        const val PLUGIN_ID = "modularvanish"

        private lateinit var instance: ModularVanishPlugin

        fun getInstance(): ModularVanishPlugin = instance

        private fun setInstance(plugin: ModularVanishPlugin) {
            instance = plugin
        }
    }
}
