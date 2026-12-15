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
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.vibeDataStore: DataStore<Preferences> by preferencesDataStore(name = "vibe_player_prefs")

enum class DecoderMode(val label: String, val shortLabel: String) {
    HW("Hardware (HW)", "HW"),
    HW_PLUS("Hardware+ (HW+)", "HW+"),
    SW("Software (SW)", "SW")
}

enum class ResumeBehavior(val label: String) {
    AUTO_RESUME("Auto Resume"),
    ASK("Ask Before Resuming"),
    START_OVER("Always Start Over")
}

enum class OrientationPreference(val label: String) {
    AUTO_VIDEO("Match Video Ratio"),
    SENSOR("Auto-Rotate Sensor"),
    LANDSCAPE("Force Landscape"),
    PORTRAIT("Force Portrait")
}

enum class SortField(val label: String) {
    NAME("Name"),
    DATE("Date Modified"),
    SIZE("File Size"),
    DURATION("Duration")
}

enum class AspectRatioMode(val label: String) {
    FIT("Fit to Screen"),
    STRETCH("Stretch"),
    CROP("Crop"),
    ORIGINAL("100%"),
    RATIO_16_9("16:9"),
    RATIO_4_3("4:3")
}

enum class SubtitleEncoding(val label: String, val charsetName: String) {
    UTF_8("UTF-8 (Unicode)", "UTF-8"),
    WINDOWS_1256("Windows-1256 (Persian / Arabic)", "windows-1256"),
    ISO_8859_1("ISO-8859-1 (Latin)", "ISO-8859-1"),
    UTF_16("UTF-16", "UTF-16")
}

data class PlayerSettings(
    // List settings
    val showFileExtension: Boolean = false,
    val showThumbnails: Boolean = true,
    val showNewBadge: Boolean = true,
    val rememberLastFolder: Boolean = false,
    val sortField: SortField = SortField.NAME,
    val sortAscending: Boolean = true,

    // Player & Controls
    val orientationPreference: OrientationPreference = OrientationPreference.AUTO_VIDEO,
    val resumeBehavior: ResumeBehavior = ResumeBehavior.AUTO_RESUME,
    val doubleTapSeekSec: Int = 10,
    val controlsAutoHideMs: Long = 3500L,
    val keepScreenOn: Boolean = true,
    val autoPlayNext: Boolean = true,
    val showRemainingTime: Boolean = false,
    val hardwareVolumeBoost200: Boolean = true,
    val backgroundPlayEnabled: Boolean = false,

    // Gestures
    val gestureBrightness: Boolean = true,
    val gestureVolume: Boolean = true,
    val gestureHorizontalSeek: Boolean = true,
    val gestureDoubleTapSeek: Boolean = true,
    val gesturePinchZoom: Boolean = true,
    val gestureLongPress2x: Boolean = true,
    val gestureSubtitleDrag: Boolean = true,

    // Decoder
    val decoderMode: DecoderMode = DecoderMode.HW,
    val swFallbackOnError: Boolean = true,

    // Audio
    val defaultAudioDelayMs: Long = 0L,

    // Subtitle (Ultra-Minimal Monochrome Only)
    val autoLoadExternalSubtitles: Boolean = true,
    val subtitleFontSizeSp: Float = 18f,
    val subtitleBold: Boolean = true,
    val subtitleBackgroundBox: Boolean = false,
    val subtitleOutlineShadow: Boolean = true,
    val subtitleBottomMarginDp: Float = 28f,
    val subtitleEncoding: SubtitleEncoding = SubtitleEncoding.UTF_8
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val SHOW_FILE_EXT = booleanPreferencesKey("show_file_ext")
        val SHOW_THUMBNAILS = booleanPreferencesKey("show_thumbnails")
        val SHOW_NEW_BADGE = booleanPreferencesKey("show_new_badge")
        val REMEMBER_LAST_FOLDER = booleanPreferencesKey("remember_last_folder")
        val SORT_FIELD = stringPreferencesKey("sort_field")
        val SORT_ASC = booleanPreferencesKey("sort_asc")

        val ORIENTATION = stringPreferencesKey("orientation")
        val RESUME_BEHAVIOR = stringPreferencesKey("resume_behavior")
        val DOUBLE_TAP_SEEK = intPreferencesKey("double_tap_seek")
        val AUTO_HIDE_MS = longPreferencesKey("auto_hide_ms")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next")
        val SHOW_REMAINING_TIME = booleanPreferencesKey("show_remaining_time")
        val VOLUME_BOOST_200 = booleanPreferencesKey("volume_boost_200")
        val BACKGROUND_PLAY = booleanPreferencesKey("background_play")

        val GESTURE_BRIGHTNESS = booleanPreferencesKey("gesture_brightness")
        val GESTURE_VOLUME = booleanPreferencesKey("gesture_volume")
        val GESTURE_SEEK = booleanPreferencesKey("gesture_seek")
        val GESTURE_DOUBLE_TAP = booleanPreferencesKey("gesture_double_tap")
        val GESTURE_PINCH = booleanPreferencesKey("gesture_pinch")
        val GESTURE_LONG_PRESS = booleanPreferencesKey("gesture_long_press")
        val GESTURE_SUB_DRAG = booleanPreferencesKey("gesture_sub_drag")

        val DECODER_MODE = stringPreferencesKey("decoder_mode")
        val SW_FALLBACK = booleanPreferencesKey("sw_fallback")
        val DEFAULT_AUDIO_DELAY = longPreferencesKey("default_audio_delay")

        val AUTO_LOAD_SUB = booleanPreferencesKey("auto_load_sub")
        val SUB_FONT_SIZE = floatPreferencesKey("sub_font_size")
        val SUB_BOLD = booleanPreferencesKey("sub_bold")
        val SUB_BOX = booleanPreferencesKey("sub_box")
        val SUB_OUTLINE = booleanPreferencesKey("sub_outline")
        val SUB_BOTTOM_MARGIN = floatPreferencesKey("sub_bottom_margin")
        val SUB_ENCODING = stringPreferencesKey("sub_encoding")
    }

    val settingsFlow: Flow<PlayerSettings> = context.vibeDataStore.data.map { prefs ->
        PlayerSettings(
            showFileExtension = prefs[Keys.SHOW_FILE_EXT] ?: false,
            showThumbnails = prefs[Keys.SHOW_THUMBNAILS] ?: true,
            showNewBadge = prefs[Keys.SHOW_NEW_BADGE] ?: true,
            rememberLastFolder = prefs[Keys.REMEMBER_LAST_FOLDER] ?: false,
            sortField = prefs[Keys.SORT_FIELD]?.let { runCatching { SortField.valueOf(it) }.getOrNull() } ?: SortField.NAME,
            sortAscending = prefs[Keys.SORT_ASC] ?: true,

            orientationPreference = prefs[Keys.ORIENTATION]?.let { runCatching { OrientationPreference.valueOf(it) }.getOrNull() } ?: OrientationPreference.AUTO_VIDEO,
            resumeBehavior = prefs[Keys.RESUME_BEHAVIOR]?.let { runCatching { ResumeBehavior.valueOf(it) }.getOrNull() } ?: ResumeBehavior.AUTO_RESUME,
            doubleTapSeekSec = prefs[Keys.DOUBLE_TAP_SEEK] ?: 10,
            controlsAutoHideMs = prefs[Keys.AUTO_HIDE_MS] ?: 3500L,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            autoPlayNext = prefs[Keys.AUTO_PLAY_NEXT] ?: true,
            showRemainingTime = prefs[Keys.SHOW_REMAINING_TIME] ?: false,
            hardwareVolumeBoost200 = prefs[Keys.VOLUME_BOOST_200] ?: true,
            backgroundPlayEnabled = prefs[Keys.BACKGROUND_PLAY] ?: false,

            gestureBrightness = prefs[Keys.GESTURE_BRIGHTNESS] ?: true,
            gestureVolume = prefs[Keys.GESTURE_VOLUME] ?: true,
            gestureHorizontalSeek = prefs[Keys.GESTURE_SEEK] ?: true,
            gestureDoubleTapSeek = prefs[Keys.GESTURE_DOUBLE_TAP] ?: true,
            gesturePinchZoom = prefs[Keys.GESTURE_PINCH] ?: true,
            gestureLongPress2x = prefs[Keys.GESTURE_LONG_PRESS] ?: true,
            gestureSubtitleDrag = prefs[Keys.GESTURE_SUB_DRAG] ?: true,

            decoderMode = prefs[Keys.DECODER_MODE]?.let { runCatching { DecoderMode.valueOf(it) }.getOrNull() } ?: DecoderMode.HW,
            swFallbackOnError = prefs[Keys.SW_FALLBACK] ?: true,
            defaultAudioDelayMs = prefs[Keys.DEFAULT_AUDIO_DELAY] ?: 0L,

            autoLoadExternalSubtitles = prefs[Keys.AUTO_LOAD_SUB] ?: true,
            subtitleFontSizeSp = prefs[Keys.SUB_FONT_SIZE] ?: 18f,
            subtitleBold = prefs[Keys.SUB_BOLD] ?: true,
            subtitleBackgroundBox = prefs[Keys.SUB_BOX] ?: false,
            subtitleOutlineShadow = prefs[Keys.SUB_OUTLINE] ?: true,
            subtitleBottomMarginDp = prefs[Keys.SUB_BOTTOM_MARGIN] ?: 28f,
            subtitleEncoding = prefs[Keys.SUB_ENCODING]?.let { runCatching { SubtitleEncoding.valueOf(it) }.getOrNull() } ?: SubtitleEncoding.UTF_8
        )
    }

    suspend fun update(transform: (PlayerSettings) -> PlayerSettings) {
        context.vibeDataStore.edit { prefs ->
            val current = PlayerSettings(
                showFileExtension = prefs[Keys.SHOW_FILE_EXT] ?: false,
                showThumbnails = prefs[Keys.SHOW_THUMBNAILS] ?: true,
                showNewBadge = prefs[Keys.SHOW_NEW_BADGE] ?: true,
                rememberLastFolder = prefs[Keys.REMEMBER_LAST_FOLDER] ?: false,
                sortField = prefs[Keys.SORT_FIELD]?.let { runCatching { SortField.valueOf(it) }.getOrNull() } ?: SortField.NAME,
                sortAscending = prefs[Keys.SORT_ASC] ?: true,
                orientationPreference = prefs[Keys.ORIENTATION]?.let { runCatching { OrientationPreference.valueOf(it) }.getOrNull() } ?: OrientationPreference.AUTO_VIDEO,
                resumeBehavior = prefs[Keys.RESUME_BEHAVIOR]?.let { runCatching { ResumeBehavior.valueOf(it) }.getOrNull() } ?: ResumeBehavior.AUTO_RESUME,
                doubleTapSeekSec = prefs[Keys.DOUBLE_TAP_SEEK] ?: 10,
                controlsAutoHideMs = prefs[Keys.AUTO_HIDE_MS] ?: 3500L,
                keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
                autoPlayNext = prefs[Keys.AUTO_PLAY_NEXT] ?: true,
                showRemainingTime = prefs[Keys.SHOW_REMAINING_TIME] ?: false,
                hardwareVolumeBoost200 = prefs[Keys.VOLUME_BOOST_200] ?: true,
                backgroundPlayEnabled = prefs[Keys.BACKGROUND_PLAY] ?: false,
                gestureBrightness = prefs[Keys.GESTURE_BRIGHTNESS] ?: true,
                gestureVolume = prefs[Keys.GESTURE_VOLUME] ?: true,
                gestureHorizontalSeek = prefs[Keys.GESTURE_SEEK] ?: true,
                gestureDoubleTapSeek = prefs[Keys.GESTURE_DOUBLE_TAP] ?: true,
                gesturePinchZoom = prefs[Keys.GESTURE_PINCH] ?: true,
                gestureLongPress2x = prefs[Keys.GESTURE_LONG_PRESS] ?: true,
                gestureSubtitleDrag = prefs[Keys.GESTURE_SUB_DRAG] ?: true,
                decoderMode = prefs[Keys.DECODER_MODE]?.let { runCatching { DecoderMode.valueOf(it) }.getOrNull() } ?: DecoderMode.HW,
                swFallbackOnError = prefs[Keys.SW_FALLBACK] ?: true,
                defaultAudioDelayMs = prefs[Keys.DEFAULT_AUDIO_DELAY] ?: 0L,
                autoLoadExternalSubtitles = prefs[Keys.AUTO_LOAD_SUB] ?: true,
                subtitleFontSizeSp = prefs[Keys.SUB_FONT_SIZE] ?: 18f,
                subtitleBold = prefs[Keys.SUB_BOLD] ?: true,
                subtitleBackgroundBox = prefs[Keys.SUB_BOX] ?: false,
                subtitleOutlineShadow = prefs[Keys.SUB_OUTLINE] ?: true,
                subtitleBottomMarginDp = prefs[Keys.SUB_BOTTOM_MARGIN] ?: 28f,
                subtitleEncoding = prefs[Keys.SUB_ENCODING]?.let { runCatching { SubtitleEncoding.valueOf(it) }.getOrNull() } ?: SubtitleEncoding.UTF_8
            )
            val next = transform(current)
            prefs[Keys.SHOW_FILE_EXT] = next.showFileExtension
            prefs[Keys.SHOW_THUMBNAILS] = next.showThumbnails
            prefs[Keys.SHOW_NEW_BADGE] = next.showNewBadge
            prefs[Keys.REMEMBER_LAST_FOLDER] = next.rememberLastFolder
            prefs[Keys.SORT_FIELD] = next.sortField.name
            prefs[Keys.SORT_ASC] = next.sortAscending
            prefs[Keys.ORIENTATION] = next.orientationPreference.name
            prefs[Keys.RESUME_BEHAVIOR] = next.resumeBehavior.name
            prefs[Keys.DOUBLE_TAP_SEEK] = next.doubleTapSeekSec
            prefs[Keys.AUTO_HIDE_MS] = next.controlsAutoHideMs
            prefs[Keys.KEEP_SCREEN_ON] = next.keepScreenOn
            prefs[Keys.AUTO_PLAY_NEXT] = next.autoPlayNext
            prefs[Keys.SHOW_REMAINING_TIME] = next.showRemainingTime
            prefs[Keys.VOLUME_BOOST_200] = next.hardwareVolumeBoost200
            prefs[Keys.BACKGROUND_PLAY] = next.backgroundPlayEnabled
            prefs[Keys.GESTURE_BRIGHTNESS] = next.gestureBrightness
            prefs[Keys.GESTURE_VOLUME] = next.gestureVolume
            prefs[Keys.GESTURE_SEEK] = next.gestureHorizontalSeek
            prefs[Keys.GESTURE_DOUBLE_TAP] = next.gestureDoubleTapSeek
            prefs[Keys.GESTURE_PINCH] = next.gesturePinchZoom
            prefs[Keys.GESTURE_LONG_PRESS] = next.gestureLongPress2x
            prefs[Keys.GESTURE_SUB_DRAG] = next.gestureSubtitleDrag
            prefs[Keys.DECODER_MODE] = next.decoderMode.name
            prefs[Keys.SW_FALLBACK] = next.swFallbackOnError
            prefs[Keys.DEFAULT_AUDIO_DELAY] = next.defaultAudioDelayMs
            prefs[Keys.AUTO_LOAD_SUB] = next.autoLoadExternalSubtitles
            prefs[Keys.SUB_FONT_SIZE] = next.subtitleFontSizeSp
            prefs[Keys.SUB_BOLD] = next.subtitleBold
            prefs[Keys.SUB_BOX] = next.subtitleBackgroundBox
            prefs[Keys.SUB_OUTLINE] = next.subtitleOutlineShadow
            prefs[Keys.SUB_BOTTOM_MARGIN] = next.subtitleBottomMarginDp
            prefs[Keys.SUB_ENCODING] = next.subtitleEncoding.name
        }
    }
}
