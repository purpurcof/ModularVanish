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
package me.purpurcof.modularvanish.api.message

import com.charleskorn.kaml.YamlComment
import kotlinx.serialization.Serializable
import me.purpurcof.modularvanish.api.Platform
import me.purpurcof.modularvanish.api.storage.redis.RedisConfig
import me.purpurcof.modularvanish.api.storage.websocket.WebSocketConfig
import me.purpurcof.modularvanish.internal.core.configuration.Config
import java.io.File

@Serializable
class MessageConfig(
    @YamlComment("Configuration for Redis database")
    val threadCount: Int = 5,
    @YamlComment("Messaging transport. Available types: WEBSOCKET, REDIS")
    val type: MessagingTypes = MessagingTypes.WEBSOCKET,
    @YamlComment(
        "Shared secret used to sign inter-server messages and to authenticate WebSocket connections.",
        "Must be the same on every server. Leave empty to disable authentication.",
    )
    val signingSecret: String = "",
    val redis: RedisConfig = RedisConfig(),
    val webSocketConfig: WebSocketConfig = WebSocketConfig(),
    val categoryTypes: List<MessagingCategoryType> = MessagingCategoryTypes.entries,
) {

    fun save() {
        Config.save(File(Platform.get().rootDirectory, FILE_NAME), this)
    }

    companion object {
        private const val FILE_NAME = "message.yml"

        @Volatile
        private var config: MessageConfig = load(previous = null)

        @JvmStatic
        fun get(): MessageConfig = config

        @JvmStatic
        fun defaultConfig(): MessageConfig = MessageConfig().also { it.save() }

        @JvmStatic
        fun fromConfig(): MessageConfig? = Config.fromFile<MessageConfig>(File(Platform.get().rootDirectory, FILE_NAME))

        @JvmStatic
        fun reload() {
            config = load(previous = config)
        }

        /**
         * [fromConfig] returns null both when message.yml is missing and when it exists but cannot be
         * parsed. Only a missing file may be replaced by freshly written defaults. Defaults carry an
         * empty [signingSecret], so falling back to them after a typo would silently switch message
         * authentication off, and writing them would overwrite the file the user needs to fix.
         */
        private fun load(previous: MessageConfig?): MessageConfig {
            fromConfig()?.let { return it }
            if (!File(Platform.get().rootDirectory, FILE_NAME).exists()) return defaultConfig()
            Platform.get().logger.severe(
                if (previous != null) {
                    "$FILE_NAME could not be read; keeping the previous messaging configuration. Fix the file and reload."
                } else {
                    "$FILE_NAME could not be read; using built-in defaults WITHOUT message signing and without " +
                        "overwriting the file. Fix the file and reload."
                },
            )
            return previous ?: MessageConfig()
        }

        @JvmStatic
        fun set(config: MessageConfig) {
            this.config = config
        }
    }
}
