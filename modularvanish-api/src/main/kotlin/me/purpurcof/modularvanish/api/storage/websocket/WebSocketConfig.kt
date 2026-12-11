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
package me.purpurcof.modularvanish.api.storage.websocket

import com.charleskorn.kaml.YamlComment
import kotlinx.serialization.Serializable

@Serializable
class WebSocketConfig(
    val threadCount: Int = 5,
    val uri: String = "ws://localhost:8083",
    @YamlComment("If true, when no websocket server is listening on the configured URI port, this node will host one locally.")
    val autoHostOnPort: Boolean = true,
    @YamlComment(
        "Bind address used when autoHostOnPort is enabled.",
        "Keep 127.0.0.1 unless another node has to connect to this server; the embedded server is unauthenticated unless signing-secret is set.",
    )
    val hostWhenAutoHosting: String = "127.0.0.1",
)
