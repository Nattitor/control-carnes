package com.nattitor.controlcarnes

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.nattitor.controlcarnes.domain.PhotoKind
import com.nattitor.controlcarnes.domain.PhotoStage
import com.nattitor.controlcarnes.ui.camera.CameraCaptureScreen
import com.nattitor.controlcarnes.ui.editor.RecordEditorScreen
import com.nattitor.controlcarnes.ui.home.HomeScreen
import com.nattitor.controlcarnes.ui.settings.SettingsScreen
import com.nattitor.controlcarnes.ui.theme.ControlCarnesTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ControlCarnesTheme {
                ControlCarnesNavHost()
            }
        }
    }
}

@Composable
private fun ControlCarnesNavHost() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = "home"
    ) {
        composable("home") {
            HomeScreen(
                onOpenRecord = { recordId ->
                    navController.navigate("editor/$recordId")
                },
                onOpenSettings = {
                    navController.navigate("settings")
                }
            )
        }

        composable("settings") {
            SettingsScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(
            route = "editor/{recordId}",
            arguments = listOf(navArgument("recordId") { type = NavType.LongType })
        ) { entry ->
            val recordId = entry.arguments?.getLong("recordId") ?: return@composable
            RecordEditorScreen(
                recordId = recordId,
                onNavigateBack = { navController.popBackStack() },
                onOpenCamera = { recId, stage, kind, cutId ->
                    val cutParam = cutId ?: -1L
                    navController.navigate("camera/$recId/${stage.name}/${kind.name}/$cutParam")
                },
                onOpenSettings = { navController.navigate("settings") }
            )
        }

        composable(
            route = "camera/{recordId}/{stage}/{kind}/{cutId}",
            arguments = listOf(
                navArgument("recordId") { type = NavType.LongType },
                navArgument("stage") { type = NavType.StringType },
                navArgument("kind") { type = NavType.StringType },
                navArgument("cutId") { type = NavType.LongType }
            )
        ) { entry ->
            val recordId = entry.arguments?.getLong("recordId") ?: return@composable
            val stageStr = entry.arguments?.getString("stage") ?: PhotoStage.INICIAL.name
            val kindStr = entry.arguments?.getString("kind") ?: PhotoKind.PRODUCTO.name
            val rawCutId = entry.arguments?.getLong("cutId") ?: -1L
            val stage = runCatching { PhotoStage.valueOf(stageStr) }.getOrDefault(PhotoStage.INICIAL)
            val kind = runCatching { PhotoKind.valueOf(kindStr) }.getOrDefault(PhotoKind.PRODUCTO)

            CameraCaptureScreen(
                recordId = recordId,
                stage = stage,
                kind = kind,
                finalCutId = if (rawCutId > 0L) rawCutId else null,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
