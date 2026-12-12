package com.formastudio.poster

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import com.formastudio.poster.data.BackupManager
import com.formastudio.poster.data.ProjectRepository
import com.formastudio.poster.engine.SvgLibrary
import com.formastudio.poster.state.PosterStudioState
import com.formastudio.poster.ui.FormaStudioScreen
import com.formastudio.poster.ui.HomeScreen
import com.formastudio.poster.ui.SplashScreen
import com.formastudio.poster.ui.theme.AppThemeMode
import com.formastudio.poster.ui.theme.FormaStudioTheme
import com.formastudio.poster.ui.theme.resolveDarkTheme

private enum class AppRoute {
    SPLASH,
    HOME,
    EDITOR
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val repository = ProjectRepository(applicationContext)
        val backupManager = BackupManager(repository)
        SvgLibrary.preloadInBackground(applicationContext)

        setContent {
            var themeMode by remember { mutableStateOf(repository.loadThemeMode()) }
            var route by remember { mutableStateOf(AppRoute.SPLASH) }
            var homeRefreshKey by remember { mutableIntStateOf(0) }
            val studioState = remember { PosterStudioState(repository) }

            val isDark = resolveDarkTheme(themeMode)
            SideEffect {
                val statusBar = if (isDark) {
                    SystemBarStyle.dark(Color.parseColor("#0D0E12"))
                } else {
                    SystemBarStyle.light(
                        Color.parseColor("#FFFFFF"),
                        Color.parseColor("#0D0E12")
                    )
                }
                val navBar = if (isDark) {
                    SystemBarStyle.dark(Color.parseColor("#141720"))
                } else {
                    SystemBarStyle.light(
                        Color.parseColor("#FFFFFF"),
                        Color.parseColor("#141720")
                    )
                }
                enableEdgeToEdge(statusBarStyle = statusBar, navigationBarStyle = navBar)
            }

            FormaStudioTheme(themeMode = themeMode) {
                when (route) {
                    AppRoute.SPLASH -> {
                        SplashScreen(onFinished = { route = AppRoute.HOME })
                    }
                    AppRoute.HOME -> {
                        HomeScreen(
                            repository = repository,
                            backupManager = backupManager,
                            themeMode = themeMode,
                            refreshKey = homeRefreshKey,
                            onChangeTheme = { nextMode ->
                                themeMode = nextMode
                                repository.saveThemeMode(nextMode)
                            },
                            onOpenDocument = { doc ->
                                studioState.openDocument(doc)
                                route = AppRoute.EDITOR
                            }
                        )
                    }
                    AppRoute.EDITOR -> {
                        FormaStudioScreen(
                            state = studioState,
                            backupManager = backupManager,
                            themeMode = themeMode,
                            onChangeTheme = { nextMode ->
                                themeMode = nextMode
                                repository.saveThemeMode(nextMode)
                            },
                            onBackToHome = {
                                homeRefreshKey++
                                route = AppRoute.HOME
                            }
                        )
                    }
                }
            }
        }
    }
}
