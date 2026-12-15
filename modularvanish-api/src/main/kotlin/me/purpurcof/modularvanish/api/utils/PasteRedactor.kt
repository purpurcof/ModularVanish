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

import java.io.File

/**
 * Masks credentials before configuration and log content is uploaded to a
 * public paste service.
 */
object PasteRedactor {

    private const val MASK = "***"
    private const val MAX_LOG_LINES = 2_000

    private val YAML_ENTRY = Regex("""^(\s*(?:-\s+)?)([A-Za-z0-9_.-]+)(\s*):(\s*)(.*)$""")

    private val BLOCK_INDICATORS = setOf("|", ">", "|-", ">-", "|+", ">+")

    private val SENSITIVE_TOKENS = setOf(
        "password",
        "passwd",
        "pass",
        "secret",
        "token",
        "credential",
        "credentials",
        "user",
        "username",
        "host",
        "address",
        "url",
        "uri",
        "jdbc",
        "database",
        "port",
        "auth",
        "apikey",
    )

    private val URL_CREDENTIALS = Regex("""(://)[^/@\s]+@""")

    private val INLINE_SECRET = Regex(
        """(?i)([A-Za-z0-9_.-]*(?:user(?:name)?|password|passwd|pwd|secret|token|api[-_]?key|jdbc|url)[A-Za-z0-9_.-]*)(\s*[=:]\s*)([^&\s"'<>]+)""",
    )

    private val LOG_SECRET = Regex(
        """(?i)([A-Za-z0-9_.-]*(?:user(?:name)?|password|passwd|pwd|secret|token|api[-_]?key|jdbc|url)[A-Za-z0-9_.-]*)(\s*:\s*)([^\s,&"'<>]+)""",
    )

    private val BEARER_TOKEN = Regex("""(?i)(authorization\s*:\s*\S+\s+)\S+""")

    private val UUID_PATTERN = Regex("""(?i)\b[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\b""")

    private val IPV4_PATTERN = Regex("""\b(?:\d{1,3}\.){3}\d{1,3}\b""")

    private val IPV6_PATTERN = Regex(
        """(?i)(?<![0-9a-f:])(?:""" +
            """::(?:ffff(?::0{1,4})?:)?(?:\d{1,3}\.){3}\d{1,3}|""" +
            """(?:[0-9a-f]{1,4}:){1,4}:(?:\d{1,3}\.){3}\d{1,3}|""" +
            """(?:[0-9a-f]{1,4}:){7}[0-9a-f]{1,4}|""" +
            """(?:[0-9a-f]{1,4}:){1,7}:|""" +
            """(?:[0-9a-f]{1,4}:){1,6}:[0-9a-f]{1,4}|""" +
            """(?:[0-9a-f]{1,4}:){1,5}(?::[0-9a-f]{1,4}){1,2}|""" +
            """(?:[0-9a-f]{1,4}:){1,4}(?::[0-9a-f]{1,4}){1,3}|""" +
            """(?:[0-9a-f]{1,4}:){1,3}(?::[0-9a-f]{1,4}){1,4}|""" +
            """(?:[0-9a-f]{1,4}:){1,2}(?::[0-9a-f]{1,4}){1,5}|""" +
            """[0-9a-f]{1,4}:(?::[0-9a-f]{1,4}){1,6}|""" +
            """::(?:[0-9a-f]{1,4}(?::[0-9a-f]{1,4}){0,6})?""" +
            """)(?![0-9a-f:])""",
    )

    fun yaml(lines: List<String>): List<String> {
        val result = ArrayList<String>(lines.size)
        var blockIndent = -1

        for (line in lines) {
            if (blockIndent >= 0) {
                val indent = line.indexOfFirst { !it.isWhitespace() }
                if (line.isBlank() || indent > blockIndent) {
                    result += if (line.isBlank()) line else line.take(indent) + MASK
                    continue
                }
                blockIndent = -1
            }

            val match = YAML_ENTRY.matchEntire(line)
            if (match == null || !isSensitive(match.groupValues[2])) {
                result += redactInline(line)
                continue
            }

            val value = match.groupValues[5].trim()
            if (value in BLOCK_INDICATORS) {
                blockIndent = match.groupValues[1].length
                result += line
                continue
            }
            if (value.isEmpty() || value.startsWith("#")) {
                result += line
                continue
            }

            val comment = match.groupValues[5].indexOf(" #")
                .takeIf { it >= 0 }
                ?.let { match.groupValues[5].substring(it) }
                .orEmpty()
            result += buildString {
                append(match.groupValues[1])
                append(match.groupValues[2])
                append(match.groupValues[3])
                append(':')
                append(match.groupValues[4])
                append(MASK)
                append(comment)
            }
        }

        return result
    }

    /**
     * Reads [file] while keeping only the lines that [log] can actually redact, so a
     * large log file does not have to be loaded into memory in full.
     */
    fun log(file: File, playerNames: Collection<String> = emptyList()): List<String> {
        val tail = ArrayDeque<String>(MAX_LOG_LINES)
        file.bufferedReader().useLines { lines ->
            lines.forEach { line ->
                if (tail.size == MAX_LOG_LINES) tail.removeFirst()
                tail.addLast(line)
            }
        }
        return log(tail.toList(), playerNames)
    }

    fun log(lines: List<String>, playerNames: Collection<String> = emptyList()): List<String> {
        val names = playerNames
            .asSequence()
            .map(String::trim)
            .filter { it.length >= 3 }
            .distinctBy(String::lowercase)
            .sortedByDescending(String::length)
            .toList()
        val namePattern = names.takeIf { it.isNotEmpty() }?.let { candidates ->
            Regex(
                "(?i)(?<![A-Za-z0-9_])(?:" +
                    candidates.joinToString("|") { Regex.escape(it) } +
                    ")(?![A-Za-z0-9_])",
            )
        }
        return lines.takeLast(MAX_LOG_LINES).map { line ->
            var redacted = redactInline(line)
                .replace(BEARER_TOKEN) { "${it.groupValues[1]}$MASK" }
                .replace(LOG_SECRET) { "${it.groupValues[1]}${it.groupValues[2]}$MASK" }
                .replace(UUID_PATTERN, "<uuid>")
                .replace(IPV6_PATTERN, "<ip>")
                .replace(IPV4_PATTERN, "<ip>")
            if (namePattern != null) {
                redacted = redacted.replace(namePattern, "<player>")
            }
            redacted
        }
    }

    private fun redactInline(line: String): String = line
        .replace(URL_CREDENTIALS) { "${it.groupValues[1]}$MASK@" }
        .replace(INLINE_SECRET) { "${it.groupValues[1]}${it.groupValues[2]}$MASK" }

    private fun isSensitive(key: String): Boolean {
        val normalized = key.lowercase().filter(Char::isLetterOrDigit)
        return SENSITIVE_TOKENS.any { normalized.contains(it) }
    }
}
