package com.example.streetvoicetv.tv

import android.view.KeyEvent
import com.example.streetvoicetv.ui.settings.SettingsRepository
import com.example.streetvoicetv.ui.settings.SettingsStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteLaunchKeyTest {

    private val unext = KeyEvent.KEYCODE_BUTTON_9

    @Test
    fun `first key-down of the chosen key launches`() {
        assertEquals(LaunchKeyDecision.LAUNCH, decideLaunchKey(unext, unext, KeyEvent.ACTION_DOWN, 0))
    }

    @Test
    fun `key-up and auto-repeat of the chosen key are swallowed without launching again`() {
        assertEquals(LaunchKeyDecision.CONSUME, decideLaunchKey(unext, unext, KeyEvent.ACTION_UP, 0))
        assertEquals(LaunchKeyDecision.CONSUME, decideLaunchKey(unext, unext, KeyEvent.ACTION_DOWN, 3))
    }

    @Test
    fun `other keys and every key when off pass through`() {
        assertEquals(
            LaunchKeyDecision.PASS,
            decideLaunchKey(unext, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.ACTION_DOWN, 0),
        )
        assertEquals(LaunchKeyDecision.PASS, decideLaunchKey(null, unext, KeyEvent.ACTION_DOWN, 0))
    }

    @Test
    fun `color and app keys can be learned, keys the TV or app needs cannot`() {
        listOf(unext, KeyEvent.KEYCODE_PROG_RED, KeyEvent.KEYCODE_PROG_BLUE, KeyEvent.KEYCODE_BUTTON_7)
            .forEach { assertTrue("$it", LaunchKeys.isAssignable(it)) }
        listOf(
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_BACK,
            KeyEvent.KEYCODE_HOME,
            KeyEvent.KEYCODE_MENU,
            KeyEvent.KEYCODE_VOLUME_UP,
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_TV_POWER,
        ).forEach { assertFalse("$it", LaunchKeys.isAssignable(it)) }
    }

    @Test
    fun `learner takes the next assignable key and stops`() {
        val repo = SettingsRepository(SettingsStorage.InMemory())
        val learner = LaunchKeyLearner(repo)
        assertFalse("not learning", learner.offer(KeyEvent.KEYCODE_PROG_RED))

        learner.start()
        assertTrue(learner.offer(KeyEvent.KEYCODE_PROG_RED))
        assertEquals(KeyEvent.KEYCODE_PROG_RED, repo.settings.value.launchKeyCode)
        assertEquals(LaunchKeyLearning.Idle, learner.state.value)
    }

    @Test
    fun `navigation keys pass silently, reserved keys are shown as rejected`() {
        val repo = SettingsRepository(SettingsStorage.InMemory())
        val learner = LaunchKeyLearner(repo)
        learner.start()

        assertFalse(learner.offer(KeyEvent.KEYCODE_DPAD_DOWN))
        assertEquals(LaunchKeyLearning.Waiting(), learner.state.value)

        assertFalse(learner.offer(KeyEvent.KEYCODE_VOLUME_UP))
        assertEquals(LaunchKeyLearning.Waiting(KeyEvent.KEYCODE_VOLUME_UP), learner.state.value)
        assertEquals(LaunchKeys.DEFAULT_KEY_CODE, repo.settings.value.launchKeyCode)

        learner.cancel()
        assertEquals(LaunchKeyLearning.Idle, learner.state.value)
    }

    @Test
    fun `BRAVIA keys have names`() {
        assertEquals("U-NEXT 鍵", LaunchKeys.label(unext))
        assertEquals("藍色鍵", LaunchKeys.label(KeyEvent.KEYCODE_PROG_BLUE))
        assertEquals("音量鍵", LaunchKeys.label(KeyEvent.KEYCODE_VOLUME_UP))
    }
}
