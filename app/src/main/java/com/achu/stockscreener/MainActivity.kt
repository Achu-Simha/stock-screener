package com.achu.stockscreener

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.achu.stockscreener.ui.AddMoneyScreen
import com.achu.stockscreener.ui.Canvas
import com.achu.stockscreener.ui.DetailScreen
import com.achu.stockscreener.ui.DisclaimerScreen
import com.achu.stockscreener.ui.HomeScreen
import com.achu.stockscreener.ui.LobbyScreen
import com.achu.stockscreener.ui.ScreenerViewModel
import com.achu.stockscreener.ui.StockScreenerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: ScreenerViewModel = viewModel()
            val state by viewModel.state.collectAsState()
            val dark = state.isDark(isSystemInDarkTheme())
            val view = LocalView.current
            SideEffect {
                val window = (view.context as Activity).window
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
                val bar = if (dark) 0xFF0B0616.toInt() else 0xFFF7F4FF.toInt()
                window.statusBarColor = bar
                window.navigationBarColor = bar
            }
            StockScreenerTheme(dark = dark) {
                val selected = state.result?.suggestions?.find { it.id == state.selectedId }
                val atHome = !state.acknowledged || (
                    state.place == "home" &&
                        state.selectedId == null &&
                        !state.showAddMoney &&
                        !state.menuOpen
                    )
                BackHandler(enabled = !atHome) { viewModel.onBack() }
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing),
                    color = Canvas,
                ) {
                    when {
                        !state.acknowledged -> DisclaimerScreen(
                            onAcknowledge = viewModel::acknowledge,
                            darkNow = dark,
                            onToggleTheme = { viewModel.useDarkTheme(!dark) },
                        )
                        selected != null -> DetailScreen(state, selected, viewModel)
                        state.showAddMoney -> AddMoneyScreen(state, viewModel)
                        state.place == "lane" -> HomeScreen(state, viewModel)
                        else -> LobbyScreen(state, viewModel)
                    }
                }
            }
        }
    }
}
