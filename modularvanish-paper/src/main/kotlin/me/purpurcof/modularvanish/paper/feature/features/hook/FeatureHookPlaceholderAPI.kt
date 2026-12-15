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
import me.clip.placeholderapi.expansion.PlaceholderExpansion
import me.purpurcof.modularvanish.api.VanishAPI
import me.purpurcof.modularvanish.api.feature.Configurable
import me.purpurcof.modularvanish.api.feature.RegisteredFeature
import me.purpurcof.modularvanish.internal.paper.PaperRuntime
import me.purpurcof.modularvanish.internal.paper.hook.PlaceholderAPIHook
import me.purpurcof.modularvanish.internal.paper.onlinePlayers
import me.purpurcof.modularvanish.paper.api.ModularVanishPaperAPI.Companion.cachedVanishUser
import me.purpurcof.modularvanish.paper.config.language
import me.purpurcof.modularvanish.paper.feature.HookFeature
import org.bukkit.OfflinePlayer

@RegisteredFeature
@Serializable
@SerialName("hook_placeholderapi")
class FeatureHookPlaceholderAPI(
    @YamlComment(
        "Inject placeholders into PlaceholderAPI",
        "Available placeholders:",
        "- %modularvanish_vanished% - Returns true if the player is vanished",
        "- %modularvanish_level% - Returns the vanish level of the player",
        "- %modularvanish_count% - Returns the count of vanished players",
        "- %modularvanish_online_here% - Returns the count of online players that are not vanished",
        "- %modularvanish_online_total% - Returns the count of online players that are not vanished in the total network",
        "- %modularvanish_online_<server_id>% - Returns the count of online players that are not vanished in the specified server",
    )
    @Configurable val injectPlaceholders: Boolean = true,
) : HookFeature() {

    @Transient override val id = "hook_placeholderapi"
    override var enabled: Boolean = true
    override val plugin: String = "PlaceholderAPI"

    @Transient private var hook: Any? = null

    override fun enable() {
        if (hasPlugin()) {
            var hook = hook as? HookPlaceholderAPI?
            if (hook == null || !hook.isRegistered) {
                hook = HookPlaceholderAPI()
                hook.register()
                this.hook = hook
            }
            if (injectPlaceholders) {
                PlaceholderAPIHook.injectComponent(true)
            }
        }
        super.enable()
    }

    override fun disable(reload: Boolean) {
        if (hasPlugin()) {
            val hook = this.hook as? HookPlaceholderAPI?
            if (hook?.isRegistered == true) {
                hook.unregister()
            }
            PlaceholderAPIHook.injectComponent(false)
        }
        super.disable(reload)
    }
}

private class HookPlaceholderAPI : PlaceholderExpansion() {

    override fun getIdentifier(): String = PaperRuntime.plugin().pluginMeta.name.lowercase()

    override fun getAuthor(): String = PaperRuntime.plugin().pluginMeta.authors.joinToString(", ")

    override fun getVersion(): String = PaperRuntime.plugin().pluginMeta.version

    override fun persist(): Boolean = true

    override fun canRegister(): Boolean = true

    override fun onRequest(player: OfflinePlayer?, params: String): String? {
        if (params.equals("vanished", true)) {
            if (player == null) return "false"
            return if (VanishAPI.get().getCacheService().getVanishUsers().values.any { it.isVanished && it.username == player.name }) "true" else "false"
        }

        if (params.equals("level", true)) {
            if (player == null) return "0"
            return player.cachedVanishUser()?.vanishLevel?.toString() ?: "0"
        }

        if (params.equals("count", true)) {
            return VanishAPI.get().getCacheService().getVanishUsers().values.count { user -> user.isVanished && user.isOnline }.toString()
        }

        if (params.equals("vanish_prefix", true)) {
            if (player == null) return ""
            return if (player.cachedVanishUser()?.isVanished == true) language.vanish.placeholderPrefix else ""
        }

        if (params.equals("vanish_suffix", true)) {
            if (player == null) return ""
            return if (player.cachedVanishUser()?.isVanished == true) language.vanish.placeholderSuffix else ""
        }

        if (params.startsWith("online_")) {
            val type = params.removePrefix("online_")
            val cache = VanishAPI.get().getCacheService()
            val vanishedOnlineNames = cache.getVanishUsers().getOnlineVanished().mapTo(HashSet()) { it.username }

            return when {
                type.equals("here", true) ->
                    onlinePlayers.count { onlinePlayer -> onlinePlayer.name !in vanishedOnlineNames }.toString()

                type.equals("total", true) ->
                    cache.getUsers().values.count { it.isOnline && it.username !in vanishedOnlineNames }.toString()

                else ->
                    cache.getUsers().getByServer(type).count { it.isOnline && it.username !in vanishedOnlineNames }.toString()
            }
        }

        return null
    }
}
