package com.buchmory.app

import com.buchmory.app.widget.BuchmoryWidget
import com.buchmory.app.widget.GildroidWidget
import android.os.Build
import android.os.Bundle
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.buchmory.app.data.ThemeMode
import com.buchmory.app.ui.BuchmoryAppUi
import com.buchmory.app.ui.theme.BuchmoryTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        requestHighestRefreshRate()
        val settings = (application as BuchmoryApplication).settings
        setContent {
            val themeMode by settings.themeMode.collectAsStateWithLifecycle()
            val dynamicColor by settings.dynamicColor.collectAsStateWithLifecycle()
            val dark = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            BuchmoryTheme(darkTheme = dark, dynamicColor = dynamicColor) {
                BuchmoryAppUi()
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // Whatever was logged shows on the home-screen widget straight away.
        GildroidWidget.refresh(this, BuchmoryWidget::class.java)
    }

    /**
     * Ask for the fastest refresh rate the screen offers at its current
     * resolution, so 90/120 Hz phones don't drop the app to 60 Hz.
     */
    @Suppress("DEPRECATION")
    private fun requestHighestRefreshRate() {
        val screen: Display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display ?: return
        } else {
            windowManager.defaultDisplay ?: return
        }
        val current = screen.mode
        val best = screen.supportedModes
            .filter {
                it.physicalWidth == current.physicalWidth &&
                    it.physicalHeight == current.physicalHeight
            }
            .maxByOrNull { it.refreshRate } ?: return
        if (window.attributes.preferredDisplayModeId == best.modeId) return
        window.attributes = window.attributes.apply { preferredDisplayModeId = best.modeId }
    }
}
