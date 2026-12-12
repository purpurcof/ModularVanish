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

import io.github.miniplaceholders.api.Expansion
import io.github.miniplaceholders.api.utils.Tags
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import me.purpurcof.modularvanish.api.VanishAPI
import me.purpurcof.modularvanish.api.feature.RegisteredFeature
import me.purpurcof.modularvanish.internal.paper.onlinePlayers
import me.purpurcof.modularvanish.internal.paper.utils.AdventureUtils.component
import me.purpurcof.modularvanish.paper.api.ModularVanishPaperAPI.Companion.cachedVanishUser
import me.purpurcof.modularvanish.paper.config.Settings
import me.purpurcof.modularvanish.paper.config.language
import me.purpurcof.modularvanish.paper.feature.HookFeature
import net.kyori.adventure.text.minimessage.tag.Tag
import org.bukkit.entity.Player

@RegisteredFeature
@Serializable
@SerialName("hook_miniplaceholders")
class FeatureHookMiniPlaceholders : HookFeature() {

    @Transient override val id = "hook_miniplaceholders"
    override var enabled: Boolean = true
    override val plugin: String = "MiniPlaceholders"

    @Transient private var expansion: MiniPlaceholdersHookImpl? = null

    override fun enable() {
        if (hasPlugin()) {
            val expansion = expansion ?: MiniPlaceholdersHookImpl(this).also { this.expansion = it }
            expansion.register()
        }
        super.enable()
    }

    override fun disable(reload: Boolean) {
        if (hasPlugin()) {
            expansion?.unregister()
            expansion = null
        }
        super.disable(reload)
    }
}

private class MiniPlaceholdersHookImpl(val feature: FeatureHookMiniPlaceholders) {
    val builder = Expansion.builder("modularvanish")

    fun register() {
        unregister()

        builder.audiencePlaceholder("vanished") { audience, queue, context ->
            val player = audience as? Player ?: return@audiencePlaceholder Tags.EMPTY_TAG
            return@audiencePlaceholder Tag.selfClosingInserting((if (player.cachedVanishUser()?.isVanished == true) "true" else "false").component())
        }

        builder.audiencePlaceholder("level") { audience, queue, context ->
            val player = audience as? Player ?: return@audiencePlaceholder Tag.selfClosingInserting("0".component())
            return@audiencePlaceholder Tag.selfClosingInserting((player.cachedVanishUser()?.vanishLevel?.toString() ?: "0").component())
        }

        builder.globalPlaceholder("count") { queue, context ->
            Tag.selfClosingInserting(VanishAPI.get().getCacheService().getVanishUsers().values.filter { it.isVanished && it.isOnline }.size.toString().component())
        }

        builder.audiencePlaceholder("vanish_prefix") { audience, queue, context ->
            Tag.selfClosingInserting((if ((audience as? Player)?.cachedVanishUser()?.isVanished == true) language.vanish.placeholderPrefix else "").component())
        }

        builder.audiencePlaceholder("vanish_suffix") { audience, queue, context ->
            Tag.selfClosingInserting((if ((audience as? Player)?.cachedVanishUser()?.isVanished == true) language.vanish.placeholderSuffix else "").component())
        }

        builder.globalPlaceholder("online") { queue, context ->
            if (!queue.hasNext()) {
                return@globalPlaceholder Tags.EMPTY_TAG
            }

            val vanishedOnlineUsers = VanishAPI.get().getCacheService().getVanishUsers().values.filter { user -> user.isVanished && user.isOnline }
            val serverName = queue.pop().value()

            val result = when (serverName) {
                "here" -> {
                    onlinePlayers.filter { onlinePlayer -> !vanishedOnlineUsers.map { vanishedOnlineUser -> vanishedOnlineUser.username }.contains(onlinePlayer.name) }.size.toString()
                }

                "total" -> {
                    if (!Settings.get().general.proxyMode) {
                        "PROXY_MODE IS NOT ENABLED!"
                    } else {
                        VanishAPI.get().getCacheService().getUsers().values.filter { !vanishedOnlineUsers.map { vanishUser -> vanishUser.username }.contains(it.username) }.size.toString()
                    }
                }

                else -> {
                    if (!Settings.get().general.proxyMode) {
                        "PROXY_MODE IS NOT ENABLED!"
                    } else {
                        VanishAPI.get().getCacheService().getUsers().values.filter { it.serverId == serverName && !vanishedOnlineUsers.map { vanishUser -> vanishUser.username }.contains(it.username) }.size.toString()
                    }
                }
            }

            Tag.selfClosingInserting(result.component())
        }

        builder.build().register()
    }

    fun unregister() {
        val expansion = builder.build()
        if (expansion.registered()) {
            expansion.unregister()
        }
    }
}
