package com.wellbe.app.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.wellbe.app.ui.screens.HabitsScreen
import com.wellbe.app.ui.screens.SourcesScreen
import com.wellbe.app.ui.screens.TodayScreen
import com.wellbe.app.ui.screens.TrendsScreen

@Composable
fun WellBeRootScreen(
    uiState: WellBeUiState,
    viewModel: WellBeViewModel,
    onRequestHealthPermissions: (Boolean) -> Unit,
    onOpenUsageAccessSettings: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.statusBanner) {
        val message = uiState.statusBanner
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearBanner()
        }
    }

    val tabs = listOf(
        Triple("Bugün", Icons.Outlined.Home, 0),
        Triple("Trendler", Icons.Outlined.BarChart, 1),
        Triple("Hedefler", Icons.Outlined.CheckCircle, 2),
        Triple("Kaynaklar", Icons.Outlined.Tune, 3)
    )

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar {
                tabs.forEach { (label, icon, index) ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        val modifier = Modifier.padding(innerPadding)
        when (selectedTab) {
            0 -> TodayScreen(
                uiState = uiState,
                viewModel = viewModel,
                onOpenSources = { selectedTab = 3 },
                modifier = modifier
            )
            1 -> TrendsScreen(
                uiState = uiState,
                viewModel = viewModel,
                modifier = modifier
            )
            2 -> HabitsScreen(
                uiState = uiState,
                viewModel = viewModel,
                modifier = modifier
            )
            3 -> SourcesScreen(
                uiState = uiState,
                viewModel = viewModel,
                onRequestHealthPermissions = onRequestHealthPermissions,
                onOpenUsageAccessSettings = onOpenUsageAccessSettings,
                modifier = modifier
            )
        }
    }
}
