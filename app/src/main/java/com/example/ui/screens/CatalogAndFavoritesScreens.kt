package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.clickable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CharacterSummaryDto
import com.example.ui.EngineUiState
import com.example.ui.components.EmptyStateCard

@Composable
fun CatalogScreen(
  state: EngineUiState,
  onQueryChange: (String) -> Unit,
  onSearch: () -> Unit,
  onAddFavorite: (CharacterSummaryDto) -> Unit,
) {
  var selectedCharacter by remember { mutableStateOf<CharacterSummaryDto?>(null) }

  selectedCharacter?.let { charItem ->
    AlertDialog(
      onDismissRequest = { selectedCharacter = null },
      title = { Text(charItem.canonicalName) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = listOfNotNull(charItem.universe, charItem.archetype).joinToString(" • ").ifBlank { "Univers non renseigné" },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (charItem.description.isNotBlank()) {
            Text(text = charItem.description, style = MaterialTheme.typography.bodyMedium)
          }
          Spacer(Modifier.height(4.dp))
          Text("Caractéristiques & statuts", style = MaterialTheme.typography.labelLarge)
          if (charItem.traits.isEmpty()) {
            Text(
              text = "Aucun trait renseigné (donnée inconnue non pénalisée).",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            charItem.traits.forEach { trait ->
              val statusLabel =
                when (trait.status) {
                  "confirmed" -> "Confirmé"
                  "estimated" -> "Estimé"
                  "unknown" -> "Inconnu"
                  "absent" -> "Absent"
                  "contradictory" -> "Contradictoire"
                  else -> trait.status
                }
              Text(
                text = "• ${trait.category} : ${trait.value} ($statusLabel, conf. ${(trait.confidence * 100).toInt()}%)",
                style = MaterialTheme.typography.bodySmall,
              )
            }
          }
        }
      },
      confirmButton = {
        Button(onClick = { onAddFavorite(charItem) }) { Text("Favori") }
      },
      dismissButton = {
        TextButton(onClick = { selectedCharacter = null }) { Text("Fermer") }
      },
    )
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(horizontal = state.density.cardPadding),
    verticalArrangement = Arrangement.spacedBy(state.density.itemSpacing),
  ) {
    item {
      Spacer(Modifier.height(4.dp))
      Text(
        text = "Catalogue commun",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
      )
      Text(
        text = "Recherche multi-sources avec statuts de traits (confirmé, estimé, inconnu…)",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = state.catalogQuery,
          onValueChange = onQueryChange,
          label = { Text("Rechercher un personnage") },
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("catalog_search_input"),
        )
        Button(onClick = onSearch, modifier = Modifier.testTag("catalog_search_button")) {
          Icon(Icons.Rounded.Search, contentDescription = "Rechercher", modifier = Modifier.size(20.dp))
        }
      }
    }

    if (state.isLoadingData) {
      item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
    }

    if (state.catalog.isEmpty()) {
      item {
        EmptyStateCard(
          icon = Icons.Rounded.Search,
          title = "Catalogue vide ou hors ligne",
          description =
            "Aucune fiche fictive n'est injectée. Démarrez votre backend FastAPI et lancez une recherche pour interroger /api/v1/characters.",
          actionLabel = "Interroger /api/v1/characters",
          onAction = onSearch,
          actionTestTag = "catalog_retry_button",
        )
      }
    } else {
      items(state.catalog, key = { it.id }) { charItem ->
        Card(
          modifier =
            Modifier.fillMaxWidth()
              .clickable { selectedCharacter = charItem }
              .testTag("catalog_card_${charItem.id}"),
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = charItem.canonicalName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text = listOfNotNull(charItem.universe, charItem.archetype).joinToString(" • "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              if (charItem.description.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(text = charItem.description, style = MaterialTheme.typography.bodySmall)
              }
            }
            IconButton(
              onClick = { onAddFavorite(charItem) },
              modifier = Modifier.testTag("catalog_fav_${charItem.id}"),
            ) {
              Icon(Icons.Rounded.BookmarkBorder, contentDescription = "Ajouter aux favoris")
            }
          }
        }
      }
    }
    item { Spacer(Modifier.height(12.dp)) }
  }
}

@Composable
fun FavoritesScreen(
  state: EngineUiState,
  onLoad: () -> Unit,
  onRemoveFavorite: (String) -> Unit,
) {
  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(horizontal = state.density.cardPadding),
    verticalArrangement = Arrangement.spacedBy(state.density.itemSpacing),
  ) {
    item {
      Spacer(Modifier.height(4.dp))
      Text(
        text = "Favoris & Historique",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
      )
      Text(
        text = "Collection privée synchronisée avec Firestore (isolée par compte Google)",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    if (state.favorites.isEmpty()) {
      item {
        EmptyStateCard(
          icon = Icons.Rounded.BookmarkBorder,
          title = "Aucun favori enregistré",
          description =
            "Ajoutez des personnages depuis Découverte ou Catalogue pour les synchroniser dans Firestore, ou importez depuis /api/v1/favorites.",
          actionLabel = "Synchroniser avec /api/v1/",
          onAction = onLoad,
          actionTestTag = "load_favorites_button",
        )
      }
    } else {
      items(state.favorites, key = { it.id }) { fav ->
        Card(
          modifier = Modifier.fillMaxWidth().testTag("favorite_card_${fav.id}"),
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(text = fav.canonicalName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
              Text(
                text = listOfNotNull(fav.universe, fav.archetype).joinToString(" • ").ifBlank { "Univers inconnu" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            IconButton(
              onClick = { onRemoveFavorite(fav.id) },
              modifier = Modifier.testTag("remove_fav_${fav.id}"),
            ) {
              Icon(Icons.Rounded.DeleteOutline, contentDescription = "Retirer des favoris")
            }
          }
        }
      }
    }

    item {
      Spacer(Modifier.height(8.dp))
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(20.dp))
        Text(text = "Historique des sessions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
      }
    }

    if (state.history.isEmpty()) {
      item {
        Text(
          text = "Aucune session enregistrée pour le moment.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    } else {
      items(state.history, key = { it.id }) { session ->
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
          Column(modifier = Modifier.padding(12.dp)) {
            Text(text = "Modèle ${session.modelVersion}", style = MaterialTheme.typography.labelLarge)
            Text(
              text = "Seuil dynamique : ${session.thresholdApplied} • ${session.createdAt}",
              style = MaterialTheme.typography.bodySmall,
            )
          }
        }
      }
    }

    item { Spacer(Modifier.height(12.dp)) }
  }
}
