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
import com.wesely.sudoku.core.Variant
import com.wesely.sudoku.data.GameKind
import com.wesely.sudoku.ui.GameScreen
import com.wesely.sudoku.ui.GameViewModel
import com.wesely.sudoku.ui.HomeScreen
import com.wesely.sudoku.ui.LevelsScreen
import com.wesely.sudoku.ui.LockedVariantScreen
import com.wesely.sudoku.ui.rememberUnlocked
import com.wesely.sudoku.ui.SettingsScreen
import com.wesely.sudoku.ui.StatsScreen
import com.wesely.sudoku.ui.LessonScreen
import com.wesely.sudoku.ui.TutorialHomeScreen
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

private fun NavHostController.playLevel(v: Variant, d: Difficulty, index: Int, replaceCurrent: Boolean = false) {
    navigate("game/level/${v.id}/${d.id}/$index") {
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
                onPlayLevel = { v, d, i -> nav.playLevel(v, d, i) },
                onDaily = { nav.navigate("game/daily") },
                onLevels = { v -> nav.navigate("levels/${v.id}") },
                onHowToPlay = { v -> nav.navigate("tutorial/${v.id}") },
                onStats = { nav.navigate("stats") },
                onSettings = { nav.navigate("settings") },
            )
        }
        composable("levels/{variant}") { entry ->
            val v = Variant.fromId(entry.arguments?.getString("variant"))
            if (!rememberUnlocked(app.premium, v)) {
                LockedVariantScreen(app, v, onBack = { nav.popBackStack() })
                return@composable
            }
            LevelsScreen(app, v, onBack = { nav.popBackStack() }, onPlayLevel = { variant, d, i -> nav.playLevel(variant, d, i) })
        }
        composable("tutorial/{variant}") { entry ->
            val v = Variant.fromId(entry.arguments?.getString("variant"))
            TutorialHomeScreen(
                app, v,
                onBack = { nav.popBackStack() },
                onOpenLesson = { i -> nav.navigate("lesson/${v.id}/$i") },
            )
        }
        composable(
            "lesson/{variant}/{index}",
            arguments = listOf(
                navArgument("variant") { type = NavType.StringType },
                navArgument("index") { type = NavType.IntType },
            ),
        ) { entry ->
            val v = Variant.fromId(entry.arguments?.getString("variant"))
            val index = entry.arguments!!.getInt("index")
            LessonScreen(
                app, v, index,
                // Leaving goes back to the lesson list; progress is already saved.
                onExit = { nav.popBackStack("tutorial/{variant}", inclusive = false) },
                onOpenLesson = { i ->
                    nav.navigate("lesson/${v.id}/$i") { popUpTo("tutorial/{variant}") }
                },
            )
        }
        composable("stats") {
            StatsScreen(app, Variant.fromId(settings.variant), onBack = { nav.popBackStack() })
        }
        composable("settings") { SettingsScreen(app, onBack = { nav.popBackStack() }) }
        composable(
            "game/level/{variant}/{difficulty}/{index}",
            arguments = listOf(
                navArgument("variant") { type = NavType.StringType },
                navArgument("difficulty") { type = NavType.StringType },
                navArgument("index") { type = NavType.IntType },
            ),
        ) { entry ->
            val d = Difficulty.fromId(entry.arguments!!.getString("difficulty")!!)
            val v = Variant.fromId(entry.arguments!!.getString("variant"))
            val index = entry.arguments!!.getInt("index")
            if (!rememberUnlocked(app.premium, v)) {
                LockedVariantScreen(app, v, onBack = { nav.popBackStack() })
                return@composable
            }
            val vm = viewModel { GameViewModel(app, GameKind.LEVEL, v, d, index) }
            GameScreen(
                vm = vm,
                settings = settings,
                onBack = { nav.popBackStack() },
                onNextLevel = { ui ->
                    val next = app.store.nextLevel(ui.variant, ui.difficulty, app.puzzles.count(ui.variant, ui.difficulty))
                    if (next != null) nav.playLevel(ui.variant, ui.difficulty, next, replaceCurrent = true) else nav.popBackStack()
                },
            )
        }
        composable("game/daily") {
            val vm = viewModel { GameViewModel(app, GameKind.DAILY, null, null, 0) }
            GameScreen(
                vm = vm,
                settings = settings,
                onBack = { nav.popBackStack() },
                onNextLevel = { nav.popBackStack("home", inclusive = false) },
            )
        }
    }
}
