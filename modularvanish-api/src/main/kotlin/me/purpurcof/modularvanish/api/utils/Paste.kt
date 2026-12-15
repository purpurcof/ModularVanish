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

import com.google.gson.JsonParser
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.nio.charset.StandardCharsets

class Paste(
    val language: String,
    val content: List<String>,
) {

    suspend fun post(): Deferred<String> = withContext(Dispatchers.IO) {
        val url = URI.create(POST_URL).toURL()
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.setRequestProperty("User-Agent", USER_AGENT)
            connection.setRequestProperty("Content-Type", "text/$language")
            connection.doOutput = true
            connection.connectTimeout = 10000
            connection.readTimeout = 15000

            connection.outputStream.use { os ->
                val input: ByteArray = content.joinToString("\n").byteInputStream(StandardCharsets.UTF_8).readAllBytes()
                os.write(input, 0, input.size)
            }

            val responseCode: Int = connection.responseCode
            if (responseCode == HttpURLConnection.HTTP_OK || responseCode == HttpURLConnection.HTTP_CREATED) {
                val body = connection.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
                val key =
                    runCatching {
                        JsonParser.parseString(body).asJsonObject.get("key").asString
                    }.getOrNull()
                        ?: connection.getHeaderField("Location")
                        ?: throw IOException("Paste API did not return a key.")

                CompletableDeferred(key)
            } else {
                throw IOException("Failed to upload content, HTTP response code: $responseCode")
            }
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private const val BASE_URL = "https://api.pastes.dev"
        private const val POST_URL = "$BASE_URL/post"
        private const val USER_AGENT: String = "Mozilla/5.0"

        const val PASTE_URL = BASE_URL

        fun url(key: String): String = "$PASTE_URL/$key"
    }
}
