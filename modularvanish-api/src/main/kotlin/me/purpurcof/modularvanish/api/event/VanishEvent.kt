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
package me.purpurcof.modularvanish.api.event

import me.purpurcof.modularvanish.api.VanishOptions
import me.purpurcof.modularvanish.api.VanishUser

/**
 * A platform independent vanish state change.
 *
 * Events with [remote] set are received from another server through the messaging service.
 * They describe a state that has already been applied, so they cannot be cancelled.
 */
abstract class VanishEvent(
    val user: VanishUser,
    val options: VanishOptions,
    val remote: Boolean,
)

class UserVanishEvent(
    user: VanishUser,
    options: VanishOptions,
    remote: Boolean = false,
) : VanishEvent(user, options, remote)

class UserUnVanishEvent(
    user: VanishUser,
    options: VanishOptions,
    remote: Boolean = false,
) : VanishEvent(user, options, remote)
