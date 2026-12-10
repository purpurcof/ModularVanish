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

import kotlinx.serialization.modules.PolymorphicModuleBuilder
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass
import me.purpurcof.modularvanish.api.Platform
import me.purpurcof.modularvanish.api.feature.Feature
import me.purpurcof.modularvanish.internal.paper.plugin
import me.purpurcof.modularvanish.internal.paper.pluginDirectory
import me.purpurcof.modularvanish.paper.api.PaperPlatformAdapter
import me.purpurcof.modularvanish.paper.config.Settings
import me.purpurcof.modularvanish.paper.feature.features.FeatureActionbar
import me.purpurcof.modularvanish.paper.feature.features.FeatureBossBar
import me.purpurcof.modularvanish.paper.feature.features.FeatureEffect
import me.purpurcof.modularvanish.paper.feature.features.FeatureFakeMessage
import me.purpurcof.modularvanish.paper.feature.features.FeatureFly
import me.purpurcof.modularvanish.paper.feature.features.FeatureGameMode
import me.purpurcof.modularvanish.paper.feature.features.FeatureInventoryInspect
import me.purpurcof.modularvanish.paper.feature.features.FeatureInvulnerability
import me.purpurcof.modularvanish.paper.feature.features.FeatureLevel
import me.purpurcof.modularvanish.paper.feature.features.FeatureRegisterPermissions
import me.purpurcof.modularvanish.paper.feature.features.FeatureRideEntity
import me.purpurcof.modularvanish.paper.feature.features.FeatureSilentContainer
import me.purpurcof.modularvanish.paper.feature.features.FeatureState
import me.purpurcof.modularvanish.paper.feature.features.FeatureUpdate
import me.purpurcof.modularvanish.paper.feature.features.hook.*
import me.purpurcof.modularvanish.paper.feature.features.prevent.FeatureLegacyPreventPickup
import me.purpurcof.modularvanish.paper.feature.features.prevent.FeaturePreventAdvancementAnnounce
import me.purpurcof.modularvanish.paper.feature.features.prevent.FeaturePreventBlockBreak
import me.purpurcof.modularvanish.paper.feature.features.prevent.FeaturePreventBlockGrief
import me.purpurcof.modularvanish.paper.feature.features.prevent.FeaturePreventBlockPlace
import me.purpurcof.modularvanish.paper.feature.features.prevent.FeaturePreventChat
import me.purpurcof.modularvanish.paper.feature.features.prevent.FeaturePreventCommandDisclosure
import me.purpurcof.modularvanish.paper.feature.features.prevent.FeaturePreventCreatureTarget
import me.purpurcof.modularvanish.paper.feature.features.prevent.FeaturePreventDamage
import me.purpurcof.modularvanish.paper.feature.features.prevent.FeaturePreventFoodLevelChange
import me.purpurcof.modularvanish.paper.feature.features.prevent.FeaturePreventInteract
import me.purpurcof.modularvanish.paper.feature.features.prevent.FeaturePreventPickup
import me.purpurcof.modularvanish.paper.feature.features.prevent.FeaturePreventPush
import me.purpurcof.modularvanish.paper.feature.features.prevent.FeaturePreventRaidTrigger
import me.purpurcof.modularvanish.paper.feature.features.prevent.FeaturePreventSculk
import me.purpurcof.modularvanish.paper.feature.features.prevent.FeaturePreventServerPing
import me.purpurcof.modularvanish.paper.feature.features.prevent.FeaturePreventSpawnerSpawn
import me.purpurcof.modularvanish.paper.feature.features.prevent.FeaturePreventTabComplete

class PaperPlatform :
    Platform(
        "bukkit",
        plugin.name,
        plugin.logger,
        pluginDirectory,
        Settings.get().general.serverId,
        PaperPlatformAdapter,
        SerializersModule {
            fun PolymorphicModuleBuilder<Feature>.registerProjectSubclasses() {
                /* Hooks */
                subclass(FeatureHookAdvancedServerList::class)
                subclass(FeatureHookCitizens::class)
                subclass(FeatureHookDiscordSRV::class)
                subclass(FeatureHookDynmap::class)
                subclass(FeatureHookEssentials::class)
                subclass(FeatureHookLuckPerms::class)
                subclass(FeatureHookMiniPlaceholders::class)
                subclass(FeatureHookPl3xMap::class)
                subclass(FeatureHookPlaceholderAPI::class)
                subclass(FeatureHookSquareMap::class)
                subclass(FeatureHookTAB::class)

                /* Prevention */
                subclass(FeaturePreventAdvancementAnnounce::class)
                subclass(FeaturePreventBlockBreak::class)
                subclass(FeaturePreventBlockGrief::class)
                subclass(FeaturePreventBlockPlace::class)
                subclass(FeaturePreventChat::class)
                subclass(FeaturePreventCommandDisclosure::class)
                subclass(FeaturePreventCreatureTarget::class)
                subclass(FeaturePreventDamage::class)
                subclass(FeaturePreventFoodLevelChange::class)
                subclass(FeaturePreventInteract::class)
                subclass(FeaturePreventPickup::class)
                subclass(FeatureLegacyPreventPickup::class)
                subclass(FeaturePreventPush::class)
                subclass(FeaturePreventRaidTrigger::class)
                subclass(FeaturePreventSculk::class)
                subclass(FeaturePreventServerPing::class)
                subclass(FeaturePreventSpawnerSpawn::class)
                subclass(FeaturePreventTabComplete::class)

                /* General */
                subclass(FeatureActionbar::class)
                subclass(FeatureBossBar::class)
                subclass(FeatureEffect::class)
                subclass(FeatureFakeMessage::class)
                subclass(FeatureFly::class)
                subclass(FeatureGameMode::class)
                subclass(FeatureInventoryInspect::class)
                subclass(FeatureInvulnerability::class)
                subclass(FeatureLevel::class)
                subclass(FeatureRideEntity::class)
                subclass(FeatureSilentContainer::class)
                subclass(FeatureState::class)
                subclass(FeatureRegisterPermissions::class)
                subclass(FeatureUpdate::class)
            }
            polymorphic(Feature::class) {
                registerProjectSubclasses()
            }
        },
    )
