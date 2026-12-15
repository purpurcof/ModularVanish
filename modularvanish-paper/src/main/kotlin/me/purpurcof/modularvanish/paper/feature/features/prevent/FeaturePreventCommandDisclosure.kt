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
import me.purpurcof.modularvanish.api.VanishAPI
import me.purpurcof.modularvanish.api.VanishUser
import me.purpurcof.modularvanish.api.feature.Configurable
import me.purpurcof.modularvanish.api.feature.RegisteredFeature
import me.purpurcof.modularvanish.api.feature.category.FeatureCategories
import me.purpurcof.modularvanish.paper.api.ModularVanishPaperAPI.Companion.cachedVanishUser
import me.purpurcof.modularvanish.paper.api.ModularVanishPaperAPI.Companion.getCachedOrCreateUser
import me.purpurcof.modularvanish.paper.api.event.PaperUserUnVanishEvent
import me.purpurcof.modularvanish.paper.feature.ListenedFeature
import org.bukkit.Bukkit
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.player.PlayerCommandPreprocessEvent
import org.bukkit.event.player.PlayerQuitEvent
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ThreadLocalRandom

@RegisteredFeature
@Serializable
@SerialName("prevent_command_disclosure")
class FeaturePreventCommandDisclosure(
    @YamlComment("Whether this feature is active. It is disabled by default because the filtering is heuristic.")
    @Configurable val active: Boolean = false,
    @YamlComment(
        "How the command list is used.",
        "- WHITELIST: only the listed commands are filtered. An empty list filters every command.",
        "- BLACKLIST: the listed commands are not filtered. An empty list filters every command.",
    )
    @Configurable val filterMode: FilterMode = FilterMode.BLACKLIST,
    @YamlComment("The commands affected by the filter mode. Only the command name is matched, without the leading slash.")
    @Configurable val commands: List<String> = emptyList(),
) : ListenedFeature() {

    @Transient override val id = "prevent_command_disclosure"
    override var enabled: Boolean = true

    @Transient override val category: FeatureCategories = FeatureCategories.PREVENTION

    @Transient private val fakeNames = ConcurrentHashMap<UUID, String>()

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    private fun onCommand(event: PlayerCommandPreprocessEvent) {
        if (!active) return
        val sender = event.player
        val senderUser = sender.cachedVanishUser()
        if (!isActive(senderUser ?: sender.getCachedOrCreateUser())) return
        if (!shouldFilter(commandName(event.message))) return

        var message = event.message
        var replaced = false
        for (vanishedUser in VanishAPI.get().getCacheService().getVanishUsers().getOnlineVanished()) {
            if (vanishedUser.username.length < 3) continue
            if (senderUser != null && senderUser.canSee(vanishedUser)) continue

            val pattern = Regex(
                "(?<![A-Za-z0-9_])${Regex.escape(vanishedUser.username)}(?![A-Za-z0-9_])",
                RegexOption.IGNORE_CASE,
            )
            if (!pattern.containsMatchIn(message)) continue

            message = pattern.replace(message, fakeName(vanishedUser))
            replaced = true
        }

        if (replaced) {
            event.message = message
        }
    }

    private fun commandName(message: String): String = message
        .removePrefix("/")
        .substringBefore(' ')
        .substringAfter(':')
        .lowercase()

    private fun shouldFilter(commandName: String): Boolean {
        if (commands.isEmpty()) return true
        val listed = commands.any { command ->
            command.removePrefix("/").substringAfter(':').lowercase() == commandName
        }
        return when (filterMode) {
            FilterMode.WHITELIST -> listed
            FilterMode.BLACKLIST -> !listed
        }
    }

    private fun fakeName(user: VanishUser): String = fakeNames.computeIfAbsent(user.uniqueId) {
        for (attempt in 0 until 100) {
            val candidate = randomName()
            if (isAvailable(candidate)) return@computeIfAbsent candidate
        }

        "Hidden" + user.uniqueId.toString().replace("-", "").take(9)
    }

    @EventHandler
    private fun onUnVanish(event: PaperUserUnVanishEvent) {
        if (event.isCancelled) return
        fakeNames.remove(event.user.uniqueId)
    }

    @EventHandler
    private fun onQuit(event: PlayerQuitEvent) {
        fakeNames.remove(event.player.uniqueId)
    }

    private fun randomName(): String {
        val random = ThreadLocalRandom.current()
        val letters = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ_"
        val characters = letters + "0123456789"
        val length = 8 + random.nextInt(9)
        return buildString {
            append(letters[random.nextInt(letters.length)])
            repeat(length - 1) {
                append(characters[random.nextInt(characters.length)])
            }
        }
    }

    private fun isAvailable(name: String): Boolean {
        if (Bukkit.getPlayerExact(name) != null) return false
        if (Bukkit.getOfflinePlayerIfCached(name) != null) return false
        return VanishAPI.get().getCacheService().getVanishUsers().values.none { user ->
            user.username.equals(name, ignoreCase = true)
        }
    }

    override fun disable(reload: Boolean) {
        fakeNames.clear()
        super.disable(reload)
    }

    @Serializable
    enum class FilterMode {
        WHITELIST,
        BLACKLIST,
    }
}
