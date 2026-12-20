package com.example.data

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class HealthResponseDto(
  val status: String,
  val version: String,
  val environment: String,
  @Json(name = "database_configured") val databaseConfigured: Boolean,
  @Json(name = "auth_configured") val authConfigured: Boolean,
  @Json(name = "embedding_version") val embeddingVersion: String,
)

@JsonClass(generateAdapter = true)
data class RecommendationReasonDto(
  val trait: String,
  val similarity: Double,
  val detail: String,
)

@JsonClass(generateAdapter = true)
data class RecommendationItemDto(
  @Json(name = "character_id") val characterId: String,
  val slug: String,
  val name: String = "",
  val universe: String? = null,
  val archetype: String? = null,
  val description: String = "",
  val compatibility: Double,
  val confidence: Double,
  @Json(name = "is_estimated") val isEstimated: Boolean = true,
  val category: String,
  val reasons: List<RecommendationReasonDto> = emptyList(),
  @Json(name = "unknown_traits_ignored") val unknownTraitsIgnored: List<String> = emptyList(),
  @Json(name = "model_version") val modelVersion: String = "",
)

@JsonClass(generateAdapter = true)
data class TraitItemDto(
  val category: String,
  val value: String,
  val status: String,
  val intensity: Double? = null,
  val confidence: Double = 0.0,
)

@JsonClass(generateAdapter = true)
data class CharacterSummaryDto(
  val id: String,
  val slug: String,
  @Json(name = "canonical_name") val canonicalName: String,
  val universe: String? = null,
  val description: String = "",
  val archetype: String? = null,
  val traits: List<TraitItemDto> = emptyList(),
  @Json(name = "image_url") val imageUrl: String? = null,
  val source: String? = null,
)

@JsonClass(generateAdapter = true)
data class RatingRequestDto(val score: Int)

@JsonClass(generateAdapter = true)
data class FeedbackRequestDto(val value: String)

@JsonClass(generateAdapter = true)
data class WeightPreferencesDto(
  val personality: Double = 0.25,
  @Json(name = "appearance_style") val appearanceStyle: Double = 0.20,
  val archetype: Double = 0.20,
  val behavior: Double = 0.15,
  @Json(name = "universe_atmosphere") val universeAtmosphere: Double = 0.10,
  @Json(name = "narrative_role") val narrativeRole: Double = 0.10,
)

@JsonClass(generateAdapter = true)
data class SessionHistoryDto(
  val id: String,
  @Json(name = "model_version") val modelVersion: String,
  @Json(name = "threshold_applied") val thresholdApplied: Double,
  @Json(name = "created_at") val createdAt: String,
)
