package com.helydra.rpgServer

import com.helydra.rpgServer.listeners.PlayerAdvancementDoneListener
import com.helydra.rpgServer.worldgen.EngineChunkGenerator
import com.helydra.rpgServer.worldgen.NoiseCustomBiomeProvider
import com.helydra.rpgServer.worldgen.NoiseCustomHeightProvider
import com.helydra.rpgServer.worldgen.SimpleBiomeProvider
import com.helydra.rpgServer.worldgen.SimpleCustomBlockPalette
import com.helydra.rpgServer.worldgen.TerrainEngine
import org.bukkit.generator.ChunkGenerator
import org.bukkit.plugin.java.JavaPlugin
import org.bukkit.util.noise.SimplexNoiseGenerator

class RpgServer : JavaPlugin() {

    override fun onEnable() {
        server.pluginManager.registerEvents(PlayerAdvancementDoneListener(), this)
    }

    override fun onDisable() {

    }

//    override fun getDefaultWorldGenerator(worldName: String, id: String?): ChunkGenerator {
//        return EngineChunkGenerator(
//            TerrainEngine(
//                NoiseCustomHeightProvider(SimplexNoiseGenerator.getInstance()),
//                SimpleCustomBlockPalette(),
//                NoiseCustomBiomeProvider(SimplexNoiseGenerator.getInstance())
//            )
//        )
//    }

}
