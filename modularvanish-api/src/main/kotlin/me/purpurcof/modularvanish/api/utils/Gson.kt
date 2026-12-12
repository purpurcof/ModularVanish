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
package me.purpurcof.modularvanish.api.utils

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import me.purpurcof.modularvanish.api.User
import me.purpurcof.modularvanish.api.VanishUser
import me.purpurcof.modularvanish.api.storage.serializers.gson.UUIDJsonAdapter
import java.util.UUID

object Gson {
    private val gson = GsonBuilder()
        .registerTypeAdapter(UUID::class.java, UUIDJsonAdapter())
        .registerTypeAdapter(User::class.java, User.JsonAdapter())
        .registerTypeAdapter(VanishUser::class.java, VanishUser.JsonAdapter())
        .setPrettyPrinting()
        .create()

    @JvmStatic
    fun get(): Gson = gson
}
