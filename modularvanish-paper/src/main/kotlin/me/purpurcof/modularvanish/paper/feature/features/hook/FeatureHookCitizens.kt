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
package me.purpurcof.modularvanish.paper.feature.features.hook

import net.citizensnpcs.api.ai.speech.SpeechContext
import net.citizensnpcs.api.ai.speech.event.NPCSpeechEvent
import net.citizensnpcs.api.ai.speech.event.SpeechEvent
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import me.purpurcof.modularvanish.api.VanishAPI
import me.purpurcof.modularvanish.api.feature.RegisteredFeature
import me.purpurcof.modularvanish.paper.api.PaperVanishUser.Companion.bukkitAdapt
import me.purpurcof.modularvanish.paper.api.ModularVanishPaperAPI.Companion.cachedVanishUser
import me.purpurcof.modularvanish.paper.feature.HookFeature
import me.purpurcof.modularvanish.internal.paper.registerListener
import kotlinx.serialization.Serializable
import com.charleskorn.kaml.YamlComment
import kotlinx.serialization.SerialName
import kotlinx.serialization.Transient

@RegisteredFeature
@Serializable
@SerialName("hook_citizens")
class FeatureHookCitizens(
    @YamlComment("Will cancel npc speech event if context of speech contains a vanished player")
    val checkSpeech: Boolean = true,
): HookFeature() {

    @Transient override val id = "hook_citizens"
    override var enabled: Boolean = true
    override val plugin: String = "Citizens"

    override fun enable() {
        if (hasPlugin()) {
            CitizensHookImpl(this)
        }
        super.enable()
    }

}

private class CitizensHookImpl(val feature: FeatureHookCitizens): Listener {

    init {
        registerListener(this)
    }

    @EventHandler
    private fun onNPCSpeech(event: NPCSpeechEvent) {
        if (!feature.checkSpeech) return
        if (!feature.isActive()) return
        val hasContext = checkContext(event.context)
        if (!hasContext) event.isCancelled = true
    }

    @EventHandler
    private fun onSpeech(event: SpeechEvent) {
        if (!feature.checkSpeech) return
        if (!feature.isActive()) return
        val hasContext = checkContext(event.context)
        if (!hasContext) event.isCancelled = true
    }

    private fun checkContext(context: SpeechContext): Boolean {
        val contains = VanishAPI.get().getCacheService().getVanishUsers().getVanished().filter { it.isOnline }.mapNotNull { it.bukkitAdapt().player() }.any { context.message.contains(it.name) }
        if (contains) return false

        val iterator = context.iterator()
        while (iterator.hasNext()) {
            val recipient = iterator.next()
            val player = recipient.getEntity() as? Player ?: continue
            val user = player.cachedVanishUser() ?: continue
            if (user.isVanished) {
                iterator.remove();
            }
        }

        return context.hasRecipients();
    }
}