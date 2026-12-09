package app.cuantila

import androidx.compose.ui.window.ComposeUIViewController
import app.cuantila.i18n.Settings
import app.cuantila.ui.App

/** Entry point called by the iOS app (iosApp/iosApp/ContentView.swift). */
fun MainViewController() = ComposeUIViewController {
    App()
}.also { Settings.load() }
