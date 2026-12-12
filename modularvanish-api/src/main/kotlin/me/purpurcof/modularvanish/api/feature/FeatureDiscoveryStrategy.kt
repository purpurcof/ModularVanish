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
package me.purpurcof.modularvanish.api.feature

import me.purpurcof.modularvanish.api.Platform
import org.reflections.Reflections

interface FeatureDiscoveryStrategy {
    fun discover(platform: Platform): Collection<Class<out Feature>>
}

/**
 * Discovery strategy that does not scan anything.
 *
 * Use it together with [RegisteredFeatureHandler.registerFeatureClass] when all features are known
 * at compile time, so startup and reloads do not have to scan the plugin jar.
 */
object EmptyFeatureDiscoveryStrategy : FeatureDiscoveryStrategy {
    override fun discover(platform: Platform): Collection<Class<out Feature>> = emptyList()
}

object DefaultFeatureDiscoveryStrategy : FeatureDiscoveryStrategy {
    override fun discover(platform: Platform): Collection<Class<out Feature>> {
        val discovered = linkedSetOf<Class<out Feature>>()
        val packages = platform.featureScanPackages.ifEmpty { setOf("me.purpurcof.modularvanish") }

        for (packageName in packages) {
            val reflections = Reflections(packageName)
            val reflectionResults = reflections
                .getTypesAnnotatedWith(RegisteredFeature::class.java)
                .filter { Feature::class.java.isAssignableFrom(it) }
                .map { it.asSubclass(Feature::class.java) }

            if (reflectionResults.isNotEmpty()) {
                discovered.addAll(reflectionResults)
                continue
            }

            discovered.addAll(
                RegisteredFeatureHandler
                    .getClassesInPackage(platform, packageName)
                    .filter { Feature::class.java.isAssignableFrom(it) }
                    .map { it.asSubclass(Feature::class.java) },
            )
        }

        return discovered
    }
}
