package com.example.streetvoicetv.tv

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.text.TextUtils
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import com.example.streetvoicetv.MainActivity
import com.example.streetvoicetv.ui.settings.SettingsRepository
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * 遙控器快捷鍵: brings the app to the front from anywhere when the chosen remote key
 * (learned on the settings screen, [LaunchKeyLearner]) is pressed.
 *
 * An accessibility service is the only way for a sideloaded app to see keys pressed while
 * another app is in front (flagRequestFilterKeyEvents). It reads no window content and
 * only acts on the one key; every other key passes through untouched.
 * The user turns it on in the system accessibility settings, or over adb:
 * `adb shell settings put secure enabled_accessibility_services
 *  com.example.streetvoicetv/com.example.streetvoicetv.tv.RemoteLaunchKeyService`
 * (keys injected with `adb shell input` do not pass accessibility filters: test with the remote).
 */
@AndroidEntryPoint
class RemoteLaunchKeyService : AccessibilityService() {

    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var learner: LaunchKeyLearner

    /** The key just learned: its key-up is swallowed too. */
    private var learnedKeyUp: Int? = null

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_UP && event.keyCode == learnedKeyUp) {
            learnedKeyUp = null
            return true
        }
        if (event.action == KeyEvent.ACTION_DOWN && learner.isWaiting) {
            val taken = learner.offer(event.keyCode)
            if (taken) learnedKeyUp = event.keyCode
            return taken
        }
        val keyCode = settingsRepository.settings.value.launchKeyCode
        return when (decideLaunchKey(keyCode, event.keyCode, event.action, event.repeatCount)) {
            LaunchKeyDecision.PASS -> false
            LaunchKeyDecision.CONSUME -> true
            LaunchKeyDecision.LAUNCH -> {
                bringAppToFront()
                true
            }
        }
    }

    private fun bringAppToFront() {
        // Same as the launcher: an existing task comes back as it was (player stays open).
        val intent = Intent(this, MainActivity::class.java)
            .setAction(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        startActivity(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    companion object {
        /** Whether the user has turned this service on in the system accessibility settings. */
        fun isEnabled(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ) ?: return false
            val self = ComponentName(context, RemoteLaunchKeyService::class.java)
            return TextUtils.SimpleStringSplitter(':').apply { setString(enabled) }
                .any { ComponentName.unflattenFromString(it) == self }
        }
    }
}

internal enum class LaunchKeyDecision { PASS, CONSUME, LAUNCH }

/**
 * What to do with a key ([launchKeyCode] null = 快捷鍵 off): the chosen key launches on its
 * first key-down and is swallowed otherwise (key-up, auto-repeat), so the system's own action
 * for it (U-NEXT, …) never runs.
 */
internal fun decideLaunchKey(launchKeyCode: Int?, keyCode: Int, action: Int, repeatCount: Int): LaunchKeyDecision =
    when {
        launchKeyCode == null || keyCode != launchKeyCode -> LaunchKeyDecision.PASS
        action == KeyEvent.ACTION_DOWN && repeatCount == 0 -> LaunchKeyDecision.LAUNCH
        else -> LaunchKeyDecision.CONSUME
    }
