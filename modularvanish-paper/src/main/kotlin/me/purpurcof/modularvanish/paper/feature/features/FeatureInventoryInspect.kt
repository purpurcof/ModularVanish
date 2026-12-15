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
package me.purpurcof.modularvanish.paper.feature.features

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import me.purpurcof.modularvanish.api.feature.Configurable
import me.purpurcof.modularvanish.api.feature.RegisteredFeature
import me.purpurcof.modularvanish.internal.paper.plugin
import me.purpurcof.modularvanish.paper.api.ModularVanishPaperAPI.Companion.cachedVanishUser
import me.purpurcof.modularvanish.paper.feature.ListenedFeature
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryCloseEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.event.inventory.InventoryType
import org.bukkit.event.player.PlayerInteractAtEntityEvent
import org.bukkit.event.player.PlayerQuitEvent
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

@RegisteredFeature
@Serializable
@SerialName("inventory_inspect")
class FeatureInventoryInspect(
    @Configurable val modificationPermission: String = "${plugin.name}.features.inventory_inspect.modify",
) : ListenedFeature() {

    @Transient override val id = "inventory_inspect"
    override var enabled: Boolean = true

    @Transient val playerInventoryMap = ConcurrentHashMap.newKeySet<UUID>()

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    private fun onInteractPlayer(event: PlayerInteractAtEntityEvent) {
        val player = event.player
        val user = player.cachedVanishUser() ?: return
        if (!isActive(user)) return
        if (player.openInventory.type != InventoryType.CRAFTING) return
        if (!user.isVanished) return
        val target = event.rightClicked as? Player ?: return

        player.openInventory(target.inventory)
        playerInventoryMap.add(player.uniqueId)
    }

    @EventHandler
    private fun onClickPlayerInventory(event: InventoryClickEvent) {
        val player = event.whoClicked as? Player ?: return
        val user = player.cachedVanishUser() ?: return
        if (!isActive(user)) return
        if (!playerInventoryMap.contains(player.uniqueId)) return
        if (player.hasPermission(modificationPermission)) return
        event.isCancelled = true
    }

    @EventHandler
    private fun onDragPlayerInventory(event: InventoryDragEvent) {
        val player = event.whoClicked as? Player ?: return
        val user = player.cachedVanishUser() ?: return
        if (!isActive(user)) return
        if (!playerInventoryMap.contains(player.uniqueId)) return
        if (player.hasPermission(modificationPermission)) return
        event.isCancelled = true
    }

    @EventHandler
    private fun onInventoryClose(event: InventoryCloseEvent) {
        val player = event.player as? Player ?: return
        playerInventoryMap.remove(player.uniqueId)
    }

    @EventHandler
    private fun onQuit(event: PlayerQuitEvent) {
        playerInventoryMap.remove(event.player.uniqueId)
    }
}
