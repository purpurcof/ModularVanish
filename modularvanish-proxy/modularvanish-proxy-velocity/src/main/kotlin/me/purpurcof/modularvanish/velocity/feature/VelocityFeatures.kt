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
package me.purpurcof.modularvanish.velocity.feature

import me.purpurcof.modularvanish.api.feature.EmptyFeatureDiscoveryStrategy
import me.purpurcof.modularvanish.api.feature.Feature
import me.purpurcof.modularvanish.api.feature.RegisteredFeatureHandler
import me.purpurcof.modularvanish.velocity.feature.features.FeatureUpdate
import me.purpurcof.modularvanish.velocity.feature.features.FeatureUpdatePing
import me.purpurcof.modularvanish.velocity.feature.features.hook.FeatureHookAdvancedServerList
import me.purpurcof.modularvanish.velocity.feature.features.hook.FeatureHookLuckPerms
import me.purpurcof.modularvanish.velocity.feature.features.hook.FeatureHookMiniPlaceholders
import me.purpurcof.modularvanish.velocity.feature.features.hook.FeatureHookTAB
import me.purpurcof.modularvanish.velocity.feature.features.hook.FeatureHookVelocitab
import me.purpurcof.modularvanish.velocity.feature.features.prevent.FeaturePreventChat
import me.purpurcof.modularvanish.velocity.feature.features.prevent.FeaturePreventTabComplete

/**
 * Registers the built-in Velocity features explicitly.
 *
 * Every built-in feature is known at build time, so scanning the plugin jar on startup and on every
 * reload only adds latency. Third-party features can still be registered with
 * [RegisteredFeatureHandler.registerFeatureClass].
 */
object VelocityFeatures {
    @JvmStatic
    fun register() {
        RegisteredFeatureHandler.setDiscoveryStrategy(EmptyFeatureDiscoveryStrategy)

        /* Hooks */
        register(FeatureHookAdvancedServerList::class.java)
        register(FeatureHookLuckPerms::class.java)
        register(FeatureHookMiniPlaceholders::class.java)
        register(FeatureHookTAB::class.java)
        register(FeatureHookVelocitab::class.java)

        /* Prevention */
        register(FeaturePreventChat::class.java)
        register(FeaturePreventTabComplete::class.java)

        /* General */
        register(FeatureUpdate::class.java)
        register(FeatureUpdatePing::class.java)
    }

    private fun register(type: Class<out Feature>) {
        RegisteredFeatureHandler.registerFeatureClass(type)
    }
}
