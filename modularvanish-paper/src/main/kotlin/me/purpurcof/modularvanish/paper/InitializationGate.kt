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

import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.player.AsyncPlayerPreLoginEvent
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

/**
 * Holds incoming logins until the asynchronous initialization has finished.
 *
 * Initialization runs off the enable thread, but the server accepts logins as soon as the plugin is
 * enabled. A player who joined before the cache was loaded was treated as having no vanish state, so
 * a vanished player was not re-vanished and joined visible. [AsyncPlayerPreLoginEvent] runs off the
 * main thread, so waiting here delays only that login.
 *
 * The wait is bounded and never rejects a login: a slow or failed initialization must not lock
 * players out, and the plugin already reports and handles that failure itself.
 */
class InitializationGate(
    private val initialization: CompletableFuture<Boolean>,
    private val maxWaitMillis: Long = DEFAULT_MAX_WAIT_MILLIS,
) : Listener {

    @EventHandler(priority = EventPriority.LOWEST)
    fun onPreLogin(@Suppress("UNUSED_PARAMETER") event: AsyncPlayerPreLoginEvent) {
        await()
    }

    internal fun await() {
        if (initialization.isDone) return
        try {
            initialization.get(maxWaitMillis, TimeUnit.MILLISECONDS)
        } catch (_: Exception) {
            // Timed out, failed or interrupted: let the login continue.
        }
    }

    companion object {
        const val DEFAULT_MAX_WAIT_MILLIS = 15_000L
    }
}
