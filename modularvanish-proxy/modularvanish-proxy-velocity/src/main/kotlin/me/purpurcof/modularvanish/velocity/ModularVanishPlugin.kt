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
import com.velocitypowered.api.event.EventTask
import com.velocitypowered.api.event.Subscribe
import com.velocitypowered.api.event.connection.LoginEvent
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent
import com.velocitypowered.api.event.proxy.ProxyShutdownEvent
import com.velocitypowered.api.plugin.annotation.DataDirectory
import com.velocitypowered.api.proxy.ProxyServer
import dev.faststats.ErrorTracker
import dev.faststats.FastStatsContext
import dev.faststats.velocity.FastStatsVelocity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import me.purpurcof.modularvanish.api.ModularVanishAPI
import me.purpurcof.modularvanish.api.Platform
import me.purpurcof.modularvanish.api.VanishAPI
import me.purpurcof.modularvanish.api.feature.Features
import me.purpurcof.modularvanish.api.health.HealthService
import me.purpurcof.modularvanish.internal.velocity.VelocityRuntime
import me.purpurcof.modularvanish.internal.velocity.command.CommandApiLifecycle
import me.purpurcof.modularvanish.internal.velocity.launch
import me.purpurcof.modularvanish.internal.velocity.registerListener
import me.purpurcof.modularvanish.proxy.config.Settings
import me.purpurcof.modularvanish.proxy.config.language
import me.purpurcof.modularvanish.velocity.command.ModularVanishProxyCommandVelocity
import me.purpurcof.modularvanish.velocity.feature.VelocityFeatures
import me.purpurcof.modularvanish.velocity.startup.StartupPurge
import me.purpurcof.modularvanish.velocity.utils.HealthUtils
import org.slf4j.Logger
import java.io.File
import java.nio.file.Path
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class ModularVanishPlugin @Inject constructor(
    val suspendingPluginContainer: SuspendingPluginContainer,
    fastStats: FastStatsVelocity,
) {

    private val errorTracker: ErrorTracker = ErrorTracker.contextAware()

    private val fastStatsContext: FastStatsContext = fastStats.builder()
        .metrics { factory -> factory.create() }
        .errorTrackerService(errorTracker)
        .build()

    @Inject
    lateinit var server: ProxyServer

    @Inject
    lateinit var logger: Logger

    @Inject
    @DataDirectory lateinit var dataDirectory: Path

    @Volatile
    private var initialization: CompletableFuture<Boolean>? = null

    private val teardownStarted = AtomicBoolean(false)

    @Subscribe
    fun onProxyInitialize(@Suppress("UNUSED_PARAMETER") event: ProxyInitializeEvent) {
        fastStatsContext.ready()
        VelocityRuntime.init(this, PLUGIN_ID, server, logger, dataDirectory)
        suspendingPluginContainer.initialize(this)
        setInstance(this)
        Platform.get().rootDirectory = dataDirectory.toFile()
        VelocityFeatures.register()

        if (!Platform.setAndRegister(VelocityPlatform())) {
            teardown(unregisterListeners = true)
            return
        }

        CommandApiLifecycle.load(server, this)
        CommandApiLifecycle.enable()

        Settings.reload()
        language

        Platform.get().serverId = Settings.get().general.serverId

        // Database, DDL and messaging setup can take seconds or time out entirely when
        // a remote host is unreachable. Keep it off the proxy thread.
        initialization = ModularVanishAPI.initializeAsync(true)

        HealthService.provide(HealthUtils::getHealthReport)

        ModularVanishProxyCommandVelocity()

        launch {
            delay(10_000)
            try {
                val reports = VanishAPI.get().getMessagingService().healthCheck().await()
                HealthService.logWarnings(reports)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                logger.warn("Health check failed: ${error.message}")
            }
        }

        registerListener(VanishManager)

        launch {
            val initialized = initialization?.let { future -> runCatching { future.join() }.getOrDefault(false) } ?: false
            if (initialized) StartupPurge.run(server)
        }

        // Register last so a failure that completes immediately cannot tear down
        // listeners and commands before the rest of the enable hook has registered them.
        initialization!!.whenComplete { _, error ->
            if (error != null) {
                logger.error("Failed to initialize ModularVanish", error)
                requestTeardown(unregisterListeners = true)
            }
        }
    }

    private fun requestTeardown(unregisterListeners: Boolean) {
        runCatching {
            VelocityRuntime.run(Runnable { teardown(unregisterListeners) })
        }.onFailure {
            logger.error("Failed to schedule ModularVanish teardown; running it now", it)
            teardown(unregisterListeners)
        }
    }

    /**
     * Holds logins until the asynchronous initialization has finished, so nobody logs in against an
     * empty cache. The wait is bounded and never rejects a login.
     */
    @Subscribe(priority = Short.MAX_VALUE)
    fun onLogin(@Suppress("UNUSED_PARAMETER") event: LoginEvent): EventTask? {
        val pending = initialization?.takeUnless { it.isDone } ?: return null
        // copy() so the timeout only ends this wait and never completes the initialization itself.
        return EventTask.resumeWhenComplete(
            pending.copy().orTimeout(INIT_WAIT_SECONDS, TimeUnit.SECONDS).handle { _, _ -> null },
        )
    }

    @Subscribe
    fun onProxyShutdown(@Suppress("UNUSED_PARAMETER") event: ProxyShutdownEvent) {
        teardown(unregisterListeners = false)
    }

    private fun teardown(unregisterListeners: Boolean) {
        if (!teardownStarted.compareAndSet(false, true)) return
        if (unregisterListeners) {
            runCatching { server.eventManager.unregisterListeners(this) }.onFailure {
                logger.error("Failed to unregister ModularVanish listeners", it)
            }
        }
        runCatching { fastStatsContext.shutdown() }.onFailure {
            logger.error("Failed to shut down FastStats", it)
        }
        // Detaching restores the proxy's uncaught exception handler, so a disabled
        // plugin stops tracking and does not leak its class loader after a reload.
        runCatching { errorTracker.detachErrorContext() }.onFailure {
            logger.error("Failed to detach the error tracker", it)
        }
        // A slow initialization may still be running when the proxy shuts down.
        initialization?.let { future ->
            runCatching { future.join() }.onFailure {
                logger.error("ModularVanish initialization did not finish cleanly", it)
            }
        }
        runCatching {
            Features.features().forEach { feature -> feature.disable(true) }
            Features.clearFeatures()
        }.onFailure {
            logger.error("Failed to disable ModularVanish features cleanly", it)
        }
        runCatching { VanishManager.unregisterEventBridge() }.onFailure {
            logger.error("Failed to unregister the vanish event bridge", it)
        }
        runCatching { VanishAPI.shutdown() }.onFailure {
            logger.error("Failed to shut down ModularVanish API cleanly", it)
        }
        CommandApiLifecycle.disable()
        runCatching { VelocityRuntime.shutdown() }.onFailure {
            logger.error("Failed to shut down the Velocity runtime executor", it)
        }
    }

    fun pluginFile(): File? {
        val directory = dataDirectory.parent?.toFile() ?: return null
        val candidate = directory.listFiles()?.asSequence()
            ?.filter { it.isFile && it.name.endsWith(".jar", ignoreCase = true) }
            ?.firstOrNull { PLUGIN_JAR_NAME.matches(it.name) }
        return candidate
    }

    companion object {
        const val PLUGIN_ID = "modularvanish"
        private const val INIT_WAIT_SECONDS = 10L

        private val PLUGIN_JAR_NAME = Regex("""^modularvanish(?:-[\w.-]+)?\.jar$""", RegexOption.IGNORE_CASE)

        private lateinit var instance: ModularVanishPlugin

        fun getInstance(): ModularVanishPlugin = instance

        private fun setInstance(plugin: ModularVanishPlugin) {
            instance = plugin
        }
    }
}
