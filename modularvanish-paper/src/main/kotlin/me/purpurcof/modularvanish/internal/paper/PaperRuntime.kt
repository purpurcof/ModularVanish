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
package me.purpurcof.modularvanish.internal.paper

import com.github.shynixn.mccoroutine.folia.entityDispatcher
import com.github.shynixn.mccoroutine.folia.launch
import com.google.common.util.concurrent.ThreadFactoryBuilder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import me.purpurcof.modularvanish.internal.paper.coroutine.dispatcher.FoliaDispatcher
import me.purpurcof.modularvanish.internal.paper.coroutine.dispatcher.PaperDispatcher
import org.bukkit.Bukkit
import org.bukkit.entity.Entity
import org.bukkit.entity.Player
import org.bukkit.event.HandlerList
import org.bukkit.event.Listener
import org.bukkit.plugin.java.JavaPlugin
import java.lang.Runnable
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit
import java.util.logging.Logger
import kotlin.coroutines.CoroutineContext

object PaperRuntime {

    private lateinit var pluginInstance: JavaPlugin

    private val asyncExecutor = Executors.newFixedThreadPool(
        1,
        ThreadFactoryBuilder().setNameFormat("modularvanish-async-thread-%d").build(),
    )

    val isFolia: Boolean = try {
        Class.forName("io.papermc.paper.threadedregions.RegionizedServer")
        true
    } catch (e: Exception) {
        false
    }

    @JvmStatic
    var debug = false

    val logger: Logger
        get() = pluginInstance.logger

    fun init(plugin: JavaPlugin) {
        pluginInstance = plugin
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
        logger.warning(message)
    }

    @JvmStatic
    fun warn(message: () -> String) {
        warn(message())
    }

    @JvmStatic
    fun error(message: String) {
        logger.severe(message)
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
    fun runSync(runnable: Runnable) {
        if (isFolia) {
            pluginInstance.server.globalRegionScheduler.runDelayed(pluginInstance, {
                runnable.run()
            }, 1)
        } else {
            pluginInstance.server.scheduler.runTask(pluginInstance, runnable)
        }
    }

    @JvmStatic
    fun runSync(runnable: Runnable, delay: Long) {
        if (isFolia) {
            pluginInstance.server.globalRegionScheduler.runDelayed(pluginInstance, {
                runnable.run()
            }, delay.coerceAtLeast(1))
        } else {
            pluginInstance.server.scheduler.runTaskLater(pluginInstance, runnable, delay)
        }
    }

    @JvmStatic
    fun runSync(runnable: Runnable, delay: Long, period: Long) {
        if (isFolia) {
            pluginInstance.server.globalRegionScheduler.runAtFixedRate(pluginInstance, {
                runnable.run()
            }, delay.coerceAtLeast(1), period)
        } else {
            pluginInstance.server.scheduler.runTaskTimer(pluginInstance, runnable, delay, period)
        }
    }

    /**
     * True when the calling thread is allowed to mutate [entity]. On Paper every
     * thread owns the entity; on Folia only the owning region thread does.
     */
    @JvmStatic
    fun owns(entity: Entity): Boolean = !isFolia || Bukkit.isOwnedByCurrentRegion(entity)

    @JvmStatic
    fun runSync(entity: Entity, runnable: Runnable) {
        if (isFolia) {
            entity.scheduler.run(pluginInstance, { runnable.run() }, null)
        } else {
            pluginInstance.server.scheduler.runTask(pluginInstance, runnable)
        }
    }

    @JvmStatic
    fun runSync(entity: Entity, runnable: Runnable, delay: Long) {
        if (isFolia) {
            entity.scheduler.runDelayed(pluginInstance, { runnable.run() }, null, delay.coerceAtLeast(1))
        } else {
            pluginInstance.server.scheduler.runTaskLater(pluginInstance, runnable, delay)
        }
    }

    @JvmStatic
    fun runAsync(runnable: Runnable) {
        if (isFolia) {
            pluginInstance.server.asyncScheduler.runNow(pluginInstance) {
                runnable.run()
            }
        } else {
            pluginInstance.server.scheduler.runTaskAsynchronously(pluginInstance, runnable)
        }
    }

    @JvmStatic
    fun runAsync(runnable: Runnable, delay: Long) {
        if (isFolia) {
            pluginInstance.server.asyncScheduler.runDelayed(pluginInstance, { runnable.run() }, delay * 50, TimeUnit.MILLISECONDS)
        } else {
            pluginInstance.server.scheduler.runTaskLaterAsynchronously(pluginInstance, runnable, delay)
        }
    }

    @JvmStatic
    fun runAsync(runnable: Runnable, delay: Long, period: Long) {
        if (isFolia) {
            pluginInstance.server.asyncScheduler.runAtFixedRate(pluginInstance, { runnable.run() }, delay * 50, period * 50, TimeUnit.MILLISECONDS)
        } else {
            pluginInstance.server.scheduler.runTaskTimerAsynchronously(pluginInstance, runnable, delay, period)
        }
    }

    @JvmStatic
    fun runEAsync(runnable: Runnable): Future<*> = try {
        asyncExecutor.submit(runnable)
    } catch (error: RejectedExecutionException) {
        CompletableFuture.failedFuture<Any?>(error)
    }

    @JvmStatic
    fun registerListener(listener: Listener) {
        pluginInstance.server.pluginManager.registerEvents(listener, pluginInstance)
    }

    @JvmStatic
    fun unregisterListener(listener: Listener) {
        HandlerList.unregisterAll(listener)
    }

    @JvmStatic
    fun unregisterAllListeners() {
        HandlerList.unregisterAll(pluginInstance)
    }

    @JvmStatic
    fun hasPlugin(name: String): Boolean = pluginInstance.server.pluginManager.isPluginEnabled(name)

    @JvmStatic
    fun hasPlugins(vararg name: String): Boolean = name.all { hasPlugin(it) }

    @JvmStatic
    fun plugin(): JavaPlugin = pluginInstance

    @JvmStatic
    fun server() = pluginInstance.server

    @JvmStatic
    fun pluginDirectory() = pluginInstance.dataFolder

    @JvmStatic
    fun onlinePlayers(): MutableCollection<out Player> = pluginInstance.server.onlinePlayers

    @JvmStatic
    fun shutdown() {
        unregisterAllListeners()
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
}

val plugin: JavaPlugin
    get() = PaperRuntime.plugin()

fun dispatcher(async: Boolean = false): CoroutineContext = if (PaperRuntime.isFolia) {
    FoliaDispatcher.get(async)
} else {
    PaperDispatcher.get(async)
}

fun launch(
    start: CoroutineStart = CoroutineStart.DEFAULT,
    block: suspend CoroutineScope.() -> Unit,
) {
    plugin.launch(dispatcher(), start, block)
}

suspend fun <T> sync(scope: suspend CoroutineScope.() -> T): T = withContext(dispatcher(), scope)

suspend fun <T> deferredAsync(scope: suspend CoroutineScope.() -> T): Deferred<T> = async {
    async {
        scope()
    }
}

suspend fun <T> async(scope: suspend CoroutineScope.() -> T): T = withContext(dispatcher(true), scope)

fun runSync(runnable: Runnable) {
    PaperRuntime.runSync(runnable)
}

fun runSync(runnable: Runnable, delay: Long) {
    PaperRuntime.runSync(runnable, delay)
}

fun runSync(runnable: Runnable, delay: Long, period: Long) {
    PaperRuntime.runSync(runnable, delay, period)
}

fun runSync(entity: Entity, runnable: Runnable) {
    PaperRuntime.runSync(entity, runnable)
}

fun runSync(entity: Entity, runnable: Runnable, delay: Long) {
    PaperRuntime.runSync(entity, runnable, delay)
}

/**
 * Runs [block] on the region that owns [entity], or immediately when the current
 * thread already owns it (always true on Paper).
 */
fun onEntity(entity: Entity, block: () -> Unit) {
    if (PaperRuntime.owns(entity)) {
        block()
    } else {
        runSync(entity, Runnable(block))
    }
}

/**
 * Suspending variant of [onEntity]: switches to the region that owns [entity]
 * and switches back to the caller's context afterwards. On Paper this is the
 * regular server thread.
 */
suspend fun <T> withEntity(entity: Entity, block: suspend CoroutineScope.() -> T): T = if (PaperRuntime.isFolia) {
    withContext(plugin.entityDispatcher(entity), block)
} else {
    withContext(dispatcher(), block)
}

fun runAsync(runnable: Runnable) {
    PaperRuntime.runAsync(runnable)
}

fun runAsync(runnable: Runnable, delay: Long) {
    PaperRuntime.runAsync(runnable, delay)
}

fun runAsync(runnable: Runnable, delay: Long, period: Long) {
    PaperRuntime.runAsync(runnable, delay, period)
}

fun runEAsync(runnable: Runnable): Future<*> = PaperRuntime.runEAsync(runnable)

fun registerListener(listener: Listener) {
    PaperRuntime.registerListener(listener)
}

fun unregisterListener(listener: Listener) {
    PaperRuntime.unregisterListener(listener)
}

fun log(message: String) {
    PaperRuntime.log(message)
}

fun log(message: () -> String) {
    PaperRuntime.log(message)
}

fun warn(message: String) {
    PaperRuntime.warn(message)
}

fun warn(message: () -> String) {
    PaperRuntime.warn(message)
}

fun error(message: String) {
    PaperRuntime.error(message)
}

fun error(message: () -> String) {
    PaperRuntime.error(message)
}

fun debug(message: String) {
    PaperRuntime.debug(message)
}

fun debug(message: () -> String) {
    PaperRuntime.debug(message)
}

fun hasPlugin(name: String): Boolean = PaperRuntime.hasPlugin(name)

fun hasPlugins(vararg name: String): Boolean = PaperRuntime.hasPlugins(*name)

val server get() = PaperRuntime.server()
val pluginDirectory get() = PaperRuntime.pluginDirectory()
val onlinePlayers get() = PaperRuntime.onlinePlayers()
