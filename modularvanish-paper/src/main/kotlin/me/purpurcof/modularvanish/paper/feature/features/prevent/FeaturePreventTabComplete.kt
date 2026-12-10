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

import com.charleskorn.kaml.YamlComment
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import me.purpurcof.modularvanish.api.Permissions
import me.purpurcof.modularvanish.api.VanishAPI
import me.purpurcof.modularvanish.api.VanishUser
import me.purpurcof.modularvanish.api.feature.Configurable
import me.purpurcof.modularvanish.api.feature.RegisteredFeature
import me.purpurcof.modularvanish.api.feature.category.FeatureCategories
import me.purpurcof.modularvanish.paper.api.ModularVanishPaperAPI.Companion.getCachedOrCreateVanishUser
import me.purpurcof.modularvanish.paper.feature.ListenedFeature
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.server.TabCompleteEvent

@RegisteredFeature
@Serializable
@SerialName("prevent_tab_complete")
class FeaturePreventTabComplete(
    @YamlComment("Whether to keep vanished player in tab completion if the player that is getting the suggestion has a higher level of vanish.")
    @Configurable val checkVanishLevel: Boolean = false,
) : ListenedFeature() {

    @Transient override val id = "prevent_tab_complete"
    override var enabled: Boolean = true

    @Transient override val category: FeatureCategories = FeatureCategories.PREVENTION

    @EventHandler(priority = EventPriority.HIGHEST)
    private fun onTabComplete(event: TabCompleteEvent) {
        val player = event.sender as? Player ?: return
        val user = player.getCachedOrCreateVanishUser()
        if (!isActive(user)) return
        val vanishedUsers = VanishAPI.get().getCacheService().getVanishUsers().getVanished()
        val completions = event.completions.toMutableSet()
        if (!user.hasPermission(Permissions.VANISH) || !checkVanishLevel) {
            event.completions = completions
                .filter { completion -> !vanishedUsers.map(VanishUser::username).contains(completion) }
            return
        }

        event.completions = completions.filter { completion ->
            !vanishedUsers
                .filter { vanishedUser -> vanishedUser.vanishLevel > user.vanishLevel }
                .map(VanishUser::username).contains(completion)
        }
    }
}
