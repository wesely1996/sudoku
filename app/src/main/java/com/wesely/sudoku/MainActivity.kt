package com.wesely.sudoku

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.wesely.sudoku.core.Difficulty
import com.wesely.sudoku.data.GameKind
import com.wesely.sudoku.ui.GameScreen
import com.wesely.sudoku.ui.GameViewModel
import com.wesely.sudoku.ui.HomeScreen
import com.wesely.sudoku.ui.LevelsScreen
import com.wesely.sudoku.ui.SettingsScreen
import com.wesely.sudoku.ui.StatsScreen
import com.wesely.sudoku.ui.theme.SudokuTheme
import com.wesely.sudoku.ui.theme.isDarkScheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as SudokuApp
        setContent {
            val settings by app.store.settings.collectAsStateWithLifecycle()
            val dark = isDarkScheme(settings.theme, isSystemInDarkTheme())
            LaunchedEffect(dark) {
                val style = if (dark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            SudokuTheme(settings.theme) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AppNavigation(app)
                }
            }
        }
    }
}

private fun NavHostController.playLevel(d: Difficulty, index: Int, replaceCurrent: Boolean = false) {
    navigate("game/level/${d.id}/$index") {
        if (replaceCurrent) popUpTo("home")
        launchSingleTop = true
    }
}

@androidx.compose.runtime.Composable
private fun AppNavigation(app: SudokuApp) {
    val nav = rememberNavController()
    val settings by app.store.settings.collectAsStateWithLifecycle()
    NavHost(nav, startDestination = "home") {
        composable("home") {
            HomeScreen(
                app = app,
                onPlayLevel = { d, i -> nav.playLevel(d, i) },
                onDaily = { nav.navigate("game/daily") },
                onLevels = { nav.navigate("levels") },
                onStats = { nav.navigate("stats") },
                onSettings = { nav.navigate("settings") },
            )
        }
        composable("levels") {
            LevelsScreen(app, onBack = { nav.popBackStack() }, onPlayLevel = { d, i -> nav.playLevel(d, i) })
        }
        composable("stats") { StatsScreen(app, onBack = { nav.popBackStack() }) }
        composable("settings") { SettingsScreen(app, onBack = { nav.popBackStack() }) }
        composable(
            "game/level/{difficulty}/{index}",
            arguments = listOf(
                navArgument("difficulty") { type = NavType.StringType },
                navArgument("index") { type = NavType.IntType },
            ),
        ) { entry ->
            val d = Difficulty.fromId(entry.arguments!!.getString("difficulty")!!)
            val index = entry.arguments!!.getInt("index")
            val vm = viewModel { GameViewModel(app, GameKind.LEVEL, d, index) }
            GameScreen(
                vm = vm,
                settings = settings,
                onBack = { nav.popBackStack() },
                onNextLevel = { ui ->
                    val next = app.store.nextLevel(ui.difficulty, app.puzzles.count(ui.difficulty))
                    if (next != null) nav.playLevel(ui.difficulty, next, replaceCurrent = true) else nav.popBackStack()
                },
            )
        }
        composable("game/daily") {
            val vm = viewModel { GameViewModel(app, GameKind.DAILY, null, 0) }
            GameScreen(
                vm = vm,
                settings = settings,
                onBack = { nav.popBackStack() },
                onNextLevel = { nav.popBackStack("home", inclusive = false) },
            )
        }
    }
}
