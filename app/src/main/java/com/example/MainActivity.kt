package com.example

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ManageSearch
import androidx.compose.material.icons.automirrored.rounded.ManageSearch
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Style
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.WaifuFirestoreRepository
import com.example.ui.EngineViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SwipeScreen
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.WaifuEngineTheme
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch

private const val APP_CHECK_TAG = "AppCheckInit"
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

fun configureAppCheck(context: Context, intent: Intent?) {
  try {
    if (FirebaseApp.getApps(context).isEmpty()) {
      FirebaseApp.initializeApp(context)
    }

    if (BuildConfig.DEBUG) {
      val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
      if (!debugToken.isNullOrEmpty()) {
        val persistenceKey = FirebaseApp.getInstance().persistenceKey
        val prefs =
          context.getSharedPreferences(
            "$DEBUG_STORE_PREFIX$persistenceKey",
            Context.MODE_PRIVATE,
          )
        prefs.edit().putString(DEBUG_SECRET_KEY, debugToken).commit()
        Log.d(APP_CHECK_TAG, "App Check debug secret configured successfully.")
      } else {
        Log.w(APP_CHECK_TAG, "No debug token found in Intent extra.")
      }

      FirebaseAppCheck.getInstance()
        .installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
      Log.d(APP_CHECK_TAG, "DebugAppCheckProviderFactory installed.")
    } else {
      val resId =
        context.resources.getIdentifier(RECAPTCHA_SITE_KEY_RES, "string", context.packageName)
      if (resId != 0) {
        val siteKey = context.getString(resId)
        if (siteKey.isNotBlank()) {
          FirebaseAppCheck.getInstance()
            .installAppCheckProviderFactory(RecaptchaAppCheckProviderFactory.getInstance(siteKey))
          Log.d(APP_CHECK_TAG, "RecaptchaAppCheckProviderFactory installed.")
        } else {
          Log.e(APP_CHECK_TAG, "recaptcha_site_key resource string is blank.")
        }
      } else {
        Log.e(APP_CHECK_TAG, "recaptcha_site_key string resource not found in package.")
      }
    }
  } catch (e: Exception) {
    Log.e(APP_CHECK_TAG, "Failed to initialize Firebase App Check", e)
  }
}

private enum class AppDestination(
  val label: String,
  val activeIcon: ImageVector,
  val inactiveIcon: ImageVector,
  val tag: String,
) {
  SWIPE("Swipe", Icons.Rounded.Style, Icons.Outlined.Style, "nav_swipe"),
  DISCOVER("Découverte", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_discover"),
  CATALOG("Catalogue", Icons.AutoMirrored.Rounded.ManageSearch, Icons.AutoMirrored.Outlined.ManageSearch, "nav_catalog"),
  FAVORITES("Favoris", Icons.Rounded.Bookmark, Icons.Outlined.BookmarkBorder, "nav_favorites"),
  PROFILE("Profil", Icons.Rounded.Tune, Icons.Outlined.Tune, "nav_profile"),
}

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
  val listener = FirebaseAuth.AuthStateListener { auth -> trySend(auth.currentUser) }
  addAuthStateListener(listener)
  awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    configureAppCheck(this, intent)
    enableEdgeToEdge()
    setContent { WaifuEngineRoot() }
  }
}

@Composable
private fun WaifuEngineRoot() {
  val auth = remember { FirebaseAuth.getInstance() }
  val currentUser by remember(auth) { auth.authStateFlow() }
    .collectAsStateWithLifecycle(initialValue = auth.currentUser)

  val user = currentUser
  if (user == null) {
    WaifuEngineTheme(mode = AppThemeMode.DARK) {
      AuthScreen()
    }
  } else {
    key(user.uid) {
      WaifuEngineApp(
        uid = user.uid,
        userDisplayName = user.displayName,
        userEmail = user.email,
      )
    }
  }
}

@Composable
private fun WaifuEngineApp(
  uid: String,
  userDisplayName: String?,
  userEmail: String?,
) {
  val context = LocalContext.current
  val appContext = context.applicationContext
  val scope = rememberCoroutineScope()
  val vm: EngineViewModel =
    viewModel(
      key = uid,
      factory =
        viewModelFactory {
          initializer {
            val repo = WaifuFirestoreRepository(appContext)
            EngineViewModel(repository = repo, currentUserId = uid)
          }
        },
    )

  val state by vm.uiState.collectAsStateWithLifecycle()
  var currentDest by remember { mutableStateOf(AppDestination.SWIPE) }
  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(state.statusMessage) {
    val msg = state.statusMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    vm.dismissMessage()
  }

  if (currentDest != AppDestination.SWIPE) {
    BackHandler { currentDest = AppDestination.SWIPE }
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
              AppDestination.SWIPE ->
                SwipeScreen(
                  state = state,
                  onSourceChange = vm::setSwipeSource,
                  onSfwCategoryChange = vm::setSfwCategory,
                  onReload = { vm.loadSwipeDeck(append = false) },
                  onSwipe = vm::performSwipe,
                  onUndo = vm::undoLastSwipe,
                  onRate = vm::rateCharacter,
                )
              AppDestination.DISCOVER ->
                DiscoverScreen(
                  state = state,
                  onTestConnection = vm::checkHealth,
                  onRefresh = vm::refreshRecommendations,
                  onSelectCategory = vm::setCategoryFilter,
                  onFavorite = { rec ->
                    vm.addFavorite(
                      characterId = rec.characterId,
                      slug = rec.slug,
                      name = rec.name.ifBlank { rec.slug },
                      universe = rec.universe,
                      archetype = rec.archetype,
                      description = rec.description,
                    )
                  },
                  onFeedback = vm::sendFeedback,
                  onRate = vm::rateCharacter,
                  onSfwCategoryChange = vm::setSfwCategory,
                  onLoadRandomIllustration = { vm.loadRandomSfwImage() },
                )
              AppDestination.CATALOG ->
                CatalogScreen(
                  state = state,
                  onQueryChange = vm::setCatalogQuery,
                  onSourceChange = vm::setCatalogSource,
                  onSfwCategoryChange = vm::setSfwCategory,
                  onSearch = vm::searchCatalog,
                  onAddFavorite = { ch ->
                    vm.addFavorite(
                      characterId = ch.id,
                      slug = ch.slug,
                      name = ch.canonicalName,
                      universe = ch.universe,
                      archetype = ch.archetype,
                      description = ch.description,
                    )
                  },
                )
              AppDestination.FAVORITES ->
                FavoritesScreen(
                  state = state,
                  onLoad = vm::loadFavoritesAndHistory,
                  onRemoveFavorite = vm::removeFavorite,
                )
              AppDestination.PROFILE ->
                ProfileScreen(
                  state = state,
                  userDisplayName = userDisplayName,
                  userEmail = userEmail,
                  onSignOut = { scope.launch { signOutUser(context) } },
                  onServerUrlChange = vm::updateServerUrl,
                  onSaveServerUrl = vm::saveServerUrl,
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
