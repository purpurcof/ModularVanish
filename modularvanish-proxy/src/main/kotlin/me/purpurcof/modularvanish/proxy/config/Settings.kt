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

import me.purpurcof.modularvanish.api.Platform
import me.purpurcof.modularvanish.internal.core.configuration.Config
import kotlinx.serialization.Serializable
import com.charleskorn.kaml.YamlComment
import java.io.File
import java.util.UUID

@Serializable
class Settings(
    @YamlComment("Do NOT copy and paste the ModularVanish directory across multiple servers.",
    "The server-id is generated during the plugin's first startup.",
    "Duplicating this file could lead to synchronization issues.",
    "",
    "General settings for the plugin")
    val general: General = General(),
    @YamlComment("Command settings for the plugin")
    val command: Command = Command()
) {

    @Serializable
    data class General(
        @YamlComment("Unique server identifier. doesn't do anything special yet.")
        val serverId: String = "${Platform.get().id}-${UUID.randomUUID()}",
        @YamlComment("Language name",
        "Note: By default, it only includes the `en_US` language.",
        "However, you can create and add your own custom languages.")
        val language: String = LanguageConfig.Language.EN_US.id,
        @YamlComment("Weather to purge online history of users on startup.")
        val purgeOnlineHistoryOnStartup: Boolean = true,
        val purgeUsersOnStartup: Boolean = true,
        @YamlComment("Cache update period in milliseconds. low values may cause performance issues.")
        val cacheUpdatePeriodMillis: Long = 300,
        @YamlComment("Basic cache update period in milliseconds. low values may cause performance issues.")
        val basicCacheUpdatePeriodMillis: Long = 5000,
        @YamlComment("Whether to include prefix in messages, can be found in the language file.")
        val includePrefixInMessages: Boolean = true,
    )

    @Serializable
    data class Command(
        @YamlComment("Name of the main command")
        val name: String = "modularvanishproxy",
        @YamlComment("Aliases for the main command")
        val aliases: List<String> = listOf(
            "vp",
            "vanishp",
            "svp"
        )
    )

    fun save() {
        Config.save(settingsFile, this)
    }

    companion object {
        private const val FILE_NAME = "settings.yml"

        val settingsFile = File(Platform.get().rootDirectory, FILE_NAME)
        var config = fromConfig() ?: defaultConfig()

        @JvmStatic
        fun defaultConfig(): Settings {
            return Settings().also { it.save() }
        }

        @JvmStatic
        fun fromConfig(): Settings? {
            return Config.fromFile<Settings>(settingsFile)
        }

        @JvmStatic
        fun reload() {
            config = fromConfig() ?: defaultConfig()
        }

        @JvmStatic
        fun get(): Settings {
            return config
        }
    }
}