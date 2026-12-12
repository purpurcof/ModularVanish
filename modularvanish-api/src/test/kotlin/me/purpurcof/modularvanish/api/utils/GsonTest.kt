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

import me.purpurcof.modularvanish.api.User
import me.purpurcof.modularvanish.api.VanishOptions
import me.purpurcof.modularvanish.api.VanishUser
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.util.UUID

class GsonTest {

    @Test
    fun `round trips a user through its interface`() {
        val user = User.Generic(UUID.randomUUID(), "Steve", true, "survival")

        val decoded = Gson.get().fromJson(Gson.get().toJson(user), User::class.java)

        assertEquals(user, decoded)
    }

    @Test
    fun `round trips a vanish user through its interface`() {
        val user = VanishUser.Generic(
            uniqueId = UUID.randomUUID(),
            username = "Alex",
            serverId = "survival",
            isVanished = true,
            isOnline = true,
            vanishLevel = 5,
            currentOptions = VanishOptions.defaultOptions().apply { sendMessage = false },
        )

        val decoded = Gson.get().fromJson(Gson.get().toJson(user), VanishUser::class.java)

        assertEquals(user, decoded)
    }
}
