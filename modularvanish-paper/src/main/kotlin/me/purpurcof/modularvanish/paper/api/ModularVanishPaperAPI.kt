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
package me.purpurcof.modularvanish.paper.api

import kotlinx.coroutines.Deferred
import me.purpurcof.modularvanish.api.User
import me.purpurcof.modularvanish.api.VanishAPI
import me.purpurcof.modularvanish.api.VanishUser
import org.bukkit.Bukkit
import org.bukkit.OfflinePlayer
import java.util.*

class ModularVanishPaperAPI {
    companion object {
        @JvmSynthetic
        suspend fun UUID.user(): Deferred<User?> = VanishAPI.get().getDatabase().getUser(this)

        @JvmSynthetic
        suspend fun UUID.getOrCreateUser(): User {
            val offlinePlayer = Bukkit.getOfflinePlayer(this)
            return VanishAPI.get().getDatabase().getUser(this).await() ?: PaperVanishUser(
                this,
                offlinePlayer.name ?: this.toString(),
            )
        }

        @JvmSynthetic
        suspend fun UUID.getOrAddUser(): User {
            val user = this.getOrCreateUser()
            VanishAPI.get().getDatabase().saveUser(user).await()
            VanishAPI.get().getCacheService().getUsers()[user.uniqueId] = user
            return user
        }

        @JvmSynthetic
        fun UUID.cachedUser(): User? = VanishAPI.get().getCacheService().getUsers().getUser(this)

        @JvmSynthetic
        fun UUID.getCachedOrCreateUser(): User = VanishAPI.get().getCacheService().getUsers().getUser(this) ?: PaperVanishUser(
            this,
            Bukkit.getOfflinePlayer(this).name ?: "N/A",
        )

        @JvmSynthetic
        suspend fun UUID.vanishUser(): Deferred<VanishUser?> = VanishAPI.get().getDatabase().getVanishUser(this)

        @JvmSynthetic
        suspend fun UUID.getOrCreateVanishUser(): VanishUser = VanishAPI.get().getDatabase().getVanishUser(this).await() ?: PaperVanishUser(
            this,
            Bukkit.getOfflinePlayer(this).name ?: "N/A",
        )

        @JvmSynthetic
        suspend fun UUID.getOrAddVanishUser(): VanishUser {
            val vanishUser = this.getOrCreateVanishUser()
            if (!VanishAPI.get().getCacheService().getVanishUsers().hasVanishUser(this)) {
                VanishAPI.get().getDatabase().saveVanishUser(vanishUser).await()
            }
            return vanishUser
        }

        @JvmSynthetic
        fun UUID.cachedVanishUser(): VanishUser? = VanishAPI.get().getCacheService().getVanishUsers().getVanishUser(this)

        @JvmSynthetic
        fun UUID.getCachedOrCreateVanishUser(): VanishUser = VanishAPI.get().getCacheService().getVanishUsers().getVanishUser(this) ?: PaperVanishUser(
            this,
            Bukkit.getOfflinePlayer(this).name ?: "N/A",
        )

        @JvmSynthetic
        suspend fun OfflinePlayer.user(): Deferred<User?> = this.uniqueId.user()

        @JvmSynthetic
        suspend fun OfflinePlayer.getOrCreateUser(): User = this.uniqueId.getOrCreateUser()

        @JvmSynthetic
        suspend fun OfflinePlayer.getOrAddUser(): User = this.uniqueId.getOrAddUser()

        @JvmSynthetic
        fun OfflinePlayer.cachedUser(): User? = this.uniqueId.cachedUser()

        @JvmSynthetic
        fun OfflinePlayer.getCachedOrCreateUser(): User = this.uniqueId.getCachedOrCreateUser()

        @JvmSynthetic
        suspend fun OfflinePlayer.vanishUser(): Deferred<VanishUser?> = this.uniqueId.vanishUser()

        @JvmSynthetic
        suspend fun OfflinePlayer.getOrCreateVanishUser(): VanishUser = this.uniqueId.getOrCreateVanishUser()

        @JvmSynthetic
        suspend fun OfflinePlayer.getOrAddVanishUser(): VanishUser = this.uniqueId.getOrAddVanishUser()

        @JvmSynthetic
        fun OfflinePlayer.cachedVanishUser(): VanishUser? = this.uniqueId.cachedVanishUser()

        @JvmSynthetic
        fun OfflinePlayer.getCachedOrCreateVanishUser(): VanishUser = this.uniqueId.getCachedOrCreateVanishUser()
    }
}
