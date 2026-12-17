package com.example.streetvoicetv.tv

import android.view.KeyEvent
import com.example.streetvoicetv.ui.settings.LaunchKey
import com.example.streetvoicetv.ui.settings.next
import org.junit.Assert.assertEquals
import org.junit.Test

class RemoteLaunchKeyTest {

    @Test
    fun `first key-down of the chosen key launches`() {
        assertEquals(
            LaunchKeyDecision.LAUNCH,
            decideLaunchKey(LaunchKey.UNEXT, KeyEvent.KEYCODE_BUTTON_9, KeyEvent.ACTION_DOWN, 0),
        )
        assertEquals(
            LaunchKeyDecision.LAUNCH,
            decideLaunchKey(LaunchKey.BLUE, KeyEvent.KEYCODE_PROG_BLUE, KeyEvent.ACTION_DOWN, 0),
        )
    }

    @Test
    fun `key-up and auto-repeat of the chosen key are swallowed without launching again`() {
        assertEquals(
            LaunchKeyDecision.CONSUME,
            decideLaunchKey(LaunchKey.UNEXT, KeyEvent.KEYCODE_BUTTON_9, KeyEvent.ACTION_UP, 0),
        )
        assertEquals(
            LaunchKeyDecision.CONSUME,
            decideLaunchKey(LaunchKey.UNEXT, KeyEvent.KEYCODE_BUTTON_9, KeyEvent.ACTION_DOWN, 3),
        )
    }

    @Test
    fun `other keys pass through`() {
        assertEquals(
            LaunchKeyDecision.PASS,
            decideLaunchKey(LaunchKey.UNEXT, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.ACTION_DOWN, 0),
        )
        assertEquals(
            LaunchKeyDecision.PASS,
            decideLaunchKey(LaunchKey.RED, KeyEvent.KEYCODE_PROG_BLUE, KeyEvent.ACTION_DOWN, 0),
        )
    }

    @Test
    fun `off passes every key through`() {
        LaunchKey.entries.mapNotNull { it.keyCode }.forEach { code ->
            assertEquals(LaunchKeyDecision.PASS, decideLaunchKey(LaunchKey.OFF, code, KeyEvent.ACTION_DOWN, 0))
        }
    }

    @Test
    fun `cycling goes through every key and back`() {
        var key = LaunchKey.UNEXT
        val seen = mutableListOf<LaunchKey>()
        repeat(LaunchKey.entries.size) {
            seen += key
            key = key.next()
        }
        assertEquals(LaunchKey.entries, seen)
        assertEquals(LaunchKey.UNEXT, key)
    }
}
