package com.wellbe.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wellbe.app.ui.WellBeRootScreen
import com.wellbe.app.ui.WellBeViewModel
import com.wellbe.app.ui.theme.WellBeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            WellBeTheme {
                val vm: WellBeViewModel = viewModel()
                val uiState by vm.uiState.collectAsStateWithLifecycle()

                val healthPermissionLauncher = rememberLauncherForActivityResult(
                    contract = PermissionController.createRequestPermissionResultContract()
                ) { _ ->
                    vm.refreshPlatformSources()
                }

                WellBeRootScreen(
                    uiState = uiState,
                    viewModel = vm,
                    onRequestHealthPermissions = { includeBackground ->
                        healthPermissionLauncher.launch(
                            vm.getHealthPermissionsToRequest(includeBackground)
                        )
                    },
                    onOpenUsageAccessSettings = {
                        startActivity(vm.getUsageAccessSettingsIntent())
                    }
                )
            }
        }
    }
}
