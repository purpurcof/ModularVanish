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
import me.purpurcof.modularvanish.api.Platform
import me.purpurcof.modularvanish.api.User
import me.purpurcof.modularvanish.api.VanishUser
import me.purpurcof.modularvanish.api.health.HealthReport
import me.purpurcof.modularvanish.api.health.HealthService
import me.purpurcof.modularvanish.api.message.types.RedisMessagingService
import me.purpurcof.modularvanish.api.message.types.WebSocketMessagingService
import me.purpurcof.modularvanish.internal.core.coroutine.dispatcher.AsyncDispatcher
import me.purpurcof.modularvanish.internal.core.messaging.MessageSigner
import me.purpurcof.modularvanish.internal.core.messaging.PayloadWrapper

class TypedMessagingService : MessagingService {
    override val dispatcher =
        AsyncDispatcher(
            "${Platform.get().pluginName.lowercase()}-messaging-thread",
            MessageConfig.get().threadCount,
        )

    val messageTypes = mutableMapOf<MessagingTypes, MessagingService>()
    var messagingConnected: Boolean = true
        private set
    var enabled: Boolean = true
        private set

    private val noOpMessagingService = object : MessagingService {
        override val dispatcher: AsyncDispatcher = this@TypedMessagingService.dispatcher

        override suspend fun syncUser(user: User): Deferred<Boolean> = CompletableDeferred(true)

        override suspend fun syncVanishUser(vanishUser: VanishUser): Deferred<Boolean> = CompletableDeferred(true)
    }

    override suspend fun initialize(enabled: Boolean): Deferred<Boolean> {
        this.enabled = enabled
        MessageSigner.configure(MessageConfig.get().signingSecret)
        if (!enabled) {
            shutdown().await()
            return CompletableDeferred(true)
        }
        if (messageTypes.isNotEmpty()) {
            return CompletableDeferred(true)
        }

        messagingConnected = true

        PayloadWrapper.registerSerializer(User::class.java, User.JsonAdapter())
        PayloadWrapper.registerDeserializer(User::class.java, User.JsonAdapter())
        PayloadWrapper.registerSerializer(VanishUser::class.java, VanishUser.JsonAdapter())
        PayloadWrapper.registerDeserializer(VanishUser::class.java, VanishUser.JsonAdapter())

        if (MessageConfig.get().categoryTypes.isEmpty()) {
            return CompletableDeferred(true)
        }

        val messagingType = MessageConfig.get().type
        if (messagingType == MessagingTypes.REDIS && MessageConfig.get().signingSecret.isEmpty()) {
            // Without a secret, anything that can publish to the Redis channels can forge vanish
            // state. The WebSocket transport already warns about an unauthenticated remote bind.
            Platform.get().logger.warning(
                "No signing-secret is set in message.yml: messages sent over Redis are not authenticated. " +
                    "Set the same secret on every server.",
            )
        }
        messageTypes[messagingType] = try {
            when (messagingType) {
                MessagingTypes.REDIS -> RedisMessagingService(MessageConfig.get().redis, dispatcher).also { redisMessaging ->
                    redisMessaging.connection.connect().await()
                    redisMessaging.connection.initialize().await()
                }

                MessagingTypes.WEBSOCKET -> WebSocketMessagingService(MessageConfig.get().webSocketConfig, dispatcher)
            }
        } catch (e: Exception) {
            messagingConnected = false
            logMessagingConnectionError()
            throw e
        }
        return CompletableDeferred(true)
    }

    override suspend fun reload(enabled: Boolean): Deferred<Boolean> {
        if (!enabled) {
            shutdown().await()
            return CompletableDeferred(true)
        }

        // Always recreate the transport: the configuration (URI, secret, auto-host,
        // Redis credentials) may have changed and initialize() would otherwise
        // return early because the previous publishers are still registered.
        shutdown().await()
        return initialize(true)
    }

    inline fun <reified M : MessagingService> getByType(): M = messageTypes.values.filterIsInstance<M>().firstOrNull()
        ?: throw IllegalArgumentException("Received database with type `${M::class.simpleName}` but it isn't registered in the TransactionDatabase database types.")

    override suspend fun syncUser(user: User): Deferred<Boolean> {
        if (!enabled || messageTypes.isEmpty()) {
            return CompletableDeferred(true)
        }
        return messagingService(MessagingCategoryTypes.SYNC_USER).syncUser(user)
    }

    override suspend fun syncVanishUser(vanishUser: VanishUser): Deferred<Boolean> {
        if (!enabled || messageTypes.isEmpty()) {
            return CompletableDeferred(true)
        }
        return messagingService(MessagingCategoryTypes.SYNC_VANISH_USER).syncVanishUser(vanishUser)
    }

    override suspend fun syncVanishEvent(payload: VanishEventPayload): Deferred<Boolean> {
        if (!enabled || messageTypes.isEmpty()) {
            return CompletableDeferred(true)
        }
        return messagingService(MessagingCategoryTypes.SYNC_VANISH_EVENT).syncVanishEvent(payload)
    }

    override suspend fun healthCheck(): Deferred<List<HealthReport>> {
        if (!enabled || messageTypes.isEmpty()) {
            return CompletableDeferred(listOfNotNull(HealthService.localReport()))
        }
        return messagingService(MessagingCategoryTypes.HEALTH_CHECK).healthCheck()
    }

    fun messagingService(type: MessagingType): MessagingService {
        if (!enabled || messageTypes.isEmpty()) {
            return noOpMessagingService
        }
        return messageTypes[type] ?: let {
            val (fallbackMethod, fallbackService) = messageTypes.entries.first()
            Platform.get().logger.warning("Tried to get a messaging service of type $type, but it was not initialized. falling back to $fallbackMethod database method.")
            fallbackService
        }
    }

    fun messagingService(categoryType: MessagingCategoryType): MessagingService {
        if (!enabled || messageTypes.isEmpty() || categoryType !in MessageConfig.get().categoryTypes) {
            return noOpMessagingService
        }
        return messagingService(MessageConfig.get().type)
    }

    private fun logMessagingConnectionError() {
        Platform.get().logger.severe("Connection to messaging service failed. Disabling the plugin...")
        Platform.get().logger.severe("Please check the following:")
        Platform.get().logger.severe("- Make sure your messaging service server is not misconfigured.")
        Platform.get().logger.severe("- Make sure your messaging service server is running.")
        Platform.get().logger.severe("Your active messaging services:")
        for (service in messageTypes) {
            Platform.get().logger.severe("- ${service.key.name} (${service.value::class.simpleName})")
        }
        Platform.get().logger.severe("Here's the full error trace:")
    }

    override suspend fun shutdown(): Deferred<Boolean> {
        for ((_, messagingService) in messageTypes) {
            when (messagingService) {
                is RedisMessagingService -> messagingService.shutdown().await()
                is WebSocketMessagingService -> messagingService.shutdown().await()
                else -> messagingService.shutdown().await()
            }
        }

        messageTypes.clear()
        this.enabled = false
        this.messagingConnected = true
        return CompletableDeferred(true)
    }
}
