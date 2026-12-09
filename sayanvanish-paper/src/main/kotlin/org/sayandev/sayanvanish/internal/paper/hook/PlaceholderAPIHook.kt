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
package org.sayandev.sayanvanish.internal.paper.hook

import me.clip.placeholderapi.PlaceholderAPI
import org.bukkit.OfflinePlayer
import org.sayandev.sayanvanish.internal.paper.hasPlugin
import org.sayandev.sayanvanish.internal.paper.plugin

object PlaceholderAPIHook {

    var injectComponent: Boolean = false
    var sendWarningIfNotInstalled: Boolean = false

    @JvmStatic
    fun injectComponent(): PlaceholderAPIHook {
        this.injectComponent = true
        return this
    }

    @JvmStatic
    fun injectComponent(injectComponent: Boolean): PlaceholderAPIHook {
        this.injectComponent = injectComponent
        return this
    }

    @JvmStatic
    fun sendWarningIfNotInstalled(): PlaceholderAPIHook {
        this.sendWarningIfNotInstalled = true
        return this
    }

    @JvmStatic
    fun sendWarningIfNotInstalled(sendWarningIfNotInstalled: Boolean): PlaceholderAPIHook {
        this.sendWarningIfNotInstalled = sendWarningIfNotInstalled
        return this
    }

    @JvmStatic
    fun injectPlaceholders(player: OfflinePlayer?, content: String): String {
        var finalContent = content
        if (injectComponent) {
            if (sendWarningIfNotInstalled && !hasPlugin("PlaceholderAPI")) {
                plugin.logger.warning("tried to parse placeholder for message `${content}` but PlaceholderAPI is not installed.")
            } else {
                finalContent = PlaceholderAPI.setPlaceholders(player, finalContent)
            }
        }
        return finalContent
    }

}