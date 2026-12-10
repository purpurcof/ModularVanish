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

import kotlinx.serialization.modules.PolymorphicModuleBuilder
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass
import me.purpurcof.modularvanish.api.Platform
import me.purpurcof.modularvanish.api.feature.Feature
import me.purpurcof.modularvanish.internal.velocity.VelocityRuntime
import me.purpurcof.modularvanish.velocity.feature.features.FeatureSyncEvents
import me.purpurcof.modularvanish.velocity.feature.features.FeatureUpdate
import me.purpurcof.modularvanish.velocity.feature.features.FeatureUpdatePing
import me.purpurcof.modularvanish.velocity.feature.features.hook.*
import me.purpurcof.modularvanish.velocity.feature.features.prevent.FeaturePreventChat
import me.purpurcof.modularvanish.velocity.feature.features.prevent.FeaturePreventTabComplete

class VelocityPlatform :
    Platform(
        "bukkit",
        "modularvanish",
        java.util.logging.Logger.getLogger("modularvanish"),
        VelocityRuntime.dataDirectory.toFile(),
        "",
        VelocityPlatformAdapter,
        SerializersModule {
            fun PolymorphicModuleBuilder<Feature>.registerProjectSubclasses() {
                /* Hooks */
                subclass(FeatureHookAdvancedServerList::class)
                subclass(FeatureHookMiniPlaceholders::class)
                subclass(FeatureHookTAB::class)
                subclass(FeatureHookVelocitab::class)
                subclass(FeatureHookLuckPerms::class)

                /* Prevention */
                subclass(FeaturePreventChat::class)
                subclass(FeaturePreventTabComplete::class)

                /* General */
                subclass(FeatureSyncEvents::class)
                subclass(FeatureUpdate::class)
                subclass(FeatureUpdatePing::class)
            }
            polymorphic(Feature::class) {
                registerProjectSubclasses()
            }
        },
    )
