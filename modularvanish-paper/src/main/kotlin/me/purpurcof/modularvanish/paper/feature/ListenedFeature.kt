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
package me.purpurcof.modularvanish.paper.feature

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import me.purpurcof.modularvanish.api.feature.Feature
import me.purpurcof.modularvanish.internal.paper.registerListener
import me.purpurcof.modularvanish.internal.paper.unregisterListener
import org.bukkit.event.Listener

@Serializable
abstract class ListenedFeature :
    Feature(),
    Listener {

    @Transient
    private var registered: Boolean = false

    @Transient
    protected var impl: Listener? = null

    override fun enable() {
        if (!condition) return
        if (!registered) {
            registerListener(this)
            registered = true
        }
        super.enable()
    }

    /**
     * Registers an optional helper listener once and keeps track of it, so a
     * disable/enable cycle or reload does not leave duplicate handlers behind.
     */
    protected fun registerImpl(listener: Listener) {
        if (impl === listener) return
        impl?.let { unregisterListener(it) }
        impl = listener
        registerListener(listener)
    }

    override fun disable(reload: Boolean) {
        if (registered) {
            unregisterListener(this)
            registered = false
        }
        impl?.let { unregisterListener(it) }
        impl = null
        super.disable(reload)
    }
}
