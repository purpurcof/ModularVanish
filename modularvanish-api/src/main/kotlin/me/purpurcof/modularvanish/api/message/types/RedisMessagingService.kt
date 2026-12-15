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
package me.purpurcof.modularvanish.api.message.types

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import me.purpurcof.modularvanish.api.Platform
import me.purpurcof.modularvanish.api.User
import me.purpurcof.modularvanish.api.VanishAPI
import me.purpurcof.modularvanish.api.VanishUser
import me.purpurcof.modularvanish.api.event.VanishEventBus
import me.purpurcof.modularvanish.api.health.HealthReport
import me.purpurcof.modularvanish.api.health.HealthService
import me.purpurcof.modularvanish.api.message.AbstractMessagingService
import me.purpurcof.modularvanish.api.message.HealthMessagePublisher
import me.purpurcof.modularvanish.api.message.HealthPayload
import me.purpurcof.modularvanish.api.message.MessagingCategoryTypes
import me.purpurcof.modularvanish.api.message.SyncMessagePublisher
import me.purpurcof.modularvanish.api.message.VanishEventPayload
import me.purpurcof.modularvanish.api.storage.redis.RedisConfig
import me.purpurcof.modularvanish.api.storage.redis.RedisConnection
import me.purpurcof.modularvanish.internal.core.coroutine.dispatcher.AsyncDispatcher
import me.purpurcof.modularvanish.internal.core.messaging.MessageMeta
import me.purpurcof.modularvanish.internal.core.messaging.PayloadBehaviour
import me.purpurcof.modularvanish.internal.core.messaging.PayloadWrapper
import me.purpurcof.modularvanish.internal.core.messaging.redis.RedisConnectionMeta
import me.purpurcof.modularvanish.internal.core.messaging.redis.RedisPublisher
import me.purpurcof.modularvanish.internal.core.utils.async
import me.purpurcof.modularvanish.internal.core.utils.launch
import java.util.UUID

class RedisMessagingService(
    val config: RedisConfig,
    dispatcher: AsyncDispatcher,
) : AbstractMessagingService(dispatcher) {
    val connection = RedisConnection(config, dispatcher)

    init {
        // Publishers take the pool while they are constructed, so the pool has
        // to exist before the publisher properties below are initialized.
        connection.initialize()
    }

    override val syncUserPublisher = SyncUserPublisher().apply { this.register() }
    override val syncVanishUserPublisher = SyncVanishUserPublisher().apply { this.register() }
    override val syncVanishEventPublisher = SyncVanishEventPublisher().apply { this.register() }
    override val healthCheckPublisher = HealthCheckPublisher().apply { this.register() }

    override suspend fun shutdown(): Deferred<Boolean> {
        super.shutdown().await()

        connection.disconnect().await()

        return CompletableDeferred(true)
    }

    inner class SyncUserPublisher :
        RedisPublisher<User, Boolean>(
            MessageMeta.create(Platform.get().pluginName.lowercase(), MessagingCategoryTypes.SYNC_USER.id),
            RedisConnectionMeta(connection.redis, dispatcher),
            Platform.get().logger,
        ),
        SyncMessagePublisher<User> {
        override suspend fun handle(payload: User): Boolean? = withContext(VanishAPI.get().getDatabase().dispatcher) {
            if (VanishAPI.get().getDatabase().hasUser(payload.uniqueId).await()) {
                VanishAPI.get().getCacheService().getUsers().put(payload.uniqueId, payload)
            } else {
                VanishAPI.get().getCacheService().getUsers().remove(payload.uniqueId)
            }
            true
        }

        override suspend fun sync(user: User): CompletableDeferred<Boolean> {
            handle(user)
            return publish(
                PayloadWrapper(
                    uniqueId = UUID.randomUUID(),
                    payload = user,
                    behaviour = PayloadBehaviour.FORWARD,
                    excludeSource = true,
                ),
            )
        }
    }

    inner class SyncVanishUserPublisher :
        RedisPublisher<VanishUser, Boolean>(
            MessageMeta.create(Platform.get().pluginName.lowercase(), MessagingCategoryTypes.SYNC_VANISH_USER.id),
            RedisConnectionMeta(connection.redis, dispatcher),
            Platform.get().logger,
        ),
        SyncMessagePublisher<VanishUser> {
        override suspend fun handle(payload: VanishUser): Boolean? = withContext(VanishAPI.get().getDatabase().dispatcher) {
            if (VanishAPI.get().getDatabase().hasVanishUser(payload.uniqueId).await()) {
                VanishAPI.get().getCacheService().getVanishUsers().put(payload.uniqueId, payload)
            } else {
                VanishAPI.get().getCacheService().getVanishUsers().remove(payload.uniqueId)
            }
            true
        }

        override suspend fun sync(vanishUser: VanishUser): CompletableDeferred<Boolean> {
            handle(vanishUser)
            return publish(
                PayloadWrapper(
                    uniqueId = UUID.randomUUID(),
                    payload = vanishUser,
                    behaviour = PayloadBehaviour.FORWARD,
                    excludeSource = true,
                ),
            )
        }
    }

    inner class SyncVanishEventPublisher :
        RedisPublisher<VanishEventPayload, Boolean>(
            MessageMeta.create(Platform.get().pluginName.lowercase(), MessagingCategoryTypes.SYNC_VANISH_EVENT.id),
            RedisConnectionMeta(connection.redis, dispatcher),
            Platform.get().logger,
        ),
        SyncMessagePublisher<VanishEventPayload> {
        override suspend fun handle(payload: VanishEventPayload): Boolean? {
            VanishEventBus.fire(payload.toEvent(remote = true))
            return true
        }

        override suspend fun sync(payload: VanishEventPayload): CompletableDeferred<Boolean> {
            publish(
                PayloadWrapper(
                    uniqueId = UUID.randomUUID(),
                    payload = payload,
                    behaviour = PayloadBehaviour.FORWARD,
                    excludeSource = true,
                ),
            )
            return CompletableDeferred(true)
        }
    }

    inner class HealthCheckPublisher :
        RedisPublisher<HealthPayload, Boolean>(
            MessageMeta.create(Platform.get().pluginName.lowercase(), MessagingCategoryTypes.HEALTH_CHECK.id),
            RedisConnectionMeta(connection.redis, dispatcher),
            Platform.get().logger,
        ),
        HealthMessagePublisher {
        override suspend fun handle(payload: HealthPayload): Boolean? {
            if (payload.report != null) {
                HealthService.record(payload.report)
                return null
            }

            launch(dispatcher) {
                val report = HealthService.localReport() ?: return@launch
                HealthService.record(report)
                publishOneWay(PayloadWrapper(payload = HealthPayload(report)))
            }
            return null
        }

        override suspend fun request(): Deferred<List<HealthReport>> {
            HealthService.beginRequest()
            publishOneWay(PayloadWrapper(payload = HealthPayload(), excludeSource = true))

            return async(dispatcher) {
                delay(HealthPayload.RESPONSE_WINDOW_MS)
                HealthService.endRequest()
                HealthService.responses()
            }
        }
    }
}
