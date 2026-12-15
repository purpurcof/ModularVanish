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

import com.destroystokyo.paper.event.server.PaperServerListPingEvent
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import me.purpurcof.modularvanish.api.VanishAPI
import me.purpurcof.modularvanish.api.feature.RegisteredFeature
import me.purpurcof.modularvanish.api.feature.category.FeatureCategories
import me.purpurcof.modularvanish.paper.api.PaperVanishUser.Companion.bukkitAdapt
import me.purpurcof.modularvanish.paper.feature.ListenedFeature
import org.bukkit.event.EventHandler
import java.util.UUID

@RegisteredFeature
@Serializable
@SerialName("prevent_server_ping")
class FeaturePreventServerPing : ListenedFeature() {

    @Transient override val id = "prevent_server_ping"
    override var enabled: Boolean = true

    @Transient override val category: FeatureCategories = FeatureCategories.PREVENTION

    @EventHandler
    private fun onPing(event: PaperServerListPingEvent) {
        if (!isActive()) return
        val removeListed = event.listedPlayers.isNotEmpty()
        val vanishedIds = if (removeListed) HashSet<UUID>() else null
        var vanishedOnline = 0
        for (user in VanishAPI.get().getCacheService().getVanishUsers().values) {
            if (!user.isVanished) continue
            if (user.bukkitAdapt().player() == null) continue
            vanishedOnline++
            if (vanishedIds != null) vanishedIds.add(user.uniqueId)
        }
        event.numPlayers -= vanishedOnline
        if (vanishedIds != null) {
            event.listedPlayers.removeIf { profile -> profile.id in vanishedIds }
        }
    }
}
