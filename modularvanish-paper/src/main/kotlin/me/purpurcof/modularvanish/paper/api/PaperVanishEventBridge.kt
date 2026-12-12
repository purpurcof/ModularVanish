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
package me.purpurcof.modularvanish.paper.api

import me.purpurcof.modularvanish.api.event.UserUnVanishEvent
import me.purpurcof.modularvanish.api.event.UserVanishEvent
import me.purpurcof.modularvanish.api.event.VanishEventBus
import me.purpurcof.modularvanish.api.event.VanishEventListener
import me.purpurcof.modularvanish.internal.paper.launch
import me.purpurcof.modularvanish.internal.paper.server
import me.purpurcof.modularvanish.paper.api.event.PaperUserUnVanishEvent
import me.purpurcof.modularvanish.paper.api.event.PaperUserVanishEvent

object PaperVanishEventBridge : VanishEventListener {

    private var registered = false

    fun register() {
        if (registered) return
        VanishEventBus.register(this)
        registered = true
    }

    fun unregister() {
        if (!registered) return
        VanishEventBus.unregister(this)
        registered = false
    }

    override fun onVanish(event: UserVanishEvent) {
        if (!event.remote) return
        val user = PaperPlatformAdapter.adapt(event.user)
        launch {
            server.pluginManager.callEvent(PaperUserVanishEvent(user, event.options))
        }
    }

    override fun onUnVanish(event: UserUnVanishEvent) {
        if (!event.remote) return
        val user = PaperPlatformAdapter.adapt(event.user)
        launch {
            server.pluginManager.callEvent(PaperUserUnVanishEvent(user, event.options))
        }
    }
}
