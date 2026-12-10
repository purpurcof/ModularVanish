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
package me.purpurcof.modularvanish.api.event

import me.purpurcof.modularvanish.api.Platform
import java.util.concurrent.CopyOnWriteArrayList

interface VanishEventListener {
    fun onVanish(event: UserVanishEvent) {}

    fun onUnVanish(event: UserUnVanishEvent) {}
}

object VanishEventBus {
    private val listeners = CopyOnWriteArrayList<VanishEventListener>()

    @JvmStatic
    fun register(listener: VanishEventListener): Boolean = listeners.add(listener)

    @JvmStatic
    fun unregister(listener: VanishEventListener): Boolean = listeners.remove(listener)

    @JvmStatic
    fun fire(event: VanishEvent) {
        for (listener in listeners) {
            val result = runCatching {
                when (event) {
                    is UserVanishEvent -> listener.onVanish(event)
                    is UserUnVanishEvent -> listener.onUnVanish(event)
                }
            }
            result.onFailure { throwable ->
                Platform.get().logger.warning("A vanish event listener failed: ${throwable.message}")
            }
        }
    }
}
