package com.example.game

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GameDatabase
import com.example.data.GameRepository
import com.example.data.GameSettings
import com.example.data.HighScore
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.atan2
import kotlin.random.Random

enum class GameState {
    READY, RUNNING, PAUSED, GAME_OVER
}

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: GameRepository

    val settingsState: StateFlow<GameSettings>
    val topScoresState: StateFlow<List<HighScore>>

    // Active screen navigation
    var currentScreen by mutableStateOf(ActiveScreen.MAIN_MENU)
        private set

    // Game states
    var gameState by mutableStateOf(GameState.READY)
        private set

    var playerScore by mutableStateOf(0)
        private set

    // Entities in the active game
    var playerSnake by mutableStateOf<Snake?>(null)
    var npcSnakes by mutableStateOf<List<Snake>>(emptyList())
    var foods by mutableStateOf<List<Food>>(emptyList())
    var obstacles by mutableStateOf<List<Obstacle>>(emptyList())
    var particles by mutableStateOf<List<Particle>>(emptyList())
    var npcSlowDurationTicks by mutableStateOf(0)

    // Game loop control
    private var gameLoopJob: Job? = null
    val arenaSize: Float get() = settingsState.value.arenaSize
    private val gridCellSize = 30f // Width/Height of each cell in classic grid mode
    var gridTickCounter = 0
    private var particleIdCounter = 0

    // Joystick offsets
    var joystickOffset by mutableStateOf(Offset.Zero)

    // Predefined colors for the Admin Panel / custom skin selector
    val skinColors = listOf(
        Color(0xFF00FFCC), // Neon Cyan
        Color(0xFF39FF14), // Neon Lime
        Color(0xFFFF007F), // Neon Pink
        Color(0xFFFFCC00), // Neon Yellow
        Color(0xFFFF5E00), // Neon Orange
        Color(0xFF9D00FF), // Neon Purple
        Color(0xFF007FFF)  // Neon Blue
    )

    private val npcNames = listOf(
        "Slytherin", "Viper", "Anaconda", "Mamba", "Cobra", "Python", "Basilisk", 
        "Asp", "Krait", "Taipan", "Boa", "Sidewinder", "Naga", "Ouroboros"
    )

    init {
        val database = GameDatabase.getDatabase(application)
        repository = GameRepository(database)
        settingsState = repository.settingsFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = GameSettings()
        )
        topScoresState = repository.topScoresFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        // Initialize default settings in Room if not present
        viewModelScope.launch {
            val s = repository.getSettings()
            if (s.id != 1) {
                repository.saveSettings(GameSettings())
            }
        }

        // Collect settings and update SoundPlayer mute state in real-time
        viewModelScope.launch {
            settingsState.collect { settings ->
                GameSoundPlayer.isMuted = settings.enableMute
            }
        }
    }

    fun navigateTo(screen: ActiveScreen) {
        currentScreen = screen
        if (screen == ActiveScreen.GAME && gameState != GameState.RUNNING) {
            initGame()
        }
    }

    fun changeGameState(state: GameState) {
        gameState = state
        if (state == GameState.RUNNING) {
            startGameLoop()
        } else {
            stopGameLoop()
        }
    }

    fun updateSettings(updated: GameSettings) {
        viewModelScope.launch {
            repository.saveSettings(updated)
            // If in continuous game and NPC count or speed changed, sync live
            if (gameState == GameState.RUNNING || gameState == GameState.PAUSED) {
                syncSettingsWithLiveGame(updated)
            }
        }
    }

    private fun syncSettingsWithLiveGame(settings: GameSettings) {
        // Change player snake color
        playerSnake?.let { player ->
            playerSnake = player.copy(color = Color(settings.playerColor))
        }

        // Add or remove NPCs to match setting
        var currentNPCs = npcSnakes.filter { !it.isDead }.toMutableList()
        if (currentNPCs.size < settings.npcCount) {
            val needed = settings.npcCount - currentNPCs.size
            for (i in 0 until needed) {
                currentNPCs.add(spawnRandomNPC(settings))
            }
        } else if (currentNPCs.size > settings.npcCount) {
            currentNPCs = currentNPCs.take(settings.npcCount).toMutableList()
        }
        npcSnakes = currentNPCs

        // Adjust food count
        var currentFoods = foods.toMutableList()
        if (currentFoods.size < settings.foodCount) {
            val needed = settings.foodCount - currentFoods.size
            for (i in 0 until needed) {
                currentFoods.add(spawnFood(currentFoods.size + i))
            }
        } else if (currentFoods.size > settings.foodCount) {
            currentFoods = currentFoods.take(settings.foodCount).toMutableList()
        }
        foods = currentFoods

        // Regenerate obstacles
        if (obstacles.size != settings.obstacleCount) {
            generateObstacles(settings.obstacleCount)
        }
    }

    fun initGame() {
        val settings = settingsState.value
        playerScore = 0
        joystickOffset = Offset.Zero
        gridTickCounter = 0
        particles = emptyList()
        npcSlowDurationTicks = 0

        // Spawn player in the center
        val center = Offset(arenaSize / 2, arenaSize / 2)
        val initialSegments = mutableListOf<Offset>()
        
        if (settings.isClassicGridMode) {
            // Align center to grid cell
            val snappedX = (center.x / gridCellSize).toInt() * gridCellSize
            val snappedY = (center.y / gridCellSize).toInt() * gridCellSize
            for (i in 0 until settings.initialSnakeLength) {
                initialSegments.add(Offset(snappedX, snappedY + (i * gridCellSize)))
            }
            playerSnake = Snake(
                id = "player",
                name = settings.playerName,
                segments = initialSegments,
                angle = -Math.PI.toFloat() / 2, // UP
                direction = GridDirection.UP,
                color = Color(settings.playerColor),
                isNPC = false,
                bodyRadius = settings.snakeThickness,
                costume = settings.activeCostume
            )
        } else {
            // Continuous slither
            for (i in 0 until settings.initialSnakeLength) {
                initialSegments.add(Offset(center.x, center.y + (i * 15f)))
            }
            playerSnake = Snake(
                id = "player",
                name = settings.playerName,
                segments = initialSegments,
                angle = -Math.PI.toFloat() / 2,
                direction = GridDirection.UP,
                color = Color(settings.playerColor),
                isNPC = false,
                bodyRadius = settings.snakeThickness,
                costume = settings.activeCostume
            )
        }

        // Spawn NPCs
        val npcs = mutableListOf<Snake>()
        for (i in 0 until settings.npcCount) {
            npcs.add(spawnRandomNPC(settings))
        }
        
        // Spawn Mega Boss NPC if requested in settings
        if (settings.bossSpawned) {
            npcs.add(spawnBossNPC(settings))
        }
        npcSnakes = npcs

        // Spawn Foods (Multiply by 2 if Food Rain is active!)
        val spawnedFoods = mutableListOf<Food>()
        val initialFoodCount = if (settings.foodRainEnabled) settings.foodCount * 2 else settings.foodCount
        for (i in 0 until initialFoodCount) {
            spawnedFoods.add(spawnFood(i))
        }
        foods = spawnedFoods

        // Generate Obstacles
        generateObstacles(settings.obstacleCount)

        gameState = GameState.READY
    }

    private fun spawnRandomNPC(settings: GameSettings): Snake {
        val randName = npcNames.random()
        val randColor = skinColors.random()
        val headX = Random.nextFloat() * (arenaSize - 100f) + 50f
        val headY = Random.nextFloat() * (arenaSize - 100f) + 50f
        val head = Offset(headX, headY)
        val angle = Random.nextFloat() * Math.PI.toFloat() * 2f
        
        // Randomly sized snakes: some short/thin, some giants!
        val sizeMultiplier = if (Random.nextFloat() < 0.15f) {
            Random.nextFloat() * 1.5f + 1.5f // 1.5x - 3.0x giant size
        } else {
            Random.nextFloat() * 0.7f + 0.6f // 0.6x - 1.3x normal/small size
        }
        val length = (settings.initialSnakeLength * (sizeMultiplier * 0.9f).coerceAtLeast(0.5f)).toInt().coerceAtLeast(4)
        val thickness = settings.snakeThickness * sizeMultiplier
        
        // Random AI personalities: normal, aggressive, smarter, cowardly
        val aiPersonality = listOf("Normal", "Aggressive", "Smarter", "Cowardly").random()

        val segments = mutableListOf<Offset>()
        if (settings.isClassicGridMode) {
            val cellX = (headX / gridCellSize).toInt() * gridCellSize
            val cellY = (headY / gridCellSize).toInt() * gridCellSize
            val dir = GridDirection.values().random()
            for (i in 0 until length) {
                segments.add(Offset(cellX, cellY)) // start clumped or trail back
            }
            return Snake(
                id = "npc_${Random.nextInt()}",
                name = randName,
                segments = segments,
                angle = angle,
                direction = dir,
                color = randColor,
                isNPC = true,
                bodyRadius = thickness,
                aiType = aiPersonality
            )
        } else {
            for (i in 0 until length) {
                segments.add(Offset(head.x - cos(angle) * i * 15f, head.y - sin(angle) * i * 15f))
            }
            return Snake(
                id = "npc_${Random.nextInt()}",
                name = randName,
                segments = segments,
                angle = angle,
                direction = GridDirection.UP,
                color = randColor,
                isNPC = true,
                bodyRadius = thickness,
                aiType = aiPersonality
            )
        }
    }

    private fun spawnBossNPC(settings: GameSettings): Snake {
        val randColor = Color(0xFFFF003C) // Angry pulsing neon crimson
        val head = Offset(arenaSize / 4f, arenaSize / 4f)
        val angle = 0f
        val length = (settings.initialSnakeLength * 3).coerceAtLeast(20)
        val thickness = settings.snakeThickness * 2.5f // 2.5x thicker
        val segments = mutableListOf<Offset>()
        for (i in 0 until length) {
            segments.add(Offset(head.x - i * 12f, head.y))
        }
        return Snake(
            id = "boss_npc",
            name = "⚠️ MEGA BOSS VIPER ⚠️",
            segments = segments,
            angle = angle,
            direction = GridDirection.RIGHT,
            color = randColor,
            isNPC = true,
            isBoss = true,
            bodyRadius = thickness,
            aiType = "Boss"
        )
    }

    private fun spawnFood(id: Int): Food {
        val settings = settingsState.value
        val x = Random.nextFloat() * (arenaSize - 60f) + 30f
        val y = Random.nextFloat() * (arenaSize - 60f) + 30f
        
        val typeChance = Random.nextFloat()
        val type = if (settings.extraFoodTypesEnabled) {
            when {
                typeChance < 0.40f -> FoodType.NORMAL
                typeChance < 0.53f -> FoodType.GOLDEN
                typeChance < 0.63f -> FoodType.SPEED_BOOST
                typeChance < 0.70f -> FoodType.SHIELD
                typeChance < 0.77f -> FoodType.MAGNET
                typeChance < 0.83f -> FoodType.SLOW
                typeChance < 0.88f -> FoodType.GHOST
                typeChance < 0.94f -> FoodType.COSMIC_EXP
                else -> FoodType.GIFT
            }
        } else {
            when {
                typeChance < 0.65f -> FoodType.NORMAL
                typeChance < 0.80f -> FoodType.GOLDEN
                typeChance < 0.88f -> FoodType.SPEED_BOOST
                typeChance < 0.95f -> FoodType.SHIELD
                else -> FoodType.GIFT
            }
        }

        val color = when (type) {
            FoodType.NORMAL -> skinColors.random()
            FoodType.GOLDEN -> Color(0xFFFFD700) // Rich Gold
            FoodType.SPEED_BOOST -> Color(0xFF00E5FF) // Electric blue
            FoodType.SHIELD -> Color(0xFFFF3D00) // Neon Red/Orange
            FoodType.MAGNET -> Color(0xFFCC00FF) // Glowing purple magnet
            FoodType.SLOW -> Color(0xFF4CAF50) // Emerald Green
            FoodType.GHOST -> Color(0xFFEEEEEE) // Ghost White
            FoodType.COSMIC_EXP -> Color(0xFFFF007F) // Hot neon pink
            FoodType.GIFT -> Color(0xFFFF9800) // Neon Orange gift box color
        }

        val radius = when (type) {
            FoodType.NORMAL -> 7f
            FoodType.GOLDEN -> 11f
            FoodType.SPEED_BOOST -> 9f
            FoodType.SHIELD -> 9f
            FoodType.MAGNET -> 10f
            FoodType.SLOW -> 9f
            FoodType.GHOST -> 10f
            FoodType.COSMIC_EXP -> 14f
            FoodType.GIFT -> 16f
        }

        val scoreValue = when (type) {
            FoodType.NORMAL -> 1
            FoodType.GOLDEN -> 5
            FoodType.SPEED_BOOST -> 2
            FoodType.SHIELD -> 3
            FoodType.MAGNET -> 3
            FoodType.SLOW -> 2
            FoodType.GHOST -> 3
            FoodType.COSMIC_EXP -> 15
            FoodType.GIFT -> 20
        }

        return Food(id, Offset(x, y), type, color, radius, scoreValue)
    }

    private fun generateObstacles(count: Int) {
        val obsList = mutableListOf<Obstacle>()
        for (i in 0 until count) {
            val radius = Random.nextFloat() * 20f + 20f // 20f to 40f radius
            // Avoid placing right in the center (player spawning point)
            var x = Random.nextFloat() * (arenaSize - 200f) + 100f
            var y = Random.nextFloat() * (arenaSize - 200f) + 100f
            val center = Offset(arenaSize / 2, arenaSize / 2)
            while ((Offset(x, y) - center).getDistance() < 150f) {
                x = Random.nextFloat() * (arenaSize - 200f) + 100f
                y = Random.nextFloat() * (arenaSize - 200f) + 100f
            }
            obsList.add(Obstacle(i, Offset(x, y), radius, Color(0xFF475569))) // Slate color
        }
        obstacles = obsList
    }

    private fun startGameLoop() {
        stopGameLoop()
        gameLoopJob = viewModelScope.launch {
            while (gameState == GameState.RUNNING) {
                updateGame()
                delay(20) // ~50 FPS
            }
        }
    }

    private fun stopGameLoop() {
        gameLoopJob?.cancel()
        gameLoopJob = null
    }

    private fun updateGame() {
        val settings = settingsState.value
        
        // 1. Update Particles (always continuous)
        updateParticles()

        // 2. Perform movement and steering
        if (settings.isClassicGridMode) {
            updateGridMode(settings)
        } else {
            updateContinuousMode(settings)
        }
    }

    private fun updateParticles() {
        particles = particles.mapNotNull { p ->
            if (p.life <= 0) null
            else p.copy(
                position = p.position + p.velocity,
                alpha = p.life.toFloat() / p.maxLife.toFloat(),
                life = p.life - 1
            )
        }
    }

    private fun spawnParticles(pos: Offset, color: Color, count: Int = 10) {
        val newList = particles.toMutableList()
        for (i in 0 until count) {
            val angle = Random.nextFloat() * Math.PI.toFloat() * 2f
            val speed = Random.nextFloat() * 4f + 1f
            val velocity = Offset(cos(angle) * speed, sin(angle) * speed)
            val life = Random.nextInt(15, 35)
            newList.add(
                Particle(
                    id = particleIdCounter++,
                    position = pos,
                    velocity = velocity,
                    color = color,
                    alpha = 1f,
                    life = life,
                    maxLife = life
                )
            )
        }
        particles = newList
    }

    private fun updateContinuousMode(settings: GameSettings) {
        // Ensure player is alive
        val player = playerSnake ?: return
        if (player.isDead) return

        val head = player.segments.first()

        // Decent NPC slow ticks
        if (npcSlowDurationTicks > 0) {
            npcSlowDurationTicks--
        }

        // -- MAGNET POWERUP PULL --
        if (player.magnetTicksLeft > 0 && foods.isNotEmpty()) {
            foods = foods.map { f ->
                val dist = (f.position - head).getDistance()
                if (dist < 220f) {
                    val diff = head - f.position
                    val len = diff.getDistance()
                    if (len > 0f) {
                        val pullForce = 8.0f
                        f.copy(position = f.position + (diff / len) * pullForce)
                    } else f
                } else f
            }
        }

        // -- PLAYER MOVEMENT --
        var playerAngle = player.angle
        if (joystickOffset != Offset.Zero) {
            // Steering towards joystick angle
            val targetAngle = atan2(joystickOffset.y, joystickOffset.x)
            val angleDiff = normalizeAngle(targetAngle - playerAngle)
            val turnSpeed = 0.15f * settings.joystickSensitivity // radians per frame (extremely responsive 360)
            playerAngle += clamp(angleDiff, -turnSpeed, turnSpeed)
        }

        // Player speed
        var speed = settings.playerSpeed
        val isBoosting = player.isBoosting && player.segments.size > 8
        if (isBoosting) {
            speed *= 1.8f
            // Play synthesized engine acceleration boost tone
            if (gridTickCounter % 15 == 0) {
                GameSoundPlayer.playBoost()
            }
        }
        if (player.speedBoostTicksLeft > 0) {
            speed *= 1.5f
        }

        var newHead = head + Offset(cos(playerAngle) * speed, sin(playerAngle) * speed)

        // Handle boundaries
        if (settings.wrapAround) {
            newHead = wrapOffset(newHead)
        } else {
            if (isOutOfBounds(newHead) && !settings.godMode && player.shieldTicksLeft <= 0) {
                handlePlayerDeath()
                return
            } else if (isOutOfBounds(newHead)) {
                newHead = clampOffsetToArena(newHead)
            }
        }

        // Speed boost length tax
        val finalSegments = player.segments.toMutableList()
        var boostFlag = player.isBoosting
        if (isBoosting && gridTickCounter % 15 == 0) {
            // Consume last segment as particles
            if (finalSegments.size > 8) {
                val tail = finalSegments.removeAt(finalSegments.size - 1)
                spawnParticles(tail, player.color, 4)
            } else {
                boostFlag = false
            }
        }

        // Keep segments following head (spacing depends on snake thickness slightly for aesthetic smoothness)
        val segmentSpacing = 14f + (player.bodyRadius * 0.12f).coerceAtMost(6f)
        val updatedSegments = followSegments(newHead, finalSegments, segmentSpacing)
        
        var shieldTicks = player.shieldTicksLeft
        if (shieldTicks > 0) shieldTicks--
        var pBoostTicks = player.speedBoostTicksLeft
        if (pBoostTicks > 0) pBoostTicks--
        var magnetTicks = player.magnetTicksLeft
        if (magnetTicks > 0) magnetTicks--
        var ghostTicks = player.ghostTicksLeft
        if (ghostTicks > 0) ghostTicks--

        playerSnake = player.copy(
            segments = updatedSegments,
            angle = playerAngle,
            isBoosting = boostFlag,
            shieldTicksLeft = shieldTicks,
            speedBoostTicksLeft = pBoostTicks,
            magnetTicksLeft = magnetTicks,
            ghostTicksLeft = ghostTicks
        )

        // -- NPC MOVEMENT & AI --
        val currentNPCs = npcSnakes.map { npc ->
            if (npc.isDead) return@map npc

            var npcAngle = npc.angle
            var npcSegments = npc.segments.toMutableList()
            val npcHead = npcSegments.first()

            var targetAngle = npc.angle
            var threatDetected = false
            
            val aiPersonality = if (npc.aiType.isNotEmpty()) npc.aiType else settings.npcAIType
            
            // Speed calculation
            var npcSpeed = if (npc.isBoss) settings.npcSpeed * 0.8f else settings.npcSpeed
            if (npcSlowDurationTicks > 0) {
                npcSpeed *= 0.5f // Frozen time!
            }
            
            // Speed boost check
            var isNpcBoosting = npc.isBoosting
            if (npc.segments.size > 12 && Random.nextFloat() < 0.05f) {
                isNpcBoosting = !isNpcBoosting
            }
            if (isNpcBoosting) {
                npcSpeed *= 1.6f
            }

            // 1. Avoid walls
            if (!settings.wrapAround) {
                val distToLeft = npcHead.x
                val distToRight = arenaSize - npcHead.x
                val distToTop = npcHead.y
                val distToBottom = arenaSize - npcHead.y
                val wallMargin = npc.bodyRadius + 80f

                if (distToLeft < wallMargin && cos(npcAngle) < 0) {
                    targetAngle = 0f // turn right
                    threatDetected = true
                } else if (distToRight < wallMargin && cos(npcAngle) > 0) {
                    targetAngle = Math.PI.toFloat() // turn left
                    threatDetected = true
                } else if (distToTop < wallMargin && sin(npcAngle) < 0) {
                    targetAngle = Math.PI.toFloat() / 2f // turn down
                    threatDetected = true
                } else if (distToBottom < wallMargin && sin(npcAngle) > 0) {
                    targetAngle = -Math.PI.toFloat() / 2f // turn up
                    threatDetected = true
                }
            }

            // 2. Avoid Deadly Obstacles
            if (!threatDetected) {
                val closestObs = obstacles.minByOrNull { (it.position - npcHead).getDistance() }
                if (closestObs != null) {
                    val dist = (closestObs.position - npcHead).getDistance()
                    if (dist < closestObs.radius + npc.bodyRadius + 60f) {
                        val angleToObs = atan2(closestObs.position.y - npcHead.y, closestObs.position.x - npcHead.x)
                        targetAngle = angleToObs + Math.PI.toFloat() // steer directly opposite
                        threatDetected = true
                    }
                }
            }

            // 3. Avoid other snakes' bodies (Advanced weaving!)
            if (!threatDetected && aiPersonality != "Normal") {
                var collisionThreat = false
                var closestSegDist = 1000f
                var closestSegPos = Offset.Zero

                // Avoid player's body
                playerSnake?.let { p ->
                    if (!p.isDead && p.ghostTicksLeft <= 0) {
                        for (seg in p.segments) {
                            val dist = (seg - npcHead).getDistance()
                            val clearance = npc.bodyRadius + 50f
                            if (dist < clearance && dist < closestSegDist) {
                                closestSegDist = dist
                                closestSegPos = seg
                                collisionThreat = true
                            }
                        }
                    }
                }

                // Avoid other NPCs' bodies
                for (otherNpc in npcSnakes) {
                    if (otherNpc.id == npc.id || otherNpc.isDead) continue
                    for (seg in otherNpc.segments) {
                        val dist = (seg - npcHead).getDistance()
                        val clearance = npc.bodyRadius + otherNpc.bodyRadius + 40f
                        if (dist < clearance && dist < closestSegDist) {
                            closestSegDist = dist
                            closestSegPos = seg
                            collisionThreat = true
                        }
                    }
                }

                if (collisionThreat) {
                    val angleToThreat = atan2(closestSegPos.y - npcHead.y, closestSegPos.x - npcHead.x)
                    val relativeAngle = normalizeAngle(angleToThreat - npcAngle)
                    targetAngle = if (relativeAngle > 0) {
                        npcAngle - 0.75f // Steer left
                    } else {
                        npcAngle + 0.75f // Steer right
                    }
                    threatDetected = true
                    if (npc.segments.size > 10) {
                        isNpcBoosting = true
                    }
                }
            }

            // 4. Seeks objectives (Foods / Hunting Player)
            if (!threatDetected) {
                when (aiPersonality) {
                    "Aggressive" -> {
                        val pSnake = playerSnake
                        if (pSnake != null && !pSnake.isDead && (pSnake.segments.first() - npcHead).getDistance() < 350f) {
                            val pHead = pSnake.segments.first()
                            val playerMoveDir = Offset(cos(pSnake.angle), sin(pSnake.angle))
                            val targetLeadPos = pHead + playerMoveDir * 60f
                            targetAngle = atan2(targetLeadPos.y - npcHead.y, targetLeadPos.x - npcHead.x)
                            
                            if ((pHead - npcHead).getDistance() < 130f && npc.segments.size > 8) {
                                isNpcBoosting = true
                            }
                        } else {
                            val closestFood = foods.minByOrNull { (it.position - npcHead).getDistance() }
                            if (closestFood != null) {
                                targetAngle = atan2(closestFood.position.y - npcHead.y, closestFood.position.x - npcHead.x)
                            }
                        }
                    }
                    "Smarter" -> {
                        val highTierFood = foods.filter { 
                            (it.type == FoodType.COSMIC_EXP || it.type == FoodType.GOLDEN || it.type != FoodType.NORMAL) &&
                            (it.position - npcHead).getDistance() < 350f
                        }.minByOrNull { (it.position - npcHead).getDistance() }

                        val targetFood = highTierFood ?: foods.minByOrNull { (it.position - npcHead).getDistance() }
                        if (targetFood != null) {
                            targetAngle = atan2(targetFood.position.y - npcHead.y, targetFood.position.x - npcHead.x)
                            if (targetFood.type == FoodType.COSMIC_EXP && (targetFood.position - npcHead).getDistance() < 150f) {
                                isNpcBoosting = true
                            }
                        }
                    }
                    "Cowardly" -> {
                        val pSnake = playerSnake
                        if (pSnake != null && !pSnake.isDead && (pSnake.segments.first() - npcHead).getDistance() < 240f) {
                            val pHead = pSnake.segments.first()
                            val angleToPlayer = atan2(pHead.y - npcHead.y, pHead.x - npcHead.x)
                            targetAngle = angleToPlayer + Math.PI.toFloat()
                            isNpcBoosting = false
                        } else {
                            val closestFood = foods.minByOrNull { (it.position - npcHead).getDistance() }
                            if (closestFood != null) {
                                targetAngle = atan2(closestFood.position.y - npcHead.y, closestFood.position.x - npcHead.x)
                            }
                        }
                    }
                    else -> { // "Normal" or "Boss"
                        val closestFood = foods.minByOrNull { (it.position - npcHead).getDistance() }
                        if (closestFood != null) {
                            targetAngle = atan2(closestFood.position.y - npcHead.y, closestFood.position.x - npcHead.x)
                        }
                    }
                }
            }

            // Steer smoothly towards target
            val angleDiff = normalizeAngle(targetAngle - npcAngle)
            val turnFactor = if (threatDetected) 0.12f else 0.07f
            npcAngle += clamp(angleDiff, -turnFactor, turnFactor)

            var npcNewHead = npcHead + Offset(cos(npcAngle) * npcSpeed, sin(npcAngle) * npcSpeed)
            if (settings.wrapAround) {
                npcNewHead = wrapOffset(npcNewHead)
            } else {
                if (isOutOfBounds(npcNewHead)) {
                    npcNewHead = clampOffsetToArena(npcNewHead)
                    npcAngle += Math.PI.toFloat()
                }
            }

            val spacing = 12f + (npc.bodyRadius * 0.15f).coerceAtMost(5f)
            val npcUpdatedSegments = followSegments(npcNewHead, npcSegments, spacing)

            npc.copy(
                segments = npcUpdatedSegments,
                angle = npcAngle,
                isBoosting = isNpcBoosting
            )
        }
        npcSnakes = currentNPCs

        // -- COLLISIONS & TRIGGERS --
        checkCollisionsContinuous(settings)
        
        gridTickCounter++
    }

    private fun checkCollisionsContinuous(settings: GameSettings) {
        val player = playerSnake ?: return
        if (player.isDead) return
        val pHead = player.segments.first()

        // 1. Player eating food
        val remainingFoods = foods.toMutableList()
        var foodEatenCount = 0
        val pIsInvincible = settings.godMode || player.shieldTicksLeft > 0 || player.ghostTicksLeft > 0

        for (i in remainingFoods.indices.reversed()) {
            val f = remainingFoods[i]
            // Eating range depends on player head size
            val eatRange = f.radius + player.bodyRadius + 8f
            if ((f.position - pHead).getDistance() < eatRange) {
                // Player eats food!
                playerScore += f.scoreValue
                foodEatenCount++
                spawnParticles(f.position, f.color, 12)
                
                // Grow player snake
                val growBy = f.scoreValue
                val updatedSegments = player.segments.toMutableList()
                val tail = updatedSegments.lastOrNull() ?: pHead
                for (g in 0 until growBy) {
                    updatedSegments.add(tail)
                }

                // Apply power-ups and play retro sounds
                var shield = player.shieldTicksLeft
                var speedBoost = player.speedBoostTicksLeft
                var magnet = player.magnetTicksLeft
                var ghost = player.ghostTicksLeft
                
                when (f.type) {
                    FoodType.NORMAL -> GameSoundPlayer.playEat()
                    FoodType.GOLDEN, FoodType.COSMIC_EXP -> GameSoundPlayer.playSpecialEat()
                    FoodType.SHIELD -> {
                        shield = 400 // ~8 seconds
                        GameSoundPlayer.playPowerup()
                    }
                    FoodType.SPEED_BOOST -> {
                        speedBoost = 250 // ~5 seconds
                        GameSoundPlayer.playPowerup()
                    }
                    FoodType.MAGNET -> {
                        magnet = 400 // ~8 seconds
                        GameSoundPlayer.playPowerup()
                    }
                    FoodType.GHOST -> {
                        ghost = 300 // ~6 seconds
                        GameSoundPlayer.playPowerup()
                    }
                    FoodType.SLOW -> {
                        npcSlowDurationTicks = 300 // ~6 seconds
                        GameSoundPlayer.playPowerup()
                    }
                    FoodType.GIFT -> {
                        shield = 400
                        magnet = 400
                        ghost = 300
                        speedBoost = 250
                        spawnParticles(f.position, Color(0xFFFF9800), 30) // Golden gift splash
                        GameSoundPlayer.playGift()
                    }
                }

                playerSnake = player.copy(
                    segments = updatedSegments,
                    score = playerScore,
                    shieldTicksLeft = shield,
                    speedBoostTicksLeft = speedBoost,
                    magnetTicksLeft = magnet,
                    ghostTicksLeft = ghost
                )

                remainingFoods.removeAt(i)
            }
        }

        // 2. NPCs eating food
        val updatedNPCs = npcSnakes.map { npc ->
            if (npc.isDead) return@map npc
            val nHead = npc.segments.first()
            var nSegments = npc.segments.toMutableList()
            var ateCount = 0

            for (i in remainingFoods.indices.reversed()) {
                val f = remainingFoods[i]
                val eatRange = f.radius + npc.bodyRadius + 8f
                if ((f.position - nHead).getDistance() < eatRange) {
                    ateCount += f.scoreValue
                    spawnParticles(f.position, f.color, 8)
                    val tail = nSegments.lastOrNull() ?: nHead
                    for (g in 0 until f.scoreValue) {
                        nSegments.add(tail)
                    }
                    remainingFoods.removeAt(i)
                }
            }
            if (ateCount > 0) {
                npc.copy(segments = nSegments, score = npc.score + ateCount)
            } else {
                npc
            }
        }
        npcSnakes = updatedNPCs

        // Respawn eaten food to keep count constant
        val maxTargetFoodCount = if (settings.foodRainEnabled) settings.foodCount * 2 else settings.foodCount
        while (remainingFoods.size < maxTargetFoodCount) {
            remainingFoods.add(spawnFood(Random.nextInt()))
        }
        foods = remainingFoods

        // 3. Player colliding with obstacles
        if (!pIsInvincible) {
            for (obs in obstacles) {
                if ((obs.position - pHead).getDistance() < obs.radius + player.bodyRadius - 2f) {
                    handlePlayerDeath()
                    return
                }
            }
        }

        // 4. NPCs colliding with obstacles (Mega Boss destroys obstacles instead!)
        npcSnakes = npcSnakes.map { npc ->
            if (npc.isDead) return@map npc
            val nHead = npc.segments.first()
            var collided = false
            var hitObs: Obstacle? = null
            for (obs in obstacles) {
                if ((obs.position - nHead).getDistance() < obs.radius + npc.bodyRadius - 2f) {
                    collided = true
                    hitObs = obs
                    break
                }
            }
            if (collided && hitObs != null) {
                if (npc.isBoss) {
                    // Boss smashes through and vaporizes solid obstacles!
                    spawnParticles(hitObs.position, hitObs.color, 25)
                    obstacles = obstacles.filter { it.id != hitObs.id }
                    npc
                } else {
                    spawnParticles(nHead, npc.color, 15)
                    explodeNPCIntoFood(npc)
                    npc.copy(isDead = true)
                }
            } else {
                npc
            }
        }

        // 5. Head-to-Body collisions (The primary Slither.io mechanic)
        // If Player hits an NPC's body -> Player dies (unless invincible)
        if (!pIsInvincible) {
            var hitNpc = false
            for (npc in npcSnakes) {
                if (npc.isDead) continue
                // Skip head to avoid head-on clipping
                for (segment in npc.segments.drop(1)) {
                    val tolerance = player.bodyRadius + npc.bodyRadius - 2f
                    if ((segment - pHead).getDistance() < tolerance) {
                        hitNpc = true
                        break
                    }
                }
                if (hitNpc) break
            }
            if (hitNpc) {
                handlePlayerDeath()
                return
            }
        }

        // If NPC hits Player's body or another NPC's body -> NPC dies
        npcSnakes = npcSnakes.map { npc ->
            if (npc.isDead) return@map npc
            val nHead = npc.segments.first()
            var died = false

            // Check against player body
            playerSnake?.let { p ->
                if (!p.isDead && p.ghostTicksLeft <= 0) {
                    for (seg in p.segments) {
                        val tolerance = npc.bodyRadius + p.bodyRadius - 2f
                        if ((seg - nHead).getDistance() < tolerance) {
                            died = true
                            break
                        }
                    }
                }
            }

            // Check against other NPCs
            if (!died) {
                for (otherNpc in npcSnakes) {
                    if (otherNpc.id == npc.id || otherNpc.isDead) continue
                    for (seg in otherNpc.segments) {
                        val tolerance = npc.bodyRadius + otherNpc.bodyRadius - 2f
                        if ((seg - nHead).getDistance() < tolerance) {
                            died = true
                            break
                        }
                    }
                    if (died) break
                }
            }

            if (died) {
                spawnParticles(nHead, npc.color, 15)
                explodeNPCIntoFood(npc)
                npc.copy(isDead = true)
            } else {
                npc
            }
        }

        // Respawn dead NPCs to maintain counts
        val aliveNPCs = npcSnakes.filter { !it.isDead }.toMutableList()
        while (aliveNPCs.size < settings.npcCount) {
            aliveNPCs.add(spawnRandomNPC(settings))
        }
        npcSnakes = aliveNPCs
    }

    private fun explodeNPCIntoFood(npc: Snake) {
        val currentFoods = foods.toMutableList()
        // Place a small normal pellet at every 3rd body segment
        npc.segments.forEachIndexed { index, pos ->
            if (index % 3 == 0) {
                currentFoods.add(
                    Food(
                        id = Random.nextInt(),
                        position = pos,
                        type = FoodType.NORMAL,
                        color = npc.color,
                        radius = 6f,
                        scoreValue = 1
                    )
                )
            }
        }
        foods = currentFoods
    }

    private fun handlePlayerDeath() {
        val player = playerSnake ?: return
        spawnParticles(player.segments.first(), player.color, 30)
        
        // Play epic down-sweep death sound
        GameSoundPlayer.playDeath()
        
        // Explode player body into gold food as a penalty/reward
        val currentFoods = foods.toMutableList()
        player.segments.forEachIndexed { index, pos ->
            if (index % 3 == 0) {
                currentFoods.add(
                    Food(
                        id = Random.nextInt(),
                        position = pos,
                        type = FoodType.GOLDEN,
                        color = Color(0xFFFFD700),
                        radius = 8f,
                        scoreValue = 2
                    )
                )
            }
        }
        foods = currentFoods

        playerSnake = player.copy(isDead = true)
        changeGameState(GameState.GAME_OVER)

        // Save high score with dynamic custom player name
        viewModelScope.launch {
            repository.insertHighScore(settingsState.value.playerName, playerScore)
        }
    }

    // -- CLASSIC GRID MODE UPDATE LOOP --
    private fun updateGridMode(settings: GameSettings) {
        // Run grid movement slower (e.g., once every 8 game loop ticks for speed 5.0)
        // Tick delay based on speed setting: e.g. delay = 12 - speed.toInt()
        val speedFactor = clamp(settings.playerSpeed, 2f, 12f)
        val tickThreshold = (14 - speedFactor).toInt().coerceAtLeast(3)

        if (gridTickCounter % tickThreshold == 0) {
            moveGridPlayer(settings)
            moveGridNPCs(settings)
            checkCollisionsGrid(settings)
        }
        gridTickCounter++
    }

    private fun moveGridPlayer(settings: GameSettings) {
        val player = playerSnake ?: return
        if (player.isDead) return

        // Translate joystickOffset to GridDirection
        var currentDir = player.direction
        if (joystickOffset != Offset.Zero) {
            val adx = Math.abs(joystickOffset.x)
            val ady = Math.abs(joystickOffset.y)
            val joystickDir = if (adx > ady) {
                if (joystickOffset.x > 0) GridDirection.RIGHT else GridDirection.LEFT
            } else {
                if (joystickOffset.y > 0) GridDirection.DOWN else GridDirection.UP
            }
            // Cannot instantly reverse into yourself
            if (joystickDir != player.direction.opposite()) {
                currentDir = joystickDir
            }
        }

        val head = player.segments.first()
        var newHead = when (currentDir) {
            GridDirection.UP -> head + Offset(0f, -gridCellSize)
            GridDirection.DOWN -> head + Offset(0f, gridCellSize)
            GridDirection.LEFT -> head + Offset(-gridCellSize, 0f)
            GridDirection.RIGHT -> head + Offset(gridCellSize, 0f)
        }

        if (settings.wrapAround) {
            newHead = wrapGridOffset(newHead)
        } else {
            if (isOutOfBoundsGrid(newHead) && !settings.godMode && player.shieldTicksLeft <= 0) {
                handlePlayerDeath()
                return
            } else if (isOutOfBoundsGrid(newHead)) {
                newHead = clampGridOffsetToArena(newHead)
            }
        }

        // Shift segments: new segment added at front, tail removed (unless growing)
        val newSegments = mutableListOf<Offset>()
        newSegments.add(newHead)
        newSegments.addAll(player.segments.dropLast(1)) // standard move is shift-right

        var shieldTicks = player.shieldTicksLeft
        if (shieldTicks > 0) shieldTicks--

        playerSnake = player.copy(
            segments = newSegments,
            direction = currentDir,
            shieldTicksLeft = shieldTicks
        )
    }

    private fun moveGridNPCs(settings: GameSettings) {
        val currentNPCs = npcSnakes.map { npc ->
            if (npc.isDead) return@map npc

            // Simple NPC AI for grid mode: steer towards closest food, avoid obstacles
            val head = npc.segments.first()
            var npcDir = npc.direction

            // AI Decision: 25% chance to steer towards food or avoid obstacles on each movement step
            if (Random.nextFloat() < 0.4f) {
                val possibleDirections = GridDirection.values().filter { it != npc.direction.opposite() }
                if (possibleDirections.isNotEmpty()) {
                    // Try to choose direction that brings us closer to a food pellet
                    val closestFood = foods.minByOrNull { (it.position - head).getDistance() }
                    if (closestFood != null) {
                        val targetFoodOffset = closestFood.position - head
                        npcDir = possibleDirections.minByOrNull { dir ->
                            val checkOffset = when (dir) {
                                GridDirection.UP -> Offset(0f, -gridCellSize)
                                GridDirection.DOWN -> Offset(0f, gridCellSize)
                                GridDirection.LEFT -> Offset(-gridCellSize, 0f)
                                GridDirection.RIGHT -> Offset(gridCellSize, 0f)
                            }
                            (targetFoodOffset - checkOffset).getDistance()
                        } ?: npc.direction
                    }
                }
            }

            var newHead = when (npcDir) {
                GridDirection.UP -> head + Offset(0f, -gridCellSize)
                GridDirection.DOWN -> head + Offset(0f, gridCellSize)
                GridDirection.LEFT -> head + Offset(-gridCellSize, 0f)
                GridDirection.RIGHT -> head + Offset(gridCellSize, 0f)
            }

            if (settings.wrapAround) {
                newHead = wrapGridOffset(newHead)
            } else {
                if (isOutOfBoundsGrid(newHead)) {
                    newHead = clampGridOffsetToArena(newHead)
                    // Pick a random valid direction to not get stuck
                    npcDir = GridDirection.values().filter { it != npcDir.opposite() }.random()
                }
            }

            val newSegments = mutableListOf<Offset>()
            newSegments.add(newHead)
            newSegments.addAll(npc.segments.dropLast(1))

            npc.copy(
                segments = newSegments,
                direction = npcDir
            )
        }
        npcSnakes = currentNPCs
    }

    private fun checkCollisionsGrid(settings: GameSettings) {
        val player = playerSnake ?: return
        if (player.isDead) return
        val pHead = player.segments.first()
        val pIsInvincible = settings.godMode || player.shieldTicksLeft > 0

        // 1. Player eating food (grid cell match threshold is larger to allow easy eating)
        val remainingFoods = foods.toMutableList()
        for (i in remainingFoods.indices.reversed()) {
            val f = remainingFoods[i]
            if ((f.position - pHead).getDistance() < gridCellSize * 1.1f) {
                playerScore += f.scoreValue
                spawnParticles(f.position, f.color, 10)

                // Grow Player: append copy of tail to segments
                val updatedSegments = player.segments.toMutableList()
                val tail = updatedSegments.lastOrNull() ?: pHead
                for (g in 0 until f.scoreValue) {
                    updatedSegments.add(tail)
                }

                var shield = player.shieldTicksLeft
                var speedBoost = player.speedBoostTicksLeft
                var magnet = player.magnetTicksLeft
                var ghost = player.ghostTicksLeft

                when (f.type) {
                    FoodType.NORMAL -> GameSoundPlayer.playEat()
                    FoodType.GOLDEN, FoodType.COSMIC_EXP -> GameSoundPlayer.playSpecialEat()
                    FoodType.SHIELD -> {
                        shield = 100
                        GameSoundPlayer.playPowerup()
                    }
                    FoodType.SPEED_BOOST -> {
                        speedBoost = 100
                        GameSoundPlayer.playPowerup()
                    }
                    FoodType.MAGNET -> {
                        magnet = 100
                        GameSoundPlayer.playPowerup()
                    }
                    FoodType.GHOST -> {
                        ghost = 100
                        GameSoundPlayer.playPowerup()
                    }
                    FoodType.SLOW -> {
                        npcSlowDurationTicks = 100
                        GameSoundPlayer.playPowerup()
                    }
                    FoodType.GIFT -> {
                        shield = 100
                        magnet = 100
                        ghost = 100
                        speedBoost = 100
                        spawnParticles(f.position, Color(0xFFFF9800), 20)
                        GameSoundPlayer.playGift()
                    }
                }

                playerSnake = player.copy(
                    segments = updatedSegments,
                    score = playerScore,
                    shieldTicksLeft = shield,
                    speedBoostTicksLeft = speedBoost,
                    magnetTicksLeft = magnet,
                    ghostTicksLeft = ghost
                )
                remainingFoods.removeAt(i)
            }
        }

        // 2. NPCs eating food in grid
        val updatedNPCs = npcSnakes.map { npc ->
            if (npc.isDead) return@map npc
            val nHead = npc.segments.first()
            var nSegments = npc.segments.toMutableList()
            var ateCount = 0

            for (i in remainingFoods.indices.reversed()) {
                val f = remainingFoods[i]
                if ((f.position - nHead).getDistance() < gridCellSize * 1.1f) {
                    ateCount++
                    spawnParticles(f.position, f.color, 6)
                    val tail = nSegments.lastOrNull() ?: nHead
                    for (g in 0 until f.scoreValue) {
                        nSegments.add(tail)
                    }
                    remainingFoods.removeAt(i)
                }
            }
            if (ateCount > 0) {
                npc.copy(segments = nSegments, score = npc.score + ateCount)
            } else {
                npc
            }
        }
        npcSnakes = updatedNPCs

        // Respawn eaten food
        while (remainingFoods.size < settings.foodCount) {
            remainingFoods.add(spawnFood(Random.nextInt()))
        }
        foods = remainingFoods

        // 3. Obstacle collisions
        if (!pIsInvincible) {
            for (obs in obstacles) {
                if ((obs.position - pHead).getDistance() < obs.radius + gridCellSize * 0.5f) {
                    handlePlayerDeath()
                    return
                }
            }
        }

        // NPCs hit obstacles
        npcSnakes = npcSnakes.map { npc ->
            if (npc.isDead) return@map npc
            val nHead = npc.segments.first()
            var collided = false
            for (obs in obstacles) {
                if ((obs.position - nHead).getDistance() < obs.radius + gridCellSize * 0.5f) {
                    collided = true
                    break
                }
            }
            if (collided) {
                spawnParticles(nHead, npc.color, 12)
                explodeNPCIntoFood(npc)
                npc.copy(isDead = true)
            } else {
                npc
            }
        }

        // 4. Head-to-Body grid collision (Traditional self-collision & hitting NPCs)
        // Self-collision (traditional grid snake style)
        if (!pIsInvincible && settings.enableSelfCollision && player.segments.size > 2) {
            for (segment in player.segments.drop(1)) {
                if ((segment - pHead).getDistance() < 5f) {
                    handlePlayerDeath()
                    return
                }
            }
        }

        // Hit NPCs in grid mode
        if (!pIsInvincible) {
            var hitNpc = false
            for (npc in npcSnakes) {
                if (npc.isDead) continue
                for (segment in npc.segments) {
                    if ((segment - pHead).getDistance() < gridCellSize * 0.8f) {
                        hitNpc = true
                        break
                    }
                }
                if (hitNpc) break
            }
            if (hitNpc) {
                handlePlayerDeath()
                return
            }
        }

        // NPCs hitting players or other NPCs
        npcSnakes = npcSnakes.map { npc ->
            if (npc.isDead) return@map npc
            val nHead = npc.segments.first()
            var died = false

            // Check hit player
            playerSnake?.let { p ->
                for (seg in p.segments) {
                    if ((seg - nHead).getDistance() < gridCellSize * 0.8f) {
                        died = true
                    }
                }
            }

            // Check hit self or other NPCs
            if (!died) {
                for (otherNpc in npcSnakes) {
                    if (otherNpc.isDead) continue
                    val isSelf = otherNpc.id == npc.id
                    val segsToCheck = if (isSelf) npc.segments.drop(1) else otherNpc.segments
                    for (seg in segsToCheck) {
                        if ((seg - nHead).getDistance() < gridCellSize * 0.8f) {
                            died = true
                            break
                        }
                    }
                    if (died) break
                }
            }

            if (died) {
                spawnParticles(nHead, npc.color, 12)
                explodeNPCIntoFood(npc)
                npc.copy(isDead = true)
            } else {
                npc
            }
        }

        // Respawn dead NPCs
        val aliveNPCs = npcSnakes.filter { !it.isDead }.toMutableList()
        while (aliveNPCs.size < settings.npcCount) {
            aliveNPCs.add(spawnRandomNPC(settings))
        }
        npcSnakes = aliveNPCs
    }

    // -- HELPERS --
    private fun isOutOfBounds(pos: Offset): Boolean {
        return pos.x < 0 || pos.x > arenaSize || pos.y < 0 || pos.y > arenaSize
    }

    private fun isOutOfBoundsGrid(pos: Offset): Boolean {
        return pos.x < 0 || pos.x >= arenaSize || pos.y < 0 || pos.y >= arenaSize
    }

    private fun clampOffsetToArena(pos: Offset): Offset {
        return Offset(
            pos.x.coerceIn(0f, arenaSize),
            pos.y.coerceIn(0f, arenaSize)
        )
    }

    private fun clampGridOffsetToArena(pos: Offset): Offset {
        return Offset(
            pos.x.coerceIn(0f, arenaSize - gridCellSize),
            pos.y.coerceIn(0f, arenaSize - gridCellSize)
        )
    }

    private fun wrapOffset(pos: Offset): Offset {
        var x = pos.x
        var y = pos.y
        if (x < 0) x += arenaSize
        else if (x > arenaSize) x -= arenaSize
        if (y < 0) y += arenaSize
        else if (y > arenaSize) y -= arenaSize
        return Offset(x, y)
    }

    private fun wrapGridOffset(pos: Offset): Offset {
        var x = pos.x
        var y = pos.y
        if (x < 0) x += arenaSize
        else if (x >= arenaSize) x -= arenaSize
        if (y < 0) y += arenaSize
        else if (y >= arenaSize) y -= arenaSize
        return Offset(x, y)
    }

    private fun normalizeAngle(angle: Float): Float {
        var a = angle
        while (a < -Math.PI) a += (2 * Math.PI).toFloat()
        while (a > Math.PI) a -= (2 * Math.PI).toFloat()
        return a
    }

    private fun clamp(value: Float, min: Float, max: Float): Float {
        return Math.max(min, Math.min(max, value))
    }

    private fun followSegments(head: Offset, segments: List<Offset>, spacing: Float): List<Offset> {
        if (segments.isEmpty()) return listOf(head)
        val newSegments = ArrayList<Offset>(segments.size)
        newSegments.add(head)
        var prev = head
        for (i in 1 until segments.size) {
            val curr = segments[i]
            val diff = curr - prev
            val dist = diff.getDistance()
            if (dist > spacing) {
                val unit = diff / dist
                val target = prev + unit * spacing
                newSegments.add(target)
                prev = target
            } else {
                newSegments.add(curr)
                prev = curr
            }
        }
        return newSegments
    }

    // Admin direct control methods
    fun adminSpawnNPC() {
        val settings = settingsState.value
        val npcs = npcSnakes.toMutableList()
        npcs.add(spawnRandomNPC(settings))
        npcSnakes = npcs
        updateSettings(settings.copy(npcCount = npcs.size))
    }

    fun adminClearNPCs() {
        val settings = settingsState.value
        npcSnakes = emptyList()
        updateSettings(settings.copy(npcCount = 0))
    }

    fun adminAddLengthToPlayer(amount: Int) {
        val player = playerSnake ?: return
        val segments = player.segments.toMutableList()
        val tail = segments.lastOrNull() ?: segments.first()
        for (i in 0 until amount) {
            segments.add(tail)
        }
        playerSnake = player.copy(segments = segments)
    }

    fun adminSpawnBossNPC() {
        val settings = settingsState.value
        val npcs = npcSnakes.toMutableList()
        npcs.add(spawnBossNPC(settings))
        npcSnakes = npcs
    }

    fun adminTriggerFoodRain() {
        val settings = settingsState.value
        val currentFoods = foods.toMutableList()
        // Inject 50 extra high-tier/standard food pellets instantly!
        val startIndex = currentFoods.size
        for (i in 0 until 50) {
            currentFoods.add(spawnFood(startIndex + i))
        }
        foods = currentFoods
    }

    fun adminResetBoard() {
        initGame()
    }

    fun adminClearScores() {
        viewModelScope.launch {
            repository.clearHighScores()
        }
    }

    fun triggerSpeedBoostButton(isBoosting: Boolean) {
        playerSnake?.let { player ->
            playerSnake = player.copy(isBoosting = isBoosting)
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopGameLoop()
    }
}
