package com.helydra.rpgServer.worldgen

import io.papermc.paper.datapack.DatapackRegistrar
import io.papermc.paper.plugin.bootstrap.BootstrapContext
import io.papermc.paper.plugin.bootstrap.PluginBootstrap
import io.papermc.paper.plugin.lifecycle.event.handler.LifecycleEventHandler
import io.papermc.paper.plugin.lifecycle.event.registrar.RegistrarEvent
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents
import io.papermc.paper.registry.RegistryAccess
import io.papermc.paper.registry.RegistryKey
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.World
import org.bukkit.block.Biome
import org.bukkit.generator.BiomeProvider
import org.bukkit.generator.BlockPopulator
import org.bukkit.generator.ChunkGenerator
import org.bukkit.generator.WorldInfo
import org.bukkit.util.noise.SimplexNoiseGenerator
import java.util.Random
import kotlin.math.abs

class NoiseCustomHeightProvider(
    private val noise: SimplexNoiseGenerator,
    private val scale: Double = 0.01,
    private val octaves: Int = 4
) : CustomHeightProvider {

    override fun height(x: Int, z: Int, biome: CustomBiomes): Int {
        // 1. Compute base noise
        var noiseValue = 0.0
        var freq = scale
        var amp = 1.0

        repeat(octaves) {
            noiseValue += noise.noise(x * freq, z * freq) * amp
            freq *= 2
            amp *= 0.5
        }

        // noiseValue is now in [-1, 1]
        val normalizedNoise = (noiseValue + 1) / 2.0 // [0,1]

        // 2. Apply biome height rules
        val base = biome.baseHeight
        val amplitude = biome.heightAmplitude

        return (base + normalizedNoise * amplitude).toInt()
    }
}


val biomesMap = mapOf(
    CustomBiomes.HARD_DESERT to getBiome(NamespacedKey("rpgserver", "hard_desert")),
    CustomBiomes.DESERT_LAKE to getBiome(NamespacedKey("rpgserver", "desert_lake")),
    CustomBiomes.OCEAN to getBiome(NamespacedKey("rpgserver", "ocean")),
    CustomBiomes.MEDIUM_DESERT to getBiome(NamespacedKey("rpgserver", "medium_desert")),
    CustomBiomes.EASY_DESERT to getBiome(NamespacedKey("rpgserver", "easy_desert")),
    CustomBiomes.PLAINS to getBiome(NamespacedKey("rpgserver", "plains")),
    CustomBiomes.MOUNTAINS to getBiome(NamespacedKey("rpgserver", "mountains")),
    CustomBiomes.ORE_LANDS to getBiome(NamespacedKey("rpgserver", "ore_lands")),
)

fun biomeWeight(
    x: Int, z: Int,
    target: CustomBiomes,
    temperatureNoise: Double,
    humidityNoise: Double
): Double {
    val tDist = abs(target.temperature - temperatureNoise)
    val hDist = abs(target.downfall - humidityNoise)

    val dist = tDist + hDist

    return 1.0 / (1.0 + dist * 4.0) // smooth falloff
}

enum class CustomBiomes(
    val temperature: Double,
    val downfall: Double,
    val baseHeight: Int,
    val heightAmplitude: Int,
    val surface: Material,
    val underSurface: Material,
    val underground: Material
) {
    HARD_DESERT(2.0, 0.0, 70, 10, Material.RED_SAND, Material.RED_SANDSTONE, Material.TERRACOTTA),
    DESERT_LAKE(1.8, 0.2, 62, 5, Material.RED_SAND, Material.RED_SANDSTONE, Material.TERRACOTTA),
    OCEAN(0.5, 0.8, 50, 8, Material.SAND, Material.SANDSTONE, Material.STONE),
    MEDIUM_DESERT(1.6, 0.1, 68, 15, Material.SAND, Material.SANDSTONE, Material.STONE),
    EASY_DESERT(1.3, 0.2, 64, 12, Material.SAND, Material.SANDSTONE, Material.SMOOTH_SANDSTONE),
    PLAINS(0.8, 0.4, 62, 20, Material.GRASS_BLOCK, Material.DIRT, Material.STONE),
    MOUNTAINS(0.2, 0.3, 90, 40, Material.GRASS_BLOCK, Material.DIRT, Material.STONE),
    ORE_LANDS(1.0, 0.0, 75, 25, Material.STONE, Material.STONE, Material.STONE)
}



class NoiseCustomBiomeProvider(
    private val noise: SimplexNoiseGenerator,
    private val scale: Double = 0.001,
) : CustomBiomeProvider {
    override fun biome(x: Int, z: Int, h: Int): CustomBiomes {
        // Generate climate noise
        val tempNoise = noise.noise(x * scale, z * scale)
        val rainNoise = noise.noise((x + 9999) * scale, (z + 9999) * scale)

        // Normalize to vanilla ranges
        val temperature = ((tempNoise + 1) / 2.0) * 2.0     // 0.0 → 2.0
        val downfall = ((rainNoise + 1) / 2.0)              // 0.0 → 1.0

        // Find closest biome
        var bestBiome: CustomBiomes? = null
        var bestDistance = Double.MAX_VALUE

        for (entry in biomesMap.keys) {
            val dt = entry.temperature - temperature
            val dd = entry.downfall - downfall
            val dist = dt * dt + dd * dd

            if (dist < bestDistance) {
                bestDistance = dist
                bestBiome = entry
            }
        }

        return bestBiome ?: CustomBiomes.PLAINS
    }
}

class SimpleBiomeProvider : BiomeProvider() {
    override fun getBiome(
        worldInfo: WorldInfo,
        x: Int,
        y: Int,
        z: Int
    ): Biome {
        return biomesMap[NoiseCustomBiomeProvider(SimplexNoiseGenerator.getInstance()).biome(x, z, y)] ?: Biome.PLAINS
    }

    override fun getBiomes(worldInfo: WorldInfo): List<Biome?> {
        return biomesMap.values.toList()
    }
}

class SimpleCustomBlockPalette : CustomBlockPalette {
    override fun blockFor(biome: CustomBiomes, y: Int, surfaceY: Int): Material {
        return when {
            y == -64 -> Material.BEDROCK
            y == surfaceY -> biome.surface
            y < surfaceY && y > surfaceY - 5 -> biome.underSurface
            y <= surfaceY - 5 -> biome.underground
            y < 62 -> Material.WATER
            else -> Material.AIR
        }
    }
}

class TerrainEngine(
    private val customHeightProvider: CustomHeightProvider,
    private val customBlockPalette: CustomBlockPalette,
    private val noiseCustomBiomeProvider: NoiseCustomBiomeProvider
) {
    fun generateChunk(chunkData: ChunkGenerator.ChunkData, chunkX: Int, chunkZ: Int) {
        for (dx in 0 until 16) {
            for (dz in 0 until 16) {
                val x = chunkX * 16 + dx
                val z = chunkZ * 16 + dz

                val biome = noiseCustomBiomeProvider.biome(x, z, 0)
                val h = customHeightProvider.height(x, z, biome)

                for (y in -64..320) {
                    val block = customBlockPalette.blockFor(biome, y, h)
                    if (block != Material.AIR) {
                        chunkData.setBlock(dx, y, dz, block)
                    }
                }
            }
        }
    }
}


class EngineChunkGenerator(private val engine: TerrainEngine) : ChunkGenerator() {

    override fun getDefaultPopulators(world: World): List<BlockPopulator?> {
        return listOf(

        )
    }

    override fun getDefaultBiomeProvider(worldInfo: WorldInfo): BiomeProvider {
        return SimpleBiomeProvider()
    }

    override fun generateNoise(
        worldInfo: WorldInfo,
        random: Random,
        chunkX: Int,
        chunkZ: Int,
        chunkData: ChunkData
    ) {
        engine.generateChunk(chunkData, chunkX, chunkZ)
    }
}


class DatapackBootstrap : PluginBootstrap {
    override fun bootstrap(context: BootstrapContext) {
        val manager = context.getLifecycleManager()

        manager.registerEventHandler(
            LifecycleEvents.DATAPACK_DISCOVERY,
            LifecycleEventHandler { event: RegistrarEvent<DatapackRegistrar> ->
                val registrar = event.registrar()

                val uri = DatapackBootstrap::class.java
                    .getResource("/pack")
                    ?.toURI()
                    ?: throw IllegalStateException("Resource /pack not found")

                registrar.discoverPack(uri, "packId")
            }
        )
    }
}

fun getBiome(key: NamespacedKey): Biome? {
    return RegistryAccess.registryAccess().getRegistry(RegistryKey.BIOME).get(key)
}