package com.example.game

import android.content.Context
import androidx.core.content.edit

data class SavedProgress(
    val hasSavedGame: Boolean,
    val playerName: String,
    val playerGender: PlayerGender,
    val playerPresetId: String,
    val homeTheme: BarangayKey,
    val mangoes: Int,
    val coins: Int,
    val trashCleaned: Int,
    val discoveredFishIds: Set<String>,
    val muted: Boolean,
    val meters: Map<BarangayKey, Int>,
)

class GameRepository(context: Context) {
    private val prefs = context.getSharedPreferences("isla_bayanihan_prefs", Context.MODE_PRIVATE)

    fun load(): SavedProgress {
        val discoveredRaw = prefs.getString("discovered_fish", "") ?: ""
        val discovered = discoveredRaw.split(",").filter { it.isNotBlank() }.toSet()
        return SavedProgress(
            hasSavedGame = prefs.getBoolean("has_saved", false),
            playerName = prefs.getString("player_name", "Maya") ?: "Maya",
            playerGender = if (prefs.getString("player_gender", "babae") == "lalaki") {
                PlayerGender.LALAKI
            } else {
                PlayerGender.BABAE
            },
            playerPresetId = prefs.getString("player_preset", "babae_morena") ?: "babae_morena",
            homeTheme = BarangayKey.fromId(prefs.getString("home_theme", "baybayin") ?: "baybayin"),
            mangoes = prefs.getInt("mangoes", 0),
            coins = prefs.getInt("coins", 0),
            trashCleaned = prefs.getInt("trash_cleaned", 0),
            discoveredFishIds = discovered,
            muted = prefs.getBoolean("muted", false),
            meters = mapOf(
                BarangayKey.BAYBAYIN to prefs.getInt("meter_baybayin", 62),
                BarangayKey.BUNDOK to prefs.getInt("meter_bundok", 74),
                BarangayKey.KANTO to prefs.getInt("meter_kanto", 48),
            ),
        )
    }

    fun save(state: GameUiState) {
        prefs.edit {
            putBoolean("has_saved", state.phase == GamePhase.PLAY)
            putString("player_name", state.playerName)
            putString("player_gender", state.playerGender.id)
            putString("player_preset", state.playerPresetId)
            putString("home_theme", state.homeTheme.id)
            putInt("mangoes", state.mangoes)
            putInt("coins", state.coins)
            putInt("trash_cleaned", state.trashCleaned)
            putString("discovered_fish", state.discoveredFishIds.joinToString(","))
            putBoolean("muted", state.muted)
            putInt("meter_baybayin", state.barangayMeters[BarangayKey.BAYBAYIN] ?: 62)
            putInt("meter_bundok", state.barangayMeters[BarangayKey.BUNDOK] ?: 74)
            putInt("meter_kanto", state.barangayMeters[BarangayKey.KANTO] ?: 48)
        }
    }

    fun clear() {
        prefs.edit { clear() }
    }
}
