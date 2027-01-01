package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.CinematicThemePreset
import com.example.data.model.NotchMode
import com.example.data.model.PlayerInterfaceStyle
import com.example.data.model.SortField
import com.example.data.model.ViewMode
import com.example.player.AudioFxSettings
import com.example.player.DecoderMode
import com.example.ui.theme.UltraThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest

private val Context.ultraDataStore: DataStore<Preferences> by preferencesDataStore(name = "ultra_player_prefs")

data class UserSettings(
    val themeMode: UltraThemeMode = UltraThemeMode.DARK,
    val customAccentHex: Long = 0xFF00E5FF,
    val sortField: SortField = SortField.DATE,
    val sortAscending: Boolean = false,
    val viewMode: ViewMode = ViewMode.LIST,
    val autoResume: Boolean = true,
    val backgroundAudio: Boolean = true,
    val doubleTapSeekSeconds: Int = 10,
    val decoderMode: DecoderMode = DecoderMode.HW_PLUS,
    // Defaults & Playback
    val defaultPlaybackSpeed: Float = 1f,
    val defaultBrightness: Float = -1f, // -1 = system default
    val defaultVolume: Float = -1f, // -1 = system default
    val autoPlayNextVideo: Boolean = true,
    val keepScreenOn: Boolean = true,
    val notchMode: NotchMode = NotchMode.SHORT_EDGES,
    // Gestures
    val gesturesEnabled: Boolean = true,
    val gestureSensitivity: Float = 1f, // 0.5f..2.0f
    // Subtitles
    val subFontSizeSp: Float = 18f,
    val subColorArgb: Long = 0xFFFFFFFF,
    val subBgColorArgb: Long = 0x80000000,
    val subEdgeType: Int = 1, // 0=none, 1=outline, 2=drop shadow
    val subBottomPadding: Float = 0.08f,
    val subEncoding: String = "UTF-8",
    // Privacy / Hidden folders & videos
    val hiddenFolders: Set<String> = emptySet(),
    val hiddenVideos: Set<String> = emptySet(),
    val privatePinHash: String = "",
    // Audio FX
    val audioFx: AudioFxSettings = AudioFxSettings(),
    // Player Interface Style & Cinematic UI customization
    val playerInterfaceStyle: PlayerInterfaceStyle = PlayerInterfaceStyle.CINEMATIC,
    val cinematicTheme: CinematicThemePreset = CinematicThemePreset.DARK_GLASS,
    val cinematicShowLeftPanel: Boolean = true,
    val cinematicShowRightPanel: Boolean = true,
    val cinematicShowSeekThumbnail: Boolean = true,
    val cinematicAutoLandscape: Boolean = true,
) {
    val hasPrivatePin: Boolean get() = privatePinHash.isNotBlank()
}

class SettingsRepository(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val CUSTOM_ACCENT = longPreferencesKey("custom_accent_hex")
        val SORT_FIELD = stringPreferencesKey("sort_field")
        val SORT_ASC = booleanPreferencesKey("sort_ascending")
        val VIEW_MODE = stringPreferencesKey("view_mode")
        val AUTO_RESUME = booleanPreferencesKey("auto_resume")
        val BACKGROUND_AUDIO = booleanPreferencesKey("background_audio")
        val DOUBLE_TAP_SEEK = intPreferencesKey("double_tap_seek_seconds")
        val DECODER_MODE = stringPreferencesKey("decoder_mode")
        val DEFAULT_SPEED = floatPreferencesKey("default_playback_speed")
        val DEFAULT_BRIGHTNESS = floatPreferencesKey("default_brightness")
        val DEFAULT_VOLUME = floatPreferencesKey("default_volume")
        val AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next_video")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val NOTCH_MODE = stringPreferencesKey("notch_mode")
        val GESTURES_ENABLED = booleanPreferencesKey("gestures_enabled")
        val GESTURE_SENSITIVITY = floatPreferencesKey("gesture_sensitivity")
        val SUB_FONT_SIZE = floatPreferencesKey("sub_font_size_sp")
        val SUB_COLOR = longPreferencesKey("sub_color_argb")
        val SUB_BG_COLOR = longPreferencesKey("sub_bg_color_argb")
        val SUB_EDGE_TYPE = intPreferencesKey("sub_edge_type")
        val SUB_BOTTOM_PADDING = floatPreferencesKey("sub_bottom_padding")
        val SUB_ENCODING = stringPreferencesKey("sub_encoding")
        val HIDDEN_FOLDERS = stringSetPreferencesKey("hidden_folders")
        val HIDDEN_VIDEOS = stringSetPreferencesKey("hidden_videos")
        val PRIVATE_PIN_HASH = stringPreferencesKey("private_pin_hash")
        val FX_ENABLED = booleanPreferencesKey("fx_enabled")
        val FX_BANDS = stringPreferencesKey("fx_bands_csv")
        val FX_BASS = intPreferencesKey("fx_bass_strength")
        val FX_VIRTUALIZER = intPreferencesKey("fx_virtualizer_strength")
        val FX_LOUDNESS = intPreferencesKey("fx_loudness_mb")
        val FX_BALANCE = floatPreferencesKey("fx_balance")
        val FX_MONO = booleanPreferencesKey("fx_mono")
        val PLAYER_UI_STYLE = stringPreferencesKey("player_interface_style")
        val CINEMATIC_THEME = stringPreferencesKey("cinematic_theme_preset")
        val CINEMATIC_LEFT_PANEL = booleanPreferencesKey("cinematic_show_left_panel")
        val CINEMATIC_RIGHT_PANEL = booleanPreferencesKey("cinematic_show_right_panel")
        val CINEMATIC_SEEK_THUMB = booleanPreferencesKey("cinematic_show_seek_thumbnail")
        val CINEMATIC_AUTO_LANDSCAPE = booleanPreferencesKey("cinematic_auto_landscape")
    }

    val settings: Flow<UserSettings> = context.ultraDataStore.data.map { prefs ->
        val bands = prefs[Keys.FX_BANDS]
            ?.split(",")
            ?.mapNotNull { it.trim().toIntOrNull() }
            ?.takeIf { it.isNotEmpty() }
            ?: listOf(0, 0, 0, 0, 0)

        UserSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { UltraThemeMode.valueOf(it) }.getOrNull() } ?: UltraThemeMode.DARK,
            customAccentHex = prefs[Keys.CUSTOM_ACCENT] ?: 0xFF00E5FF,
            sortField = prefs[Keys.SORT_FIELD]?.let { runCatching { SortField.valueOf(it) }.getOrNull() } ?: SortField.DATE,
            sortAscending = prefs[Keys.SORT_ASC] ?: false,
            viewMode = prefs[Keys.VIEW_MODE]?.let { runCatching { ViewMode.valueOf(it) }.getOrNull() } ?: ViewMode.LIST,
            autoResume = prefs[Keys.AUTO_RESUME] ?: true,
            backgroundAudio = prefs[Keys.BACKGROUND_AUDIO] ?: true,
            doubleTapSeekSeconds = prefs[Keys.DOUBLE_TAP_SEEK] ?: 10,
            decoderMode = prefs[Keys.DECODER_MODE]?.let { runCatching { DecoderMode.valueOf(it) }.getOrNull() } ?: DecoderMode.HW_PLUS,
            defaultPlaybackSpeed = (prefs[Keys.DEFAULT_SPEED] ?: 1f).coerceIn(0.25f, 4f),
            defaultBrightness = prefs[Keys.DEFAULT_BRIGHTNESS] ?: -1f,
            defaultVolume = prefs[Keys.DEFAULT_VOLUME] ?: -1f,
            autoPlayNextVideo = prefs[Keys.AUTO_PLAY_NEXT] ?: true,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            notchMode = prefs[Keys.NOTCH_MODE]?.let { runCatching { NotchMode.valueOf(it) }.getOrNull() } ?: NotchMode.SHORT_EDGES,
            gesturesEnabled = prefs[Keys.GESTURES_ENABLED] ?: true,
            gestureSensitivity = (prefs[Keys.GESTURE_SENSITIVITY] ?: 1f).coerceIn(0.5f, 2f),
            subFontSizeSp = (prefs[Keys.SUB_FONT_SIZE] ?: 18f).coerceIn(12f, 36f),
            subColorArgb = prefs[Keys.SUB_COLOR] ?: 0xFFFFFFFF,
            subBgColorArgb = prefs[Keys.SUB_BG_COLOR] ?: 0x80000000,
            subEdgeType = (prefs[Keys.SUB_EDGE_TYPE] ?: 1).coerceIn(0, 2),
            subBottomPadding = (prefs[Keys.SUB_BOTTOM_PADDING] ?: 0.08f).coerceIn(0.02f, 0.4f),
            subEncoding = prefs[Keys.SUB_ENCODING] ?: "UTF-8",
            hiddenFolders = prefs[Keys.HIDDEN_FOLDERS] ?: emptySet(),
            hiddenVideos = prefs[Keys.HIDDEN_VIDEOS] ?: emptySet(),
            privatePinHash = prefs[Keys.PRIVATE_PIN_HASH] ?: "",
            audioFx = AudioFxSettings(
                enabled = prefs[Keys.FX_ENABLED] ?: false,
                bandLevelsNormalized = bands,
                bassBoostStrength = (prefs[Keys.FX_BASS] ?: 0).coerceIn(0, 1000),
                virtualizerStrength = (prefs[Keys.FX_VIRTUALIZER] ?: 0).coerceIn(0, 1000),
                loudnessGainMb = (prefs[Keys.FX_LOUDNESS] ?: 0).coerceIn(0, 1500),
                balance = (prefs[Keys.FX_BALANCE] ?: 0f).coerceIn(-1f, 1f),
                mono = prefs[Keys.FX_MONO] ?: false,
            ),
            playerInterfaceStyle = prefs[Keys.PLAYER_UI_STYLE]
                ?.let { runCatching { PlayerInterfaceStyle.valueOf(it) }.getOrNull() }
                ?: PlayerInterfaceStyle.CINEMATIC,
            cinematicTheme = prefs[Keys.CINEMATIC_THEME]
                ?.let { runCatching { CinematicThemePreset.valueOf(it) }.getOrNull() }
                ?: CinematicThemePreset.DARK_GLASS,
            cinematicShowLeftPanel = prefs[Keys.CINEMATIC_LEFT_PANEL] ?: true,
            cinematicShowRightPanel = prefs[Keys.CINEMATIC_RIGHT_PANEL] ?: true,
            cinematicShowSeekThumbnail = prefs[Keys.CINEMATIC_SEEK_THUMB] ?: true,
            cinematicAutoLandscape = prefs[Keys.CINEMATIC_AUTO_LANDSCAPE] ?: true,
        )
    }

    suspend fun setThemeMode(mode: UltraThemeMode) { context.ultraDataStore.edit { it[Keys.THEME_MODE] = mode.name } }
    suspend fun setCustomAccent(hex: Long) { context.ultraDataStore.edit { it[Keys.CUSTOM_ACCENT] = hex } }
    suspend fun setSort(field: SortField, ascending: Boolean) {
        context.ultraDataStore.edit {
            it[Keys.SORT_FIELD] = field.name
            it[Keys.SORT_ASC] = ascending
        }
    }
    suspend fun setViewMode(mode: ViewMode) { context.ultraDataStore.edit { it[Keys.VIEW_MODE] = mode.name } }
    suspend fun setAutoResume(enabled: Boolean) { context.ultraDataStore.edit { it[Keys.AUTO_RESUME] = enabled } }
    suspend fun setBackgroundAudio(enabled: Boolean) { context.ultraDataStore.edit { it[Keys.BACKGROUND_AUDIO] = enabled } }
    suspend fun setDoubleTapSeekSeconds(seconds: Int) { context.ultraDataStore.edit { it[Keys.DOUBLE_TAP_SEEK] = seconds } }
    suspend fun setDecoderMode(mode: DecoderMode) { context.ultraDataStore.edit { it[Keys.DECODER_MODE] = mode.name } }
    suspend fun setDefaultSpeed(speed: Float) { context.ultraDataStore.edit { it[Keys.DEFAULT_SPEED] = speed.coerceIn(0.25f, 4f) } }
    suspend fun setDefaultBrightness(value: Float) { context.ultraDataStore.edit { it[Keys.DEFAULT_BRIGHTNESS] = value } }
    suspend fun setDefaultVolume(value: Float) { context.ultraDataStore.edit { it[Keys.DEFAULT_VOLUME] = value } }
    suspend fun setAutoPlayNext(enabled: Boolean) { context.ultraDataStore.edit { it[Keys.AUTO_PLAY_NEXT] = enabled } }
    suspend fun setKeepScreenOn(enabled: Boolean) { context.ultraDataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled } }
    suspend fun setNotchMode(mode: NotchMode) { context.ultraDataStore.edit { it[Keys.NOTCH_MODE] = mode.name } }
    suspend fun setGesturesEnabled(enabled: Boolean) { context.ultraDataStore.edit { it[Keys.GESTURES_ENABLED] = enabled } }
    suspend fun setGestureSensitivity(value: Float) { context.ultraDataStore.edit { it[Keys.GESTURE_SENSITIVITY] = value.coerceIn(0.5f, 2f) } }

    suspend fun updateSubtitleStyle(
        fontSizeSp: Float? = null,
        colorArgb: Long? = null,
        bgColorArgb: Long? = null,
        edgeType: Int? = null,
        bottomPadding: Float? = null,
        encoding: String? = null,
    ) {
        context.ultraDataStore.edit { prefs ->
            fontSizeSp?.let { prefs[Keys.SUB_FONT_SIZE] = it.coerceIn(12f, 36f) }
            colorArgb?.let { prefs[Keys.SUB_COLOR] = it }
            bgColorArgb?.let { prefs[Keys.SUB_BG_COLOR] = it }
            edgeType?.let { prefs[Keys.SUB_EDGE_TYPE] = it.coerceIn(0, 2) }
            bottomPadding?.let { prefs[Keys.SUB_BOTTOM_PADDING] = it.coerceIn(0.02f, 0.4f) }
            encoding?.let { prefs[Keys.SUB_ENCODING] = it }
        }
    }

    suspend fun setFolderHidden(pathKey: String, hidden: Boolean) {
        context.ultraDataStore.edit { prefs ->
            val updated = (prefs[Keys.HIDDEN_FOLDERS] ?: emptySet()).toMutableSet()
            if (hidden) updated.add(pathKey) else updated.remove(pathKey)
            prefs[Keys.HIDDEN_FOLDERS] = updated
        }
    }

    suspend fun setVideoHidden(mediaKey: String, hidden: Boolean) {
        setVideosHidden(listOf(mediaKey), hidden)
    }

    suspend fun setVideosHidden(mediaKeys: Collection<String>, hidden: Boolean) {
        if (mediaKeys.isEmpty()) return
        context.ultraDataStore.edit { prefs ->
            val updated = (prefs[Keys.HIDDEN_VIDEOS] ?: emptySet()).toMutableSet()
            if (hidden) updated.addAll(mediaKeys) else updated.removeAll(mediaKeys.toSet())
            prefs[Keys.HIDDEN_VIDEOS] = updated
        }
    }

    suspend fun setPrivatePin(rawPin: String) {
        context.ultraDataStore.edit { prefs ->
            prefs[Keys.PRIVATE_PIN_HASH] = if (rawPin.isBlank()) "" else hashPin(rawPin)
        }
    }

    suspend fun setAudioFx(fx: AudioFxSettings) {
        context.ultraDataStore.edit { prefs ->
            prefs[Keys.FX_ENABLED] = fx.enabled
            prefs[Keys.FX_BANDS] = fx.bandLevelsNormalized.joinToString(",")
            prefs[Keys.FX_BASS] = fx.bassBoostStrength.coerceIn(0, 1000)
            prefs[Keys.FX_VIRTUALIZER] = fx.virtualizerStrength.coerceIn(0, 1000)
            prefs[Keys.FX_LOUDNESS] = fx.loudnessGainMb.coerceIn(0, 1500)
            prefs[Keys.FX_BALANCE] = fx.balance.coerceIn(-1f, 1f)
            prefs[Keys.FX_MONO] = fx.mono
        }
    }

    suspend fun setPlayerInterfaceStyle(style: PlayerInterfaceStyle) {
        context.ultraDataStore.edit { it[Keys.PLAYER_UI_STYLE] = style.name }
    }

    suspend fun setCinematicTheme(theme: CinematicThemePreset) {
        context.ultraDataStore.edit { it[Keys.CINEMATIC_THEME] = theme.name }
    }

    suspend fun setCinematicShowLeftPanel(show: Boolean) {
        context.ultraDataStore.edit { it[Keys.CINEMATIC_LEFT_PANEL] = show }
    }

    suspend fun setCinematicShowRightPanel(show: Boolean) {
        context.ultraDataStore.edit { it[Keys.CINEMATIC_RIGHT_PANEL] = show }
    }

    suspend fun setCinematicShowSeekThumbnail(show: Boolean) {
        context.ultraDataStore.edit { it[Keys.CINEMATIC_SEEK_THUMB] = show }
    }

    suspend fun setCinematicAutoLandscape(enabled: Boolean) {
        context.ultraDataStore.edit { it[Keys.CINEMATIC_AUTO_LANDSCAPE] = enabled }
    }

    suspend fun resetAll() {
        context.ultraDataStore.edit { it.clear() }
    }

    companion object {
        fun hashPin(pin: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(pin.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
