/*
 * This file is part of SayanVanish, licensed under the GNU General Public License v3.0.
 *
 * Copyright (c) 2026 Sayan Development and contributors
 *
 * SayanVanish is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * SayanVanish is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package org.sayandev.sayanvanish.internal.velocity.command

import com.velocitypowered.api.proxy.ProxyServer
import dev.jorel.commandapi.CommandAPI
import dev.jorel.commandapi.CommandAPIVelocityConfig

object CommandApiLifecycle {

    private var loaded = false
    private var enabled = false

    @JvmStatic
    @Synchronized
    fun load(server: ProxyServer, plugin: Any, configure: (CommandAPIVelocityConfig.() -> Unit)? = null) {
        if (loaded) {
            return
        }

        val config = CommandAPIVelocityConfig(server, plugin)
            .silentLogs(true)

        configure?.invoke(config)

        CommandAPI.onLoad(config)
        loaded = true
        enabled = false
    }

    @JvmStatic
    @Synchronized
    fun enable() {
        if (!loaded || enabled) {
            return
        }

        CommandAPI.onEnable()
        enabled = true
    }

    @JvmStatic
    @Synchronized
    fun disable() {
        if (!loaded) {
            return
        }

        CommandAPI.onDisable()
        loaded = false
        enabled = false
    }
}
