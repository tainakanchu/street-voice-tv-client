package com.example.streetvoicetv.tv

import android.view.KeyEvent
import com.example.streetvoicetv.ui.settings.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Which remote keys can be the 快捷鍵 (any key the user presses, except the ones below). */
object LaunchKeys {
    /** BRAVIA remote U-NEXT button: does nothing useful when U-NEXT is not set up. */
    const val DEFAULT_KEY_CODE = KeyEvent.KEYCODE_BUTTON_9

    /** Moving around and confirming: pass through silently while learning (the dialog needs them). */
    private val NAVIGATION = setOf(
        KeyEvent.KEYCODE_DPAD_UP,
        KeyEvent.KEYCODE_DPAD_DOWN,
        KeyEvent.KEYCODE_DPAD_LEFT,
        KeyEvent.KEYCODE_DPAD_RIGHT,
        KeyEvent.KEYCODE_DPAD_CENTER,
        KeyEvent.KEYCODE_ENTER,
        KeyEvent.KEYCODE_NUMPAD_ENTER,
        KeyEvent.KEYCODE_BACK,
        KeyEvent.KEYCODE_ESCAPE,
    )

    /** Keys the TV or this app cannot do without (taking them would lock the user out). */
    private val RESERVED = NAVIGATION + setOf(
        KeyEvent.KEYCODE_UNKNOWN,
        KeyEvent.KEYCODE_HOME,
        KeyEvent.KEYCODE_MENU,
        KeyEvent.KEYCODE_SETTINGS,
        KeyEvent.KEYCODE_VOLUME_UP,
        KeyEvent.KEYCODE_VOLUME_DOWN,
        KeyEvent.KEYCODE_VOLUME_MUTE,
        KeyEvent.KEYCODE_MUTE,
        KeyEvent.KEYCODE_POWER,
        KeyEvent.KEYCODE_TV_POWER,
        KeyEvent.KEYCODE_SLEEP,
        KeyEvent.KEYCODE_WAKEUP,
        KeyEvent.KEYCODE_SEARCH,
        KeyEvent.KEYCODE_ASSIST,
        KeyEvent.KEYCODE_VOICE_ASSIST,
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
        KeyEvent.KEYCODE_MEDIA_PLAY,
        KeyEvent.KEYCODE_MEDIA_PAUSE,
        KeyEvent.KEYCODE_MEDIA_STOP,
        KeyEvent.KEYCODE_MEDIA_NEXT,
        KeyEvent.KEYCODE_MEDIA_PREVIOUS,
        KeyEvent.KEYCODE_MEDIA_FAST_FORWARD,
        KeyEvent.KEYCODE_MEDIA_REWIND,
    )

    /** Names of BRAVIA remote keys and of the reserved ones (others show their KeyEvent name). */
    private val NAMES = mapOf(
        KeyEvent.KEYCODE_BUTTON_9 to "U-NEXT 鍵",
        KeyEvent.KEYCODE_PROG_RED to "紅色鍵",
        KeyEvent.KEYCODE_PROG_GREEN to "綠色鍵",
        KeyEvent.KEYCODE_PROG_YELLOW to "黃色鍵",
        KeyEvent.KEYCODE_PROG_BLUE to "藍色鍵",
        KeyEvent.KEYCODE_HOME to "主畫面鍵",
        KeyEvent.KEYCODE_MENU to "選單鍵",
        KeyEvent.KEYCODE_SETTINGS to "設定鍵",
        KeyEvent.KEYCODE_VOLUME_UP to "音量鍵",
        KeyEvent.KEYCODE_VOLUME_DOWN to "音量鍵",
        KeyEvent.KEYCODE_VOLUME_MUTE to "靜音鍵",
        KeyEvent.KEYCODE_MUTE to "靜音鍵",
        KeyEvent.KEYCODE_POWER to "電源鍵",
        KeyEvent.KEYCODE_TV_POWER to "電源鍵",
        KeyEvent.KEYCODE_SEARCH to "搜尋鍵",
        KeyEvent.KEYCODE_ASSIST to "語音鍵",
        KeyEvent.KEYCODE_VOICE_ASSIST to "語音鍵",
    ) + listOf(
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
        KeyEvent.KEYCODE_MEDIA_PLAY,
        KeyEvent.KEYCODE_MEDIA_PAUSE,
        KeyEvent.KEYCODE_MEDIA_STOP,
        KeyEvent.KEYCODE_MEDIA_NEXT,
        KeyEvent.KEYCODE_MEDIA_PREVIOUS,
        KeyEvent.KEYCODE_MEDIA_FAST_FORWARD,
        KeyEvent.KEYCODE_MEDIA_REWIND,
    ).associateWith { "播放控制鍵" }

    fun isNavigation(keyCode: Int): Boolean = keyCode in NAVIGATION

    fun isAssignable(keyCode: Int): Boolean = keyCode !in RESERVED

    fun label(keyCode: Int): String {
        NAMES[keyCode]?.let { return it }
        // keyCodeToString gives the bare number for codes it has no name for.
        val name = KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_")
        return if (name.all(Char::isDigit)) "按鍵 $keyCode" else name
    }
}

/** State of 設定快捷鍵 (waiting for the user to press the key to use). */
sealed interface LaunchKeyLearning {
    data object Idle : LaunchKeyLearning

    /** [rejectedKeyCode]: the last key pressed that cannot be used, shown in the dialog. */
    data class Waiting(val rejectedKeyCode: Int? = null) : LaunchKeyLearning
}

/**
 * Learns the 快捷鍵 from the next key press. Keys are offered both by [RemoteLaunchKeyService]
 * (sees every key, also those the system keeps from apps, such as U-NEXT) and by the dialog
 * itself (works while the service is still off).
 */
@Singleton
class LaunchKeyLearner @Inject constructor(private val settingsRepository: SettingsRepository) {

    private val _state = MutableStateFlow<LaunchKeyLearning>(LaunchKeyLearning.Idle)
    val state: StateFlow<LaunchKeyLearning> = _state.asStateFlow()

    val isWaiting: Boolean get() = _state.value is LaunchKeyLearning.Waiting

    fun start() {
        _state.value = LaunchKeyLearning.Waiting()
    }

    fun cancel() {
        _state.value = LaunchKeyLearning.Idle
    }

    /**
     * A key-down while learning. Returns true when the key was taken as the new 快捷鍵 (the
     * caller swallows it); navigation and reserved keys return false and go on as usual.
     */
    fun offer(keyCode: Int): Boolean {
        if (!isWaiting || LaunchKeys.isNavigation(keyCode)) return false
        if (!LaunchKeys.isAssignable(keyCode)) {
            _state.value = LaunchKeyLearning.Waiting(rejectedKeyCode = keyCode)
            return false
        }
        settingsRepository.setLaunchKeyCode(keyCode)
        _state.value = LaunchKeyLearning.Idle
        return true
    }
}
