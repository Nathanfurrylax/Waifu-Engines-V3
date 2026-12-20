package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.ThumbDownOffAlt
import androidx.compose.material.icons.rounded.ThumbUpOffAlt
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Slider
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.RecommendationItemDto
import com.example.ui.EngineUiState
import com.example.ui.components.ConnectionBanner
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ScoreMeter

private val CategoryFilters =
  listOf(
    "all" to "Toutes",
    "direct_similarity" to "Directes (40%)",
    "neighbor_discovery" to "Voisines (35%)",
    "free_exploration" to "Libres (25%)",
  )

@Composable
fun DiscoverScreen(
  state: EngineUiState,
  onTestConnection: () -> Unit,
  onRefresh: () -> Unit,
  onSelectCategory: (String) -> Unit,
  onFavorite: (RecommendationItemDto) -> Unit,
  onFeedback: (String, String) -> Unit,
  onRate: (String, Int) -> Unit,
  onSfwCategoryChange: (String) -> Unit,
  onLoadRandomIllustration: () -> Unit,
) {
  val filtered =
    remember(state.recommendations, state.selectedCategoryFilter) {
      if (state.selectedCategoryFilter == "all") state.recommendations
      else state.recommendations.filter { it.category == state.selectedCategoryFilter }
    }

  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(horizontal = state.density.cardPadding),
    verticalArrangement = Arrangement.spacedBy(state.density.itemSpacing),
  ) {
    item {
      Spacer(Modifier.height(4.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Waifu Engine",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = "Moteur commun • Compatibilité ≠ probabilité",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(
          onClick = onRefresh,
          modifier = Modifier.testTag("refresh_recommendations_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = "Actualiser les recommandations",
            modifier = Modifier.size(24.dp),
          )
        }
      }
    }

    item { ConnectionBanner(status = state.connectionStatus, onTestConnection = onTestConnection) }

    item {
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        CategoryFilters.forEach { (key, label) ->
          FilterChip(
            selected = state.selectedCategoryFilter == key,
            onClick = { onSelectCategory(key) },
            label = { Text(label) },
            modifier = Modifier.testTag("filter_$key"),
          )
        }
      }
    }

    if (state.isLoadingData) {
      item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
    }

    if (filtered.isEmpty()) {
      item {
        EmptyStateCard(
          icon = Icons.Rounded.AutoAwesome,
          title = "Aucune suggestion chargée",
          description =
            "Cette application ne génère aucune donnée fictive. Connectez votre backend FastAPI (/api/v1/) relié à Supabase pour calculer des recommandations réelles (seuil dynamique, MMR, exploration 40/35/25).",
          actionLabel = "Charger depuis /api/v1/",
          onAction = onRefresh,
          actionTestTag = "load_recommendations_button",
        )
      }
    } else {
      items(filtered, key = { it.characterId }) { item ->
        RecommendationCard(
          item = item,
          savedRating = state.ratings[item.characterId],
          savedFeedback = state.feedbackMap[item.characterId],
          animationsEnabled = state.animationsEnabled,
          onFavorite = { onFavorite(item) },
          onFeedback = { fb -> onFeedback(item.characterId, fb) },
          onRate = { score -> onRate(item.characterId, score) },
        )
      }
    }

    item {
      Card(
        modifier = Modifier.fillMaxWidth().testTag("waifu_pics_spotlight_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Illustration SFW (Waifu.pics)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text = "Image aléatoire sans métadonnée de traits",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            TextButton(
              onClick = onLoadRandomIllustration,
              modifier = Modifier.testTag("refresh_waifu_pic_button"),
            ) {
              Text(if (state.isLoadingIllustration) "Chargement…" else "Nouvelle")
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            listOf("waifu", "neko", "smile", "wave", "happy", "megumin").forEach { cat ->
              FilterChip(
                selected = state.selectedSfwCategory == cat,
                onClick = { onSfwCategoryChange(cat) },
                label = { Text(cat) },
                modifier = Modifier.testTag("discover_sfw_$cat"),
              )
            }
          }

          if (!state.randomIllustrationUrl.isNullOrBlank()) {
            AsyncImage(
              model = state.randomIllustrationUrl,
              contentDescription = "Illustration SFW Waifu.pics (${state.selectedSfwCategory})",
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(14.dp)),
            )
          }
        }
      }
    }

    item { Spacer(Modifier.height(12.dp)) }
  }
}

@Composable
private fun RecommendationCard(
  item: RecommendationItemDto,
  savedRating: Int?,
  savedFeedback: String?,
  animationsEnabled: Boolean,
  onFavorite: () -> Unit,
  onFeedback: (String) -> Unit,
  onRate: (Int) -> Unit,
) {
  var showReasons by remember { mutableStateOf(false) }
  var showRatingDialog by remember { mutableStateOf(false) }
  var pendingRating by remember(savedRating) { mutableFloatStateOf((savedRating ?: 8).toFloat()) }

  if (showRatingDialog) {
    AlertDialog(
      onDismissRequest = { showRatingDialog = false },
      title = { Text("Noter ${item.name.ifBlank { item.slug }}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Note sélectionnée : ${pendingRating.toInt()} / 10",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          Slider(
            value = pendingRating,
            onValueChange = { pendingRating = it },
            valueRange = 1f..10f,
            steps = 8,
            modifier = Modifier.testTag("rating_slider_${item.characterId}"),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onRate(pendingRating.toInt())
            showRatingDialog = false
          },
          modifier = Modifier.testTag("confirm_rating_${item.characterId}"),
        ) {
          Text("Enregistrer")
        }
      },
      dismissButton = {
        TextButton(onClick = { showRatingDialog = false }) { Text("Annuler") }
      },
    )
  }

  Card(
    modifier = Modifier.fillMaxWidth().testTag("rec_card_${item.characterId}"),
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = item.name.ifBlank { item.slug },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text =
              listOfNotNull(item.universe, item.archetype)
                .joinToString(" • ")
                .ifBlank { "Catégorie : ${item.category}" },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        AssistChip(
          onClick = { showReasons = !showReasons },
          label = { Text(if (item.isEstimated) "Estimation" else "Calibré") },
          modifier = Modifier.testTag("toggle_reasons_${item.characterId}"),
        )
      }

      if (item.description.isNotBlank()) {
        Text(text = item.description, style = MaterialTheme.typography.bodyMedium)
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ScoreMeter("Compatibilité", item.compatibility, isPrimary = true, modifier = Modifier.weight(1f))
        ScoreMeter("Confiance", item.confidence, isPrimary = false, modifier = Modifier.weight(1f))
      }

      if (savedRating != null || savedFeedback != null) {
        Text(
          text =
            buildString {
              if (savedRating != null) append("Note enregistrée : $savedRating/10")
              if (savedRating != null && savedFeedback != null) append(" • ")
              if (savedFeedback != null) append("Avis : $savedFeedback")
            },
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
      }

      if (animationsEnabled) {
        AnimatedVisibility(visible = showReasons) { ReasonsBlock(item) }
      } else if (showReasons) {
        ReasonsBlock(item)
      }

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = onFavorite, modifier = Modifier.testTag("fav_${item.characterId}")) {
          Icon(Icons.Rounded.FavoriteBorder, contentDescription = "Ajouter aux favoris", modifier = Modifier.size(22.dp))
        }
        IconButton(onClick = { onFeedback("like") }, modifier = Modifier.testTag("like_${item.characterId}")) {
          Icon(Icons.Rounded.ThumbUpOffAlt, contentDescription = "J'aime", modifier = Modifier.size(22.dp))
        }
        IconButton(onClick = { onFeedback("neutral") }, modifier = Modifier.testTag("neutral_${item.characterId}")) {
          Icon(Icons.Rounded.RemoveCircleOutline, contentDescription = "Neutre", modifier = Modifier.size(22.dp))
        }
        IconButton(onClick = { onFeedback("dislike") }, modifier = Modifier.testTag("dislike_${item.characterId}")) {
          Icon(Icons.Rounded.ThumbDownOffAlt, contentDescription = "Je n'aime pas", modifier = Modifier.size(22.dp))
        }
        IconButton(onClick = { onFeedback("not_interested") }, modifier = Modifier.testTag("skip_${item.characterId}")) {
          Icon(Icons.Rounded.Block, contentDescription = "Pas intéressé", modifier = Modifier.size(22.dp))
        }
        IconButton(
          onClick = { showRatingDialog = true },
          modifier = Modifier.testTag("rate_${item.characterId}"),
        ) {
          Icon(Icons.Rounded.StarOutline, contentDescription = "Noter sur 10", modifier = Modifier.size(22.dp))
        }
        TextButton(onClick = { showReasons = !showReasons }) {
          Text(if (showReasons) "Masquer" else "Détails")
        }
      }
    }
  }
}

@Composable
private fun ReasonsBlock(item: RecommendationItemDto) {
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Text(
      text = "Raisons vérifiables (modèle ${item.modelVersion.ifBlank { "n/a" }})",
      style = MaterialTheme.typography.labelMedium,
      fontWeight = FontWeight.SemiBold,
    )
    item.reasons.forEach { reason ->
      Text(
        text = "• ${reason.detail}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    if (item.unknownTraitsIgnored.isNotEmpty()) {
      Text(
        text =
          "Traits inconnus non pénalisés : ${item.unknownTraitsIgnored.joinToString(", ")}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.secondary,
      )
    }
  }
}
