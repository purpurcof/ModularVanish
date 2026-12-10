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

import com.google.gson.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.future.asCompletableFuture
import kotlinx.coroutines.runBlocking
import me.purpurcof.modularvanish.api.User.Companion.user
import me.purpurcof.modularvanish.api.event.UserUnVanishEvent
import me.purpurcof.modularvanish.api.event.UserVanishEvent
import me.purpurcof.modularvanish.api.event.VanishEventBus
import me.purpurcof.modularvanish.api.message.VanishEventPayload
import me.purpurcof.modularvanish.api.storage.PlatformTable
import me.purpurcof.modularvanish.internal.core.utils.async
import me.purpurcof.modularvanish.internal.core.utils.launch
import java.lang.reflect.Type
import java.util.*
import java.util.concurrent.CompletableFuture

interface VanishUser : User {

    var currentOptions: VanishOptions

    var isVanished: Boolean

    var vanishLevel: Int

    // TODO: better implementation for this
    fun stateText(isVanished: Boolean = this.isVanished) = if (isVanished) "<green>ON</green>" else "<red>OFF</red>"

    fun disappear(options: VanishOptions) {
        if (this::class.java.isInterface) {
            Platform.get().logger.warning("This platform does not support VanishUser#disappear")
            return
        }
        Platform.get().adapter.adapt(this).disappear(options)
    }

    fun disappear() {
        disappear(VanishOptions.defaultOptions())
    }

    fun saveDisappear(options: VanishOptions) {
        isVanished = true
        VanishAPI.get().getCacheService().getVanishUsers()[uniqueId] = this
        VanishEventBus.fire(UserVanishEvent(this, options))
        launch(VanishAPI.get().getDatabase().dispatcher) {
            VanishAPI.get().getMessagingService().syncVanishEvent(VanishEventPayload.from(this@VanishUser, true, options)).await()
        }
        launch(VanishAPI.get().getDatabase().dispatcher) {
            saveAndSync()
        }
    }

    fun appear(options: VanishOptions) {
        if (this::class.java.isInterface) {
            Platform.get().logger.warning("This platform does not support VanishUser#appear")
            return
        }
        Platform.get().adapter.adapt(this).appear(options)
    }

    fun appear() {
        appear(VanishOptions.defaultOptions())
    }

    fun saveAppear(options: VanishOptions) {
        isVanished = false
        VanishAPI.get().getCacheService().getVanishUsers()[uniqueId] = this
        VanishEventBus.fire(UserUnVanishEvent(this, options))
        launch(VanishAPI.get().getDatabase().dispatcher) {
            VanishAPI.get().getMessagingService().syncVanishEvent(VanishEventPayload.from(this@VanishUser, false, options)).await()
        }
        launch(VanishAPI.get().getDatabase().dispatcher) {
            saveAndSync()
        }
    }

    suspend fun toggleVanish(options: VanishOptions) {
        if (isVanished) appear(options) else disappear(options)
    }

    suspend fun toggleVanish() {
        toggleVanish(VanishOptions.defaultOptions())
    }

    /**
     * @param otherVanishUser The user to check if this user can see
     * */
    fun canSee(otherVanishUser: VanishUser): Boolean = VanishAPI.get().canSee(this, otherVanishUser)

    @JvmSynthetic
    override suspend fun save(): Deferred<Boolean> {
        val deferred = CompletableDeferred<Boolean>()
        async(VanishAPI.get().getDatabase().dispatcher) {
            listOf(
                super.save(),
                VanishAPI.get().getDatabase().saveVanishUser(this@VanishUser),
            ).awaitAll()
            deferred.complete(true)
        }
        return deferred
    }

    override fun saveBlocking(): Boolean = runBlocking { save().await() }

    override fun saveFuture(): CompletableFuture<Boolean> = async(VanishAPI.get().getDatabase().dispatcher) {
        save().await()
    }.asCompletableFuture()

    override suspend fun delete(): Deferred<Boolean> {
        val deferred = CompletableDeferred<Boolean>()
        async(VanishAPI.get().getDatabase().dispatcher) {
            VanishAPI.get().getDatabase().removeVanishUser(uniqueId).await()
            VanishAPI.get().getMessagingService().syncVanishUser(this@VanishUser).await()
            VanishAPI.get().getCacheService().getVanishUsers().remove(uniqueId)

            deferred.complete(true)
        }

        return deferred
    }

    @JvmSynthetic
    override suspend fun sync(): Deferred<Boolean> {
        val deferred = CompletableDeferred<Boolean>()
        async(VanishAPI.get().getDatabase().dispatcher) {
            listOf(
                super.sync(),
                VanishAPI.get().getMessagingService().syncVanishUser(this@VanishUser),
            ).awaitAll()
            deferred.complete(true)
        }
        return deferred
    }

    override fun syncBlocking(): Boolean = runBlocking { sync().await() }

    override fun syncFuture(): CompletableFuture<Boolean> = async(VanishAPI.get().getDatabase().dispatcher) {
        sync().await()
    }.asCompletableFuture()

    @JvmSynthetic
    override suspend fun saveAndSync(): List<Deferred<Boolean>> = listOf(
        save(),
        sync(),
    )

    override fun saveAndSyncBlocking(): List<Boolean> = runBlocking { saveAndSync().awaitAll() }

    override fun adapt(): VanishUser = Platform.get().adapter.adapt(this)

    class JsonAdapter :
        JsonSerializer<VanishUser>,
        JsonDeserializer<VanishUser> {
        override fun serialize(src: VanishUser, typeOfSrc: Type, context: JsonSerializationContext): JsonObject = JsonParser.parseString(Gson().toJson(src)).asJsonObject

        override fun deserialize(json: JsonElement, typeOfT: Type, context: JsonDeserializationContext): VanishUser = Gson().fromJson(json, Generic::class.java)
    }

    object Schema : PlatformTable("vanish_users") {
        val uniqueId = reference("unique_id", User.Schema.uniqueId).uniqueIndex()
        val isVanished = bool("is_vanished").default(false)
        val vanishLevel = integer("vanish_level").default(0)

        override val primaryKey = PrimaryKey(uniqueId)
    }

    data class Generic(
        override val uniqueId: UUID,
        override var username: String,
        override var serverId: String = Platform.get().serverId,
        override var isVanished: Boolean = false,
        override var isOnline: Boolean = false,
        override var vanishLevel: Int = 1,
        override var currentOptions: VanishOptions = VanishOptions.defaultOptions(),
    ) : VanishUser

    companion object {
        @JvmSynthetic
        fun UUID.vanishUserFromCache(): VanishUser? = VanishAPI.get().getCacheService().getVanishUsers().getVanishUser(this)

        @JvmSynthetic
        suspend fun UUID.vanishUser(): Deferred<VanishUser?> = VanishAPI.get().getDatabase().getVanishUser(this)

        @JvmSynthetic
        fun UUID.vanishUserBlocking(): VanishUser? = runBlocking { vanishUser().await() }

        @JvmStatic
        fun getUserBlocking(uniqueId: UUID): VanishUser? = uniqueId.vanishUserBlocking()

        @JvmSynthetic
        fun UUID.vanishUserFuture(): CompletableFuture<VanishUser?> = async(VanishAPI.get().getDatabase().dispatcher) {
            vanishUser().await()
        }.asCompletableFuture()

        @JvmStatic
        fun getVanishUserFuture(uniqueId: UUID): CompletableFuture<VanishUser?> = uniqueId.vanishUserFuture()
    }
}
