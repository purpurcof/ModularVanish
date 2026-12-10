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
package me.purpurcof.modularvanish.velocity.feature.features.prevent

import com.charleskorn.kaml.YamlComment
import com.velocitypowered.api.event.PostOrder
import com.velocitypowered.api.event.Subscribe
import com.velocitypowered.api.event.player.PlayerChatEvent
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import me.purpurcof.modularvanish.api.feature.Configurable
import me.purpurcof.modularvanish.api.feature.RegisteredFeature
import me.purpurcof.modularvanish.api.feature.category.FeatureCategories
import me.purpurcof.modularvanish.proxy.config.language
import me.purpurcof.modularvanish.velocity.api.ModularVanishVelocityAPI.Companion.getCachedOrCreateVanishUser
import me.purpurcof.modularvanish.velocity.api.ModularVanishVelocityAPI.Companion.getOrCreateUser
import me.purpurcof.modularvanish.velocity.feature.ListenedFeature
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder

@RegisteredFeature
@Serializable
@SerialName("prevent_chat")
class FeaturePreventChat(
    @YamlComment("The character that vanished players can use to bypass the chat prevention.")
    @Configurable val bypassChar: String = "!",
) : ListenedFeature() {

    @Transient override val id = "prevent_chat"
    override val category = FeatureCategories.PREVENTION
    override var enabled: Boolean = false

    @Subscribe(order = PostOrder.LAST)
    fun onPlayerChat(event: PlayerChatEvent) {
        val player = event.player
        val user = player.getCachedOrCreateVanishUser()
        if (!isActive(user)) return
        if (!user.isVanished) return

        val message = event.message
        if (message.startsWith(bypassChar)) {
            event.result = PlayerChatEvent.ChatResult.message(message.removePrefix(bypassChar))
        } else {
            user.sendMessage(language.vanish.cantChatWhileVanished, Placeholder.unparsed("char", bypassChar))
            event.result = PlayerChatEvent.ChatResult.denied()
        }
    }
}
