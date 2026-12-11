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
import me.purpurcof.modularvanish.api.User
import me.purpurcof.modularvanish.api.VanishUser
import me.purpurcof.modularvanish.api.health.HealthReport
import me.purpurcof.modularvanish.internal.core.coroutine.dispatcher.AsyncDispatcher

/**
 * A transport backed publisher that can be registered and shut down.
 */
interface MessagePublisher {
    fun register()

    fun shutdown()
}

/**
 * Publisher that forwards a payload and returns the acknowledgement of the remote side.
 */
interface SyncMessagePublisher<P : Any> : MessagePublisher {
    suspend fun sync(payload: P): Deferred<Boolean>
}

/**
 * Publisher that asks every other node for a health report.
 */
interface HealthMessagePublisher : MessagePublisher {
    suspend fun request(): Deferred<List<HealthReport>>
}

/**
 * Shared wiring for the Redis and WebSocket messaging services.
 *
 * Both transports expose the same four publishers, so the service level API lives here
 * instead of being duplicated in every transport implementation.
 */
abstract class AbstractMessagingService(
    override val dispatcher: AsyncDispatcher,
) : MessagingService {

    protected abstract val syncUserPublisher: SyncMessagePublisher<User>

    protected abstract val syncVanishUserPublisher: SyncMessagePublisher<VanishUser>

    protected abstract val syncVanishEventPublisher: SyncMessagePublisher<VanishEventPayload>

    protected abstract val healthCheckPublisher: HealthMessagePublisher

    override suspend fun syncUser(user: User): Deferred<Boolean> = syncUserPublisher.sync(user)

    override suspend fun syncVanishUser(vanishUser: VanishUser): Deferred<Boolean> = syncVanishUserPublisher.sync(vanishUser)

    override suspend fun syncVanishEvent(payload: VanishEventPayload): Deferred<Boolean> = syncVanishEventPublisher.sync(payload)

    override suspend fun healthCheck(): Deferred<List<HealthReport>> = healthCheckPublisher.request()

    override suspend fun shutdown(): Deferred<Boolean> {
        syncUserPublisher.shutdown()
        syncVanishUserPublisher.shutdown()
        syncVanishEventPublisher.shutdown()
        healthCheckPublisher.shutdown()
        return CompletableDeferred(true)
    }
}
