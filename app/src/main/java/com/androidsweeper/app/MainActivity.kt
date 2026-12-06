package com.androidsweeper.app

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.androidsweeper.app.ui.SweeperViewModel
import com.androidsweeper.app.ui.screen.SweeperScreen
import com.androidsweeper.app.ui.theme.AndroidSweeperTheme

class MainActivity : ComponentActivity() {

    private val viewModel: SweeperViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(Color.BLACK)
        )
        super.onCreate(savedInstanceState)

        setContent {
            AndroidSweeperTheme {
                var activeUninstallPackage by rememberSaveable { mutableStateOf<String?>(null) }

                val uninstallLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) {
                    val pkg = activeUninstallPackage
                    activeUninstallPackage = null
                    viewModel.onSystemUninstallResult(pkg)
                }

                LaunchedEffect(viewModel) {
                    viewModel.pendingSystemUninstallPackage.collect { packageName ->
                        activeUninstallPackage = packageName
                        val intent = Intent(Intent.ACTION_DELETE).apply {
                            data = Uri.parse("package:$packageName")
                            putExtra(Intent.EXTRA_RETURN_RESULT, true)
                        }
                        uninstallLauncher.launch(intent)
                    }
                }

                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                    viewModel.onResumeLifecycle()
                }

                SweeperScreen(viewModel = viewModel)
            }
        }
    }
}
