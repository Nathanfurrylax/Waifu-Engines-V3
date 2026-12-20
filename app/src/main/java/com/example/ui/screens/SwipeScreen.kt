package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.ALLOWED_SFW_CATEGORIES
import com.example.data.PublicApiSource
import com.example.data.SwipeCardItem
import com.example.data.SwipeDirection
import com.example.ui.EngineUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.RoseAccent
import kotlin.math.abs
import kotlinx.coroutines.launch

@Composable
fun SwipeScreen(
  state: EngineUiState,
  onSourceChange: (PublicApiSource) -> Unit,
  onSfwCategoryChange: (String) -> Unit,
  onReload: () -> Unit,
  onSwipe: (SwipeCardItem, SwipeDirection) -> Unit,
  onUndo: () -> Unit,
  onRate: (String, Int) -> Unit,
) {
  val scope = rememberCoroutineScope()
  val haptics = LocalHapticFeedback.current
  val density = LocalDensity.current

  var detailCard by remember { mutableStateOf<SwipeCardItem?>(null) }
  var ratingCard by remember { mutableStateOf<SwipeCardItem?>(null) }

  LaunchedEffect(state.swipeSource) {
    if (state.swipeDeck.isEmpty() && !state.isLoadingSwipeDeck && state.swipeError == null) {
      onReload()
    }
  }

  detailCard?.let { card ->
    SwipeDetailDialog(
      card = card,
      savedRating = state.ratings[card.id],
      onDismiss = { detailCard = null },
      onRateClick = {
        detailCard = null
        ratingCard = card
      },
      onFavoriteClick = {
        detailCard = null
        onSwipe(card, SwipeDirection.UP)
      },
    )
  }

  ratingCard?.let { card ->
    val initialScore = (state.ratings[card.id] ?: 8).toFloat()
    var pendingScore by remember(card.id) { mutableFloatStateOf(initialScore) }
    AlertDialog(
      onDismissRequest = { ratingCard = null },
      title = { Text("Noter ${card.name}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Note sélectionnée : ${pendingScore.toInt()} / 10",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          Slider(
            value = pendingScore,
            onValueChange = { pendingScore = it },
            valueRange = 1f..10f,
            steps = 8,
            modifier = Modifier.testTag("swipe_rating_slider"),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onRate(card.id, pendingScore.toInt())
            ratingCard = null
          },
          modifier = Modifier.testTag("swipe_confirm_rating"),
        ) {
          Text("Enregistrer")
        }
      },
      dismissButton = {
        TextButton(onClick = { ratingCard = null }) { Text("Annuler") }
      },
    )
  }

  Column(
    modifier =
      Modifier.fillMaxSize()
        .padding(horizontal = state.density.cardPadding, vertical = 6.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    // Compact top header with session counters
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "Swipe & Découverte",
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          SessionPill(label = "${state.swipePassedCount}", color = RoseAccent, icon = Icons.Rounded.Close)
          SessionPill(label = "${state.swipeLikedCount}", color = EmeraldAccent, icon = Icons.Rounded.Favorite)
          SessionPill(label = "${state.swipeSuperLikedCount}", color = CyanAccent, icon = Icons.Rounded.Bookmark)
        }
      }
      IconButton(
        onClick = onReload,
        modifier = Modifier.testTag("swipe_reload_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Refresh,
          contentDescription = "Recharger les cartes",
          modifier = Modifier.size(24.dp),
        )
      }
    }

    // Source selector chips
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      PublicApiSource.entries.forEach { src ->
        FilterChip(
          selected = state.swipeSource == src,
          onClick = { onSourceChange(src) },
          label = { Text(src.label) },
          modifier = Modifier.testTag("swipe_source_chip_${src.name.lowercase()}"),
        )
      }
    }

    if (state.swipeSource == PublicApiSource.WAIFU_PICS) {
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        ALLOWED_SFW_CATEGORIES.forEach { cat ->
          FilterChip(
            selected = state.selectedSfwCategory == cat,
            onClick = { onSfwCategoryChange(cat) },
            label = { Text(cat) },
            modifier = Modifier.testTag("swipe_sfw_cat_$cat"),
          )
        }
      }
    }

    val topCard = state.swipeDeck.firstOrNull()
    val animOffset = remember(topCard?.id) { Animatable(Offset.Zero, Offset.VectorConverter) }
    var isAnimatingOut by remember(topCard?.id) { mutableStateOf(false) }

    // Responsive card deck stage
    BoxWithConstraints(
      modifier =
        Modifier.weight(1f)
          .fillMaxWidth()
          .testTag("swipe_deck_container"),
      contentAlignment = Alignment.Center,
    ) {
      val deckWidth = minOf(maxWidth, 440.dp)
      val deckWidthPx = with(density) { deckWidth.toPx() }.coerceAtLeast(1f)
      val deckHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
      val swipeThresholdX = deckWidthPx * 0.28f
      val swipeThresholdY = deckHeightPx * 0.22f

      fun launchSwipe(card: SwipeCardItem, direction: SwipeDirection) {
        if (isAnimatingOut) return
        isAnimatingOut = true
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        scope.launch {
          if (state.animationsEnabled) {
            val target =
              when (direction) {
                SwipeDirection.RIGHT -> Offset(deckWidthPx * 1.45f, -deckHeightPx * 0.08f)
                SwipeDirection.LEFT -> Offset(-deckWidthPx * 1.45f, -deckHeightPx * 0.08f)
                SwipeDirection.UP -> Offset(0f, -deckHeightPx * 1.35f)
              }
            animOffset.animateTo(
              targetValue = target,
              animationSpec = tween(durationMillis = 250),
            )
          }
          onSwipe(card, direction)
        }
      }

      when {
        state.isLoadingSwipeDeck && state.swipeDeck.isEmpty() -> {
          Surface(
            modifier = Modifier.width(deckWidth).fillMaxSize(),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
          ) {
            Column(
              modifier = Modifier.fillMaxSize().padding(24.dp),
              verticalArrangement = Arrangement.Center,
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              CircularProgressIndicator()
              Spacer(Modifier.height(14.dp))
              Text(
                text = "Chargement depuis ${state.swipeSource.label}…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
        state.swipeDeck.isEmpty() -> {
          Box(modifier = Modifier.widthIn(max = 460.dp)) {
            EmptyStateCard(
              icon = Icons.Rounded.Style,
              title =
                if (state.swipeError != null) "Source indisponible"
                else "Pile terminée",
              description =
                state.swipeError
                  ?: "Vous avez parcouru toutes les cartes de ${state.swipeSource.label}. Rechargez la pile ou changez de source.",
              actionLabel = "Recharger ${state.swipeSource.label}",
              onAction = onReload,
              actionTestTag = "swipe_empty_reload_button",
            )
          }
        }
        else -> {
          val dragProgress =
            (maxOf(abs(animOffset.value.x) / swipeThresholdX, (-animOffset.value.y) / swipeThresholdY))
              .coerceIn(0f, 1f)

          // Render back-to-front (up to 3 stacked cards)
          val visibleCards = state.swipeDeck.take(3)
          for (idx in visibleCards.lastIndex downTo 0) {
            val card = visibleCards[idx]
            val isTop = idx == 0

            val scale =
              when (idx) {
                0 -> 1f
                1 -> 0.94f + (0.06f * dragProgress)
                else -> 0.88f + (0.06f * dragProgress)
              }
            val offsetYDp =
              when (idx) {
                0 -> 0.dp
                1 -> (16f * (1f - dragProgress)).dp
                else -> (30f - (14f * dragProgress)).dp
              }
            val cardAlpha = if (idx == 2) 0.72f + (0.28f * dragProgress) else 1f

            val likeRatio =
              if (isTop) (animOffset.value.x / swipeThresholdX).coerceIn(0f, 1f) else 0f
            val passRatio =
              if (isTop) (-animOffset.value.x / swipeThresholdX).coerceIn(0f, 1f) else 0f
            val superRatio =
              if (isTop && abs(animOffset.value.x) < swipeThresholdX * 0.8f) {
                (-animOffset.value.y / swipeThresholdY).coerceIn(0f, 1f)
              } else {
                0f
              }

            var crossedThreshold by remember(card.id) { mutableStateOf(false) }

            SwipeCardSurface(
              card = card,
              savedRating = state.ratings[card.id],
              likeRatio = likeRatio,
              passRatio = passRatio,
              superRatio = superRatio,
              onOpenDetails = { if (isTop) detailCard = card },
              modifier =
                Modifier.width(deckWidth)
                  .fillMaxSize()
                  .padding(bottom = 12.dp)
                  .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    alpha = cardAlpha
                    translationY = with(density) { offsetYDp.toPx() }
                    if (isTop) {
                      translationX = animOffset.value.x
                      translationY += animOffset.value.y
                      rotationZ = (animOffset.value.x / deckWidthPx) * 14f
                    }
                  }
                  .then(
                    if (isTop) {
                      Modifier.testTag("swipe_top_card")
                        .pointerInput(card.id, isAnimatingOut) {
                          if (isAnimatingOut) return@pointerInput
                          detectDragGestures(
                            onDragEnd = {
                              scope.launch {
                                val dx = animOffset.value.x
                                val dy = animOffset.value.y
                                when {
                                  dx >= swipeThresholdX -> launchSwipe(card, SwipeDirection.RIGHT)
                                  dx <= -swipeThresholdX -> launchSwipe(card, SwipeDirection.LEFT)
                                  dy <= -swipeThresholdY -> launchSwipe(card, SwipeDirection.UP)
                                  else -> {
                                    crossedThreshold = false
                                    if (state.animationsEnabled) {
                                      animOffset.animateTo(
                                        Offset.Zero,
                                        spring(
                                          dampingRatio = Spring.DampingRatioMediumBouncy,
                                          stiffness = Spring.StiffnessMediumLow,
                                        ),
                                      )
                                    } else {
                                      animOffset.snapTo(Offset.Zero)
                                    }
                                  }
                                }
                              }
                            },
                            onDragCancel = {
                              scope.launch {
                                crossedThreshold = false
                                animOffset.animateTo(Offset.Zero, spring())
                              }
                            },
                            onDrag = { change, dragAmount ->
                              change.consume()
                              val next = animOffset.value + dragAmount
                              val over =
                                abs(next.x) >= swipeThresholdX || next.y <= -swipeThresholdY
                              if (over && !crossedThreshold) {
                                crossedThreshold = true
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                              } else if (!over) {
                                crossedThreshold = false
                              }
                              scope.launch { animOffset.snapTo(next) }
                            },
                          )
                        }
                    } else {
                      Modifier
                    }
                  ),
            )
          }
        }
      }

      // Action dock placed cleanly below the card deck inside the parent Column
    }

    // Bottom floating tactile action dock
    val activeCard = state.swipeDeck.firstOrNull()
    val deckWidthPxForBtn = with(density) { 400.dp.toPx() }
    val deckHeightPxForBtn = with(density) { 560.dp.toPx() }

    fun buttonSwipe(direction: SwipeDirection) {
      val card = activeCard ?: return
      if (isAnimatingOut) return
      isAnimatingOut = true
      haptics.performHapticFeedback(HapticFeedbackType.LongPress)
      scope.launch {
        if (state.animationsEnabled) {
          val target =
            when (direction) {
              SwipeDirection.RIGHT -> Offset(deckWidthPxForBtn * 1.45f, -deckHeightPxForBtn * 0.08f)
              SwipeDirection.LEFT -> Offset(-deckWidthPxForBtn * 1.45f, -deckHeightPxForBtn * 0.08f)
              SwipeDirection.UP -> Offset(0f, -deckHeightPxForBtn * 1.35f)
            }
          animOffset.animateTo(target, tween(durationMillis = 250))
        }
        onSwipe(card, direction)
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
      horizontalArrangement = Arrangement.SpaceEvenly,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      SwipeActionButton(
        icon = Icons.AutoMirrored.Rounded.Undo,
        contentDescription = "Annuler le dernier swipe",
        accent = AmberAccent,
        size = 48.dp,
        iconSize = 22.dp,
        enabled = state.swipeHistory.isNotEmpty() && !isAnimatingOut,
        testTag = "swipe_btn_undo",
        onClick = onUndo,
      )
      SwipeActionButton(
        icon = Icons.Rounded.Close,
        contentDescription = "Passer",
        accent = RoseAccent,
        size = 60.dp,
        iconSize = 30.dp,
        enabled = activeCard != null && !isAnimatingOut,
        testTag = "swipe_btn_pass",
        onClick = { buttonSwipe(SwipeDirection.LEFT) },
      )
      SwipeActionButton(
        icon = Icons.Rounded.Star,
        contentDescription = "Noter sur 10",
        accent = MaterialTheme.colorScheme.secondary,
        size = 48.dp,
        iconSize = 22.dp,
        enabled = activeCard != null && !isAnimatingOut,
        testTag = "swipe_btn_rate",
        onClick = { activeCard?.let { ratingCard = it } },
      )
      SwipeActionButton(
        icon = Icons.Rounded.Bookmark,
        contentDescription = "Super Like & Favori",
        accent = CyanAccent,
        size = 60.dp,
        iconSize = 28.dp,
        enabled = activeCard != null && !isAnimatingOut,
        testTag = "swipe_btn_super_like",
        onClick = { buttonSwipe(SwipeDirection.UP) },
      )
      SwipeActionButton(
        icon = Icons.Rounded.Favorite,
        contentDescription = "J'aime",
        accent = EmeraldAccent,
        size = 60.dp,
        iconSize = 28.dp,
        enabled = activeCard != null && !isAnimatingOut,
        testTag = "swipe_btn_like",
        onClick = { buttonSwipe(SwipeDirection.RIGHT) },
      )
    }
  }
}

@Composable
private fun SwipeCardSurface(
  card: SwipeCardItem,
  savedRating: Int?,
  likeRatio: Float,
  passRatio: Float,
  superRatio: Float,
  onOpenDetails: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Card(
    modifier = modifier,
    shape = RoundedCornerShape(28.dp),
    elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      // Full-bleed portrait or themed gradient fallback
      if (!card.imageUrl.isNullOrBlank()) {
        AsyncImage(
          model = card.imageUrl,
          contentDescription = card.name,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      } else {
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(
                Brush.linearGradient(
                  listOf(
                    MaterialTheme.colorScheme.primaryContainer,
                    MaterialTheme.colorScheme.secondaryContainer,
                    MaterialTheme.colorScheme.surface,
                  )
                )
              ),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.35f),
            modifier = Modifier.size(96.dp),
          )
        }
      }

      // Top subtle scrim for pills contrast
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(92.dp)
            .align(Alignment.TopCenter)
            .background(
              Brush.verticalGradient(
                listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent)
              )
            )
      )

      // Bottom rich scrim for crisp typography
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(220.dp)
            .align(Alignment.BottomCenter)
            .background(
              Brush.verticalGradient(
                listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f), Color.Black.copy(alpha = 0.92f))
              )
            )
      )

      // Top provenance + engine score pills
      Row(
        modifier = Modifier.fillMaxWidth().padding(14.dp).align(Alignment.TopCenter),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          shape = RoundedCornerShape(99.dp),
          color = Color.Black.copy(alpha = 0.58f),
          border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
        ) {
          Text(
            text = card.sourceLabel,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          )
        }
        if (card.compatibility != null && card.confidence != null) {
          Surface(
            shape = RoundedCornerShape(99.dp),
            color = EmeraldAccent.copy(alpha = 0.88f),
          ) {
            Text(
              text = "${card.compatibility.toInt()}% • conf. ${card.confidence.toInt()}%",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = Color.Black,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
          }
        } else if (savedRating != null) {
          Surface(
            shape = RoundedCornerShape(99.dp),
            color = AmberAccent.copy(alpha = 0.9f),
          ) {
            Text(
              text = "★ $savedRating/10",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = Color.Black,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
          }
        }
      }

      // Dynamic tilted Tinder-style stamps
      if (likeRatio > 0.05f) {
        SwipeStamp(
          text = "J'AIME",
          color = EmeraldAccent,
          rotation = -14f,
          alpha = likeRatio,
          modifier = Modifier.align(Alignment.TopStart).padding(top = 68.dp, start = 22.dp).testTag("swipe_stamp_like"),
        )
      }
      if (passRatio > 0.05f) {
        SwipeStamp(
          text = "PASSER",
          color = RoseAccent,
          rotation = 14f,
          alpha = passRatio,
          modifier = Modifier.align(Alignment.TopEnd).padding(top = 68.dp, end = 22.dp).testTag("swipe_stamp_pass"),
        )
      }
      if (superRatio > 0.05f) {
        SwipeStamp(
          text = "FAVORI ★",
          color = CyanAccent,
          rotation = 0f,
          alpha = superRatio,
          modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 172.dp).testTag("swipe_stamp_super"),
        )
      }

      // Bottom card info overlay
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .align(Alignment.BottomCenter)
            .clickable { onOpenDetails() }
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.Bottom,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = card.name,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          val subtitle = listOfNotNull(card.universe, card.archetype).joinToString(" • ")
          if (subtitle.isNotBlank()) {
            Text(
              text = subtitle,
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.Medium,
              color = Color.White.copy(alpha = 0.88f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          if (card.description.isNotBlank()) {
            Text(
              text = card.description,
              style = MaterialTheme.typography.bodySmall,
              color = Color.White.copy(alpha = 0.78f),
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        Spacer(Modifier.width(8.dp))
        IconButton(
          onClick = onOpenDetails,
          modifier = Modifier.testTag("swipe_btn_info"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Info,
            contentDescription = "Voir les détails",
            tint = Color.White,
            modifier = Modifier.size(26.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun SwipeStamp(
  text: String,
  color: Color,
  rotation: Float,
  alpha: Float,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.rotate(rotation).alpha(alpha.coerceIn(0f, 1f)),
    shape = RoundedCornerShape(10.dp),
    color = Color.Black.copy(alpha = 0.35f),
    border = BorderStroke(3.dp, color),
  ) {
    Text(
      text = text,
      color = color,
      fontSize = 24.sp,
      fontWeight = FontWeight.Black,
      letterSpacing = 2.sp,
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
    )
  }
}

@Composable
private fun SwipeActionButton(
  icon: ImageVector,
  contentDescription: String,
  accent: Color,
  size: Dp,
  iconSize: Dp,
  enabled: Boolean,
  testTag: String,
  onClick: () -> Unit,
) {
  val tint = if (enabled) accent else accent.copy(alpha = 0.35f)
  Surface(
    onClick = onClick,
    enabled = enabled,
    shape = CircleShape,
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 4.dp,
    shadowElevation = if (enabled) 6.dp else 0.dp,
    border = BorderStroke(1.5.dp, tint.copy(alpha = 0.55f)),
    modifier = Modifier.size(size.coerceAtLeast(48.dp)).testTag(testTag),
  ) {
    Box(contentAlignment = Alignment.Center) {
      Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        tint = tint,
        modifier = Modifier.size(iconSize),
      )
    }
  }
}

@Composable
private fun SessionPill(label: String, color: Color, icon: ImageVector) {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
    Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
    Text(text = label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = color)
  }
}

@Composable
private fun SwipeDetailDialog(
  card: SwipeCardItem,
  savedRating: Int?,
  onDismiss: () -> Unit,
  onRateClick: () -> Unit,
  onFavoriteClick: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(card.name) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (!card.imageUrl.isNullOrBlank()) {
          AsyncImage(
            model = card.imageUrl,
            contentDescription = card.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(14.dp)),
          )
        }
        Text(
          text =
            listOfNotNull(card.sourceLabel, card.universe, card.archetype)
              .joinToString(" • ")
              .ifBlank { "Fiche personnage" },
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (card.compatibility != null && card.confidence != null) {
          Text(
            text =
              "Compatibilité : ${card.compatibility.toInt()} % • Confiance : ${card.confidence.toInt()} % (${if (card.isEstimated) "Estimation" else "Calibré"})",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        if (savedRating != null) {
          Text(
            text = "Votre note : $savedRating / 10",
            style = MaterialTheme.typography.bodySmall,
            color = AmberAccent,
            fontWeight = FontWeight.Bold,
          )
        }
        if (card.description.isNotBlank()) {
          Text(text = card.description, style = MaterialTheme.typography.bodyMedium)
        }
        if (card.traits.isNotEmpty()) {
          Text("Caractéristiques", style = MaterialTheme.typography.labelLarge)
          card.traits.forEach { t ->
            Text(
              text = "• ${t.category} : ${t.value} (${t.status}, conf. ${(t.confidence * 100).toInt()}%)",
              style = MaterialTheme.typography.bodySmall,
            )
          }
        }
        if (card.reasons.isNotEmpty()) {
          Text("Explications du moteur", style = MaterialTheme.typography.labelLarge)
          card.reasons.forEach { r ->
            Text(text = "• ${r.detail}", style = MaterialTheme.typography.bodySmall)
          }
        }
      }
    },
    confirmButton = {
      Button(onClick = onFavoriteClick) { Text("Ajouter aux favoris") }
    },
    dismissButton = {
      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        TextButton(onClick = onRateClick) { Text("Noter") }
        TextButton(onClick = onDismiss) { Text("Fermer") }
      }
    },
  )
}
