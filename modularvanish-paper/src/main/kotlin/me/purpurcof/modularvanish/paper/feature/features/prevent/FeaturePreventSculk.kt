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

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import me.purpurcof.modularvanish.api.feature.Configurable
import me.purpurcof.modularvanish.api.feature.RegisteredFeature
import me.purpurcof.modularvanish.api.feature.category.FeatureCategories
import me.purpurcof.modularvanish.internal.paper.utils.ServerVersion
import me.purpurcof.modularvanish.paper.api.ModularVanishPaperAPI.Companion.cachedVanishUser
import me.purpurcof.modularvanish.paper.feature.ListenedFeature
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.block.Action
import org.bukkit.event.block.BlockReceiveGameEvent
import org.bukkit.event.player.PlayerInteractEvent

@RegisteredFeature
@Serializable
@SerialName("prevent_sculk")
class FeaturePreventSculk(
    @Configurable val preventSculkSensor: Boolean = true,
    @Configurable val preventShriek: Boolean = true,
) : ListenedFeature() {

    @Transient override val id = "prevent_sculk"
    override var enabled: Boolean = true

    @Transient override val category: FeatureCategories = FeatureCategories.PREVENTION

    val sculkBlocks = listOf(
        "SCULK_SENSOR",
        "CALIBRATED_SCULK_SENSOR",
        "SCULK_SHRIEKER",
    )

    @Transient
    override var condition: Boolean = ServerVersion.supports(19)

    @EventHandler(priority = EventPriority.HIGH)
    private fun cancelSculkSensor(event: BlockReceiveGameEvent) {
        if (!preventSculkSensor) return
        val player = event.entity as? Player ?: return
        val user = player.cachedVanishUser() ?: return
        if (!user.isVanished) return
        if (!isActive(user)) return
        event.isCancelled = true
    }

    @EventHandler
    private fun cancelShriek(event: PlayerInteractEvent) {
        if (!preventShriek) return
        val block = event.clickedBlock ?: return
        if (event.action != Action.PHYSICAL) return
        if (!sculkBlocks.contains(block.type.name)) return
        val player = event.player
        val user = player.cachedVanishUser() ?: return
        if (!user.isVanished) return
        if (!isActive(user)) return
        event.isCancelled = true
    }
}
