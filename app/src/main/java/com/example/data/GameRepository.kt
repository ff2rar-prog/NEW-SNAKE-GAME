package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class GameRepository(private val db: GameDatabase) {
    val settingsFlow: Flow<GameSettings> = db.settingsDao().getSettingsFlow()
        .map { it ?: GameSettings() }

    val topScoresFlow: Flow<List<HighScore>> = db.highScoreDao().getTopScores()

    suspend fun getSettings(): GameSettings {
        return db.settingsDao().getSettings() ?: GameSettings()
    }

    suspend fun saveSettings(settings: GameSettings) {
        db.settingsDao().saveSettings(settings)
    }

    suspend fun insertHighScore(playerName: String, score: Int) {
        db.highScoreDao().insertScore(HighScore(playerName = playerName, score = score))
    }

    suspend fun clearHighScores() {
        db.highScoreDao().clearAllScores()
    }
}
