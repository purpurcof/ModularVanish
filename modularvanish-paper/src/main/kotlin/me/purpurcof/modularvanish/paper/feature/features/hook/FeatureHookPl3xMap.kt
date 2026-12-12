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
package me.purpurcof.modularvanish.paper.feature.features.hook

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import me.purpurcof.modularvanish.api.VanishAPI
import me.purpurcof.modularvanish.api.feature.RegisteredFeature
import me.purpurcof.modularvanish.paper.api.ModularVanishPaperAPI.Companion.cachedVanishUser
import me.purpurcof.modularvanish.paper.api.event.PaperUserUnVanishEvent
import me.purpurcof.modularvanish.paper.api.event.PaperUserVanishEvent
import me.purpurcof.modularvanish.paper.feature.HookFeature
import net.pl3x.map.core.Pl3xMap
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerJoinEvent

@RegisteredFeature
@Serializable
@SerialName("hook_pl3xmap")
class FeatureHookPl3xMap : HookFeature() {

    @Transient override val id = "hook_pl3xmap"
    override var enabled: Boolean = true
    override val plugin: String = "Pl3xMap"

    override fun enable() {
        if (hasPlugin()) {
            registerImpl(Pl3xMapHookImpl(this))
            (impl as? Pl3xMapHookImpl)?.hideAll()
        }
        super.enable()
    }

    override fun disable(reload: Boolean) {
        (impl as? Pl3xMapHookImpl)?.showAll()
        super.disable(reload)
    }
}

private class Pl3xMapHookImpl(val feature: FeatureHookPl3xMap) : Listener {

    @EventHandler
    private fun onVanish(event: PaperUserVanishEvent) {
        if (event.isCancelled) return
        val user = event.user
        if (!feature.isActive(user)) return
        Pl3xMap.api().playerRegistry.get(user.uniqueId)?.setHidden(true, false)
    }

    @EventHandler
    private fun onUnVanish(event: PaperUserUnVanishEvent) {
        if (event.isCancelled) return
        val user = event.user
        if (!feature.isActive(user)) return
        Pl3xMap.api().playerRegistry.get(user.uniqueId)?.setHidden(false, false)
    }

    @EventHandler(priority = EventPriority.MONITOR)
    private fun onJoin(event: PlayerJoinEvent) {
        val user = event.player.cachedVanishUser() ?: return
        if (!user.isVanished || !feature.isActive(user)) return
        Pl3xMap.api().playerRegistry.get(user.uniqueId)?.setHidden(true, false)
    }

    fun hideAll() {
        for (user in VanishAPI.get().getCacheService().getVanishUsers().getOnlineVanished()) {
            if (!feature.isActive(user)) continue
            Pl3xMap.api().playerRegistry.get(user.uniqueId)?.setHidden(true, false)
        }
    }

    fun showAll() {
        for (user in VanishAPI.get().getCacheService().getVanishUsers().getOnlineVanished()) {
            Pl3xMap.api().playerRegistry.get(user.uniqueId)?.setHidden(false, false)
        }
    }
}
