package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CharacterSummaryDto
import com.example.data.EngineApiClientFactory
import com.example.data.FeedbackRequestDto
import com.example.data.HealthResponseDto
import com.example.data.LivePublicCatalogClient
import com.example.data.PublicApiSource
import com.example.data.PublicCatalogDataSource
import com.example.data.RatingRequestDto
import com.example.data.RecommendationItemDto
import com.example.data.SessionHistoryDto
import com.example.data.SwipeCardItem
import com.example.data.SwipeDirection
import com.example.data.SwipeHistoryEntry
import com.example.data.WaifuUserDataSource
import com.example.data.WeightPreferencesDto
import com.example.data.WeightsMapDoc
import com.example.data.toSwipeCard
import com.example.ui.theme.AppDensity
import com.example.ui.theme.AppThemeMode
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface ConnectionStatus {
  data object Disconnected : ConnectionStatus

  data object Checking : ConnectionStatus

  data class Connected(val health: HealthResponseDto) : ConnectionStatus

  data class Error(val message: String) : ConnectionStatus
}

data class EngineUiState(
  val serverUrl: String = "http://10.0.2.2:8000",
  val jwtToken: String = "",
  val connectionStatus: ConnectionStatus = ConnectionStatus.Disconnected,
  val selectedCategoryFilter: String = "all",
  val selectedCatalogSource: PublicApiSource = PublicApiSource.ANILIST,
  val selectedSfwCategory: String = "waifu",
  val swipeSource: PublicApiSource = PublicApiSource.ANILIST,
  val swipeDeck: List<SwipeCardItem> = emptyList(),
  val swipeHistory: List<SwipeHistoryEntry> = emptyList(),
  val isLoadingSwipeDeck: Boolean = false,
  val swipeError: String? = null,
  val swipeLikedCount: Int = 0,
  val swipePassedCount: Int = 0,
  val swipeSuperLikedCount: Int = 0,
  val randomIllustrationUrl: String? = null,
  val isLoadingIllustration: Boolean = false,
  val catalogQuery: String = "",
  val recommendations: List<RecommendationItemDto> = emptyList(),
  val catalog: List<CharacterSummaryDto> = emptyList(),
  val favorites: List<CharacterSummaryDto> = emptyList(),
  val ratings: Map<String, Int> = emptyMap(),
  val feedbackMap: Map<String, String> = emptyMap(),
  val history: List<SessionHistoryDto> = emptyList(),
  val isLoadingData: Boolean = false,
  val isSyncingCloud: Boolean = false,
  val statusMessage: String? = null,
  val weights: WeightPreferencesDto = WeightPreferencesDto(),
  val themeMode: AppThemeMode = AppThemeMode.DARK,
  val density: AppDensity = AppDensity.COMFORTABLE,
  val animationsEnabled: Boolean = true,
)

class EngineViewModel(
  private val repository: WaifuUserDataSource,
  private val currentUserId: String,
  private val publicCatalogClient: PublicCatalogDataSource = LivePublicCatalogClient(),
) : ViewModel() {
  private val _uiState = MutableStateFlow(EngineUiState())
  val uiState: StateFlow<EngineUiState> = _uiState.asStateFlow()

  private var hasUnsavedWeights = false
  private var hasUnsavedServerUrl = false

  init {
    observeCloudState()
  }

  private fun observeCloudState() {
    viewModelScope.launch {
      repository
        .observePreferences(currentUserId)
        .catch { e -> handleStreamError(e, "préférences") }
        .collect { prefs ->
          if (prefs != null) {
            val mode =
              runCatching { AppThemeMode.valueOf(prefs.themeMode) }.getOrDefault(AppThemeMode.DARK)
            val density =
              runCatching { AppDensity.valueOf(prefs.density) }
                .getOrDefault(AppDensity.COMFORTABLE)
            _uiState.update { state ->
              state.copy(
                themeMode = mode,
                density = density,
                animationsEnabled = prefs.animationsEnabled,
                serverUrl =
                  if (hasUnsavedServerUrl) state.serverUrl
                  else prefs.serverUrl.ifBlank { state.serverUrl },
                weights = if (hasUnsavedWeights) state.weights else prefs.weights.toDto(),
              )
            }
          }
        }
    }

    viewModelScope.launch {
      repository
        .observeFavorites(currentUserId)
        .catch { e -> handleStreamError(e, "favoris") }
        .collect { docs ->
          _uiState.update { it.copy(favorites = docs.map { d -> d.toSummaryDto() }) }
        }
    }

    viewModelScope.launch {
      repository
        .observeRatings(currentUserId)
        .catch { e -> handleStreamError(e, "notes") }
        .collect { map -> _uiState.update { it.copy(ratings = map) } }
    }

    viewModelScope.launch {
      repository
        .observeFeedback(currentUserId)
        .catch { e -> handleStreamError(e, "avis") }
        .collect { map -> _uiState.update { it.copy(feedbackMap = map) } }
    }

    viewModelScope.launch {
      repository
        .observeHistory(currentUserId)
        .catch { e -> handleStreamError(e, "historique") }
        .collect { docs ->
          _uiState.update { it.copy(history = docs.map { d -> d.toSessionDto() }) }
        }
    }
  }

  private fun handleStreamError(error: Throwable, section: String) {
    if (error is CancellationException) throw error
    val msg =
      when {
        error is FirebaseFirestoreException &&
          error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
          "Accès Firestore refusé pour $section."
        error is FirebaseFirestoreException &&
          error.code == FirebaseFirestoreException.Code.UNAVAILABLE ->
          "Cloud temporairement indisponible ($section)."
        else -> "Synchronisation $section interrompue : ${error.localizedMessage ?: "erreur"}"
      }
    _uiState.update { it.copy(statusMessage = msg) }
  }

  private fun persistPreferencesToCloud() {
    val state = _uiState.value
    viewModelScope.launch {
      _uiState.update { it.copy(isSyncingCloud = true) }
      repository
        .savePreferences(
          themeMode = state.themeMode.name,
          density = state.density.name,
          animationsEnabled = state.animationsEnabled,
          serverUrl = state.serverUrl,
          weights = WeightsMapDoc.fromDto(state.weights),
        )
        .onFailure { err ->
          _uiState.update {
            it.copy(
              statusMessage =
                "Sync préférences impossible : ${err.localizedMessage ?: "hors ligne"}"
            )
          }
        }
      _uiState.update { it.copy(isSyncingCloud = false) }
    }
  }

  fun updateServerUrl(url: String) {
    hasUnsavedServerUrl = true
    _uiState.update { it.copy(serverUrl = url) }
  }

  fun saveServerUrl() {
    hasUnsavedServerUrl = false
    persistPreferencesToCloud()
    _uiState.update { it.copy(statusMessage = "URL serveur enregistrée dans Firestore.") }
  }

  fun updateJwtToken(token: String) {
    // Kept strictly in memory — never persisted to Firestore.
    _uiState.update { it.copy(jwtToken = token) }
  }

  fun setCategoryFilter(filter: String) {
    _uiState.update { it.copy(selectedCategoryFilter = filter) }
  }

  fun setCatalogQuery(query: String) {
    _uiState.update { it.copy(catalogQuery = query) }
  }

  fun setCatalogSource(source: PublicApiSource) {
    _uiState.update { it.copy(selectedCatalogSource = source, catalog = emptyList()) }
    searchCatalog()
  }

  fun setSfwCategory(category: String) {
    _uiState.update { it.copy(selectedSfwCategory = category) }
    if (_uiState.value.selectedCatalogSource == PublicApiSource.WAIFU_PICS) {
      searchCatalog()
    }
    if (_uiState.value.swipeSource == PublicApiSource.WAIFU_PICS) {
      loadSwipeDeck(append = false)
    }
    loadRandomSfwImage(category)
  }

  fun setSwipeSource(source: PublicApiSource) {
    _uiState.update { it.copy(swipeSource = source, swipeDeck = emptyList(), swipeError = null) }
    loadSwipeDeck(append = false)
  }

  fun loadSwipeDeck(append: Boolean = false) {
    val state = _uiState.value
    if (state.isLoadingSwipeDeck) return
    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isLoadingSwipeDeck = true,
          swipeError = null,
          swipeDeck = if (append) it.swipeDeck else emptyList(),
        )
      }
      runCatching {
          when (state.swipeSource) {
            PublicApiSource.ANILIST ->
              publicCatalogClient.searchAniList(state.catalogQuery).map { it.toSwipeCard() }
            PublicApiSource.JIKAN ->
              publicCatalogClient.searchJikan(state.catalogQuery).map { it.toSwipeCard() }
            PublicApiSource.WAIFU_PICS ->
              publicCatalogClient
                .fetchWaifuPicsGallery(state.selectedSfwCategory)
                .map { it.toSwipeCard() }
            PublicApiSource.BACKEND ->
              EngineApiClientFactory.create(state.serverUrl, state.jwtToken)
                .refreshRecommendations()
                .map { it.toSwipeCard() }
          }
        }
        .onSuccess { fetched ->
          _uiState.update { current ->
            val seenIds = buildSet {
              addAll(current.swipeDeck.map { it.id })
              addAll(current.swipeHistory.map { it.card.id })
            }
            val fresh = fetched.filter { it.id !in seenIds }.distinctBy { it.id }
            val merged = if (append) current.swipeDeck + fresh else fresh
            current.copy(
              swipeDeck = merged,
              isLoadingSwipeDeck = false,
              swipeError = null,
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isLoadingSwipeDeck = false,
              swipeError =
                "${state.swipeSource.label} indisponible : ${err.localizedMessage ?: "erreur réseau"}",
            )
          }
        }
    }
  }

  fun performSwipe(card: SwipeCardItem, direction: SwipeDirection) {
    val shouldAutoAppend: Boolean
    val addedToFav = direction == SwipeDirection.UP
    _uiState.update { current ->
      if (current.swipeDeck.none { it.id == card.id }) {
        return@update current
      }
      val nextDeck = current.swipeDeck.filterNot { it.id == card.id }
      val entry =
        SwipeHistoryEntry(
          card = card,
          direction = direction,
          addedToFavorites = addedToFav,
        )
      current.copy(
        swipeDeck = nextDeck,
        swipeHistory = (current.swipeHistory + entry).takeLast(30),
        swipeLikedCount = current.swipeLikedCount + if (direction == SwipeDirection.RIGHT) 1 else 0,
        swipePassedCount = current.swipePassedCount + if (direction == SwipeDirection.LEFT) 1 else 0,
        swipeSuperLikedCount =
          current.swipeSuperLikedCount + if (direction == SwipeDirection.UP) 1 else 0,
      )
    }
    shouldAutoAppend =
      _uiState.value.swipeSource == PublicApiSource.WAIFU_PICS &&
        _uiState.value.swipeDeck.size <= 3 &&
        !_uiState.value.isLoadingSwipeDeck

    when (direction) {
      SwipeDirection.LEFT -> sendFeedback(card.id, "dislike")
      SwipeDirection.RIGHT -> sendFeedback(card.id, "like")
      SwipeDirection.UP -> {
        addFavorite(
          characterId = card.id,
          slug = card.slug,
          name = card.name,
          universe = card.universe,
          archetype = card.archetype,
          description = card.description,
        )
        sendFeedback(card.id, "like")
      }
    }

    if (shouldAutoAppend) {
      loadSwipeDeck(append = true)
    }
  }

  fun undoLastSwipe() {
    var restored: SwipeHistoryEntry? = null
    _uiState.update { current ->
      val last = current.swipeHistory.lastOrNull() ?: return@update current
      restored = last
      current.copy(
        swipeDeck = listOf(last.card) + current.swipeDeck.filterNot { it.id == last.card.id },
        swipeHistory = current.swipeHistory.dropLast(1),
        swipeLikedCount =
          (current.swipeLikedCount - if (last.direction == SwipeDirection.RIGHT) 1 else 0)
            .coerceAtLeast(0),
        swipePassedCount =
          (current.swipePassedCount - if (last.direction == SwipeDirection.LEFT) 1 else 0)
            .coerceAtLeast(0),
        swipeSuperLikedCount =
          (current.swipeSuperLikedCount - if (last.direction == SwipeDirection.UP) 1 else 0)
            .coerceAtLeast(0),
        statusMessage = "Carte « ${last.card.name} » restaurée.",
      )
    }
    val entryToRemove = restored
    if (entryToRemove?.addedToFavorites == true) {
      removeFavorite(entryToRemove.card.id)
    }
  }

  fun loadRandomSfwImage(category: String = _uiState.value.selectedSfwCategory) {
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingIllustration = true) }
      runCatching { publicCatalogClient.fetchRandomWaifuPic(category) }
        .onSuccess { url ->
          _uiState.update {
            it.copy(
              randomIllustrationUrl = url,
              isLoadingIllustration = false,
              statusMessage =
                if (url == null) "Aucune image SFW reçue depuis waifu.pics." else it.statusMessage,
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isLoadingIllustration = false,
              statusMessage =
                "Waifu.pics indisponible : ${err.localizedMessage ?: "erreur réseau"}",
            )
          }
        }
    }
  }

  fun setThemeMode(mode: AppThemeMode) {
    _uiState.update { it.copy(themeMode = mode) }
    persistPreferencesToCloud()
  }

  fun setDensity(density: AppDensity) {
    _uiState.update { it.copy(density = density) }
    persistPreferencesToCloud()
  }

  fun setAnimationsEnabled(enabled: Boolean) {
    _uiState.update { it.copy(animationsEnabled = enabled) }
    persistPreferencesToCloud()
  }

  fun updateWeight(key: String, value: Float) {
    hasUnsavedWeights = true
    val v = value.toDouble().coerceIn(0.0, 1.0)
    _uiState.update { state ->
      val w = state.weights
      val updated =
        when (key) {
          "personality" -> w.copy(personality = v)
          "appearance_style" -> w.copy(appearanceStyle = v)
          "archetype" -> w.copy(archetype = v)
          "behavior" -> w.copy(behavior = v)
          "universe_atmosphere" -> w.copy(universeAtmosphere = v)
          "narrative_role" -> w.copy(narrativeRole = v)
          else -> w
        }
      state.copy(weights = updated)
    }
  }

  fun dismissMessage() {
    _uiState.update { it.copy(statusMessage = null) }
  }

  fun checkHealth() {
    val state = _uiState.value
    viewModelScope.launch {
      _uiState.update { it.copy(connectionStatus = ConnectionStatus.Checking, statusMessage = null) }
      runCatching { EngineApiClientFactory.create(state.serverUrl, state.jwtToken).health() }
        .onSuccess { health ->
          _uiState.update {
            it.copy(
              connectionStatus = ConnectionStatus.Connected(health),
              statusMessage = "Serveur /api/v1/ joignable (v${health.version}).",
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              connectionStatus =
                ConnectionStatus.Error(
                  err.localizedMessage ?: "Impossible de joindre le serveur /api/v1/."
                )
            )
          }
        }
    }
  }

  fun refreshRecommendations() {
    val state = _uiState.value
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingData = true, statusMessage = null) }
      runCatching {
          EngineApiClientFactory.create(state.serverUrl, state.jwtToken).refreshRecommendations()
        }
        .onSuccess { recs ->
          _uiState.update { it.copy(recommendations = recs, isLoadingData = false) }
          val modelVersion = recs.firstOrNull()?.modelVersion?.ifBlank { "v1" } ?: "v1"
          val minScore = recs.minOfOrNull { it.compatibility } ?: 0.0
          repository.recordSession(
            modelVersion = modelVersion,
            thresholdApplied = minScore,
            resultCount = recs.size,
          )
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isLoadingData = false,
              statusMessage =
                "Actualisation impossible : ${err.localizedMessage ?: "backend non connecté"}",
            )
          }
        }
    }
  }

  fun searchCatalog() {
    val state = _uiState.value
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingData = true, statusMessage = null) }
      runCatching {
          when (state.selectedCatalogSource) {
            PublicApiSource.ANILIST -> publicCatalogClient.searchAniList(state.catalogQuery)
            PublicApiSource.JIKAN -> publicCatalogClient.searchJikan(state.catalogQuery)
            PublicApiSource.WAIFU_PICS ->
              publicCatalogClient.fetchWaifuPicsGallery(state.selectedSfwCategory)
            PublicApiSource.BACKEND ->
              EngineApiClientFactory.create(state.serverUrl, state.jwtToken)
                .listCharacters(state.catalogQuery)
                .map { ch -> ch.copy(source = ch.source ?: "FastAPI") }
          }
        }
        .onSuccess { list -> _uiState.update { it.copy(catalog = list, isLoadingData = false) } }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isLoadingData = false,
              statusMessage =
                "${state.selectedCatalogSource.label} inaccessible : ${err.localizedMessage ?: "erreur réseau"}",
            )
          }
        }
    }
  }

  fun loadFavoritesAndHistory() {
    val state = _uiState.value
    viewModelScope.launch {
      _uiState.update { it.copy(isLoadingData = true, statusMessage = null) }
      val api = EngineApiClientFactory.create(state.serverUrl, state.jwtToken)
      runCatching { api.listFavorites() to api.getHistory() }
        .onSuccess { (favs, hist) ->
          favs.forEach { fav ->
            repository.saveFavorite(
              characterId = fav.id,
              slug = fav.slug,
              name = fav.canonicalName,
              universe = fav.universe,
              archetype = fav.archetype,
              description = fav.description,
            )
          }
          _uiState.update {
            it.copy(
              favorites = if (it.favorites.isEmpty()) favs else it.favorites,
              history = if (it.history.isEmpty()) hist else it.history,
              isLoadingData = false,
              statusMessage = "Synchronisé avec /api/v1/ et Firestore.",
            )
          }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isLoadingData = false,
              statusMessage =
                "Backend /api/v1/ indisponible (vos données Firestore restent affichées) : ${err.localizedMessage ?: "hors ligne"}",
            )
          }
        }
    }
  }

  fun sendFeedback(characterId: String, value: String) {
    val state = _uiState.value
    viewModelScope.launch {
      val cloudResult = repository.saveFeedback(characterId, value)
      val apiResult =
        runCatching {
          EngineApiClientFactory.create(state.serverUrl, state.jwtToken)
            .sendFeedback(characterId, FeedbackRequestDto(value))
        }
      val message =
        when {
          cloudResult.isSuccess && apiResult.isSuccess ->
            "Avis '$value' enregistré (Firestore + /api/v1/)."
          cloudResult.isSuccess ->
            "Avis '$value' sauvegardé dans Firestore (backend hors ligne)."
          else ->
            "Échec d'enregistrement de l'avis : ${cloudResult.exceptionOrNull()?.localizedMessage ?: "erreur"}"
        }
      _uiState.update { it.copy(statusMessage = message) }
    }
  }

  fun addFavorite(
    characterId: String,
    slug: String = characterId,
    name: String = characterId,
    universe: String? = null,
    archetype: String? = null,
    description: String? = null,
  ) {
    val state = _uiState.value
    viewModelScope.launch {
      val cloudResult =
        repository.saveFavorite(
          characterId = characterId,
          slug = slug,
          name = name,
          universe = universe,
          archetype = archetype,
          description = description,
        )
      val apiResult =
        runCatching {
          EngineApiClientFactory.create(state.serverUrl, state.jwtToken).addFavorite(characterId)
        }
      val message =
        when {
          cloudResult.isSuccess && apiResult.isSuccess ->
            "Ajouté aux favoris (Firestore + /api/v1/)."
          cloudResult.isSuccess ->
            "Ajouté aux favoris Firestore (backend hors ligne)."
          else ->
            "Échec favori : ${cloudResult.exceptionOrNull()?.localizedMessage ?: "erreur"}"
        }
      _uiState.update { it.copy(statusMessage = message) }
    }
  }

  fun removeFavorite(characterId: String) {
    viewModelScope.launch {
      repository
        .removeFavorite(characterId)
        .onSuccess {
          _uiState.update { it.copy(statusMessage = "Retiré des favoris Firestore.") }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              statusMessage = "Échec suppression : ${err.localizedMessage ?: "erreur"}"
            )
          }
        }
    }
  }

  fun rateCharacter(characterId: String, score: Int) {
    val clamped = score.coerceIn(1, 10)
    val state = _uiState.value
    viewModelScope.launch {
      val cloudResult = repository.saveRating(characterId, clamped)
      val apiResult =
        runCatching {
          EngineApiClientFactory.create(state.serverUrl, state.jwtToken)
            .rateCharacter(characterId, RatingRequestDto(clamped))
        }
      val message =
        when {
          cloudResult.isSuccess && apiResult.isSuccess ->
            "Note $clamped/10 enregistrée (Firestore + /api/v1/)."
          cloudResult.isSuccess ->
            "Note $clamped/10 sauvegardée dans Firestore (backend hors ligne)."
          else ->
            "Échec notation : ${cloudResult.exceptionOrNull()?.localizedMessage ?: "erreur"}"
        }
      _uiState.update { it.copy(statusMessage = message) }
    }
  }

  fun saveWeights() {
    val state = _uiState.value
    viewModelScope.launch {
      val cloudResult =
        repository.savePreferences(
          themeMode = state.themeMode.name,
          density = state.density.name,
          animationsEnabled = state.animationsEnabled,
          serverUrl = state.serverUrl,
          weights = WeightsMapDoc.fromDto(state.weights),
        )
      if (cloudResult.isSuccess) {
        hasUnsavedWeights = false
        hasUnsavedServerUrl = false
      }
      val apiResult =
        runCatching {
          EngineApiClientFactory.create(state.serverUrl, state.jwtToken).updateWeights(state.weights)
        }
      val message =
        when {
          cloudResult.isSuccess && apiResult.isSuccess ->
            "Poids enregistrés (Firestore + /api/v1/)."
          cloudResult.isSuccess ->
            "Poids sauvegardés dans Firestore (backend /api/v1/ hors ligne)."
          else ->
            "Échec sauvegarde poids : ${cloudResult.exceptionOrNull()?.localizedMessage ?: "erreur"}"
        }
      _uiState.update { it.copy(statusMessage = message) }
    }
  }
}
