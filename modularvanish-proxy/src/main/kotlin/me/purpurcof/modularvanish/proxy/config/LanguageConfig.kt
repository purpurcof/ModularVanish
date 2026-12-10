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
package me.purpurcof.modularvanish.proxy.config

import kotlinx.serialization.Serializable
import me.purpurcof.modularvanish.api.Platform
import me.purpurcof.modularvanish.internal.core.configuration.Config
import java.io.File

public var language: LanguageConfig = LanguageConfig.fromConfig() ?: LanguageConfig.defaultConfig()

@Serializable
class LanguageConfig(
    val general: General = General(),
    val vanish: Vanish = Vanish(),
    val health: Health = Health(),
) {

    @Serializable
    data class General(
        val prefix: String = "<#67e8f9>ModularVanish</#67e8f9> <gray>|</gray> <yellow>",
        val reloaded: String = "<green>Plugin successfully reloaded. <red>Please note that some changes may require a server restart to take effect. Subsequent reloads may cause issues.",
        val playerNotFound: String = "<red>Player not found",
        val userNotFound: String = "<red>Couldn't get user data for player <gold><player></gold>",
        val haveToProvidePlayer: String = "<red>You have to provide a player.",
        val dontHavePermission: String = "<red>You don't have permission to do that.",
        val confirmUpdate: String = "<red>Execute update again to update the plugin.",
        val updating: String = "<gray>Updating the plugin... please wait.",
        val updated: String = "<green>Plugin has been successfully updated to version <gold><version></gold>. make sure to restart the server to prevent unexpected behaviour.",
        val proxyUpdateWarning: String = "<red>Please note that this update could impact your proxy server. Be sure to update your proxy server separately to ensure compatibility.",
        val updateFailed: String = "<red>Failed to update the plugin. Please try again later.",
    )

    @Serializable
    data class Vanish(
        val placeholderPrefix: String = "&7[Vanished]&r ",
        val placeholderSuffix: String = " &r&7[Vanished]",
        val vanishToggle: String = "<gray>Successfully updated <aqua><player></aqua> vanish state to <state>",
        val cantChatWhileVanished: String = "<gray>You can't chat while you are vanished, add <gold><bold><char></bold></gold> at the beginning of your message to bypass this.",
    )

    @Serializable
    data class Health(
        val collecting: String = "<gray>Collecting health reports...",
        val noReports: String = "<red>No health reports were received. Make sure messaging is enabled and the other servers are connected.",
        val notFound: String = "<red>No health report found for <gold><server></gold>.",
        val summary: String = "<gray>- <gold><server></gold> <dark_gray>(</dark_gray><white><platform></white><dark_gray>)</dark_gray> <gray>players <white><online></white>, vanished <white><vanished></white>, features <white><features></white>, uptime <white><uptime></white>, response <white><response></white>",
        val report: String = "<gray>Server: <gold><server></gold>\n<gray>Platform: <white><platform></white> <dark_gray>|</dark_gray> <gray>Server version: <white><server-version></white> <dark_gray>|</dark_gray> <gray>Plugin: <white><plugin-version></white>\n<gray>Database: <white><database></white> <dark_gray>|</dark_gray> <gray>Messaging: <white><messaging></white> <dark_gray>|</dark_gray> <gray>Proxy mode: <white><proxy-mode></white>\n<gray>Players: <white><online></white> <dark_gray>|</dark_gray> <gray>Vanished: <white><vanished></white> <dark_gray>|</dark_gray> <gray>Features: <white><features></white>\n<gray>Uptime: <white><uptime></white> <dark_gray>|</dark_gray> <gray>Response: <white><response></white> <dark_gray>|</dark_gray> <gray>Reported: <white><reported></white>",
        val warningsHeader: String = "<gold>Detected <white><amount></white> possible configuration issue(s) in this network:",
        val warning: String = "<red>! <white><warning>",
    )

    @Serializable
    enum class Language(val id: String) {
        EN_US("en_US"),
    }

    fun save() {
        Config.save(File(languageDirectory, "${Settings.get().general.language}.yml"), this)
    }

    companion object {
        val languageDirectory = File(Platform.get().rootDirectory, "languages")

        @JvmStatic
        fun defaultConfig(): LanguageConfig = LanguageConfig().also { it.save() }

        @JvmStatic
        fun fromConfig(): LanguageConfig? = Config.fromFile<LanguageConfig>(File(languageDirectory, "${Settings.get().general.language}.yml"))
    }
}
