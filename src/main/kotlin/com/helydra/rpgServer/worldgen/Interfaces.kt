package com.helydra.rpgServer.worldgen

import org.bukkit.Chunk
import org.bukkit.Material
import org.bukkit.block.Biome
import kotlin.random.Random

interface CustomHeightProvider {
    fun height(x: Int, z: Int, biome: CustomBiomes): Int
}

interface CustomBiomeProvider {
    fun biome(x: Int, z: Int, h: Int): CustomBiomes
}

interface CustomBlockPalette {
    fun blockFor(biome: CustomBiomes, y: Int, surfaceY: Int): Material
}

interface FeaturePlacer {
    fun placeFeatures(chunk: Chunk, random: Random)
}
