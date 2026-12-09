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
package me.purpurcof.modularvanish.api

enum class Permissions(val value: String, val default: PermissionDefaults = PermissionDefaults.FALSE) {
    VANISH("vanish.use", PermissionDefaults.ADMIN),
    VANISH_OTHERS("commands.vanish.others"),
    VANISH_ON_JOIN("action.vanish.onjoin"),
    FEATURE_PLAYER_TOGGLE("commands.feature.toggleplayer.other"),
    INVULNERABLE("action.vanish.invulnerable"),
    FLY_KEEP_AFTER_REAPPEAR("action.vanish.fly.keep_after_reappear", PermissionDefaults.TRUE),
    FLY("action.vanish.fly", PermissionDefaults.ADMIN);

    fun permission(): String {
        return "${Platform.get().pluginName.lowercase()}.${value}"
    }
}

enum class PermissionDefaults {
    TRUE,
    FALSE,
    ADMIN,
    NOT_ADMIN,
}