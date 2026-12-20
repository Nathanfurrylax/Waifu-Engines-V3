package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class WeightsMapDoc(
  val personality: Double = 0.25,
  val appearanceStyle: Double = 0.20,
  val archetype: Double = 0.20,
  val behavior: Double = 0.15,
  val universeAtmosphere: Double = 0.10,
  val narrativeRole: Double = 0.10,
) {
  fun toDto(): WeightPreferencesDto =
    WeightPreferencesDto(
      personality = personality,
      appearanceStyle = appearanceStyle,
      archetype = archetype,
      behavior = behavior,
      universeAtmosphere = universeAtmosphere,
      narrativeRole = narrativeRole,
    )

  fun toFirestoreMap(): Map<String, Double> =
    mapOf(
      "personality" to personality.coerceIn(0.0, 1.0),
      "appearanceStyle" to appearanceStyle.coerceIn(0.0, 1.0),
      "archetype" to archetype.coerceIn(0.0, 1.0),
      "behavior" to behavior.coerceIn(0.0, 1.0),
      "universeAtmosphere" to universeAtmosphere.coerceIn(0.0, 1.0),
      "narrativeRole" to narrativeRole.coerceIn(0.0, 1.0),
    )

  companion object {
    fun fromDto(dto: WeightPreferencesDto): WeightsMapDoc =
      WeightsMapDoc(
        personality = dto.personality.coerceIn(0.0, 1.0),
        appearanceStyle = dto.appearanceStyle.coerceIn(0.0, 1.0),
        archetype = dto.archetype.coerceIn(0.0, 1.0),
        behavior = dto.behavior.coerceIn(0.0, 1.0),
        universeAtmosphere = dto.universeAtmosphere.coerceIn(0.0, 1.0),
        narrativeRole = dto.narrativeRole.coerceIn(0.0, 1.0),
      )
  }
}

@Keep
@IgnoreExtraProperties
data class UserPreferencesDoc(
  @DocumentId val id: String = "",
  val userId: String = "",
  val themeMode: String = "DARK",
  val density: String = "COMFORTABLE",
  val animationsEnabled: Boolean = true,
  val serverUrl: String = "http://10.0.2.2:8000",
  val weights: WeightsMapDoc = WeightsMapDoc(),
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FavoriteCharacterDoc(
  @DocumentId val id: String = "",
  val userId: String = "",
  val slug: String = "",
  val name: String = "",
  val universe: String? = null,
  val archetype: String? = null,
  val description: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toSummaryDto(): CharacterSummaryDto =
    CharacterSummaryDto(
      id = id,
      slug = slug.ifBlank { id },
      canonicalName = name.ifBlank { slug.ifBlank { id } },
      universe = universe,
      description = description.orEmpty(),
      archetype = archetype,
    )
}

@Keep
@IgnoreExtraProperties
data class UserRatingDoc(
  @DocumentId val id: String = "",
  val userId: String = "",
  val score: Int = 5,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserFeedbackDoc(
  @DocumentId val id: String = "",
  val userId: String = "",
  val value: String = "neutral",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class RecommendationHistoryDoc(
  @DocumentId val id: String = "",
  val userId: String = "",
  val modelVersion: String = "",
  val thresholdApplied: Double = 0.0,
  val resultCount: Int = 0,
  @ServerTimestamp val createdAt: Timestamp? = null,
) {
  fun toSessionDto(): SessionHistoryDto =
    SessionHistoryDto(
      id = id,
      modelVersion = modelVersion,
      thresholdApplied = thresholdApplied,
      createdAt = createdAt?.toDate()?.toInstant()?.toString() ?: "En cours…",
    )
}
