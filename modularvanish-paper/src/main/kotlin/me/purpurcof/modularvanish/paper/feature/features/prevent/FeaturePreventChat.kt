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
import io.papermc.paper.event.player.AsyncChatEvent
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import me.purpurcof.modularvanish.api.feature.Configurable
import me.purpurcof.modularvanish.api.feature.RegisteredFeature
import me.purpurcof.modularvanish.api.feature.category.FeatureCategories
import me.purpurcof.modularvanish.internal.paper.PaperRuntime
import me.purpurcof.modularvanish.internal.paper.plugin
import me.purpurcof.modularvanish.paper.api.ModularVanishPaperAPI.Companion.cachedVanishUser
import me.purpurcof.modularvanish.paper.config.language
import me.purpurcof.modularvanish.paper.feature.ListenedFeature
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.bukkit.Bukkit
import org.bukkit.event.Event
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener

@RegisteredFeature
@Serializable
@SerialName("prevent_chat")
class FeaturePreventChat(
    @YamlComment("The character that vanished players can use to bypass the chat prevention.")
    @Configurable val bypassChar: String = "!",
    @YamlComment("Requires server restart to apply.")
    val priority: EventPriority = EventPriority.HIGH,
) : ListenedFeature() {

    @Transient override val id = "prevent_chat"
    override var enabled: Boolean = true

    @Transient override val category: FeatureCategories = FeatureCategories.PREVENTION

    override fun enable() {
        Bukkit.getPluginManager().registerEvent(
            AsyncChatEvent::class.java,
            this,
            priority,
            { listener: Listener, event: Event ->
                if (event !is AsyncChatEvent) return@registerEvent
                if (event.isCancelled) return@registerEvent
                val user = event.player.cachedVanishUser() ?: return@registerEvent
                if (!isActive(user)) return@registerEvent
                if (!user.isVanished) return@registerEvent
                val message = PlainTextComponentSerializer.plainText().serialize(event.message())
                if (bypassChar.isNotEmpty() && message.startsWith(bypassChar)) {
                    event.message(Component.text(message.removePrefix(bypassChar)))
                } else {
                    user.sendMessage(language.vanish.cantChatWhileVanished, Placeholder.unparsed("char", bypassChar))
                    event.isCancelled = true
                }
            },
            plugin,
            false,
        )
        super.enable()
    }

    override fun disable(reload: Boolean) {
        PaperRuntime.unregisterListener(this)
        super.disable(reload)
    }
}
