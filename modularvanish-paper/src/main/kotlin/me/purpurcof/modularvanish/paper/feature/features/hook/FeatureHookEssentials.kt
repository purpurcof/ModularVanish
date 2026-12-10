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

import com.charleskorn.kaml.YamlComment
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import me.purpurcof.modularvanish.api.feature.Configurable
import me.purpurcof.modularvanish.api.feature.RegisteredFeature
import me.purpurcof.modularvanish.internal.paper.registerListener
import me.purpurcof.modularvanish.paper.api.ModularVanishPaperAPI.Companion.cachedVanishUser
import me.purpurcof.modularvanish.paper.feature.HookFeature
import net.ess3.api.events.AfkStatusChangeEvent
import net.ess3.api.events.PrivateMessagePreSendEvent
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import java.util.*

@RegisteredFeature
@Serializable
@SerialName("hook_essentials")
class FeatureHookEssentials(
    @YamlComment("Prevent Essentials from changing the AFK status of vanished players")
    @Configurable val preventAfkStatusChange: Boolean = true,
    @YamlComment("Prevent players to send private messages to vanished players using Essentials")
    @Configurable val preventPrivateMessage: Boolean = true,
) : HookFeature() {

    @Transient override val id = "hook_essentials"
    override var enabled: Boolean = true
    override val plugin: String = "Essentials"

    override fun enable() {
        if (hasPlugin()) {
            EssentialsHookImpl(this)
        }
        super.enable()
    }
}

private class EssentialsHookImpl(val feature: FeatureHookEssentials) : Listener {

    val lastAfkValue = mutableMapOf<UUID, Boolean>()

    init {
        registerListener(this)
    }

    @EventHandler
    private fun preventAfkStatusChange(event: AfkStatusChangeEvent) {
        if (!feature.preventAfkStatusChange) return
        val user = event.affected.uuid?.cachedVanishUser() ?: return
        if (!feature.isActive(user)) return
        if (!user.isVanished) return
        event.isCancelled = true
    }

    @EventHandler
    private fun preventPrivateMessage(event: PrivateMessagePreSendEvent) {
        if (!feature.preventPrivateMessage) return
        val user = event.recipient.uuid?.cachedVanishUser() ?: return
        if (!feature.isActive(user)) return
        if (user.isVanished) {
            event.sender.sendMessage(com.earth2me.essentials.I18n.tlLiteral("errorWithMessage", com.earth2me.essentials.I18n.tlLiteral("playerNotFound")))
            event.isCancelled = true
        }
    }
}
