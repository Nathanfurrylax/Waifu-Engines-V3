package com.example

import com.example.data.CharacterSummaryDto
import com.example.data.EngineApiClientFactory
import com.example.data.FavoriteCharacterDoc
import com.example.data.PublicApiParser
import com.example.data.PublicApiSource
import com.example.data.PublicCatalogDataSource
import com.example.data.RecommendationHistoryDoc
import com.example.data.SwipeDirection
import com.example.data.UserPreferencesDoc
import com.example.data.WaifuUserDataSource
import com.example.data.WeightPreferencesDto
import com.example.data.WeightsMapDoc
import com.example.ui.EngineViewModel
import com.example.ui.theme.AppDensity
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class FakeUserDataSource : WaifuUserDataSource {
  val prefs = MutableStateFlow<UserPreferencesDoc?>(null)
  val favorites = MutableStateFlow<List<FavoriteCharacterDoc>>(emptyList())
  val ratings = MutableStateFlow<Map<String, Int>>(emptyMap())
  val feedback = MutableStateFlow<Map<String, String>>(emptyMap())
  val history = MutableStateFlow<List<RecommendationHistoryDoc>>(emptyList())
  var savedPrefsCount = 0
  val savedFavorites = mutableListOf<String>()
  val removedFavorites = mutableListOf<String>()
  val savedFeedback = mutableListOf<Pair<String, String>>()

  override fun observePreferences(userId: String): Flow<UserPreferencesDoc?> = prefs

  override fun observeFavorites(userId: String): Flow<List<FavoriteCharacterDoc>> = favorites

  override fun observeRatings(userId: String): Flow<Map<String, Int>> = ratings

  override fun observeFeedback(userId: String): Flow<Map<String, String>> = feedback

  override fun observeHistory(userId: String): Flow<List<RecommendationHistoryDoc>> = history

  override suspend fun savePreferences(
    themeMode: String,
    density: String,
    animationsEnabled: Boolean,
    serverUrl: String,
    weights: WeightsMapDoc,
  ): Result<Unit> {
    savedPrefsCount++
    prefs.value =
      UserPreferencesDoc(
        id = "u1",
        userId = "u1",
        themeMode = themeMode,
        density = density,
        animationsEnabled = animationsEnabled,
        serverUrl = serverUrl,
        weights = weights,
      )
    return Result.success(Unit)
  }

  override suspend fun saveFavorite(
    characterId: String,
    slug: String,
    name: String,
    universe: String?,
    archetype: String?,
    description: String?,
  ): Result<Unit> {
    savedFavorites.add(characterId)
    return Result.success(Unit)
  }

  override suspend fun removeFavorite(characterId: String): Result<Unit> {
    removedFavorites.add(characterId)
    return Result.success(Unit)
  }

  override suspend fun saveRating(characterId: String, score: Int): Result<Unit> =
    Result.success(Unit)

  override suspend fun saveFeedback(characterId: String, value: String): Result<Unit> {
    savedFeedback.add(characterId to value)
    return Result.success(Unit)
  }

  override suspend fun recordSession(
    modelVersion: String,
    thresholdApplied: Double,
    resultCount: Int,
  ): Result<Unit> = Result.success(Unit)
}

private class FakePublicCatalogClient : PublicCatalogDataSource {
  override suspend fun searchAniList(query: String): List<CharacterSummaryDto> =
    listOf(
      CharacterSummaryDto(
        id = "anilist_1",
        slug = "anilist-1",
        canonicalName = "Frieren",
        universe = "Sousou no Frieren",
        source = "AniList",
      ),
      CharacterSummaryDto(
        id = "anilist_2",
        slug = "anilist-2",
        canonicalName = "Fern",
        universe = "Sousou no Frieren",
        source = "AniList",
      ),
    )

  override suspend fun searchJikan(query: String): List<CharacterSummaryDto> =
    listOf(
      CharacterSummaryDto(
        id = "jikan_1",
        slug = "jikan-1",
        canonicalName = "Violet Evergarden",
        source = "Jikan / MAL",
      )
    )

  override suspend fun fetchWaifuPicsGallery(category: String): List<CharacterSummaryDto> =
    listOf(
      CharacterSummaryDto(
        id = "wp_${category}_abc123",
        slug = "wp-$category-abc123",
        canonicalName = "Illustration SFW ($category)",
        source = "Waifu.pics",
      )
    )

  override suspend fun fetchRandomWaifuPic(category: String): String =
    "https://i.waifu.pics/$category.jpg"
}

@OptIn(ExperimentalCoroutinesApi::class)
class EngineClientUnitTest {
  private val testDispatcher = StandardTestDispatcher()

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun normalizeBaseUrl_addsSchemeAndApiV1Prefix() {
    assertEquals(
      "http://10.0.2.2:8000/api/v1/",
      EngineApiClientFactory.normalizeBaseUrl("http://10.0.2.2:8000"),
    )
    assertEquals(
      "http://localhost:8000/api/v1/",
      EngineApiClientFactory.normalizeBaseUrl("localhost:8000/"),
    )
    assertEquals(
      "https://api.example.com/api/v1/",
      EngineApiClientFactory.normalizeBaseUrl("https://api.example.com/api/v1"),
    )
  }

  @Test
  fun defaultWeights_sumToOne() {
    val w = WeightPreferencesDto()
    val sum =
      w.personality +
        w.appearanceStyle +
        w.archetype +
        w.behavior +
        w.universeAtmosphere +
        w.narrativeRole
    assertEquals(1.0, sum, 0.0001)
  }

  @Test
  fun viewModel_updatesThemeDensityAnimationsWeightsAndPersists() = runTest {
    val fakeRepo = FakeUserDataSource()
    val vm =
      EngineViewModel(
        repository = fakeRepo,
        currentUserId = "u1",
        publicCatalogClient = FakePublicCatalogClient(),
      )
    vm.setThemeMode(AppThemeMode.CYBERPUNK)
    vm.setDensity(AppDensity.COMPACT)
    vm.setAnimationsEnabled(false)
    vm.updateWeight("personality", 0.5f)
    advanceUntilIdle()

    val state = vm.uiState.value
    assertEquals(AppThemeMode.CYBERPUNK, state.themeMode)
    assertEquals(AppDensity.COMPACT, state.density)
    assertFalse(state.animationsEnabled)
    assertEquals(0.5, state.weights.personality, 0.0001)
    assertEquals(3, fakeRepo.savedPrefsCount)
  }

  @Test
  fun viewModel_switchesBetweenThreePublicApisAndLoadsSfwImage() = runTest {
    val vm =
      EngineViewModel(
        repository = FakeUserDataSource(),
        currentUserId = "u1",
        publicCatalogClient = FakePublicCatalogClient(),
      )
    vm.setCatalogSource(PublicApiSource.ANILIST)
    advanceUntilIdle()
    assertEquals("AniList", vm.uiState.value.catalog.first().source)

    vm.setCatalogSource(PublicApiSource.JIKAN)
    advanceUntilIdle()
    assertEquals("Jikan / MAL", vm.uiState.value.catalog.first().source)

    vm.setCatalogSource(PublicApiSource.WAIFU_PICS)
    advanceUntilIdle()
    assertEquals("Waifu.pics", vm.uiState.value.catalog.first().source)

    vm.loadRandomSfwImage("neko")
    advanceUntilIdle()
    assertEquals("https://i.waifu.pics/neko.jpg", vm.uiState.value.randomIllustrationUrl)
  }

  @Test(expected = IllegalArgumentException::class)
  fun publicApiParser_rejectsNonSfwCategory() {
    PublicApiParser.validateSfwCategory("nsfw")
  }

  @Test
  fun publicApiParser_cleansAniListHtmlAndSpoilers() {
    val cleaned = PublicApiParser.cleanAniListDescription("~!secret!~ An <b>elven</b> mage.")
    assertFalse(cleaned.contains("secret"))
    assertFalse(cleaned.contains("<b>"))
    assertTrue(cleaned.contains("elven"))
  }

  @Test
  fun viewModel_swipeLikePassSuperLikeAndUndo() = runTest {
    val fakeRepo = FakeUserDataSource()
    val vm =
      EngineViewModel(
        repository = fakeRepo,
        currentUserId = "u1",
        publicCatalogClient = FakePublicCatalogClient(),
      )
    vm.setSwipeSource(PublicApiSource.ANILIST)
    advanceUntilIdle()
    assertEquals(2, vm.uiState.value.swipeDeck.size)

    val first = vm.uiState.value.swipeDeck.first()
    vm.performSwipe(first, SwipeDirection.UP)
    advanceUntilIdle()
    assertEquals(1, vm.uiState.value.swipeDeck.size)
    assertEquals(1, vm.uiState.value.swipeSuperLikedCount)
    assertTrue(fakeRepo.savedFavorites.contains(first.id))
    assertTrue(fakeRepo.savedFeedback.contains(first.id to "like"))

    vm.undoLastSwipe()
    advanceUntilIdle()
    assertEquals(2, vm.uiState.value.swipeDeck.size)
    assertEquals(first.id, vm.uiState.value.swipeDeck.first().id)
    assertEquals(0, vm.uiState.value.swipeSuperLikedCount)
    assertTrue(fakeRepo.removedFavorites.contains(first.id))

    val second = vm.uiState.value.swipeDeck[1]
    vm.performSwipe(first, SwipeDirection.RIGHT)
    vm.performSwipe(second, SwipeDirection.LEFT)
    advanceUntilIdle()
    assertEquals(0, vm.uiState.value.swipeDeck.size)
    assertEquals(1, vm.uiState.value.swipeLikedCount)
    assertEquals(1, vm.uiState.value.swipePassedCount)
    assertTrue(fakeRepo.savedFeedback.contains(second.id to "dislike"))
  }
}
