package app.cuantila

import androidx.compose.ui.window.ComposeUIViewController
import app.cuantila.i18n.Settings
import app.cuantila.ui.App

/** Punto de entrada que llama la app de iOS (iosApp/iosApp/ContentView.swift). */
fun MainViewController() = ComposeUIViewController {
    App()
}.also { Settings.load() }
