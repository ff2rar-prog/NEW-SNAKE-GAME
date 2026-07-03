package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "game_settings")
data class GameSettings(
    @PrimaryKey val id: Int = 1,
    val playerSpeed: Float = 5.0f,
    val playerColor: Long = 0xFF00FFCC, // Neon Turquoise
    val npcCount: Int = 4,
    val npcSpeed: Float = 3.5f,
    val foodCount: Int = 25,
    val godMode: Boolean = false,
    val isClassicGridMode: Boolean = false,
    val joystickSensitivity: Float = 1.0f,
    val initialSnakeLength: Int = 10,
    val obstacleCount: Int = 5,
    val wrapAround: Boolean = true,
    val gameDifficulty: String = "Medium",
    val arenaSize: Float = 1800f,
    val npcAIType: String = "Smarter", // Normal, Aggressive, Smarter, Cowardly
    val activeCostume: String = "Classic", // Classic, Cyber Punk, Rainbow Laser, Golden Dragon, Ghost Flame
    val bossSpawned: Boolean = false,
    val foodRainEnabled: Boolean = false,
    val particleIntensity: Float = 1.0f,
    val snakeThickness: Float = 14f,
    val extraFoodTypesEnabled: Boolean = true,
    val playerName: String = "SovereignSlither",
    val mapTheme: String = "Cyber Space", // Cyber Space, Toxic Swamp, Cosmic Void, Retro Arcade
    val enableSelfCollision: Boolean = false, // Defaults to false so player doesn't die on their own body
    val enableMute: Boolean = false
)

@Entity(tableName = "high_scores")
data class HighScore(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val playerName: String,
    val score: Int,
    val date: Long = System.currentTimeMillis()
)
