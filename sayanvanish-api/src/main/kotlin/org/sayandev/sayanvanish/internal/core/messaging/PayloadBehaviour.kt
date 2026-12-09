/*
 * This file is part of SayanVanish, licensed under the GNU General Public License v3.0.
 *
 * Copyright (c) 2026 Sayan Development and contributors
 *
 * SayanVanish is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * SayanVanish is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package org.sayandev.sayanvanish.internal.core.messaging

enum class PayloadBehaviour {
    /**
     * Forwards to all available subscribers.
     * Subscribers will handle the message and return a response if provided.
     * The result will only be available if one of the subscribers returns a response.
     * If none of the subscribers return a response, the payload will be ignored.
     */
    FORWARD,

    FORWARD_PROXY,

    /**
     * The payload will be sent to the source of the message.
     */
    RESPONSE
}