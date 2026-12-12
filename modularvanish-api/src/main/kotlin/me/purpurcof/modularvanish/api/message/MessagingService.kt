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

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.future.asCompletableFuture
import kotlinx.coroutines.runBlocking
import me.purpurcof.modularvanish.api.User
import me.purpurcof.modularvanish.api.VanishUser
import me.purpurcof.modularvanish.api.health.HealthReport
import me.purpurcof.modularvanish.api.health.HealthService
import me.purpurcof.modularvanish.internal.core.coroutine.dispatcher.AsyncDispatcher
import me.purpurcof.modularvanish.internal.core.utils.async
import java.util.concurrent.CompletableFuture

interface MessagingService {
    val dispatcher: AsyncDispatcher

    suspend fun initialize(enabled: Boolean = true): Deferred<Boolean> = CompletableDeferred(true)

    fun initializeFuture(enabled: Boolean): CompletableFuture<Boolean> = async(dispatcher) { initialize(enabled).await() }.asCompletableFuture()

    fun initializeFuture(): CompletableFuture<Boolean> = initializeFuture(true)

    fun initializeBlocking(enabled: Boolean): Boolean = runBlocking { initialize(enabled).await() }

    fun initializeBlocking(): Boolean = initializeBlocking(true)

    suspend fun reload(enabled: Boolean): Deferred<Boolean> = initialize(enabled)

    fun reloadFuture(enabled: Boolean): CompletableFuture<Boolean> = async(dispatcher) { reload(enabled).await() }.asCompletableFuture()

    fun reloadBlocking(enabled: Boolean): Boolean = runBlocking { reload(enabled).await() }

    suspend fun shutdown(): Deferred<Boolean> = CompletableDeferred(true)

    fun shutdownFuture(): CompletableFuture<Boolean> = async(dispatcher) { shutdown().await() }.asCompletableFuture()

    fun shutdownBlocking(): Boolean = runBlocking { shutdown().await() }

    suspend fun syncUser(user: User): Deferred<Boolean>

    fun syncUserFuture(user: User): CompletableFuture<Boolean> = async(dispatcher) { syncUser(user).await() }.asCompletableFuture()

    fun syncUserBlocking(user: User): Boolean = runBlocking { syncUser(user).await() }

    suspend fun syncVanishUser(vanishUser: VanishUser): Deferred<Boolean>

    fun syncVanishUserFuture(vanishUser: VanishUser): CompletableFuture<Boolean> = async(dispatcher) { syncVanishUser(vanishUser).await() }.asCompletableFuture()

    fun syncVanishUserBlocking(vanishUser: VanishUser): Boolean = runBlocking { syncVanishUser(vanishUser).await() }

    suspend fun syncVanishEvent(payload: VanishEventPayload): Deferred<Boolean> = CompletableDeferred(true)

    fun syncVanishEventFuture(payload: VanishEventPayload): CompletableFuture<Boolean> = async(dispatcher) { syncVanishEvent(payload).await() }.asCompletableFuture()

    fun syncVanishEventBlocking(payload: VanishEventPayload): Boolean = runBlocking { syncVanishEvent(payload).await() }

    suspend fun healthCheck(): Deferred<List<HealthReport>> = CompletableDeferred(listOfNotNull(HealthService.localReport()))

    fun healthCheckFuture(): CompletableFuture<List<HealthReport>> = async(dispatcher) { healthCheck().await() }.asCompletableFuture()

    fun healthCheckBlocking(): List<HealthReport> = runBlocking { healthCheck().await() }
}
