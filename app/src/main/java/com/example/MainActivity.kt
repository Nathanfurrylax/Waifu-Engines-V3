package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ManageSearch
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.ManageSearch
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.EngineViewModel
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.WaifuEngineTheme
import androidx.compose.foundation.layout.BoxWithConstraints

private enum class AppDestination(
  val label: String,
  val activeIcon: ImageVector,
  val inactiveIcon: ImageVector,
  val tag: String,
) {
  DISCOVER("Découverte", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_discover"),
  CATALOG("Catalogue", Icons.Rounded.ManageSearch, Icons.Outlined.ManageSearch, "nav_catalog"),
  FAVORITES("Favoris", Icons.Rounded.Bookmark, Icons.Outlined.BookmarkBorder, "nav_favorites"),
  PROFILE("Profil", Icons.Rounded.Tune, Icons.Outlined.Tune, "nav_profile"),
}

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent { WaifuEngineApp() }
  }
}

@Composable
private fun WaifuEngineApp(vm: EngineViewModel = viewModel()) {
  val state by vm.uiState.collectAsStateWithLifecycle()
  var currentDest by remember { mutableStateOf(AppDestination.DISCOVER) }
  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(state.statusMessage) {
    val msg = state.statusMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    vm.dismissMessage()
  }

  if (currentDest != AppDestination.DISCOVER) {
    BackHandler { currentDest = AppDestination.DISCOVER }
  }

  WaifuEngineTheme(mode = state.themeMode) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val useRail = maxWidth >= 600.dp

      Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
          if (!useRail) {
            NavigationBar(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
              AppDestination.entries.forEach { dest ->
                val selected = currentDest == dest
                NavigationBarItem(
                  selected = selected,
                  onClick = { currentDest = dest },
                  icon = {
                    Icon(
                      imageVector = if (selected) dest.activeIcon else dest.inactiveIcon,
                      contentDescription = dest.label,
                    )
                  },
                  label = { Text(dest.label) },
                  modifier = Modifier.testTag(dest.tag),
                )
              }
            }
          }
        },
      ) { innerPadding ->
        Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
          if (useRail) {
            NavigationRail {
              AppDestination.entries.forEach { dest ->
                val selected = currentDest == dest
                NavigationRailItem(
                  selected = selected,
                  onClick = { currentDest = dest },
                  icon = {
                    Icon(
                      imageVector = if (selected) dest.activeIcon else dest.inactiveIcon,
                      contentDescription = dest.label,
                    )
                  },
                  label = { Text(dest.label) },
                  modifier = Modifier.testTag(dest.tag),
                )
              }
            }
          }
          Box(modifier = Modifier.weight(1f).fillMaxSize()) {
            when (currentDest) {
              AppDestination.DISCOVER ->
                DiscoverScreen(
                  state = state,
                  onTestConnection = vm::checkHealth,
                  onRefresh = vm::refreshRecommendations,
                  onSelectCategory = vm::setCategoryFilter,
                  onFavorite = vm::addFavorite,
                  onFeedback = vm::sendFeedback,
                  onRate = vm::rateCharacter,
                )
              AppDestination.CATALOG ->
                CatalogScreen(
                  state = state,
                  onQueryChange = vm::setCatalogQuery,
                  onSearch = vm::searchCatalog,
                  onAddFavorite = vm::addFavorite,
                )
              AppDestination.FAVORITES ->
                FavoritesScreen(state = state, onLoad = vm::loadFavoritesAndHistory)
              AppDestination.PROFILE ->
                ProfileScreen(
                  state = state,
                  onServerUrlChange = vm::updateServerUrl,
                  onJwtChange = vm::updateJwtToken,
                  onTestHealth = vm::checkHealth,
                  onWeightChange = vm::updateWeight,
                  onSaveWeights = vm::saveWeights,
                  onThemeChange = vm::setThemeMode,
                  onDensityChange = vm::setDensity,
                  onAnimationsToggle = vm::setAnimationsEnabled,
                )
            }
          }
        }
      }
    }
  }
}
