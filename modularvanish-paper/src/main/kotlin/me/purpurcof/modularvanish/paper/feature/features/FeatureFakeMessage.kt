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
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import me.purpurcof.modularvanish.api.Permissions
import me.purpurcof.modularvanish.api.feature.Configurable
import me.purpurcof.modularvanish.api.feature.RegisteredFeature
import me.purpurcof.modularvanish.internal.paper.hook.PlaceholderAPIHook
import me.purpurcof.modularvanish.internal.paper.onlinePlayers
import me.purpurcof.modularvanish.paper.api.ModularVanishPaperAPI.Companion.cachedVanishUser
import me.purpurcof.modularvanish.paper.api.event.PaperUserUnVanishEvent
import me.purpurcof.modularvanish.paper.api.event.PaperUserVanishEvent
import me.purpurcof.modularvanish.paper.feature.ListenedFeature
import me.purpurcof.modularvanish.paper.utils.PlayerUtils.sendRawComponent
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerQuitEvent

@RegisteredFeature
@Serializable
@SerialName("fake_message")
class FeatureFakeMessage(
    @YamlComment("Whether to send a fake join message when a player vanishes")
    @Configurable val sendFakeJoinMessage: Boolean = false,
    @YamlComment("The message to send when a player vanishes")
    @Configurable val sendFakeQuitMessage: Boolean = false,
    @YamlComment(
        "The message to send when a player vanishes",
        "",
        "Note: All PlaceholderAPI placeholders are supported",
        "Internal Placeholders:",
        "- <player> - the vanished player's name",
    )
    @Configurable val fakeJoinMessage: String = "<yellow><player> joined the game",
    @YamlComment(
        "The message to send when a player vanishes",
        "",
        "Note: All PlaceholderAPI placeholders are supported",
        "Internal Placeholders:",
        "- <player> - the vanished player's name",
    )
    @Configurable val fakeQuitMessage: String = "<yellow><player> left the game",
    @YamlComment("Whether to use the legacy formatter for the fake messages (NOT RECOMMENDED)")
    @Configurable val useLegacyFormatter: Boolean = false,
    @YamlComment("Whether to disable the join message if the player is vanished")
    @Configurable val disableJoinMessageIfVanished: Boolean = true,
    @YamlComment("Whether to disable the quit message if the player is vanished")
    @Configurable val disableQuitMessageIfVanished: Boolean = true,
) : ListenedFeature() {

    @Transient override val id = "fake_message"
    override var enabled: Boolean = true

    @EventHandler(priority = EventPriority.LOWEST)
    private fun onJoin(event: PlayerJoinEvent) {
        val user = event.player.cachedVanishUser() ?: return
        if (!isActive(user)) return
        if (!user.isVanished && !user.hasPermission(Permissions.VANISH_ON_JOIN)) return
        if (disableJoinMessageIfVanished) {
            event.joinMessage = null
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    private fun onQuit(event: PlayerQuitEvent) {
        val user = event.player.cachedVanishUser() ?: return
        if (!isActive(user)) return
        if (!user.isVanished) return
        if (disableQuitMessageIfVanished) {
            event.quitMessage = null
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    private fun onJoinLast(event: PlayerJoinEvent) {
        val user = event.player.cachedVanishUser() ?: return
        if (!isActive(user)) return
        if (!user.isVanished && !user.hasPermission(Permissions.VANISH_ON_JOIN)) return
        if (disableJoinMessageIfVanished) {
            event.joinMessage = null
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    private fun onQuitLast(event: PlayerQuitEvent) {
        val user = event.player.cachedVanishUser() ?: return
        if (!isActive(user)) return
        if (!user.isVanished) return
        if (disableQuitMessageIfVanished) {
            event.quitMessage = null
        }
    }

    @EventHandler
    private fun onVanish(event: PaperUserVanishEvent) {
        if (event.isCancelled) return
        val user = event.user
        if (!isActive(user)) return
        if (!event.options.sendMessage) return
        if (sendFakeQuitMessage && !event.options.isOnJoin && !event.options.isOnQuit) {
            for (player in onlinePlayers) {
                if (useLegacyFormatter) {
                    player.sendMessage(
                        LegacyComponentSerializer.legacyAmpersand().deserialize(
                            PlaceholderAPIHook.injectPlaceholders(user.offlinePlayer(), fakeQuitMessage)
                                .replace("<player>", user.username),
                        ),
                    )
                } else {
                    player.sendRawComponent(PlaceholderAPIHook.injectPlaceholders(user.offlinePlayer(), fakeQuitMessage), Placeholder.unparsed("player", user.username))
                }
            }
        }
    }

    @EventHandler
    private fun onUnVanish(event: PaperUserUnVanishEvent) {
        if (event.isCancelled) return
        val user = event.user
        if (!event.options.sendMessage) return
        if (!isActive(user)) return
        if (sendFakeJoinMessage && !event.options.isOnJoin && !event.options.isOnQuit) {
            for (player in onlinePlayers) {
                if (useLegacyFormatter) {
                    player.sendMessage(
                        LegacyComponentSerializer.legacyAmpersand().deserialize(
                            PlaceholderAPIHook.injectPlaceholders(user.offlinePlayer(), fakeJoinMessage)
                                .replace("<player>", user.username),
                        ),
                    )
                } else {
                    player.sendRawComponent(PlaceholderAPIHook.injectPlaceholders(user.offlinePlayer(), fakeJoinMessage), Placeholder.unparsed("player", user.username))
                }
            }
        }
    }
}
