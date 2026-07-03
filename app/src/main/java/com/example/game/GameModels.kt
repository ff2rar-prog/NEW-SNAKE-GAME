package com.example.game

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color

enum class FoodType {
    NORMAL, GOLDEN, SPEED_BOOST, SHIELD, MAGNET, SLOW, GHOST, COSMIC_EXP, GIFT
}

data class Food(
    val id: Int,
    val position: Offset,
    val type: FoodType,
    val color: Color,
    val radius: Float,
    val scoreValue: Int
)

data class Obstacle(
    val id: Int,
    val position: Offset,
    val radius: Float,
    val color: Color
)

data class Snake(
    val id: String,
    val name: String,
    val segments: List<Offset>, // Index 0 is the head
    val angle: Float, // in radians, for continuous mode
    val direction: GridDirection, // for classic grid mode
    val color: Color,
    val isNPC: Boolean,
    val isDead: Boolean = false,
    val isBoosting: Boolean = false,
    val score: Int = 0,
    val speedBoostTicksLeft: Int = 0,
    val shieldTicksLeft: Int = 0,
    val isBoss: Boolean = false,
    val bodyRadius: Float = 14f,
    val costume: String = "Classic",
    val aiType: String = "Smarter",
    val magnetTicksLeft: Int = 0,
    val ghostTicksLeft: Int = 0
)

enum class GridDirection {
    UP, DOWN, LEFT, RIGHT;

    fun opposite(): GridDirection = when (this) {
        UP -> DOWN
        DOWN -> UP
        LEFT -> RIGHT
        RIGHT -> LEFT
    }
}

data class Particle(
    val id: Int,
    val position: Offset,
    val velocity: Offset,
    val color: Color,
    val alpha: Float,
    val life: Int,
    val maxLife: Int
)

enum class ActiveScreen {
    MAIN_MENU, GAME, ADMIN_PANEL, HIGH_SCORES
}
