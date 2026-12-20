package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ui.EngineUiState
import com.example.ui.components.ConnectionBanner
import com.example.ui.theme.AppDensity
import com.example.ui.theme.AppThemeMode

@Composable
fun ProfileScreen(
  state: EngineUiState,
  onServerUrlChange: (String) -> Unit,
  onJwtChange: (String) -> Unit,
  onTestHealth: () -> Unit,
  onWeightChange: (String, Float) -> Unit,
  onSaveWeights: () -> Unit,
  onThemeChange: (AppThemeMode) -> Unit,
  onDensityChange: (AppDensity) -> Unit,
  onAnimationsToggle: (Boolean) -> Unit,
) {
  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(horizontal = state.density.cardPadding),
    verticalArrangement = Arrangement.spacedBy(state.density.itemSpacing),
  ) {
    item {
      Spacer(Modifier.height(4.dp))
      Text(
        text = "Profil & Paramètres",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
      )
      Text(
        text = "Connexion API commune, pondérations et personnalisation visuelle",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    item { ConnectionBanner(status = state.connectionStatus, onTestConnection = onTestHealth) }

    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Connexion au backend FastAPI", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
          OutlinedTextField(
            value = state.serverUrl,
            onValueChange = onServerUrlChange,
            label = { Text("URL serveur (ex. http://10.0.2.2:8000)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("server_url_input"),
          )
          OutlinedTextField(
            value = state.jwtToken,
            onValueChange = onJwtChange,
            label = { Text("Jeton JWT Supabase (optionnel pour /health)") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth().testTag("jwt_input"),
          )
          Text(
            text = "Sécurité : aucune clé service_role ne doit jamais être saisie dans l'application Android.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Pondération des 6 groupes (§7.1)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
          WeightSlider("Personnalité", state.weights.personality.toFloat()) { onWeightChange("personality", it) }
          WeightSlider("Apparence & style", state.weights.appearanceStyle.toFloat()) { onWeightChange("appearance_style", it) }
          WeightSlider("Archétype", state.weights.archetype.toFloat()) { onWeightChange("archetype", it) }
          WeightSlider("Comportement & capacités", state.weights.behavior.toFloat()) { onWeightChange("behavior", it) }
          WeightSlider("Univers & ambiance", state.weights.universeAtmosphere.toFloat()) { onWeightChange("universe_atmosphere", it) }
          WeightSlider("Rôle narratif", state.weights.narrativeRole.toFloat()) { onWeightChange("narrative_role", it) }
          Button(onClick = onSaveWeights, modifier = Modifier.fillMaxWidth().testTag("save_weights_button")) {
            Text("Enregistrer sur /api/v1/preferences/weights")
          }
        }
      }
    }

    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text("Personnalisation visuelle (§15.2)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            AppThemeMode.entries.forEach { mode ->
              FilterChip(
                selected = state.themeMode == mode,
                onClick = { onThemeChange(mode) },
                label = { Text(mode.label) },
                modifier = Modifier.testTag("theme_${mode.name.lowercase()}"),
              )
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            AppDensity.entries.forEach { d ->
              FilterChip(
                selected = state.density == d,
                onClick = { onDensityChange(d) },
                label = { Text(d.label) },
                modifier = Modifier.testTag("density_${d.name.lowercase()}"),
              )
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Animations actives", style = MaterialTheme.typography.bodyMedium)
            Switch(
              checked = state.animationsEnabled,
              onCheckedChange = onAnimationsToggle,
              modifier = Modifier.testTag("animations_switch"),
            )
          }
        }
      }
    }

    item { Spacer(Modifier.height(12.dp)) }
  }
}

@Composable
private fun WeightSlider(label: String, value: Float, onValueChange: (Float) -> Unit) {
  Column {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      Text(label, style = MaterialTheme.typography.bodySmall)
      Text("${(value * 100).toInt()} %", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
    }
    Slider(value = value, onValueChange = onValueChange, valueRange = 0f..1f)
  }
}
