package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.game.*
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                val gameViewModel: GameViewModel = viewModel()
                
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    // Route to screen based on VM state
                    when (gameViewModel.currentScreen) {
                        ActiveScreen.MAIN_MENU -> {
                            MainMenuScreen(
                                viewModel = gameViewModel,
                                onStartGame = {
                                    gameViewModel.navigateTo(ActiveScreen.GAME)
                                },
                                onOpenAdmin = {
                                    gameViewModel.navigateTo(ActiveScreen.ADMIN_PANEL)
                                },
                                onViewScores = {
                                    gameViewModel.navigateTo(ActiveScreen.HIGH_SCORES)
                                }
                            )
                        }
                        ActiveScreen.GAME -> {
                            GameScreen(
                                viewModel = gameViewModel,
                                onOpenAdmin = {
                                    gameViewModel.navigateTo(ActiveScreen.ADMIN_PANEL)
                                },
                                onBackToMenu = {
                                    gameViewModel.changeGameState(GameState.READY)
                                    gameViewModel.navigateTo(ActiveScreen.MAIN_MENU)
                                }
                            )
                        }
                        ActiveScreen.ADMIN_PANEL -> {
                            AdminPanelScreen(
                                viewModel = gameViewModel,
                                onBack = {
                                    // Go back to the screen we came from
                                    val destination = if (gameViewModel.gameState == GameState.RUNNING) {
                                        ActiveScreen.GAME
                                    } else {
                                        ActiveScreen.MAIN_MENU
                                    }
                                    gameViewModel.navigateTo(destination)
                                }
                            )
                        }
                        ActiveScreen.HIGH_SCORES -> {
                            HighScoresScreen(
                                viewModel = gameViewModel,
                                onBack = {
                                    gameViewModel.navigateTo(ActiveScreen.MAIN_MENU)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
