package com.helydra.rpgServer.listeners

import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerAdvancementDoneEvent

class PlayerAdvancementDoneListener : Listener {

    @EventHandler
    fun onPlayerAdvancementDone(event: PlayerAdvancementDoneEvent) {
        val player = event.player
        val advancement = event.advancement

        if (advancement.key.namespace == "minecraft") {
            player.getAdvancementProgress(advancement).revokeCriteria(
                player.getAdvancementProgress(advancement).awardedCriteria.firstOrNull() ?: ""
            )
            event.message(null)
        }
    }
}