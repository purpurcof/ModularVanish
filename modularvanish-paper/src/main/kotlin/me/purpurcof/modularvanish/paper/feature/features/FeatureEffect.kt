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
package me.purpurcof.modularvanish.paper.feature.features

import com.charleskorn.kaml.YamlComment
import kotlinx.serialization.Contextual
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import me.purpurcof.modularvanish.api.feature.RegisteredFeature
import me.purpurcof.modularvanish.internal.core.configuration.Config
import me.purpurcof.modularvanish.internal.paper.onEntity
import me.purpurcof.modularvanish.internal.paper.onlinePlayers
import me.purpurcof.modularvanish.internal.paper.utils.PotionEffectNames
import me.purpurcof.modularvanish.internal.paper.warn
import me.purpurcof.modularvanish.paper.api.event.PaperUserUnVanishEvent
import me.purpurcof.modularvanish.paper.api.event.PaperUserVanishEvent
import me.purpurcof.modularvanish.paper.feature.ListenedFeature
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import java.util.concurrent.ConcurrentHashMap

private val warnedUnknownEffects = ConcurrentHashMap.newKeySet<String>()

private fun warnUnknownPotionEffect(name: String) {
    if (warnedUnknownEffects.add(name)) {
        warn("Unknown potion effect '$name' in the effect feature config, skipping it.")
    }
}

@RegisteredFeature
@Serializable
@SerialName("effect")
@Suppress("DEPRECATION")
data class FeatureEffect(
    @YamlComment(
        "All effects will being sent using packets to prevent conflict with other plugins or desyncs.",
        "List of effects to apply when a player vanishes",
    )
    @Contextual val effects: List<PotionEffectData> = listOf(
        PotionEffectData(
            usePacket = true,
            keepAfterAppear = false,
            type = PotionEffectType.NIGHT_VISION.name,
            duration = Int.MAX_VALUE,
            amplifier = 0,
            ambient = false,
            particles = false,
        ),
        PotionEffectData(
            usePacket = false,
            keepAfterAppear = false,
            type = PotionEffectType.WATER_BREATHING.name,
            duration = Int.MAX_VALUE,
            amplifier = 0,
            ambient = false,
            particles = false,
        ),
        PotionEffectData(
            usePacket = false,
            keepAfterAppear = false,
            type = PotionEffectType.FIRE_RESISTANCE.name,
            duration = Int.MAX_VALUE,
            amplifier = 0,
            ambient = false,
            particles = false,
        ),
    ),
) : ListenedFeature() {

    @Transient override val id = "effect"
    override var enabled: Boolean = true

    @EventHandler
    private fun onVanish(event: PaperUserVanishEvent) {
        if (event.isCancelled) return
        val user = event.user
        if (!isActive(user)) return
        val player = user.player() ?: return
        onEntity(player) {
            for (effect in effects) {
                val potionEffect = effect.toPotionEffect() ?: continue
                if (effect.usePacket) {
                    player.sendPotionEffectChange(player, potionEffect)
                } else {
                    player.addPotionEffect(potionEffect)
                }
            }
        }
    }

    @EventHandler
    private fun onUnVanish(event: PaperUserUnVanishEvent) {
        if (event.isCancelled) return
        val player = event.user.player() ?: return
        // Effects must be removed even if the feature was disabled per user while
        // the player was vanished, otherwise they stay forever.
        onEntity(player) { removeEffects(player) }
    }

    override fun disable(reload: Boolean) {
        for (player in onlinePlayers) {
            onEntity(player) { removeEffects(player) }
        }
        super.disable(reload)
    }

    private fun removeEffects(player: Player) {
        for (effect in effects.filter { !it.keepAfterAppear }) {
            val type = effect.toPotionEffect()?.type ?: continue
            if (effect.usePacket) {
                player.sendPotionEffectChangeRemove(player, type)
            } else {
                if (player.activePotionEffects.any { it.type == type && it.amplifier == effect.amplifier && it.isAmbient == effect.ambient && it.hasParticles() == effect.particles }) {
                    player.removePotionEffect(type)
                }
            }
        }
    }

    companion object {
        init {
            Config.registerSerializer(PotionEffectTypeSerializer)
        }
    }
}

@Serializable
class PotionEffectData(
    val usePacket: Boolean = true,
    val keepAfterAppear: Boolean = false,
    val type: String = PotionEffectType.NIGHT_VISION.name,
    val duration: Int = Int.MAX_VALUE,
    val amplifier: Int = 0,
    val ambient: Boolean = false,
    val particles: Boolean = false,
) {
    fun toPotionEffect(): PotionEffect? {
        val effectType = PotionEffectType.getByName(PotionEffectNames.resolve(type)) ?: run {
            warnUnknownPotionEffect(type)
            return null
        }
        return PotionEffect(
            effectType,
            if (duration == Int.MAX_VALUE) -1 else duration,
            amplifier,
            ambient,
            particles,
        )
    }
}

object PotionEffectTypeSerializer : KSerializer<PotionEffectType> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("name", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): PotionEffectType {
        val name = decoder.decodeString()
        return PotionEffectType.getByName(name) ?: throw IllegalArgumentException("Unknown PotionEffectType: $name")
    }

    override fun serialize(encoder: Encoder, value: PotionEffectType) {
        encoder.encodeString(value.name)
    }
}
