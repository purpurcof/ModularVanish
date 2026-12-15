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
package me.purpurcof.modularvanish.internal.velocity

import com.github.shynixn.mccoroutine.velocity.launch
import com.github.shynixn.mccoroutine.velocity.velocityDispatcher
import com.google.common.util.concurrent.ThreadFactoryBuilder
import com.velocitypowered.api.event.EventHandler
import com.velocitypowered.api.plugin.PluginContainer
import com.velocitypowered.api.proxy.Player
import com.velocitypowered.api.proxy.ProxyServer
import com.velocitypowered.api.scheduler.Scheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.withContext
import org.slf4j.Logger
import java.nio.file.Path
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.CoroutineContext

object VelocityRuntime {

    lateinit var instance: Any
        private set

    lateinit var id: String
        private set

    lateinit var server: ProxyServer
        private set

    lateinit var logger: Logger
        private set

    lateinit var dataDirectory: Path
        private set

    lateinit var container: PluginContainer
        private set

    private val asyncExecutor = Executors.newFixedThreadPool(
        1,
        ThreadFactoryBuilder().setNameFormat("modularvanish-async-thread-%d").build(),
    )

    @JvmStatic
    var debug = false

    fun init(instance: Any, id: String, server: ProxyServer, logger: Logger, dataDirectory: Path) {
        this.instance = instance
        this.id = id
        this.server = server
        this.logger = logger
        this.dataDirectory = dataDirectory
        this.container = server.pluginManager.getPlugin(id).orElseThrow {
            IllegalStateException("Could not find the ModularVanish plugin container for id `$id`")
        }
    }

    @JvmStatic
    fun log(message: String) {
        logger.info(message)
    }

    @JvmStatic
    fun log(message: () -> String) {
        log(message())
    }

    @JvmStatic
    fun warn(message: String) {
        logger.warn(message)
    }

    @JvmStatic
    fun warn(message: () -> String) {
        warn(message())
    }

    @JvmStatic
    fun error(message: String) {
        logger.error(message)
    }

    @JvmStatic
    fun error(message: () -> String) {
        error(message())
    }

    @JvmStatic
    fun debug(message: String) {
        if (debug) {
            logger.info("[DEBUG] $message")
        }
    }

    @JvmStatic
    fun debug(message: () -> String) {
        if (debug) {
            debug(message())
        }
    }

    @JvmStatic
    fun scheduler(): Scheduler = server.scheduler

    @JvmStatic
    fun run(runnable: Runnable) {
        scheduler().buildTask(container, runnable).schedule()
    }

    @JvmStatic
    fun run(runnable: Runnable, delay: Long, unit: TimeUnit) {
        scheduler().buildTask(container, runnable).delay(delay, unit).schedule()
    }

    @JvmStatic
    fun run(runnable: Runnable, delay: Long, delayUnit: TimeUnit, period: Long, periodUnit: TimeUnit) {
        scheduler().buildTask(container, runnable).delay(delay, delayUnit).repeat(period, periodUnit).schedule()
    }

    @JvmStatic
    fun runEAsync(runnable: Runnable): Future<*> = try {
        asyncExecutor.submit(runnable)
    } catch (error: RejectedExecutionException) {
        CompletableFuture.failedFuture<Any?>(error)
    }

    @JvmStatic
    fun registerListener(listener: Any) {
        server.eventManager.register(instance, listener)
    }

    @JvmStatic
    fun unregisterListener(listener: EventHandler<*>) {
        server.eventManager.unregister(instance, listener)
    }

    @JvmStatic
    fun hasPlugin(name: String): Boolean = server.pluginManager.getPlugin(name).isPresent

    @JvmStatic
    fun hasPlugins(vararg names: String): Boolean = names.all { hasPlugin(it) }

    @JvmStatic
    fun onlinePlayers(): MutableCollection<out Player> = server.allPlayers

    @JvmStatic
    fun getPlayer(name: String): Player? = server.getPlayer(name).orElse(null)

    @JvmStatic
    fun getPlayer(uniqueId: UUID): Player? = server.getPlayer(uniqueId).orElse(null)

    @JvmStatic
    fun shutdown() {
        asyncExecutor.shutdown()
        try {
            if (!asyncExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                asyncExecutor.shutdownNow()
            }
        } catch (_: InterruptedException) {
            asyncExecutor.shutdownNow()
            Thread.currentThread().interrupt()
        }
    }

    @JvmStatic
    fun plugin() = this
}

val plugin: VelocityRuntime
    get() = VelocityRuntime

fun dispatcher(): CoroutineContext = VelocityRuntime.container.velocityDispatcher

fun launch(
    start: CoroutineStart = CoroutineStart.DEFAULT,
    block: suspend CoroutineScope.() -> Unit,
) {
    VelocityRuntime.container.launch(dispatcher(), start, block)
}

suspend fun <T> async(scope: CoroutineScope.() -> T): T = withContext(dispatcher(), scope)

fun run(runnable: Runnable) {
    VelocityRuntime.run(runnable)
}

fun run(runnable: Runnable, delay: Long, unit: TimeUnit) {
    VelocityRuntime.run(runnable, delay, unit)
}

fun run(runnable: Runnable, delay: Long, delayUnit: TimeUnit, period: Long, periodUnit: TimeUnit) {
    VelocityRuntime.run(runnable, delay, delayUnit, period, periodUnit)
}

fun runEAsync(runnable: Runnable): Future<*> = VelocityRuntime.runEAsync(runnable)

fun registerListener(listener: Any) {
    VelocityRuntime.registerListener(listener)
}

fun unregisterListener(listener: EventHandler<*>) {
    VelocityRuntime.unregisterListener(listener)
}

fun log(message: String) {
    VelocityRuntime.log(message)
}

fun log(message: () -> String) {
    VelocityRuntime.log(message)
}

fun warn(message: String) {
    VelocityRuntime.warn(message)
}

fun warn(message: () -> String) {
    VelocityRuntime.warn(message)
}

fun error(message: String) {
    VelocityRuntime.error(message)
}

fun error(message: () -> String) {
    VelocityRuntime.error(message)
}

fun debug(message: String) {
    VelocityRuntime.debug(message)
}

fun debug(message: () -> String) {
    VelocityRuntime.debug(message)
}

fun hasPlugin(name: String): Boolean = VelocityRuntime.hasPlugin(name)

fun hasPlugins(vararg name: String): Boolean = VelocityRuntime.hasPlugins(*name)

val server get() = VelocityRuntime.server
val dataDirectory get() = VelocityRuntime.dataDirectory
val onlinePlayers get() = VelocityRuntime.onlinePlayers()
