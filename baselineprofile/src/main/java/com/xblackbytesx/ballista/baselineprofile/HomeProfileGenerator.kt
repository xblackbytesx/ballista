package com.xblackbytesx.ballista.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Cold start plus the paths that must never stutter: the alphabet wave
 * dragged top to bottom, the app list flung, search opened and typed in.
 */
@RunWith(AndroidJUnit4::class)
class HomeProfileGenerator {
    @get:Rule val rule = BaselineProfileRule()

    @Test
    fun generate() {
        val pkg = InstrumentationRegistry.getArguments().getString("targetAppId") ?: "com.xblackbytesx.ballista"
        rule.collect(packageName = pkg, includeInStartupProfile = true) {
            pressHome()
            startActivityAndWait()
            device.waitForIdle()
            val w = device.displayWidth
            val h = device.displayHeight
            // The wave on the right edge, dragged slowly from top to bottom.
            device.swipe(w - 12, (h * 0.2).toInt(), w - 12, (h * 0.8).toInt(), 120)
            device.waitForIdle(300)
            // Fling the list both ways, then back to home.
            device.swipe(w / 2, (h * 0.8).toInt(), w / 2, (h * 0.2).toInt(), 8)
            device.waitForIdle(300)
            device.swipe(w / 2, (h * 0.2).toInt(), w / 2, (h * 0.8).toInt(), 8)
            device.waitForIdle(300)
            device.pressBack()
            device.waitForIdle(300)
            // Swipe up opens search; type a little.
            device.swipe(w / 2, (h * 0.85).toInt(), w / 2, (h * 0.35).toInt(), 10)
            device.waitForIdle(400)
            device.executeShellCommand("input text ca")
            device.waitForIdle(300)
            device.pressBack()
            device.pressBack()
            device.waitForIdle(300)
        }
    }
}
