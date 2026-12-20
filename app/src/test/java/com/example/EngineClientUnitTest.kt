package com.example

import com.example.data.EngineApiClientFactory
import com.example.data.WeightPreferencesDto
import com.example.ui.EngineViewModel
import com.example.ui.theme.AppDensity
import com.example.ui.theme.AppThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class EngineClientUnitTest {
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
  fun viewModel_updatesThemeDensityAnimationsAndWeights() {
    val vm = EngineViewModel()
    vm.setThemeMode(AppThemeMode.CYBERPUNK)
    vm.setDensity(AppDensity.COMPACT)
    vm.setAnimationsEnabled(false)
    vm.updateWeight("personality", 0.5f)
    val state = vm.uiState.value
    assertEquals(AppThemeMode.CYBERPUNK, state.themeMode)
    assertEquals(AppDensity.COMPACT, state.density)
    assertFalse(state.animationsEnabled)
    assertEquals(0.5, state.weights.personality, 0.0001)
  }
}
