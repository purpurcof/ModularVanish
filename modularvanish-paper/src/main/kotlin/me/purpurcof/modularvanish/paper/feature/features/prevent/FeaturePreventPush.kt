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
import me.purpurcof.modularvanish.api.feature.RegisteredFeature
import me.purpurcof.modularvanish.api.feature.category.FeatureCategories
import me.purpurcof.modularvanish.internal.paper.PaperRuntime
import me.purpurcof.modularvanish.internal.paper.hasPlugin
import me.purpurcof.modularvanish.internal.paper.onlinePlayers
import me.purpurcof.modularvanish.paper.api.event.PaperUserUnVanishEvent
import me.purpurcof.modularvanish.paper.api.event.PaperUserVanishEvent
import me.purpurcof.modularvanish.paper.feature.ListenedFeature
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.scoreboard.Team

@RegisteredFeature
@Serializable
@SerialName("prevent_push")
class FeaturePreventPush : ListenedFeature() {

    @Transient override val id = "prevent_push"

    @YamlComment("This feature might cause compatibility issues with eGlow plugin. If you use eGlow, disable this feature.")
    override var enabled: Boolean = false

    @Transient override val category: FeatureCategories = FeatureCategories.PREVENTION

    @EventHandler
    private fun onVanish(event: PaperUserVanishEvent) {
        if (event.isCancelled) return
        val user = event.user
        if (!isActive(user)) return
        val player = user.player() ?: return

        if (hasPlugin("eGlow")) {
            PaperRuntime.warn("tried to register vanished team for user ${user.username} but $id feature is not compatible with eGlow. disable $id feature to remove the warning.")
            return
        }

        var team = player.scoreboard.getTeam("Vanished")
        if (team == null) {
            team = player.scoreboard.registerNewTeam("Vanished")
        }
        team.setOption(Team.Option.COLLISION_RULE, Team.OptionStatus.NEVER)
        team.addEntry(player.name)
    }

    @EventHandler
    private fun onUnVanish(event: PaperUserUnVanishEvent) {
        if (event.isCancelled) return
        val player = event.user.player() ?: return
        // Cleanup must not depend on isActive(): disabling the feature (or the
        // per-user toggle) used to leave the player in the Vanished team forever.
        if (hasPlugin("eGlow")) {
            PaperRuntime.warn("tried to remove vanished team for user ${event.user.username} but $id feature is not compatible with eGlow. disable $id feature to remove the warning.")
            return
        }
        removeFromVanishedTeam(player)
    }

    override fun disable(reload: Boolean) {
        for (player in onlinePlayers) {
            removeFromVanishedTeam(player)
        }
        super.disable(reload)
    }

    private fun removeFromVanishedTeam(player: Player) {
        // Removing an entry that is not on the Vanished team throws IllegalStateException.
        val team = player.scoreboard.getEntryTeam(player.name) ?: return
        if (team.name != "Vanished") return
        team.removeEntry(player.name)
    }
}
