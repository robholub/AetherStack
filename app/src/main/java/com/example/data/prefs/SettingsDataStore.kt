package com.example.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.PlanetPreset
import com.example.data.model.ProcessingConfig
import com.example.data.model.StackMode
import com.example.data.model.UpscaleMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "aether_settings")

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val KEEP_TOP_PERCENT = intPreferencesKey("keep_top_percent")
        val SCAN_ALL_FRAMES = booleanPreferencesKey("scan_all_frames")
        val MAX_FRAMES = intPreferencesKey("max_frames")
        val CROP_MARGIN = floatPreferencesKey("crop_margin")
        val STACK_MODE = stringPreferencesKey("stack_mode")
        val AUTO_CONTRAST = booleanPreferencesKey("auto_contrast")
        val SHARPEN_AMOUNT = floatPreferencesKey("sharpen_amount")
        val GAMMA = floatPreferencesKey("gamma")
        val SATURATION = floatPreferencesKey("saturation")
        val RGB_BALANCE = booleanPreferencesKey("rgb_balance")
        val UNCOMPRESSED_PNG = booleanPreferencesKey("uncompressed_png")
        val UPSCALE_MODE = stringPreferencesKey("upscale_mode")
        val PRESET = stringPreferencesKey("preset")
    }

    val configFlow: Flow<ProcessingConfig> = context.settingsDataStore.data.map { prefs ->
        ProcessingConfig(
            keepTopPercent = prefs[Keys.KEEP_TOP_PERCENT] ?: 25,
            scanAllFrames = prefs[Keys.SCAN_ALL_FRAMES] ?: true,
            maxFramesToScan = prefs[Keys.MAX_FRAMES] ?: 300,
            cropMarginFactor = prefs[Keys.CROP_MARGIN] ?: 1.65f,
            stackMode = runCatching {
                StackMode.valueOf(prefs[Keys.STACK_MODE] ?: StackMode.WEIGHTED_MEAN.name)
            }.getOrDefault(StackMode.WEIGHTED_MEAN),
            autoContrast = prefs[Keys.AUTO_CONTRAST] ?: true,
            sharpenAmount = prefs[Keys.SHARPEN_AMOUNT] ?: 0.55f,
            gamma = prefs[Keys.GAMMA] ?: 1.08f,
            saturation = prefs[Keys.SATURATION] ?: 1.12f,
            rgbAutoBalance = prefs[Keys.RGB_BALANCE] ?: true,
            uncompressedPng = prefs[Keys.UNCOMPRESSED_PNG] ?: true,
            upscaleMode = runCatching {
                UpscaleMode.valueOf(prefs[Keys.UPSCALE_MODE] ?: UpscaleMode.NONE.name)
            }.getOrDefault(UpscaleMode.NONE),
            preset = runCatching {
                PlanetPreset.valueOf(prefs[Keys.PRESET] ?: PlanetPreset.AUTO.name)
            }.getOrDefault(PlanetPreset.AUTO)
        )
    }

    suspend fun saveConfig(config: ProcessingConfig) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.KEEP_TOP_PERCENT] = config.keepTopPercent
            prefs[Keys.SCAN_ALL_FRAMES] = config.scanAllFrames
            prefs[Keys.MAX_FRAMES] = config.maxFramesToScan
            prefs[Keys.CROP_MARGIN] = config.cropMarginFactor
            prefs[Keys.STACK_MODE] = config.stackMode.name
            prefs[Keys.AUTO_CONTRAST] = config.autoContrast
            prefs[Keys.SHARPEN_AMOUNT] = config.sharpenAmount
            prefs[Keys.GAMMA] = config.gamma
            prefs[Keys.SATURATION] = config.saturation
            prefs[Keys.RGB_BALANCE] = config.rgbAutoBalance
            prefs[Keys.UNCOMPRESSED_PNG] = config.uncompressedPng
            prefs[Keys.UPSCALE_MODE] = config.upscaleMode.name
            prefs[Keys.PRESET] = config.preset.name
        }
    }
}
