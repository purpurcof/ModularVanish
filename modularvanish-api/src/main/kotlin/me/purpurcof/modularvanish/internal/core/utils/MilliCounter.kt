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
package me.purpurcof.modularvanish.internal.core.utils

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.pow

class MilliCounter {
    var decimalFormat = DecimalFormat("#.00", DecimalFormatSymbols(Locale.ROOT))

    private var time: Long = 0
    private var elapsed = 0.0
    var stopped: Boolean = false

    fun start() {
        stopped = false
        time = System.nanoTime()
    }

    fun stop() {
        elapsed = (System.nanoTime() - time) / 1_000_000.0
        stopped = true
    }

    fun get(): Float {
        return if (!stopped) {
            ((System.nanoTime() - time) / 1_000_000.0).toFloat()
        } else decimalFormat.format(elapsed).toFloat()
    }

    fun getExact(): Double {
        return elapsed
    }
}