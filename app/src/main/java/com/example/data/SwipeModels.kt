package com.example.data

enum class SwipeDirection {
  LEFT,
  RIGHT,
  UP,
}

data class SwipeCardItem(
  val id: String,
  val slug: String,
  val name: String,
  val universe: String? = null,
  val archetype: String? = null,
  val description: String = "",
  val imageUrl: String? = null,
  val sourceLabel: String = "",
  val traits: List<TraitItemDto> = emptyList(),
  val compatibility: Double? = null,
  val confidence: Double? = null,
  val isEstimated: Boolean = true,
  val category: String? = null,
  val reasons: List<RecommendationReasonDto> = emptyList(),
)

data class SwipeHistoryEntry(
  val card: SwipeCardItem,
  val direction: SwipeDirection,
  val addedToFavorites: Boolean = false,
)

fun CharacterSummaryDto.toSwipeCard(): SwipeCardItem =
  SwipeCardItem(
    id = id,
    slug = slug.ifBlank { id },
    name = canonicalName.ifBlank { slug.ifBlank { id } },
    universe = universe,
    archetype = archetype,
    description = description,
    imageUrl = imageUrl,
    sourceLabel = source ?: "Catalogue",
    traits = traits,
    compatibility = null,
    confidence = null,
    isEstimated = true,
  )

fun RecommendationItemDto.toSwipeCard(): SwipeCardItem =
  SwipeCardItem(
    id = characterId,
    slug = slug.ifBlank { characterId },
    name = name.ifBlank { slug.ifBlank { characterId } },
    universe = universe,
    archetype = archetype,
    description = description,
    imageUrl = null,
    sourceLabel = "FastAPI /api/v1/",
    compatibility = compatibility,
    confidence = confidence,
    isEstimated = isEstimated,
    category = category,
    reasons = reasons,
  )
