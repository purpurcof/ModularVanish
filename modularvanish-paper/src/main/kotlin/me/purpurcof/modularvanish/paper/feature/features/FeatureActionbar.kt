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

import com.charleskorn.kaml.YamlComment
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import me.purpurcof.modularvanish.api.VanishAPI
import me.purpurcof.modularvanish.api.feature.Configurable
import me.purpurcof.modularvanish.api.feature.RegisteredFeature
import me.purpurcof.modularvanish.internal.paper.PaperRuntime
import me.purpurcof.modularvanish.internal.paper.launch
import me.purpurcof.modularvanish.paper.api.PaperVanishUser.Companion.bukkitAdapt
import me.purpurcof.modularvanish.paper.api.event.PaperUserUnVanishEvent
import me.purpurcof.modularvanish.paper.api.event.PaperUserVanishEvent
import me.purpurcof.modularvanish.paper.feature.ListenedFeature
import org.bukkit.event.EventHandler

@RegisteredFeature
@Serializable
@SerialName("actionbar")
class FeatureActionbar(
    @YamlComment("The content of the actionbar message.")
    @Configurable val content: String = "<gray>You are currently vanished!",
    @YamlComment("The delay before the actionbar message is sent. doesn't really matter.")
    @Configurable val delayMillis: Long = 1000,
    @YamlComment("The period between each actionbar message. values higher than 2000 will make it not always visible.")
    @Configurable val periodMillis: Long = 1000,
) : ListenedFeature() {

    @Transient override val id = "actionbar"
    override var enabled: Boolean = true

    @EventHandler
    private fun onVanish(event: PaperUserVanishEvent) {
        if (event.isCancelled) return
        val user = event.user
        if (!isActive(user)) return
        user.sendActionbar(content)
    }

    @EventHandler
    private fun onUnVanish(event: PaperUserUnVanishEvent) {
        if (event.isCancelled) return
        val user = event.user
        if (!isActive(user)) return
        user.sendActionbar("")
    }

    override fun enable() {
        launch {
            delay(delayMillis)
            while (PaperRuntime.plugin().isEnabled && enabled && isActive) {
                for (user in VanishAPI.get().getCacheService().getVanishUsers().getOnlineVanished()) {
                    val vanishUser = user.bukkitAdapt()
                    if (!isActive(vanishUser)) continue
                    vanishUser.sendActionbar(content)
                }
                delay(periodMillis)
            }
        }
        super.enable()
    }
}
