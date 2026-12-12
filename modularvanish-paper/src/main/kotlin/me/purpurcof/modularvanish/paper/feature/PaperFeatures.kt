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

import me.purpurcof.modularvanish.api.feature.EmptyFeatureDiscoveryStrategy
import me.purpurcof.modularvanish.api.feature.Feature
import me.purpurcof.modularvanish.api.feature.RegisteredFeatureHandler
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
import me.purpurcof.modularvanish.paper.feature.features.hook.FeatureHookAdvancedServerList
import me.purpurcof.modularvanish.paper.feature.features.hook.FeatureHookCitizens
import me.purpurcof.modularvanish.paper.feature.features.hook.FeatureHookDiscordSRV
import me.purpurcof.modularvanish.paper.feature.features.hook.FeatureHookDynmap
import me.purpurcof.modularvanish.paper.feature.features.hook.FeatureHookEssentials
import me.purpurcof.modularvanish.paper.feature.features.hook.FeatureHookLuckPerms
import me.purpurcof.modularvanish.paper.feature.features.hook.FeatureHookMiniPlaceholders
import me.purpurcof.modularvanish.paper.feature.features.hook.FeatureHookPl3xMap
import me.purpurcof.modularvanish.paper.feature.features.hook.FeatureHookPlaceholderAPI
import me.purpurcof.modularvanish.paper.feature.features.hook.FeatureHookSquareMap
import me.purpurcof.modularvanish.paper.feature.features.hook.FeatureHookTAB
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

/**
 * Registers the built-in Paper features explicitly.
 *
 * Every built-in feature is known at build time, so scanning the plugin jar on startup and on every
 * reload only adds latency. Third-party features can still be registered with
 * [RegisteredFeatureHandler.registerFeatureClass].
 */
object PaperFeatures {
    @JvmStatic
    fun register() {
        RegisteredFeatureHandler.setDiscoveryStrategy(EmptyFeatureDiscoveryStrategy)

        /* Hooks */
        register(FeatureHookAdvancedServerList::class.java)
        register(FeatureHookCitizens::class.java)
        register(FeatureHookDiscordSRV::class.java)
        register(FeatureHookDynmap::class.java)
        register(FeatureHookEssentials::class.java)
        register(FeatureHookLuckPerms::class.java)
        register(FeatureHookMiniPlaceholders::class.java)
        register(FeatureHookPl3xMap::class.java)
        register(FeatureHookPlaceholderAPI::class.java)
        register(FeatureHookSquareMap::class.java)
        register(FeatureHookTAB::class.java)

        /* Prevention */
        register(FeaturePreventAdvancementAnnounce::class.java)
        register(FeaturePreventBlockBreak::class.java)
        register(FeaturePreventBlockGrief::class.java)
        register(FeaturePreventBlockPlace::class.java)
        register(FeaturePreventChat::class.java)
        register(FeaturePreventCommandDisclosure::class.java)
        register(FeaturePreventCreatureTarget::class.java)
        register(FeaturePreventDamage::class.java)
        register(FeaturePreventFoodLevelChange::class.java)
        register(FeaturePreventInteract::class.java)
        register(FeaturePreventPickup::class.java)
        register(FeatureLegacyPreventPickup::class.java)
        register(FeaturePreventPush::class.java)
        register(FeaturePreventRaidTrigger::class.java)
        register(FeaturePreventSculk::class.java)
        register(FeaturePreventServerPing::class.java)
        register(FeaturePreventSpawnerSpawn::class.java)
        register(FeaturePreventTabComplete::class.java)

        /* General */
        register(FeatureActionbar::class.java)
        register(FeatureBossBar::class.java)
        register(FeatureEffect::class.java)
        register(FeatureFakeMessage::class.java)
        register(FeatureFly::class.java)
        register(FeatureGameMode::class.java)
        register(FeatureInventoryInspect::class.java)
        register(FeatureInvulnerability::class.java)
        register(FeatureLevel::class.java)
        register(FeatureRegisterPermissions::class.java)
        register(FeatureRideEntity::class.java)
        register(FeatureSilentContainer::class.java)
        register(FeatureState::class.java)
        register(FeatureUpdate::class.java)
    }

    private fun register(type: Class<out Feature>) {
        RegisteredFeatureHandler.registerFeatureClass(type)
    }
}
