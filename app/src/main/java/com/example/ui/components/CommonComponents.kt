package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.ConnectionStatus

@Composable
fun ConnectionBanner(
  status: ConnectionStatus,
  onTestConnection: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val (icon, title, detail, accent) =
    when (status) {
      is ConnectionStatus.Disconnected ->
        BannerStyle(
          Icons.Rounded.CloudOff,
          "Backend /api/v1/ non connecté",
          "Configurez l'URL FastAPI + JWT dans Profil pour charger des données réelles.",
          MaterialTheme.colorScheme.secondary,
        )
      is ConnectionStatus.Checking ->
        BannerStyle(
          Icons.Rounded.Sync,
          "Vérification en cours...",
          "Appel réseau vers /api/v1/health.",
          MaterialTheme.colorScheme.primary,
        )
      is ConnectionStatus.Connected ->
        BannerStyle(
          Icons.Rounded.CheckCircle,
          "Connecté (API v${status.health.version})",
          "Base: ${if (status.health.databaseConfigured) "OK" else "non configurée"} • Auth: ${if (status.health.authConfigured) "OK" else "non configurée"}",
          MaterialTheme.colorScheme.tertiary,
        )
      is ConnectionStatus.Error ->
        BannerStyle(
          Icons.Rounded.ErrorOutline,
          "Connexion impossible",
          status.message,
          MaterialTheme.colorScheme.error,
        )
    }

  Card(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
  ) {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .background(
            Brush.horizontalGradient(
              listOf(accent.copy(alpha = 0.14f), MaterialTheme.colorScheme.surface)
            )
          )
          .padding(16.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier.size(40.dp).clip(CircleShape).background(accent.copy(alpha = 0.2f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(imageVector = icon, contentDescription = title, tint = accent, modifier = Modifier.size(22.dp))
      }
      Spacer(Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(
          text = detail,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Spacer(Modifier.width(8.dp))
      Button(
        onClick = onTestConnection,
        modifier = Modifier.testTag("test_health_button"),
      ) {
        Text("Tester")
      }
    }
  }
}

private data class BannerStyle(
  val icon: ImageVector,
  val title: String,
  val detail: String,
  val color: androidx.compose.ui.graphics.Color,
)

@Composable
fun ScoreMeter(label: String, value: Double, isPrimary: Boolean, modifier: Modifier = Modifier) {
  val fraction = (value / 100.0).coerceIn(0.0, 1.0).toFloat()
  val barColor = if (isPrimary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
  Column(modifier = modifier) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = "${value.toInt()} %",
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = barColor,
      )
    }
    Spacer(Modifier.height(4.dp))
    LinearProgressIndicator(
      progress = { fraction },
      modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp)),
      color = barColor,
      trackColor = MaterialTheme.colorScheme.surfaceVariant,
    )
  }
}

@Composable
fun EmptyStateCard(
  icon: ImageVector,
  title: String,
  description: String,
  actionLabel: String? = null,
  onAction: (() -> Unit)? = null,
  actionTestTag: String = "empty_state_action",
) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(24.dp),
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 2.dp,
  ) {
    Column(
      modifier = Modifier.padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier =
          Modifier.size(56.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onPrimaryContainer,
          modifier = Modifier.size(28.dp),
        )
      }
      Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
      Text(
        text = description,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      if (actionLabel != null && onAction != null) {
        Button(onClick = onAction, modifier = Modifier.testTag(actionTestTag)) {
          Text(actionLabel)
        }
      }
    }
  }
}
