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
package me.purpurcof.modularvanish.paper.feature.features.prevent

import com.destroystokyo.paper.event.entity.PreSpawnerSpawnEvent
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import me.purpurcof.modularvanish.api.feature.RegisteredFeature
import me.purpurcof.modularvanish.api.feature.category.FeatureCategories
import me.purpurcof.modularvanish.internal.paper.PaperRuntime
import me.purpurcof.modularvanish.internal.paper.onlinePlayers
import me.purpurcof.modularvanish.paper.api.ModularVanishPaperAPI.Companion.cachedVanishUser
import me.purpurcof.modularvanish.paper.feature.ListenedFeature
import org.bukkit.GameMode
import org.bukkit.event.EventHandler

@RegisteredFeature
@Serializable
@SerialName("prevent_spawner_spawn")
class FeaturePreventSpawnerSpawn : ListenedFeature() {

    @Transient override val id = "prevent_spawner_spawn"
    override var enabled: Boolean = true

    @Transient override val category: FeatureCategories = FeatureCategories.PREVENTION

    /**
     * @note This feature will be too performance intense if i want to check feature is active or not on a per-player basis
     * */
    @EventHandler
    private fun onPreSpawn(event: PreSpawnerSpawnEvent) {
        if (!isActive()) return
        val spawnerLocation = event.spawnerLocation
        val world = spawnerLocation.world ?: return
        val candidates = onlinePlayers.filter { it.world == world }
        // On Folia only the region owning a player may read its state. If a
        // candidate lives in another region we cannot safely inspect it, so
        // leave the spawn untouched instead of throwing on a foreign thread.
        if (candidates.any { !PaperRuntime.owns(it) }) return
        val nearPlayers = candidates
            .filter { player -> player.gameMode != GameMode.SPECTATOR && player.location.distance(spawnerLocation) <= 256 }
        val allIsVanished = nearPlayers.all { it.cachedVanishUser()?.isVanished == true }
        if (allIsVanished) {
            event.isCancelled = true
        }
    }
}
