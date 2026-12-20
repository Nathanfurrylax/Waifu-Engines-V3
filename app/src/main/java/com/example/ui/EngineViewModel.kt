package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CharacterSummaryDto
import com.example.data.EngineApiClientFactory
import com.example.data.FeedbackRequestDto
import com.example.data.HealthResponseDto
import com.example.data.RatingRequestDto
import com.example.data.RecommendationItemDto
import com.example.data.SessionHistoryDto
import com.example.data.WeightPreferencesDto
import com.example.ui.theme.AppDensity
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
  val catalogQuery: String = "",
  val recommendations: List<RecommendationItemDto> = emptyList(),
  val catalog: List<CharacterSummaryDto> = emptyList(),
  val favorites: List<CharacterSummaryDto> = emptyList(),
  val history: List<SessionHistoryDto> = emptyList(),
  val isLoadingData: Boolean = false,
  val statusMessage: String? = null,
  val weights: WeightPreferencesDto = WeightPreferencesDto(),
  val themeMode: AppThemeMode = AppThemeMode.DARK,
  val density: AppDensity = AppDensity.COMFORTABLE,
  val animationsEnabled: Boolean = true,
)

class EngineViewModel : ViewModel() {
  private val _uiState = MutableStateFlow(EngineUiState())
  val uiState: StateFlow<EngineUiState> = _uiState.asStateFlow()

  fun updateServerUrl(url: String) {
    _uiState.update { it.copy(serverUrl = url) }
  }

  fun updateJwtToken(token: String) {
    _uiState.update { it.copy(jwtToken = token) }
  }

  fun setCategoryFilter(filter: String) {
    _uiState.update { it.copy(selectedCategoryFilter = filter) }
  }

  fun setCatalogQuery(query: String) {
    _uiState.update { it.copy(catalogQuery = query) }
  }

  fun setThemeMode(mode: AppThemeMode) {
    _uiState.update { it.copy(themeMode = mode) }
  }

  fun setDensity(density: AppDensity) {
    _uiState.update { it.copy(density = density) }
  }

  fun setAnimationsEnabled(enabled: Boolean) {
    _uiState.update { it.copy(animationsEnabled = enabled) }
  }

  fun updateWeight(key: String, value: Float) {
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
          EngineApiClientFactory.create(state.serverUrl, state.jwtToken)
            .listCharacters(state.catalogQuery)
        }
        .onSuccess { list -> _uiState.update { it.copy(catalog = list, isLoadingData = false) } }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isLoadingData = false,
              statusMessage = "Catalogue inaccessible : ${err.localizedMessage ?: "erreur réseau"}",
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
          _uiState.update { it.copy(favorites = favs, history = hist, isLoadingData = false) }
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              isLoadingData = false,
              statusMessage = "Données privées indisponibles : ${err.localizedMessage ?: "JWT requis"}",
            )
          }
        }
    }
  }

  fun sendFeedback(characterId: String, value: String) {
    val state = _uiState.value
    viewModelScope.launch {
      runCatching {
          EngineApiClientFactory.create(state.serverUrl, state.jwtToken)
            .sendFeedback(characterId, FeedbackRequestDto(value))
        }
        .onSuccess { _uiState.update { it.copy(statusMessage = "Avis '$value' enregistré.") } }
        .onFailure { err ->
          _uiState.update {
            it.copy(statusMessage = "Échec d'envoi de l'avis : ${err.localizedMessage ?: "hors ligne"}")
          }
        }
    }
  }

  fun addFavorite(characterId: String) {
    val state = _uiState.value
    viewModelScope.launch {
      runCatching {
          EngineApiClientFactory.create(state.serverUrl, state.jwtToken).addFavorite(characterId)
        }
        .onSuccess { _uiState.update { it.copy(statusMessage = "Ajouté aux favoris.") } }
        .onFailure { err ->
          _uiState.update {
            it.copy(statusMessage = "Échec favori : ${err.localizedMessage ?: "hors ligne"}")
          }
        }
    }
  }

  fun rateCharacter(characterId: String, score: Int) {
    val state = _uiState.value
    viewModelScope.launch {
      runCatching {
          EngineApiClientFactory.create(state.serverUrl, state.jwtToken)
            .rateCharacter(characterId, RatingRequestDto(score.coerceIn(1, 10)))
        }
        .onSuccess { _uiState.update { it.copy(statusMessage = "Note $score/10 enregistrée.") } }
        .onFailure { err ->
          _uiState.update {
            it.copy(statusMessage = "Échec notation : ${err.localizedMessage ?: "hors ligne"}")
          }
        }
    }
  }

  fun saveWeights() {
    val state = _uiState.value
    viewModelScope.launch {
      runCatching {
          EngineApiClientFactory.create(state.serverUrl, state.jwtToken).updateWeights(state.weights)
        }
        .onSuccess { _uiState.update { it.copy(statusMessage = "Poids enregistrés sur /api/v1/.") } }
        .onFailure { err ->
          _uiState.update {
            it.copy(
              statusMessage =
                "Sauvegarde serveur impossible (conservés localement) : ${err.localizedMessage ?: "hors ligne"}"
            )
          }
        }
    }
  }
}
