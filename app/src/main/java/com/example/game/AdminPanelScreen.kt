package com.example.game

import androidx.compose.foundation.*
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.GameSettings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPanelScreen(
    viewModel: GameViewModel,
    modifier: Modifier = Modifier,
    onBack: () -> Unit
) {
    val settings by viewModel.settingsState.collectAsState()
    val scrollState = rememberScrollState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "SYSTEM ADMIN CONSOLE",
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 18.sp,
                        color = Color(0xFFFF007F)
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                        Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF0F172A),
                    titleContentColor = Color.White
                )
            )
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0F172A))
                .padding(innerPadding)
                .verticalScroll(scrollState)
        ) {
            // Header Cyber Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
                    .background(Color.Black)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.retro_snake_banner),
                    contentDescription = "Retro Snake Banner",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color(0xFF0F172A))
                            )
                        )
                )
                Text(
                    text = "REAL-TIME ENGINE CONTROL",
                    fontSize = 11.sp,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp)
                        .background(Color(0xE6FF007F), RoundedCornerShape(4.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // SECTION 1: CORE GAMEPLAY MECHANIC
                AdminSectionCard(title = "CORE GAME ENGINE", icon = Icons.Default.Casino) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Switch between modern slithering movement and classical pixel-snapped grid logic in real-time.",
                            fontSize = 12.sp,
                            color = Color.LightGray
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Classic Grid Controls",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 14.sp
                            )
                            Switch(
                                checked = settings.isClassicGridMode,
                                onCheckedChange = { checked ->
                                    viewModel.updateSettings(settings.copy(isClassicGridMode = checked))
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFFFF007F),
                                    checkedTrackColor = Color(0xFFFF007F).copy(alpha = 0.4f)
                                ),
                                modifier = Modifier.testTag("classic_mode_switch")
                            )
                        }
                    }
                }

                // SECTION 2: PLAYER SETTINGS & COSMETICS
                AdminSectionCard(title = "PLAYER CONFIGURATION", icon = Icons.Default.Person) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        // Player Name Change
                        var adminNameValue by remember(settings.playerName) { mutableStateOf(settings.playerName) }
                        OutlinedTextField(
                            value = adminNameValue,
                            onValueChange = {
                                adminNameValue = it
                                viewModel.updateSettings(settings.copy(playerName = it))
                            },
                            label = { Text("Player Display Name", color = Color.Gray, fontSize = 11.sp, fontFamily = FontFamily.Monospace) },
                            textStyle = androidx.compose.ui.text.TextStyle(
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 14.sp
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFF00FFCC),
                                unfocusedBorderColor = Color(0xFF1E293B)
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("admin_name_field"),
                            singleLine = true
                        )

                        Divider(color = Color(0x33FFFFFF))

                        // Self Collision (Inner World) Toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Enable Self-Collision",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "If disabled (default), player can coil and navigate their inner world without dying.",
                                    fontSize = 11.sp,
                                    color = Color.Gray
                                )
                            }
                            Switch(
                                checked = settings.enableSelfCollision,
                                onCheckedChange = { checked ->
                                    viewModel.updateSettings(settings.copy(enableSelfCollision = checked))
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFF00FFCC),
                                    checkedTrackColor = Color(0xFF00FFCC).copy(alpha = 0.4f)
                                )
                            )
                        }

                        Divider(color = Color(0x33FFFFFF))

                        // Audio Synth Mute Toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Mute Sound Synthesizer",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "Disable synthesized retro bleeps and rumbles.",
                                    fontSize = 11.sp,
                                    color = Color.Gray
                                )
                            }
                            Switch(
                                checked = settings.enableMute,
                                onCheckedChange = { checked ->
                                    viewModel.updateSettings(settings.copy(enableMute = checked))
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFFFFCC00),
                                    checkedTrackColor = Color(0xFFFFCC00).copy(alpha = 0.4f)
                                )
                            )
                        }

                        Divider(color = Color(0x33FFFFFF))

                        // God Mode
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "God Mode (Immortality)",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "Invulnerable to boundaries, obstacles and NPC bodies.",
                                    fontSize = 11.sp,
                                    color = Color.Gray
                                )
                            }
                            Switch(
                                checked = settings.godMode,
                                onCheckedChange = { checked ->
                                    viewModel.updateSettings(settings.copy(godMode = checked))
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFF39FF14),
                                    checkedTrackColor = Color(0xFF39FF14).copy(alpha = 0.4f)
                                ),
                                modifier = Modifier.testTag("god_mode_switch")
                            )
                        }

                        Divider(color = Color(0x33FFFFFF))

                        // Custom Skin Color
                        Text(
                            text = "PLAYER SNAKE SKIN COLOR",
                            fontSize = 11.sp,
                            color = Color(0xFF00FFCC),
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            viewModel.skinColors.forEach { color ->
                                val isSelected = settings.playerColor == color.value.toLong()
                                Box(
                                    modifier = Modifier
                                        .size(45.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .border(
                                            width = if (isSelected) 3.dp else 0.dp,
                                            color = if (isSelected) Color.White else Color.Transparent,
                                            shape = CircleShape
                                        )
                                        .clickable {
                                            viewModel.updateSettings(settings.copy(playerColor = color.value.toLong()))
                                        }
                                        .testTag("skin_color_${color.value}")
                                )
                            }
                        }

                        Divider(color = Color(0x33FFFFFF))

                        // Player speed slider
                        AdminSlider(
                            label = "Player Speed",
                            value = settings.playerSpeed,
                            range = 2f..12f,
                            displayValue = String.format("%.1f", settings.playerSpeed),
                            onValueChange = {
                                viewModel.updateSettings(settings.copy(playerSpeed = it))
                            }
                        )

                        // Initial Length slider
                        AdminSlider(
                            label = "Initial Snake Length",
                            value = settings.initialSnakeLength.toFloat(),
                            range = 5f..30f,
                            displayValue = settings.initialSnakeLength.toString(),
                            onValueChange = {
                                viewModel.updateSettings(settings.copy(initialSnakeLength = it.toInt()))
                            }
                        )

                        Divider(color = Color(0x33FFFFFF))

                        // Player Costumes
                        Text(
                            text = "ACTIVE PLAYER COSTUME SKIN",
                            fontSize = 11.sp,
                            color = Color(0xFF00FFCC),
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("Classic", "Cyber Punk", "Rainbow Laser", "Golden Dragon", "Ghost Flame").forEach { costume ->
                                val isSelected = settings.activeCostume == costume
                                Button(
                                    onClick = {
                                        viewModel.updateSettings(settings.copy(activeCostume = costume))
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isSelected) Color(0xFFFF007F) else Color(0xFF1E293B)
                                    ),
                                    border = BorderStroke(1.dp, if (isSelected) Color.White else Color(0x33FFFFFF)),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(costume.uppercase(), fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = Color.White)
                                }
                            }
                        }
                    }
                }

                // SECTION 3: WORLD & AI PARAMETERS
                AdminSectionCard(title = "ARENA & NPC INTELLIGENCE", icon = Icons.Default.SmartToy) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        // NPC count slider
                        AdminSlider(
                            label = "NPC Snake Count",
                            value = settings.npcCount.toFloat(),
                            range = 0f..10f,
                            displayValue = settings.npcCount.toString(),
                            onValueChange = {
                                viewModel.updateSettings(settings.copy(npcCount = it.toInt()))
                            }
                        )

                        // NPC Speed slider
                        AdminSlider(
                            label = "NPC Speed Limit",
                            value = settings.npcSpeed,
                            range = 2f..10f,
                            displayValue = String.format("%.1f", settings.npcSpeed),
                            onValueChange = {
                                viewModel.updateSettings(settings.copy(npcSpeed = it))
                            }
                        )

                        Divider(color = Color(0x33FFFFFF))

                        // Food Pellet Density
                        AdminSlider(
                            label = "Max Food Pellet Count",
                            value = settings.foodCount.toFloat(),
                            range = 10f..150f,
                            displayValue = settings.foodCount.toString(),
                            onValueChange = {
                                viewModel.updateSettings(settings.copy(foodCount = it.toInt()))
                            }
                        )

                        // Obstacle count
                        AdminSlider(
                            label = "Deadly Obstacle Count",
                            value = settings.obstacleCount.toFloat(),
                            range = 0f..15f,
                            displayValue = settings.obstacleCount.toString(),
                            onValueChange = {
                                viewModel.updateSettings(settings.copy(obstacleCount = it.toInt()))
                            }
                        )

                        Divider(color = Color(0x33FFFFFF))

                        // Arena Size
                        AdminSlider(
                            label = "Dynamic Arena Size (px)",
                            value = settings.arenaSize,
                            range = 1200f..10000f,
                            displayValue = String.format("%.0f x %.0f", settings.arenaSize, settings.arenaSize),
                            onValueChange = {
                                viewModel.updateSettings(settings.copy(arenaSize = it))
                            }
                        )

                        Divider(color = Color(0x33FFFFFF))

                        // Map / Arena Selection
                        Text(
                            text = "ACTIVE WORLD MAP THEME",
                            fontSize = 11.sp,
                            color = Color(0xFF00FFCC),
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("Cyber Space", "Toxic Swamp", "Cosmic Void", "Retro Arcade").forEach { map ->
                                val isSelected = settings.mapTheme == map
                                Button(
                                    onClick = {
                                        viewModel.updateSettings(settings.copy(mapTheme = map))
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isSelected) Color(0xFFFF007F) else Color(0xFF1E293B)
                                    ),
                                    border = BorderStroke(1.dp, if (isSelected) Color.White else Color(0x33FFFFFF)),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = map.uppercase(),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        // Snake thickness
                        AdminSlider(
                            label = "Snake Thickness (dp)",
                            value = settings.snakeThickness,
                            range = 8f..30f,
                            displayValue = String.format("%.1f", settings.snakeThickness),
                            onValueChange = {
                                viewModel.updateSettings(settings.copy(snakeThickness = it))
                            }
                        )

                        // Particle intensity
                        AdminSlider(
                            label = "Particle Graphics Intensity",
                            value = settings.particleIntensity,
                            range = 0.2f..3.0f,
                            displayValue = String.format("%.1f", settings.particleIntensity),
                            onValueChange = {
                                viewModel.updateSettings(settings.copy(particleIntensity = it))
                            }
                        )

                        Divider(color = Color(0x33FFFFFF))

                        // NPC AI Personality Selector
                        Text(
                            text = "NPC AI BEHAVIOR PERSONALITY",
                            fontSize = 11.sp,
                            color = Color(0xFFFF007F),
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("Normal", "Aggressive", "Smarter", "Cowardly").forEach { aiType ->
                                val isSelected = settings.npcAIType == aiType
                                Button(
                                    onClick = {
                                        viewModel.updateSettings(settings.copy(npcAIType = aiType))
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isSelected) Color(0xFFFF007F) else Color(0xFF1E293B)
                                    ),
                                    border = BorderStroke(1.dp, if (isSelected) Color.White else Color(0x33FFFFFF)),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(aiType.uppercase(), fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = Color.White)
                                }
                            }
                        }

                        Divider(color = Color(0x33FFFFFF))

                        // Extra Powerups Toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Premium Power-Ups",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "Enable MAGNET, SLOW, GHOST, and COSMIC_EXP food spawns.",
                                    fontSize = 11.sp,
                                    color = Color.Gray
                                )
                            }
                            Switch(
                                checked = settings.extraFoodTypesEnabled,
                                onCheckedChange = { checked ->
                                    viewModel.updateSettings(settings.copy(extraFoodTypesEnabled = checked))
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFFCC00FF),
                                    checkedTrackColor = Color(0xFFCC00FF).copy(alpha = 0.4f)
                                )
                            )
                        }

                        Divider(color = Color(0x33FFFFFF))

                        // Food Rain Toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Permanent Food Rain",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "Double the active food density on the field permanently.",
                                    fontSize = 11.sp,
                                    color = Color.Gray
                                )
                            }
                            Switch(
                                checked = settings.foodRainEnabled,
                                onCheckedChange = { checked ->
                                    viewModel.updateSettings(settings.copy(foodRainEnabled = checked))
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFF00FFCC),
                                    checkedTrackColor = Color(0xFF00FFCC).copy(alpha = 0.4f)
                                )
                            )
                        }

                        Divider(color = Color(0x33FFFFFF))

                        // Mega Boss Spawned Toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Mega Boss Viper Spawn",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "Ensure the giant AI Mega Boss is spawned at startup.",
                                    fontSize = 11.sp,
                                    color = Color.Gray
                                )
                            }
                            Switch(
                                checked = settings.bossSpawned,
                                onCheckedChange = { checked ->
                                    viewModel.updateSettings(settings.copy(bossSpawned = checked))
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFFFF003C),
                                    checkedTrackColor = Color(0xFFFF003C).copy(alpha = 0.4f)
                                )
                            )
                        }

                        Divider(color = Color(0x33FFFFFF))

                        // Arena Bounds Wrap-around
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Edge Wrap-Around",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "Snakes reappear on the opposite side of the arena boundaries.",
                                    fontSize = 11.sp,
                                    color = Color.Gray
                                )
                            }
                            Switch(
                                checked = settings.wrapAround,
                                onCheckedChange = { checked ->
                                    viewModel.updateSettings(settings.copy(wrapAround = checked))
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color(0xFFFFCC00),
                                    checkedTrackColor = Color(0xFFFFCC00).copy(alpha = 0.4f)
                                ),
                                modifier = Modifier.testTag("wrap_around_switch")
                            )
                        }
                    }
                }

                // SECTION 4: LIVE OVERRIDES & TRIGGERS
                AdminSectionCard(title = "LIVE OVERRIDES (ACTION OVER BOARD)", icon = Icons.Default.Bolt) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Inject entities or manipulate elements immediately on the live field.",
                            fontSize = 11.sp,
                            color = Color.Gray,
                            fontFamily = FontFamily.Monospace
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { viewModel.adminSpawnNPC() },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B)),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_spawn_npc_btn"),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("+ NPC", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = Color.White)
                            }

                            Button(
                                onClick = { viewModel.adminClearNPCs() },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B)),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_clear_npcs_btn"),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("CLEAR NPCs", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = Color.White)
                            }

                            Button(
                                onClick = { viewModel.adminAddLengthToPlayer(5) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B)),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_grow_player_btn"),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("GROW (+5)", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = Color.White)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { viewModel.adminSpawnBossNPC() },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF991B1B)),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_spawn_boss_btn"),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("⚡ BOSS", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = Color.White)
                            }

                            Button(
                                onClick = { viewModel.adminTriggerFoodRain() },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E)),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_food_rain_btn"),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("🌧️ STORM", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = Color.White)
                            }

                            Button(
                                onClick = { viewModel.adminResetBoard() },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_reset_board_btn"),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("🔄 RESET", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = Color.White)
                            }
                        }
                    }
                }

                // SECTION 5: DATABASE CONTROL
                AdminSectionCard(title = "DATABASE MAINTENANCE", icon = Icons.Default.Delete) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = { viewModel.adminClearScores() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF991B1B)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("clear_high_scores_btn"),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Delete, contentDescription = "Clear database", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "RESET HIGH SCORES TABLE",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminSectionCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF1E293B) // Dark grey blue background
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(12.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color(0xFFFF007F),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title.uppercase(),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = Color.White
                )
            }
            content()
        }
    }
}

@Composable
fun AdminSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    displayValue: String,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp
            )
            Text(
                text = displayValue,
                color = Color(0xFFFF007F),
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
                fontSize = 14.sp
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = Color(0xFFFF007F),
                activeTrackColor = Color(0xFFFF007F).copy(alpha = 0.5f)
            ),
            modifier = Modifier.testTag("slider_${label.lowercase().replace(" ", "_")}")
        )
    }
}
