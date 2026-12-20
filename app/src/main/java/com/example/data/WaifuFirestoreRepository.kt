package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

interface WaifuUserDataSource {
  fun observePreferences(userId: String): Flow<UserPreferencesDoc?>

  fun observeFavorites(userId: String): Flow<List<FavoriteCharacterDoc>>

  fun observeRatings(userId: String): Flow<Map<String, Int>>

  fun observeFeedback(userId: String): Flow<Map<String, String>>

  fun observeHistory(userId: String): Flow<List<RecommendationHistoryDoc>>

  suspend fun savePreferences(
    themeMode: String,
    density: String,
    animationsEnabled: Boolean,
    serverUrl: String,
    weights: WeightsMapDoc,
  ): Result<Unit>

  suspend fun saveFavorite(
    characterId: String,
    slug: String,
    name: String,
    universe: String? = null,
    archetype: String? = null,
    description: String? = null,
  ): Result<Unit>

  suspend fun removeFavorite(characterId: String): Result<Unit>

  suspend fun saveRating(characterId: String, score: Int): Result<Unit>

  suspend fun saveFeedback(characterId: String, value: String): Result<Unit>

  suspend fun recordSession(
    modelVersion: String,
    thresholdApplied: Double,
    resultCount: Int,
  ): Result<Unit>
}

class WaifuFirestoreRepository(
  private val firestore: FirebaseFirestore,
  private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
) : WaifuUserDataSource {

  constructor(
    context: Context,
  ) : this(
    firestore =
      FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id)),
    auth = FirebaseAuth.getInstance(),
  )

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("Connexion Google requise pour synchroniser les données.")

  private fun normalizeValidId(raw: String): String {
    val trimmed = raw.trim()
    require(trimmed.isNotEmpty() && trimmed.length <= 128 && VALID_ID_REGEX.matches(trimmed)) {
      "Identifiant Firestore invalide."
    }
    return trimmed
  }

  private fun userDocRef(userId: String) =
    firestore.collection(COLLECTION_USERS).document(normalizeValidId(userId))

  override fun observePreferences(userId: String): Flow<UserPreferencesDoc?> {
    val path = "$COLLECTION_USERS/$userId"
    return userDocRef(userId)
      .snapshots()
      .map { snap ->
        snap.toObject(
          UserPreferencesDoc::class.java,
          DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
        )
      }
      .catch { e ->
        handleFirestoreError(e, OperationType.GET, path, auth)
        throw e
      }
  }

  override fun observeFavorites(userId: String): Flow<List<FavoriteCharacterDoc>> {
    val path = "$COLLECTION_USERS/$userId/$COLLECTION_FAVORITES"
    return userDocRef(userId)
      .collection(COLLECTION_FAVORITES)
      .orderBy("updatedAt", Query.Direction.DESCENDING)
      .snapshots()
      .map { snap ->
        snap.documents.mapNotNull { doc ->
          doc.toObject(
            FavoriteCharacterDoc::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
      }
      .catch { e ->
        handleFirestoreError(e, OperationType.LIST, path, auth)
        throw e
      }
  }

  override fun observeRatings(userId: String): Flow<Map<String, Int>> {
    val path = "$COLLECTION_USERS/$userId/$COLLECTION_RATINGS"
    return userDocRef(userId)
      .collection(COLLECTION_RATINGS)
      .snapshots()
      .map { snap ->
        snap.documents.mapNotNull { doc ->
          val rating =
            doc.toObject(
              UserRatingDoc::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
          rating?.let { doc.id to it.score }
        }.toMap()
      }
      .catch { e ->
        handleFirestoreError(e, OperationType.LIST, path, auth)
        throw e
      }
  }

  override fun observeFeedback(userId: String): Flow<Map<String, String>> {
    val path = "$COLLECTION_USERS/$userId/$COLLECTION_FEEDBACK"
    return userDocRef(userId)
      .collection(COLLECTION_FEEDBACK)
      .snapshots()
      .map { snap ->
        snap.documents.mapNotNull { doc ->
          val fb =
            doc.toObject(
              UserFeedbackDoc::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
          fb?.let { doc.id to it.value }
        }.toMap()
      }
      .catch { e ->
        handleFirestoreError(e, OperationType.LIST, path, auth)
        throw e
      }
  }

  override fun observeHistory(userId: String): Flow<List<RecommendationHistoryDoc>> {
    val path = "$COLLECTION_USERS/$userId/$COLLECTION_HISTORY"
    return userDocRef(userId)
      .collection(COLLECTION_HISTORY)
      .orderBy("createdAt", Query.Direction.DESCENDING)
      .limit(30)
      .snapshots()
      .map { snap ->
        snap.documents.mapNotNull { doc ->
          doc.toObject(
            RecommendationHistoryDoc::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
      }
      .catch { e ->
        handleFirestoreError(e, OperationType.LIST, path, auth)
        throw e
      }
  }

  override suspend fun savePreferences(
    themeMode: String,
    density: String,
    animationsEnabled: Boolean,
    serverUrl: String,
    weights: WeightsMapDoc,
  ): Result<Unit> {
    val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
    val path = "$COLLECTION_USERS/$uid"
    return try {
      require(themeMode in ALLOWED_THEMES) { "Thème invalide : $themeMode" }
      require(density in ALLOWED_DENSITIES) { "Densité invalide : $density" }
      val safeUrl = serverUrl.trim().take(300)
      val ref = userDocRef(uid)
      val weightsMap = weights.toFirestoreMap()
      val exists = ref.get().await().exists()
      if (exists) {
        ref
          .update(
            mapOf(
              "themeMode" to themeMode,
              "density" to density,
              "animationsEnabled" to animationsEnabled,
              "serverUrl" to safeUrl,
              "weights" to weightsMap,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      } else {
        ref
          .set(
            mapOf(
              "userId" to uid,
              "themeMode" to themeMode,
              "density" to density,
              "animationsEnabled" to animationsEnabled,
              "serverUrl" to safeUrl,
              "weights" to weightsMap,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path, auth)
      Result.failure(e)
    }
  }

  override suspend fun saveFavorite(
    characterId: String,
    slug: String,
    name: String,
    universe: String?,
    archetype: String?,
    description: String?,
  ): Result<Unit> {
    val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
    val safeId = runCatching { normalizeValidId(characterId) }.getOrElse { return Result.failure(it) }
    val path = "$COLLECTION_USERS/$uid/$COLLECTION_FAVORITES/$safeId"
    return try {
      val safeSlug = slug.trim().ifEmpty { safeId }.take(128)
      val safeName = name.trim().ifEmpty { safeSlug }.take(160)
      val ref = userDocRef(uid).collection(COLLECTION_FAVORITES).document(safeId)
      val exists = ref.get().await().exists()

      val optionalFields =
        mapOf<String, Any?>(
            "universe" to universe?.trim()?.takeIf { it.isNotEmpty() }?.take(160),
            "archetype" to archetype?.trim()?.takeIf { it.isNotEmpty() }?.take(120),
            "description" to description?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
          )
          .filterValues { it != null }

      if (exists) {
        val updateMap =
          mutableMapOf<String, Any>(
            "slug" to safeSlug,
            "name" to safeName,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        optionalFields.forEach { (k, v) -> if (v != null) updateMap[k] = v }
        ref.update(updateMap).await()
      } else {
        val createMap =
          mutableMapOf<String, Any>(
            "userId" to uid,
            "slug" to safeSlug,
            "name" to safeName,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        optionalFields.forEach { (k, v) -> if (v != null) createMap[k] = v }
        ref.set(createMap).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path, auth)
      Result.failure(e)
    }
  }

  override suspend fun removeFavorite(characterId: String): Result<Unit> {
    val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
    val safeId = runCatching { normalizeValidId(characterId) }.getOrElse { return Result.failure(it) }
    val path = "$COLLECTION_USERS/$uid/$COLLECTION_FAVORITES/$safeId"
    return try {
      userDocRef(uid).collection(COLLECTION_FAVORITES).document(safeId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path, auth)
      Result.failure(e)
    }
  }

  override suspend fun saveRating(characterId: String, score: Int): Result<Unit> {
    val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
    val safeId = runCatching { normalizeValidId(characterId) }.getOrElse { return Result.failure(it) }
    val path = "$COLLECTION_USERS/$uid/$COLLECTION_RATINGS/$safeId"
    return try {
      val clampedScore = score.coerceIn(1, 10)
      val ref = userDocRef(uid).collection(COLLECTION_RATINGS).document(safeId)
      val exists = ref.get().await().exists()
      if (exists) {
        ref.update(mapOf("score" to clampedScore, "updatedAt" to FieldValue.serverTimestamp())).await()
      } else {
        ref
          .set(
            mapOf(
              "userId" to uid,
              "score" to clampedScore,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path, auth)
      Result.failure(e)
    }
  }

  override suspend fun saveFeedback(characterId: String, value: String): Result<Unit> {
    val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
    val safeId = runCatching { normalizeValidId(characterId) }.getOrElse { return Result.failure(it) }
    val path = "$COLLECTION_USERS/$uid/$COLLECTION_FEEDBACK/$safeId"
    return try {
      require(value in ALLOWED_FEEDBACK) { "Avis invalide : $value" }
      val ref = userDocRef(uid).collection(COLLECTION_FEEDBACK).document(safeId)
      val exists = ref.get().await().exists()
      if (exists) {
        ref.update(mapOf("value" to value, "updatedAt" to FieldValue.serverTimestamp())).await()
      } else {
        ref
          .set(
            mapOf(
              "userId" to uid,
              "value" to value,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path, auth)
      Result.failure(e)
    }
  }

  override suspend fun recordSession(
    modelVersion: String,
    thresholdApplied: Double,
    resultCount: Int,
  ): Result<Unit> {
    val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
    val sessionId = UUID.randomUUID().toString()
    val path = "$COLLECTION_USERS/$uid/$COLLECTION_HISTORY/$sessionId"
    return try {
      val safeVersion = modelVersion.trim().ifEmpty { "unknown" }.take(64)
      userDocRef(uid)
        .collection(COLLECTION_HISTORY)
        .document(sessionId)
        .set(
          mapOf(
            "userId" to uid,
            "modelVersion" to safeVersion,
            "thresholdApplied" to thresholdApplied.coerceIn(0.0, 100.0),
            "resultCount" to resultCount.coerceIn(0, 500),
            "createdAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path, auth)
      Result.failure(e)
    }
  }

  companion object {
    const val COLLECTION_USERS = "users"
    const val COLLECTION_FAVORITES = "favorites"
    const val COLLECTION_RATINGS = "ratings"
    const val COLLECTION_FEEDBACK = "feedback"
    const val COLLECTION_HISTORY = "history"

    private val VALID_ID_REGEX = Regex("^[A-Za-z0-9_-]+$")
    private val ALLOWED_THEMES = setOf("AUTO", "DARK", "LIGHT", "COLORED", "CYBERPUNK", "NEON")
    private val ALLOWED_DENSITIES = setOf("COMPACT", "COMFORTABLE", "SPACIOUS")
    private val ALLOWED_FEEDBACK = setOf("like", "neutral", "dislike", "not_interested")
  }
}
