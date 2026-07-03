package com.example.game

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
fun GameScreen(
    viewModel: GameViewModel,
    modifier: Modifier = Modifier,
    onOpenAdmin: () -> Unit,
    onBackToMenu: () -> Unit
) {
    val settings by viewModel.settingsState.collectAsState()
    val playerSnake = viewModel.playerSnake
    val npcSnakes = viewModel.npcSnakes
    val foods = viewModel.foods
    val obstacles = viewModel.obstacles
    val particles = viewModel.particles
    val playerScore = viewModel.playerScore
    val gameState = viewModel.gameState

    val mapTheme = settings.mapTheme
    val backgroundColor = when (mapTheme) {
        "Toxic Swamp" -> Color(0xFF041008)
        "Cosmic Void" -> Color(0xFF060312)
        "Retro Arcade" -> Color(0xFF000000)
        else -> Color(0xFF070A13) // Cyber Space / Default
    }

    val gridTickCounter = viewModel.gridTickCounter

    val rankedSnakes = remember(playerSnake, npcSnakes, settings.playerName) {
        val list = mutableListOf<MapSnakeInfo>()
        playerSnake?.let {
            list.add(
                MapSnakeInfo(
                    name = if (settings.playerName.isNotEmpty()) settings.playerName else "YOU",
                    score = it.score,
                    isPlayer = true,
                    isDead = it.isDead,
                    color = it.color,
                    length = it.segments.size
                )
            )
        }
        npcSnakes.forEach { npc ->
            val nameText = if (npc.isBoss) "MEGA BOSS VIPER" else (if (npc.name.isNotEmpty()) npc.name else "AI SLITHER")
            list.add(
                MapSnakeInfo(
                    name = nameText,
                    score = npc.segments.size * 5,
                    isPlayer = false,
                    isDead = npc.isDead,
                    color = npc.color,
                    length = npc.segments.size
                )
            )
        }
        list.sortedByDescending { it.score }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundColor)
    ) {
        val widthDp = maxWidth
        val isWideScreen = widthDp > 750.dp

        Row(modifier = Modifier.fillMaxSize()) {
            // Main Game Area Container
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                // Main Game Drawing Area
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                ) {
                    val widthPx = constraints.maxWidth.toFloat()
                    val heightPx = constraints.maxHeight.toFloat()

                    // Calculate camera offset centered on player's head
                    val playerHead = playerSnake?.segments?.firstOrNull() ?: Offset(600f, 600f)
                    val cameraOffset = Offset(
                        widthPx / 2f - playerHead.x,
                        heightPx / 2f - playerHead.y
                    )

                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("game_canvas")
                            .pointerInput(Unit) {
                                // Support direct tap in canvas for optional quick movement or speed boosts
                            }
                    ) {
                        // A. Draw Map Background Features
                        when (mapTheme) {
                            "Cosmic Void" -> {
                                val random = java.util.Random(42L)
                                for (i in 0 until 60) {
                                    val starX = (random.nextFloat() * viewModel.arenaSize + cameraOffset.x) % viewModel.arenaSize
                                    val starY = (random.nextFloat() * viewModel.arenaSize + cameraOffset.y) % viewModel.arenaSize
                                    val starRadius = random.nextFloat() * 2f + 1f
                                    val starAlpha = random.nextFloat() * 0.5f + 0.5f
                                    drawCircle(
                                        color = Color.White.copy(alpha = starAlpha),
                                        radius = starRadius,
                                        center = Offset(starX, starY)
                                    )
                                }
                            }
                            "Toxic Swamp" -> {
                                val random = java.util.Random(99L)
                                for (i in 0 until 15) {
                                    val bx = (random.nextFloat() * viewModel.arenaSize + cameraOffset.x) % viewModel.arenaSize
                                    val by = (random.nextFloat() * viewModel.arenaSize + cameraOffset.y + (gridTickCounter.toFloat() * 0.2f)) % viewModel.arenaSize
                                    val br = random.nextFloat() * 12f + 4f
                                    drawCircle(
                                        color = Color(0xFF4CAF50).copy(alpha = 0.08f),
                                        radius = br,
                                        center = Offset(bx, by)
                                    )
                                }
                            }
                        }

                        // 1. Draw Grid Background
                        drawCyberGrid(cameraOffset, viewModel.arenaSize, mapTheme)

                        // 2. Draw Bounding Walls
                        drawArenaBounds(cameraOffset, viewModel.arenaSize, mapTheme)

                        // 3. Draw Obstacles
                        obstacles.forEach { obs ->
                            val screenPos = obs.position + cameraOffset
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(obs.color, Color(0xFF1E293B)),
                                    center = screenPos,
                                    radius = obs.radius
                                ),
                                radius = obs.radius,
                                center = screenPos
                            )
                            drawCircle(
                                color = Color(0xFFF43F5E), // Volcanic glow border
                                radius = obs.radius,
                                center = screenPos,
                                style = Stroke(width = 2f)
                            )
                        }

                        // 4. Draw Food Pellets
                        foods.forEach { food ->
                            val screenPos = food.position + cameraOffset
                            // Ensure food is visible inside camera
                            if (screenPos.x > -50f && screenPos.x < size.width + 50f &&
                                screenPos.y > -50f && screenPos.y < size.height + 50f
                            ) {
                                if (food.type == FoodType.GIFT) {
                                    // Draw beautifully styled glowing gift box
                                    val r = food.radius
                                    drawRect(
                                        color = food.color.copy(alpha = 0.4f),
                                        topLeft = Offset(screenPos.x - r * 1.5f, screenPos.y - r * 1.5f),
                                        size = androidx.compose.ui.geometry.Size(r * 3f, r * 3f)
                                    )
                                    drawRect(
                                        color = food.color,
                                        topLeft = Offset(screenPos.x - r, screenPos.y - r),
                                        size = androidx.compose.ui.geometry.Size(r * 2f, r * 2f)
                                    )
                                    // Ribbon horizontal line
                                    drawLine(
                                        color = Color.White,
                                        start = Offset(screenPos.x - r, screenPos.y),
                                        end = Offset(screenPos.x + r, screenPos.y),
                                        strokeWidth = 3f
                                    )
                                    // Ribbon vertical line
                                    drawLine(
                                        color = Color.White,
                                        start = Offset(screenPos.x, screenPos.y - r),
                                        end = Offset(screenPos.x, screenPos.y + r),
                                        strokeWidth = 3f
                                    )
                                } else {
                                    // Drawing glowing center
                                    drawCircle(
                                        color = food.color.copy(alpha = 0.4f),
                                        radius = food.radius * 2.2f,
                                        center = screenPos
                                    )
                                    drawCircle(
                                        color = food.color,
                                        radius = food.radius,
                                        center = screenPos
                                    )
                                    // Star accent on Golden/Special food
                                    if (food.type == FoodType.GOLDEN) {
                                        drawCircle(
                                            color = Color.White,
                                            radius = food.radius * 0.4f,
                                            center = screenPos
                                        )
                                    }
                                }
                            }
                        }

                        // 5. Draw NPC Snakes
                        npcSnakes.forEach { npc ->
                            if (!npc.isDead) {
                                drawSnake(npc, cameraOffset, isClassicMode = settings.isClassicGridMode)
                            }
                        }

                        // 6. Draw Player Snake
                        playerSnake?.let { player ->
                            if (!player.isDead) {
                                drawSnake(player, cameraOffset, isClassicMode = settings.isClassicGridMode, isPlayer = true)
                            }
                        }

                        // 7. Draw Visual Particles
                        particles.forEach { p ->
                            drawCircle(
                                color = p.color.copy(alpha = p.alpha),
                                radius = 4f,
                                center = p.position + cameraOffset
                            )
                        }
                    }
                }

                // --- HUD Overlay (Upper Screen) ---
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 40.dp, start = 16.dp, end = 16.dp)
                        .statusBarsPadding()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Back Button
                        IconButton(
                            onClick = onBackToMenu,
                            modifier = Modifier
                                .background(Color(0x7F0F172A), CircleShape)
                                .border(1.dp, Color(0x33FFFFFF), CircleShape)
                                .testTag("back_to_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowBack,
                                contentDescription = "Main Menu",
                                tint = Color.White
                            )
                        }

                        // Scores & Multipliers
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0x990F172A))
                                .border(1.dp, Color(0x5500FFCC), RoundedCornerShape(12.dp))
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "SCORE",
                                fontSize = 11.sp,
                                color = Color(0xFF00FFCC),
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = String.format("%04d", playerScore),
                                fontSize = 24.sp,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.testTag("score_display")
                            )
                        }

                        // Admin Panel Button
                        Button(
                            onClick = onOpenAdmin,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFFF007F) // Hot neon pink for admin
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .shadow(6.dp, RoundedCornerShape(12.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                .testTag("admin_panel_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Admin Settings",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "ADMIN",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // FLOATING OVERLAY LEADERBOARD (Top 5) in Upper Left!
                    Box(
                        modifier = Modifier
                            .width(170.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xD80F172A)) // Semi-transparent dark slate
                            .border(1.dp, Color(0xFFFF007F).copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            .padding(8.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "🏆 LIVE BOARD",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = Color(0xFFFF007F),
                                letterSpacing = 1.sp
                            )
                            HorizontalDivider(color = Color(0x33FFFFFF), thickness = 1.dp)
                            
                            // Ranked list
                            rankedSnakes.take(5).forEachIndexed { idx, info ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${idx + 1}. ${info.name}",
                                        fontSize = 9.sp,
                                        fontWeight = if (info.isPlayer) FontWeight.Bold else FontWeight.Normal,
                                        color = if (info.isPlayer) Color(0xFF00FFCC) else Color.White,
                                        fontFamily = FontFamily.Monospace,
                                        maxLines = 1,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "${info.score}",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (info.isPlayer) Color(0xFF00FFCC) else Color.LightGray,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Live HUD Stats
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // NPCs counter
                        val aliveCount = npcSnakes.filter { !it.isDead }.size
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0x7F0F172A))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Group,
                                    contentDescription = "NPC Count",
                                    tint = Color.LightGray,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "NPCs: $aliveCount",
                                    fontSize = 11.sp,
                                    color = Color.LightGray,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }

                        // God mode state indicator
                        val player = playerSnake
                        val isInvincible = settings.godMode || (player != null && player.shieldTicksLeft > 0)
                        if (isInvincible) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0x99D32F2F))
                                    .border(1.dp, Color(0xFFFF5252), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = if (settings.godMode) "GOD MODE: ACTIVE" else "SHIELD: ${player?.shieldTicksLeft ?: 0}",
                                    fontSize = 10.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }

                        // Speed boost state indicator
                        val isSpeedBoost = player != null && player.speedBoostTicksLeft > 0
                        if (isSpeedBoost) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0x990288D1))
                                    .border(1.dp, Color(0xFF40C4FF), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "SPEED BOOST: ${player?.speedBoostTicksLeft ?: 0}",
                                    fontSize = 10.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }

                // --- CONTROLS OVERLAY (Lower Screen) ---
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(bottom = 32.dp, start = 24.dp, end = 24.dp)
                ) {
                    // Joystick on the left
                    Joystick(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .testTag("game_joystick"),
                        onJoystickMoved = { offset ->
                            viewModel.joystickOffset = offset
                        },
                        onJoystickReleased = {
                            viewModel.joystickOffset = Offset.Zero
                        }
                    )

                    // Boosting Button on the right (Only in Continuous Mode)
                    if (!settings.isClassicGridMode) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(80.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color(0xFFFF007F), Color(0xFFC2005F))
                                    )
                                )
                                .border(2.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onPress = {
                                            viewModel.triggerSpeedBoostButton(true)
                                            tryAwaitRelease()
                                            viewModel.triggerSpeedBoostButton(false)
                                        }
                                    )
                                }
                                .shadow(8.dp, CircleShape)
                                .testTag("boost_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Default.Speed,
                                    contentDescription = "Boost",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                                Text(
                                    text = "BOOST",
                                    fontSize = 10.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }

                // --- OVERLAYS: Ready / Paused / Game Over ---
                when (gameState) {
                    GameState.READY -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xCC070A13)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Text(
                                    text = "READY PLAYER ONE",
                                    fontSize = 32.sp,
                                    color = Color(0xFF00FFCC),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = if (settings.isClassicGridMode) "Classic Grid Controls Active" else "Slither Continuous Arena Active",
                                    fontSize = 14.sp,
                                    color = Color.LightGray,
                                    fontFamily = FontFamily.Monospace
                                )
                                Spacer(modifier = Modifier.height(24.dp))
                                Button(
                                    onClick = { viewModel.changeGameState(GameState.RUNNING) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF39FF14),
                                        contentColor = Color.Black
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth(0.6f)
                                        .height(56.dp)
                                        .testTag("start_game_button")
                                ) {
                                    Text(
                                        "START GAME",
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                        }
                    }
                    GameState.PAUSED -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xCC070A13)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Text(
                                    text = "GAME PAUSED",
                                    fontSize = 32.sp,
                                    color = Color(0xFFFFCC00),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace
                                )
                                Spacer(modifier = Modifier.height(24.dp))
                                Button(
                                    onClick = { viewModel.changeGameState(GameState.RUNNING) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00FFCC)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth(0.6f)
                                        .height(50.dp)
                                ) {
                                    Text(
                                        "RESUME",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                        }
                    }
                    GameState.GAME_OVER -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xF2070A13)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Text(
                                    text = "GAME OVER",
                                    fontSize = 42.sp,
                                    color = Color(0xFFFF007F),
                                    fontWeight = FontWeight.Black,
                                    fontFamily = FontFamily.Monospace
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "FINAL SCORE",
                                    fontSize = 12.sp,
                                    color = Color.LightGray,
                                    fontFamily = FontFamily.Monospace
                                )
                                Text(
                                    text = "$playerScore",
                                    fontSize = 48.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                                Spacer(modifier = Modifier.height(32.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    Button(
                                        onClick = { viewModel.initGame() },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF39FF14), contentColor = Color.Black),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(horizontal = 8.dp)
                                            .height(50.dp)
                                            .testTag("retry_game_button")
                                    ) {
                                        Text(
                                            "RETRY",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace
                                        )
                                    }
                                    Button(
                                        onClick = onBackToMenu,
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B)),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(horizontal = 8.dp)
                                            .height(50.dp)
                                    ) {
                                        Text(
                                            "EXIT",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace
                                        )
                                    }
                                }
                            }
                        }
                    }
                    else -> {}
                }
            }

            // Side Screen Supporting Pane for Wide Viewports (Tablets / DeX / Landscape / ChromeOS)
            if (isWideScreen) {
                GameSideScreen(
                    viewModel = viewModel,
                    settings = settings,
                    playerSnake = playerSnake,
                    npcSnakes = npcSnakes,
                    foods = foods,
                    obstacles = obstacles,
                    playerScore = playerScore,
                    onOpenAdmin = onOpenAdmin
                )
            }
        }
    }
}

// --- RENDERING HELPER EXTENSIONS ---

private fun DrawScope.drawCyberGrid(offset: Offset, size: Float, mapTheme: String) {
    val gridSize = 60f
    val gridColor = when (mapTheme) {
        "Toxic Swamp" -> Color(0xFF1B4D22).copy(alpha = 0.25f)
        "Cosmic Void" -> Color(0xFF3B1E54).copy(alpha = 0.35f)
        "Retro Arcade" -> Color(0xFFFF5722).copy(alpha = 0.15f)
        else -> Color(0xFF00FFCC).copy(alpha = 0.12f) // Cyber Space / Default
    }
    
    // Grid horizontal lines
    var y = offset.y % gridSize
    while (y < this.size.height) {
        drawLine(
            color = gridColor,
            start = Offset(0f, y),
            end = Offset(this.size.width, y),
            strokeWidth = 1f
        )
        y += gridSize
    }

    // Grid vertical lines
    var x = offset.x % gridSize
    while (x < this.size.width) {
        drawLine(
            color = gridColor,
            start = Offset(x, 0f),
            end = Offset(x, this.size.height),
            strokeWidth = 1f
        )
        x += gridSize
    }
}

private fun DrawScope.drawArenaBounds(offset: Offset, size: Float, mapTheme: String) {
    val boundsColor = when (mapTheme) {
        "Toxic Swamp" -> Color(0xFF39FF14) // Toxic neon green
        "Cosmic Void" -> Color(0xFFFF00FF) // Glowing space magenta
        "Retro Arcade" -> Color(0xFFFFCC00) // Retro Gold arcade border
        else -> Color(0xFF00FFCC) // Cyber Space neon cyan
    }
    val boundsStrokeWidth = 8f
    
    // Top boundary line
    val topY = offset.y
    if (topY >= 0 && topY <= this.size.height) {
        drawLine(
            color = boundsColor,
            start = Offset(Math.max(0f, offset.x), topY),
            end = Offset(Math.min(this.size.width, offset.x + size), topY),
            strokeWidth = boundsStrokeWidth
        )
    }

    // Bottom boundary line
    val bottomY = offset.y + size
    if (bottomY >= 0 && bottomY <= this.size.height) {
        drawLine(
            color = boundsColor,
            start = Offset(Math.max(0f, offset.x), bottomY),
            end = Offset(Math.min(this.size.width, offset.x + size), bottomY),
            strokeWidth = boundsStrokeWidth
        )
    }

    // Left boundary line
    val leftX = offset.x
    if (leftX >= 0 && leftX <= this.size.width) {
        drawLine(
            color = boundsColor,
            start = Offset(leftX, Math.max(0f, offset.y)),
            end = Offset(leftX, Math.min(this.size.height, offset.y + size)),
            strokeWidth = boundsStrokeWidth
        )
    }

    // Right boundary line
    val rightX = offset.x + size
    if (rightX >= 0 && rightX <= this.size.width) {
        drawLine(
            color = boundsColor,
            start = Offset(rightX, Math.max(0f, offset.y)),
            end = Offset(rightX, Math.min(this.size.height, offset.y + size)),
            strokeWidth = boundsStrokeWidth
        )
    }
}

private fun DrawScope.drawSnake(
    snake: Snake,
    cameraOffset: Offset,
    isClassicMode: Boolean,
    isPlayer: Boolean = false
) {
    if (snake.segments.isEmpty()) return

    // Segment size
    val baseRadius = if (snake.bodyRadius > 0f) snake.bodyRadius else (if (isClassicMode) 14f else 12f)
    val headRadius = baseRadius * 1.3f

    // 1. Draw Body Segments (tail to neck)
    val bodySegments = snake.segments.drop(1)
    bodySegments.forEachIndexed { index, seg ->
        val screenPos = seg + cameraOffset
        if (screenPos.x > -50f && screenPos.x < size.width + 50f &&
            screenPos.y > -50f && screenPos.y < size.height + 50f
        ) {
            val taperFactor = 1f - (index.toFloat() / snake.segments.size.toFloat() * 0.3f)
            val rad = baseRadius * taperFactor

            // Active costume check
            val activeCostume = snake.costume
            
            // Set dynamic segment color or gradient
            val segmentColor = when (activeCostume) {
                "Rainbow Laser" -> {
                    val hue = (index * 12f + System.currentTimeMillis() / 20f) % 360f
                    Color.hsv(hue, 0.85f, 0.95f)
                }
                "Ghost Flame" -> Color(0xFF00E5FF)
                "Golden Dragon" -> Color(0xFFFFD700)
                else -> snake.color
            }

            // Draw shadow/glow behind segments
            val glowAlpha = if (snake.ghostTicksLeft > 0) 0.12f else 0.25f
            drawCircle(
                color = segmentColor.copy(alpha = glowAlpha),
                radius = rad * 1.8f,
                center = screenPos
            )

            // Draw costume specifics
            when (activeCostume) {
                "Cyber Punk" -> {
                    // Holographic cyber ring
                    drawCircle(
                        color = segmentColor,
                        radius = rad,
                        center = screenPos,
                        style = Stroke(width = 3f)
                    )
                    drawCircle(
                        color = segmentColor.copy(alpha = 0.2f),
                        radius = rad - 2f,
                        center = screenPos
                    )
                }
                "Golden Dragon" -> {
                    // Dragon scale gradient
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFFFEE58), Color(0xFFE65100)),
                            center = screenPos,
                            radius = rad
                        ),
                        radius = rad,
                        center = screenPos
                    )
                    // Draw outer gold stroke
                    drawCircle(
                        color = Color(0xFFFFB300),
                        radius = rad,
                        center = screenPos,
                        style = Stroke(width = 1.5f)
                    )
                }
                "Ghost Flame" -> {
                    // Ethereal flame bubble
                    drawCircle(
                        color = Color.White.copy(alpha = 0.8f),
                        radius = rad * 0.4f,
                        center = screenPos
                    )
                    drawCircle(
                        color = Color(0xFF00E5FF).copy(alpha = 0.4f),
                        radius = rad,
                        center = screenPos
                    )
                }
                else -> {
                    // Classic or normal fill
                    drawCircle(
                        color = segmentColor,
                        radius = rad,
                        center = screenPos
                    )
                }
            }
        }
    }

    // 2. Draw Snake Head
    val head = snake.segments.first()
    val headScreenPos = head + cameraOffset
    if (headScreenPos.x > -60f && headScreenPos.x < size.width + 60f &&
        headScreenPos.y > -60f && headScreenPos.y < size.height + 60f
    ) {
        val activeCostume = snake.costume
        
        // Glowing head aura
        val isShielded = snake.shieldTicksLeft > 0
        val isGhost = snake.ghostTicksLeft > 0
        val isMagnetized = snake.magnetTicksLeft > 0
        
        val headColor = when (activeCostume) {
            "Rainbow Laser" -> {
                val hue = (System.currentTimeMillis() / 20f) % 360f
                Color.hsv(hue, 0.85f, 0.95f)
            }
            "Ghost Flame" -> Color(0xFFEEEEEE)
            "Golden Dragon" -> Color(0xFFFFD700)
            else -> snake.color
        }

        // Draw multiple power-up aura glows!
        if (isGhost) {
            // Pulsing spectral white halo
            val pulseRadius = headRadius * (1.6f + sin(System.currentTimeMillis() / 150f) * 0.2f)
            drawCircle(
                color = Color.White.copy(alpha = 0.4f),
                radius = pulseRadius,
                center = headScreenPos
            )
        }
        if (isShielded) {
            // Pulsing neon electric blue shield barrier
            val pulseRadius = headRadius * (1.8f + sin(System.currentTimeMillis() / 100f) * 0.15f)
            drawCircle(
                color = Color(0xFF00E5FF).copy(alpha = 0.35f),
                radius = pulseRadius,
                center = headScreenPos
            )
            drawCircle(
                color = Color(0xFF00E5FF),
                radius = pulseRadius,
                center = headScreenPos,
                style = Stroke(width = 2.5f)
            )
        }
        if (isMagnetized) {
            // Pulsing magenta magnetic field
            val pulseRadius = headRadius * (1.5f + cos(System.currentTimeMillis() / 120f) * 0.2f)
            drawCircle(
                color = Color(0xFFD500F9).copy(alpha = 0.3f),
                radius = pulseRadius,
                center = headScreenPos,
                style = Stroke(width = 2f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f))
            )
        }

        // Standard head background glow
        drawCircle(
            color = headColor.copy(alpha = 0.4f),
            radius = headRadius * 1.8f,
            center = headScreenPos
        )

        // Draw Head base
        if (activeCostume == "Golden Dragon") {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFF59D), Color(0xFFE65100)),
                    center = headScreenPos,
                    radius = headRadius
                ),
                radius = headRadius,
                center = headScreenPos
            )
        } else if (activeCostume == "Ghost Flame") {
            drawCircle(
                color = Color(0xFFE0F7FA),
                radius = headRadius,
                center = headScreenPos
            )
        } else {
            drawCircle(
                color = headColor,
                radius = headRadius,
                center = headScreenPos
            )
        }

        // Draw cute Eyes looking in the direction of snake's movement angle
        val lookAngle = if (isClassicMode) {
            when (snake.direction) {
                GridDirection.UP -> -Math.PI.toFloat() / 2
                GridDirection.DOWN -> Math.PI.toFloat() / 2
                GridDirection.LEFT -> Math.PI.toFloat()
                GridDirection.RIGHT -> 0f
            }
        } else {
            snake.angle
        }

        val eyeDistance = headRadius * 0.5f
        val eyeRadius = headRadius * 0.28f
        val pupilRadius = eyeRadius * 0.5f

        // Left eye
        val leftEyeAngle = lookAngle - 0.5f
        val leftEyePos = headScreenPos + Offset(cos(leftEyeAngle) * eyeDistance, sin(leftEyeAngle) * eyeDistance)
        drawCircle(color = Color.White, radius = eyeRadius, center = leftEyePos)
        drawCircle(color = if (activeCostume == "Cyber Punk") Color(0xFF00FFCC) else Color.Black, radius = pupilRadius, center = leftEyePos)

        // Right eye
        val rightEyeAngle = lookAngle + 0.5f
        val rightEyePos = headScreenPos + Offset(cos(rightEyeAngle) * eyeDistance, sin(rightEyeAngle) * eyeDistance)
        drawCircle(color = Color.White, radius = eyeRadius, center = rightEyePos)
        drawCircle(color = if (activeCostume == "Cyber Punk") Color(0xFF00FFCC) else Color.Black, radius = pupilRadius, center = rightEyePos)

        // Dragon Horns or Cyber details
        if (activeCostume == "Golden Dragon") {
            // Draw small elegant red dragon whiskers/horns
            val leftHornAngle = lookAngle - 1.2f
            val rightHornAngle = lookAngle + 1.2f
            drawLine(
                color = Color(0xFFFF1744),
                start = headScreenPos,
                end = headScreenPos + Offset(cos(leftHornAngle) * headRadius * 1.5f, sin(leftHornAngle) * headRadius * 1.5f),
                strokeWidth = 3f
            )
            drawLine(
                color = Color(0xFFFF1744),
                start = headScreenPos,
                end = headScreenPos + Offset(cos(rightHornAngle) * headRadius * 1.5f, sin(rightHornAngle) * headRadius * 1.5f),
                strokeWidth = 3f
            )
        }

        // Player crown or indicator
        if (isPlayer) {
            drawCircle(
                color = Color.White,
                radius = headRadius * 0.18f,
                center = headScreenPos + Offset(cos(lookAngle) * (headRadius * 0.4f), sin(lookAngle) * (headRadius * 0.4f))
            )
        }
    }
}

// --- VIRTUAL JOYSTICK COMPOSABLE ---

@Composable
fun Joystick(
    modifier: Modifier = Modifier,
    onJoystickMoved: (Offset) -> Unit,
    onJoystickReleased: () -> Unit
) {
    var dragPosition by remember { mutableStateOf(Offset.Zero) }
    val radius = 60.dp
    val radiusPx = with(LocalDensity.current) { radius.toPx() }

    Box(
        modifier = modifier
            .size(radius * 2)
            .clip(CircleShape)
            .background(Color(0x3300FFCC)) // matching theme
            .border(2.dp, Color(0xFF00FFCC).copy(alpha = 0.5f), CircleShape)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = {},
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val newPos = dragPosition + dragAmount
                        val distance = sqrt(newPos.x * newPos.x + newPos.y * newPos.y)
                        dragPosition = if (distance > radiusPx) {
                            newPos / distance * radiusPx
                        } else {
                            newPos
                        }
                        // Send normalized direction vector
                        onJoystickMoved(Offset(dragPosition.x / radiusPx, dragPosition.y / radiusPx))
                    },
                    onDragEnd = {
                        dragPosition = Offset.Zero
                        onJoystickReleased()
                    },
                    onDragCancel = {
                        dragPosition = Offset.Zero
                        onJoystickReleased()
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        // Inner knob
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        dragPosition.x.toInt(),
                        dragPosition.y.toInt()
                    )
                }
                .size(48.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0xFF00FFCC), Color(0xFF00B38F))
                    )
                )
                .shadow(6.dp, CircleShape)
        )
    }
}

// --- ADAPTIVE SUPPORTING PANEL & HELPER COMPOSABLES ---

data class MapSnakeInfo(
    val name: String,
    val score: Int,
    val isPlayer: Boolean,
    val isDead: Boolean,
    val color: Color,
    val length: Int
)

@Composable
fun GameSideScreen(
    viewModel: GameViewModel,
    settings: com.example.data.GameSettings,
    playerSnake: com.example.game.Snake?,
    npcSnakes: List<com.example.game.Snake>,
    foods: List<com.example.game.Food>,
    obstacles: List<com.example.game.Obstacle>,
    playerScore: Int,
    onOpenAdmin: () -> Unit
) {
    val npcSlowDurationTicks = viewModel.npcSlowDurationTicks
    val aliveCount = npcSnakes.filter { !it.isDead }.size
    
    // Ranked snakes
    val rankedSnakes = remember(playerSnake, npcSnakes) {
        val list = mutableListOf<MapSnakeInfo>()
        playerSnake?.let {
            list.add(MapSnakeInfo(name = "YOU (${settings.activeCostume})", score = it.score, isPlayer = true, isDead = it.isDead, color = it.color, length = it.segments.size))
        }
        npcSnakes.forEach { npc ->
            val nameText = if (npc.isBoss) "MEGA BOSS VIPER" else (if (npc.name.isNotEmpty()) npc.name else "AI SLITHER")
            list.add(MapSnakeInfo(name = nameText, score = npc.segments.size * 5, isPlayer = false, isDead = npc.isDead, color = npc.color, length = npc.segments.size))
        }
        list.sortedByDescending { it.score }
    }

    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(320.dp)
            .background(Color(0xFF0F172A))
            .border(1.dp, Color(0x3300FFCC))
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Upper Title HUD
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF1E293B))
                .border(1.dp, Color(0x5500FFCC), RoundedCornerShape(8.dp))
                .padding(10.dp)
        ) {
            Text(
                text = "SLITHER OS // HUD CORE",
                fontSize = 11.sp,
                color = Color(0xFF00FFCC),
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SYS ONLINE",
                    fontSize = 14.sp,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace
                )
                // Small pulsing green dot
                val infiniteTransition = rememberInfiniteTransition()
                val pulseAlpha by infiniteTransition.animateFloat(
                    initialValue = 0.3f,
                    targetValue = 1.0f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(1000, easing = LinearEasing),
                        repeatMode = RepeatMode.Reverse
                    )
                )
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF39FF14).copy(alpha = pulseAlpha))
                )
            }
        }

        // Live Radar / Minimap
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF070A13))
                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(12.dp))
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "REAL-TIME RADAR SENSOR",
                fontSize = 10.sp,
                color = Color.LightGray,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            // Minimap Canvas
            Box(
                modifier = Modifier
                    .size(160.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF0F172A))
                    .border(1.dp, Color(0x5500FFCC), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                val arenaSize = viewModel.arenaSize
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val rSize = size.width
                    val scale = rSize / arenaSize

                    // 1. Concentric circular sweep indicators
                    val sweepRadiusList = listOf(0.25f, 0.5f, 0.75f, 1.0f)
                    sweepRadiusList.forEach { rPercent ->
                        drawCircle(
                            color = Color(0x1100FFCC),
                            radius = (rSize / 2f) * rPercent,
                            center = Offset(rSize / 2f, rSize / 2f),
                            style = Stroke(width = 1f)
                        )
                    }

                    // 2. Sweeping radar line effect
                    val sweepAngle = (System.currentTimeMillis() / 800f) % (2f * Math.PI.toFloat())
                    val sweepEnd = Offset(
                        x = rSize / 2f + cos(sweepAngle) * (rSize / 2f),
                        y = rSize / 2f + sin(sweepAngle) * (rSize / 2f)
                    )
                    drawLine(
                        color = Color(0x2200FFCC),
                        start = Offset(rSize / 2f, rSize / 2f),
                        end = sweepEnd,
                        strokeWidth = 2f
                    )

                    // 3. Draw Foods
                    foods.forEach { food ->
                        val rx = food.position.x * scale
                        val ry = food.position.y * scale
                        val isSpecial = food.type != FoodType.NORMAL
                        drawCircle(
                            color = if (isSpecial) food.color else Color(0xAA00FFCC),
                            radius = if (isSpecial) 3f else 1.5f,
                            center = Offset(rx, ry)
                        )
                    }

                    // 4. Draw Obstacles
                    obstacles.forEach { obs ->
                        val rx = obs.position.x * scale
                        val ry = obs.position.y * scale
                        drawCircle(
                            color = Color(0xFFFF416C),
                            radius = (obs.radius * scale).coerceAtLeast(4f),
                            center = Offset(rx, ry)
                        )
                    }

                    // 5. Draw NPC snakes
                    npcSnakes.forEach { npc ->
                        if (!npc.isDead && npc.segments.isNotEmpty()) {
                            val head = npc.segments.first()
                            val rx = head.x * scale
                            val ry = head.y * scale
                            drawCircle(
                                color = npc.color,
                                radius = if (npc.isBoss) 5f else 3f,
                                center = Offset(rx, ry)
                            )
                        }
                    }

                    // 6. Draw Player snake (large turquoise pulsing dot)
                    playerSnake?.let { player ->
                        if (!player.isDead && player.segments.isNotEmpty()) {
                            val head = player.segments.first()
                            val rx = head.x * scale
                            val ry = head.y * scale
                            drawCircle(
                                color = Color(0xFF39FF14),
                                radius = 4f + sin(System.currentTimeMillis() / 150f) * 1.5f,
                                center = Offset(rx, ry)
                            )
                        }
                    }
                }
            }
        }

        // Score Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF1E293B))
                .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(10.dp))
                .padding(12.dp)
        ) {
            Text(
                text = "YOUR STATISTICS",
                fontSize = 10.sp,
                color = Color.Gray,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("CURRENT SCORE", fontSize = 9.sp, color = Color.LightGray)
                    Text(
                        text = "$playerScore",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("SNAKE SIZE", fontSize = 9.sp, color = Color.LightGray)
                    Text(
                        text = "${playerSnake?.segments?.size ?: 0}",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF00FFCC),
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        // Leaderboard Panel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF1E293B))
                .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(10.dp))
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "🏆 LIVE FIELD LEADERBOARD",
                    fontSize = 11.sp,
                    color = Color(0xFFFFD700),
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "$aliveCount ALIVE",
                    fontSize = 9.sp,
                    color = Color.LightGray,
                    fontFamily = FontFamily.Monospace
                )
            }
            Spacer(modifier = Modifier.height(8.dp))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                rankedSnakes.take(5).forEachIndexed { index, snake ->
                    val isYou = snake.isPlayer
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isYou) Color(0x3300FFCC) else Color(0x1F070A13))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "#${index + 1}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (index == 0) Color(0xFFFFD700) else Color.LightGray,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.width(24.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(snake.color)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = snake.name.uppercase(),
                                fontSize = 11.sp,
                                fontWeight = if (isYou) FontWeight.ExtraBold else FontWeight.Medium,
                                color = if (isYou) Color(0xFF00FFCC) else Color.White,
                                maxLines = 1,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.width(130.dp)
                            )
                        }
                        Text(
                            text = "${snake.score}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isYou) Color(0xFF39FF14) else Color.LightGray,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }

        // Active Powerups Status indicators
        playerSnake?.let { p ->
            val hasShield = p.shieldTicksLeft > 0 || settings.godMode
            val hasSpeed = p.speedBoostTicksLeft > 0
            val hasMagnet = p.magnetTicksLeft > 0
            val hasGhost = p.ghostTicksLeft > 0
            val hasSlow = npcSlowDurationTicks > 0

            if (hasShield || hasSpeed || hasMagnet || hasGhost || hasSlow) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF1E293B))
                        .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(10.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "⚡ ACTIVE BUFFS / SYSTEMS",
                        fontSize = 10.sp,
                        color = Color(0xFFFF007F),
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )

                    if (settings.godMode) {
                        PowerupBar(name = "GOD MODE OVERRIDE", ratio = 1f, color = Color(0xFFD32F2F), displayVal = "INF")
                    } else if (p.shieldTicksLeft > 0) {
                        PowerupBar(name = "SHIELD SYSTEM", ratio = p.shieldTicksLeft / 400f, color = Color(0xFFFF3D00), displayVal = "${p.shieldTicksLeft / 50}s")
                    }

                    if (p.speedBoostTicksLeft > 0) {
                        PowerupBar(name = "THRUSTER BOOST", ratio = p.speedBoostTicksLeft / 250f, color = Color(0xFF00E5FF), displayVal = "${p.speedBoostTicksLeft / 50}s")
                    }

                    if (p.magnetTicksLeft > 0) {
                        PowerupBar(name = "MAGNET PULL", ratio = p.magnetTicksLeft / 400f, color = Color(0xFFCC00FF), displayVal = "${p.magnetTicksLeft / 50}s")
                    }

                    if (p.ghostTicksLeft > 0) {
                        PowerupBar(name = "GHOST SLITHER", ratio = p.ghostTicksLeft / 300f, color = Color(0xFFEEEEEE), displayVal = "${p.ghostTicksLeft / 50}s")
                    }

                    if (npcSlowDurationTicks > 0) {
                        PowerupBar(name = "NPC ICE FREEZE", ratio = npcSlowDurationTicks / 300f, color = Color(0xFF4CAF50), displayVal = "${npcSlowDurationTicks / 50}s")
                    }
                }
            }
        }

        // Live Arena Parameters Diagnostics
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF0F172A))
                .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "DIAGNOSTICS & TELEMETRY",
                fontSize = 10.sp,
                color = Color.Gray,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )

            DiagnosticRow(label = "ARENA RESOLUTION", value = "${settings.arenaSize.toInt()}x${settings.arenaSize.toInt()} PX")
            DiagnosticRow(label = "ACTIVE FOOD BULLETS", value = "${foods.size} PELLET spawns")
            DiagnosticRow(label = "OBSTACLES LOADED", value = "${obstacles.size} COLLISION hazards")
            DiagnosticRow(label = "NPC PATHFINDING", value = "${settings.npcAIType.uppercase()}")
            DiagnosticRow(label = "PARTICLES SCALE", value = String.format("%.1fx EMISSION", settings.particleIntensity))
        }

        // Instant Quick Actions inside Side Panel!
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onOpenAdmin,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF007F)),
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("ADMIN PANEL", fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}

@Composable
fun PowerupBar(name: String, ratio: Float, color: Color, displayVal: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = name, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.White, fontFamily = FontFamily.Monospace)
            Text(text = displayVal, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = color, fontFamily = FontFamily.Monospace)
        }
        Spacer(modifier = Modifier.height(3.dp))
        LinearProgressIndicator(
            progress = ratio.coerceIn(0f, 1f),
            color = color,
            trackColor = Color(0x33FFFFFF),
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
        )
    }
}

@Composable
fun DiagnosticRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, fontSize = 9.sp, color = Color.Gray, fontFamily = FontFamily.Monospace)
        Text(text = value, fontSize = 9.sp, color = Color.LightGray, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
    }
}
